#!/usr/bin/env python3
"""Independent C5 reception: pinned snapshots, actual C0/C1, evidence hashes, negative fixtures.

No runtime imports or registry mutation. Full C0 scope conditions are an audit
sidecar: the abbreviated #236 snapshots stay byte-identical to their source.
"""
import argparse
import hashlib
import json
from pathlib import Path
import subprocess
import sys

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[3]
OUT = ROOT / 'docs/evidence/c5-reception-20261029'
BASE = '70d70d494f3f51ae64fab1155ff69f67597ba556'
SOURCES = {'227': '858c50b799e23fa30b7050e6c123ef83965a5b28',
           '236': '64fc1b4bdee965bd9f3afdf8c0ff5397bc3f15e3',
           '230': 'f15076f22c700d32da5782c390b7e544d49e4bab',
           '237': 'e2c318a620a2d53f94dda195d1e9818cfa9a996f',
           '226': '4b9a99442e4a4a98406ca097a882d9b85ac0419f',
           '235': '02a564a877c1bf650bccaf195a3b42562f21d14b'}
PREFIXES = ('docs/chemin/c5/', 'docs/evidence/chemin-c5-20261028/',
            'docs/evidence/chemin-c5-preuves-20261029/',
            'tools/assistant-bench/corpus/chemin-c5-preuves/')


def git(*args):
    return subprocess.check_output(['git', '-C', str(ROOT), *args])


def sha(data):
    return hashlib.sha256(data).hexdigest()


def read(path):
    return json.loads((ROOT / path).read_text())


def outputs():
    import build_snapshots as snapshots
    import build_matrix as matrix
    import test_c5_preuves as fixtures
    import validate_c5_preuves as validator

    assert not snapshots.verify_pins(read(str((HERE / 'snapshot/PROVENANCE.json').relative_to(ROOT))))
    for name, data in snapshots.build().items():
        # Exact upstream snapshot bytes, independent of generator formatting.
        path = str((HERE / 'snapshot' / name).relative_to(ROOT))
        current = (ROOT / path).read_bytes()
        assert current == git('show', SOURCES['236'] + ':' + path), 'Snapshot rewritten: ' + path
        assert current.decode() == snapshots.dump(data), 'Snapshot source drift: ' + path
    for path in ('proposals/le-chemin/c0-v1/ontology.proposal.json',
                 'proposals/le-chemin/c0-v1/scopes.proposal.json',
                 'tools/assistant-bench/corpus/chemin-c1/c0-alignment/ALIGNMENT.json'):
        source = SOURCES['235'] if '/chemin-c1/' in path else SOURCES['226']
        assert (ROOT/path).read_bytes() == git('show', source+':'+path), 'Actual receiving catalogue drift: '+path

    # Entire already-received C0/C1 corpus/tools are preserved, including Codex fixes.
    preserved = {}
    for prefix in ('proposals/le-chemin/c0-v1', 'tools/assistant-bench/corpus/chemin-c1'):
        for p in git('ls-tree', '-r', '--name-only', BASE, prefix).decode().splitlines():
            b = (ROOT/p).read_bytes()
            assert b == git('show', BASE+':'+p), 'Previous reception changed: '+p
            preserved[p] = sha(b)

    folder = 'docs/chemin/c5/preuves/'
    methods = read(folder+'methods.json')['methods']
    refs = read(folder+'references.json')['references']
    events = read(folder+'events.json')
    mx = matrix.build()
    assert mx == read(folder+'MATRIX.json'), 'Generated matrix drift'
    rows = {r['rowId']: r for r in mx['rows']}
    assert rows['c5m-02']['c5ProtocolIds'] == []
    assert rows['c5m-11']['c1RequirementIds'] == []
    gaps = [r['rowId'] for r in mx['rows'] if r['protocolStatus']=='AUCUN_PROTOCOLE_VALIDE']
    assert len(gaps)==12
    unknown = [f for f in events['figures'] if f['status']=='UNKNOWN']
    assert len(unknown)==8 and all(f['value'] is None for f in unknown)
    assert all(m['qualificationStatus']=='NON_QUALIFIE'
               and m['linkStatus']=='CANDIDAT_RECHERCHE' for m in methods)
    assert all(c['studyDose']['prescriptiveStatus']=='NON_PRESCRIPTIF'
               for m in methods for c in m['claims'] if 'studyDose' in c)

    # Reconcile every scope link against the full current C0 object, without
    # promoting DOCUMENTE/EXACT semantic links into qualified methods.
    scopes = {s['id']: s for s in read('proposals/le-chemin/c0-v1/scopes.proposal.json')['scopes']}
    scope_links = []
    for r in mx['rows']:
        for link in r['c0ScopeLinks']:
            actual = scopes[link['id']]
            assert actual['status']=='PROPOSED'
            assert link['class']!='CORRESPONDANCE_EXACTE'
            scope_links.append({'rowId': r['rowId'], 'methodId': r['methodId'],
                                'scopeId': actual['id'], 'class': link['class'],
                                'reasons': link['reasons'], 'actualScope': actual,
                                'snapshotOmittedConditionKeys': sorted(set(actual['conditions'])-set(link['conditions']))})
    assert len(scopes)==47
    assert all(s['status']=='PROPOSED' for s in scopes.values())
    assert all(a['status']=='PROPOSED' for s in scopes.values() for a in s['adapts_to'])
    audit = read('proposals/le-chemin/c0-v1/qualification-audit.proposal.json')
    assert audit['technical_qualifications']==[]

    evidence = ROOT/'docs/evidence/chemin-c5-preuves-20261029'
    verified = []
    for entry in json.loads((evidence/'inventory.json').read_text())['committed']:
        actual = sha((evidence/entry['file']).read_bytes())
        assert actual==entry['sha256'], 'Evidence digest mismatch: '+entry['file']
        verified.append({'path': str((evidence/entry['file']).relative_to(ROOT)), 'sha256': actual})
    linked = []
    for ref in refs:
        for p in (ref.get('consultation') or {}).get('evidenceFiles', []):
            assert (ROOT/p).is_file(), 'Missing evidence: '+p
            linked.append({'referenceId': ref['id'], 'path': p, 'sha256': sha((ROOT/p).read_bytes())})

    # Bibliographic identity is distinct from scientific support for a claim.
    summaries = {}
    for name in ('esummary-1.json', 'esummary-2.json'):
        summaries.update(json.loads((evidence/'pubmed'/name).read_text())['result'])
    bibliography = []
    for ref in refs:
        citation = ref.get('citation') or {}
        uid = citation.get('pmid')
        record = summaries.get(uid)
        if record:
            doi = next(x['value'] for x in record['articleids'] if x['idtype']=='doi')
            assert doi==citation['doi'], 'Bibliographic DOI mismatch: '+ref['id']
            assert record['title'].rstrip('.')==citation['title'].rstrip('.'), 'Bibliographic title mismatch: '+ref['id']
            assert record['authors'][0]['name']==citation['authors'][0], 'First author mismatch: '+ref['id']
        bibliography.append({'referenceId':ref['id'], 'registeredStatus':ref['verificationStatus'],
                             'effectiveStatus':validator.effective_status(ref),
                             'consultation':ref.get('consultation'), 'citation':citation,
                             'correction':ref.get('correction'),
                             'identityCheckedAgainstVersionedPubMedSummary':bool(record)})

    rep = validator.validate(ROOT, HERE/'snapshot')
    assert not rep.errors, rep.errors
    negatives = []
    for p in sorted((HERE/'fixtures/negative').glob('*.json')):
        spec = json.loads(p.read_text())
        rep = fixtures.FixtureTests().run_on_copy(spec['patch'])
        assert spec['expectCode'] in rep.codes(), p.name
        negatives.append({'fixture': p.name, 'sha256': sha(p.read_bytes()),
                          'expectedCode': spec['expectCode'], 'observedCodes': sorted(rep.codes()), 'passed': True})
    assert len(negatives)==74

    inventory = []
    paths = git('ls-tree', '-r', '--name-only', SOURCES['236'], '--', *PREFIXES).decode().splitlines()
    for p in paths:
        source = git('show', SOURCES['236']+':'+p)
        actual = (ROOT/p).read_bytes()
        historical = subprocess.run(['git','-C',str(ROOT),'cat-file','-e',SOURCES['227']+':'+p], capture_output=True).returncode==0
        inventory.append({'path':p, 'sourceSha': SOURCES['236'], 'sourceSha256':sha(source),
                          'receivedSha256':sha(actual), 'receivedVerbatim':source==actual,
                          'presentInHistorical227':historical})
    delta = git('diff', '--name-status', SOURCES['227'], SOURCES['236']).decode().splitlines()
    return {'RECEIVED-FILES.json': inventory,
            'STACK-DELTA.json': {'from': SOURCES['227'], 'to': SOURCES['236'],
                                 'commits':git('rev-list', '--reverse', SOURCES['227']+'..'+SOURCES['236']).decode().splitlines(),
                                 'delta':delta},
            'ACTUAL-CATALOGUE-CONTROL.json': {'receivingBase':BASE, 'sources':SOURCES,
                'status':'CANDIDATE_NON_QUALIFIEE', 'preservedC0C1FilesSha256':preserved,
                'scopeLinksWithCompleteConditions':scope_links,
                'warningFr':'L’instantané #236 omet population_limits_fr et limitations_fr. Ce complément les conserve sans changer les instantanés ni approuver les conditions.',
                'protocolGapRows':gaps, 'unknownFigureIds':[f['id'] for f in unknown],
                'matrixTotals':mx['totals'], 'evidenceInventoryVerified':verified, 'referenceEvidenceFiles':linked},
            'BIBLIOGRAPHIC-CONTROL.json': bibliography,
            '74-NEGATIVE-FIXTURES.json': negatives}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--write', action='store_true')
    parser.add_argument('--check', action='store_true')
    args = parser.parse_args()
    for name, obj in outputs().items():
        content = json.dumps(obj, ensure_ascii=False, indent=2)+'\n'
        path = OUT/name
        if args.write:
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_text(content)
        if args.check:
            assert path.read_text()==content, 'Stale C5 reception report: '+name
    print('C5 reception OK: pinned snapshots, actual C0/C1, 47 PROPOSED scopes, 74 negative fixtures, 8 UNKNOWN; no qualification')


if __name__=='__main__':
    main()
