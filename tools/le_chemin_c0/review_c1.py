"""Independent, reproducible C1 reception ledger and replays on actual documentary C0."""
import argparse
import collections
import copy
import hashlib
import importlib.util
import json
import os
from pathlib import Path
import re
import subprocess
import sys
import tempfile

ROOT=Path(__file__).resolve().parents[2]
C1=ROOT/'tools/assistant-bench/corpus/chemin-c1'
OUT=ROOT/'docs/evidence/c1-m6-reception-20261029'
SOURCE='02a564a877c1bf650bccaf195a3b42562f21d14b'
OLD='e917de9b16e2d56d6c8bacb8cc1b5991f5c06984'
sys.path.insert(0,str(C1));sys.path.insert(0,str(C1/'c0-alignment'))
import seal_calc as S
import replay_c0_snapshot as RP
import validate_alignment as V

def git_bytes(rev,path):
    env=dict(os.environ)
    for k in ('GIT_DIR','GIT_WORK_TREE','GIT_INDEX_FILE'):env.pop(k,None)
    return subprocess.check_output(['git','-C',str(ROOT),'show',rev+':'+path],env=env)

def sha(b):return hashlib.sha256(b).hexdigest()

def outputs():
    assert json.loads((C1/'RECEPTION-STATUS.json').read_text())['status']=='CANDIDAT NON APPROUVE'
    regs=S.load_registries(repo=ROOT)
    assert regs and regs['verifyTestBodies']
    ontology=json.loads((ROOT/'proposals/le-chemin/c0-v1/ontology.proposal.json').read_text())
    assert ontology['runtime_enabled'] is False and regs['solvers']['dispatch_enabled'] is False
    assert all(s['status']=='PROPOSED' for s in regs['scopes'].values())
    assert not regs['audit']['technical_qualifications']
    assert V.validate()['ok']
    source_manifest={}
    for n in ('ambitions.jsonl','adverses.jsonl','manifest.json'):
        p=str((C1/n).relative_to(ROOT));b=(C1/n).read_bytes()
        assert b==git_bytes(SOURCE,p)==git_bytes(OLD,p)
        source_manifest[p]=sha(b)
    doc=json.loads((C1/'c0-alignment/ALIGNMENT.json').read_text())
    cases=RP.ambitions();case_index={a['id']:a for a in cases}
    pack=json.loads((ROOT/'content/src/main/resources/base-fr.json').read_text())
    protocols={p['id']:p for p in pack['tests']}
    requirements={f"{a['id']}#{i}":r for a in cases for i,r in enumerate(a['requiredScopes'])}
    ledger=[]
    for row in doc['rows']:
        req=requirements[row['rowId']];sc=regs['scopes'].get(row['m4Candidate'])
        assert req['capacityId']==row['retainedCapacityId'] and req.get('facets',{})==row['retainedFacets']
        assert req['registration']=='unregistered' and row['approval']=='NONE'
        assert row['justificationFr'].strip()
        flags=[]
        if sc:
            assert sc['capacity_id']==req['capacityId']
            if row['status']=='ALIGNE':assert sc['facets']==req.get('facets',{})
            flags.append('CLAUDE_APPROVAL_PENDING')
            if any(v is None for v in sc['conditions'].values()):flags.append('SCOPE_CONDITIONS_UNSPECIFIED')
            if not sc['protocol_ids']:flags.append('NO_QUALIFIED_SCOPE_PROTOCOL')
            if ':flat_running_performance:' in sc['id']:flags.append('FLAT_TERRAIN_NOT_STATED_IN_PHRASE')
            if req['capacityId'].startswith('energy.') and not req.get('facets',{}).get('modality'):flags.append('ENERGY_MODALITY_MISSING')
        distance_comparison=[]
        if sc and row['status']=='ALIGNE' and ':flat_running_performance:' in sc['id']:
            case=case_index[row['ambitionId']]
            magnitudes=case.get('declaredMagnitudes',[])+case.get('inferredFormatMagnitudes',[])
            distances={float(m['value'])*(1000 if m['unit']=='km' else 1) for m in magnitudes
                if m.get('kind')=='distance' and m.get('unit') in ('km','m') and isinstance(m.get('value'),(int,float))}
            ids=set(re.findall(r'\brun_\d+k\b',row['justificationFr']))
            if len(distances)==1:
                for pid in sorted(ids):
                    meters=protocols[pid]['guided']['distanceM']
                    distance_comparison.append({'protocolId':pid,'packDistanceM':meters,'c1AnnotationDistanceM':next(iter(distances))})
                    if meters not in distances:flags.append('C1_ANNOTATED_DISTANCE_DIFFERS_FROM_PACK_PROTOCOL')
        if row['rowId']=='c1-amb-155#0':flags.append('ASPHALT_DOES_NOT_DECLARE_FLATNESS')
        if row['ambitionId']=='c1-amb-099':flags.append('FIXED_DURATION_COOPER_TIME_TARGET_AMBIGUOUS')
        if row['rowId']=='c1-amb-131#0':flags.append('RELAY_ALLOCATION_NOT_DECLARED')
        ledger.append({'rowId':row['rowId'],'sourceStatus':row['status'],'capacityId':req['capacityId'],
            'facets':req.get('facets',{}),'originalScopeId':req['scopeId'],'candidateScopeId':row['m4Candidate'],
            'candidateDefinition':sc['definition_fr'] if sc else None,'candidateConditions':sc['conditions'] if sc else None,
            'distanceComparison':distance_comparison,'justificationSha256':sha(row['justificationFr'].encode()),'independentReviewFlags':flags,
            'verdict':'REFERENCE_STRUCTURE_VERIFIED_CANDIDATE_NOT_APPROVED','migrationPerformed':False,'approval':'NONE'})
    assert len(ledger)==len(requirements)==583
    replays={}
    for name,statuses in [('asIs',set()),('candidateAligned',{'ALIGNE'}),('candidateToReview',{'ALIGNE','A_REVOIR'})]:
        res=RP.run(regs,RP.apply(cases,doc['rows'],statuses))
        assert len(res)==200 and all(r['computedSeal']=='HORS_CHAMP' for r in res)
        replays[name]=res
    fix=C1/'fixtures/seal-calc-synthetic';synthetic=S.load_synthetic_registries(fix)
    scenarios=json.loads((fix/'cases.synthetic.json').read_text())['cases'];comparisons=[]
    with tempfile.TemporaryDirectory() as td:
        f=Path(td)/'tools/assistant-bench/corpus/chemin-c1/seal_calc.py';f.parent.mkdir(parents=True)
        f.write_bytes(git_bytes(OLD,str(C1.relative_to(ROOT))+'/seal_calc.py'))
        spec=importlib.util.spec_from_file_location('source_e917_calculator',f);old=importlib.util.module_from_spec(spec);spec.loader.exec_module(old)
        for c in scenarios:
            a=old.compute_seal_from_case(c,registries=old.load_synthetic_registries(fix))['computedSeal']
            b=S.compute_seal_from_case(c,registries=synthetic)['computedSeal'];assert b==c['expectComputed'],c['id']
            comparisons.append({'id':c['id'],'expected':c['expectComputed'],'old':a,'received':b,'oldDiverges':a!=c['expectComputed']})
    assert len(comparisons)==35 and sum(c['oldDiverges'] for c in comparisons)==7
    fingerprints={str(p.relative_to(ROOT)):sha(p.read_bytes()) for p in (ROOT/'proposals/le-chemin/c0-v1').glob('*.json')}
    summary={'status':'CANDIDAT NON APPROUVE','source_sha':SOURCE,'stack_base_sha':OLD,
        'requirements':len(ledger),'source_counts':dict(collections.Counter(r['sourceStatus'] for r in ledger)),
        'scope_count':len(regs['scopes']),'actual_scope_statuses':dict(collections.Counter(s['status'] for s in regs['scopes'].values())),
        'actual_registry_files_sha256':fingerprints,'corpus_source_sha256':source_manifest,
        'semantic_approval':False,'corpus_migration':False,'runtime_enabled':False,'dispatch_enabled':False,'c2_open':False,
        'checks_scope_fr':'583 identités/facettes/références/justifications contrôlées ; candidats et conditions restent soumis à Claude. Ces contrôles ne constituent pas une validation conceptuelle des 27 ALIGNE.',
        'flat_candidates_with_unstated_terrain':[r['rowId'] for r in ledger if r['sourceStatus']=='ALIGNE' and 'FLAT_TERRAIN_NOT_STATED_IN_PHRASE' in r['independentReviewFlags']],
        'actual_replay_counts':{k:dict(collections.Counter(x['computedSeal'] for x in v)) for k,v in replays.items()},
        'synthetic_scenarios':35,'old_divergences':7,'received_divergences':0}
    for p,h in fingerprints.items():assert sha((ROOT/p).read_bytes())==h
    return {'C1-INDEPENDENT-REVIEW.json':json.dumps(summary,ensure_ascii=False,indent=2)+'\n',
        'REVIEW-PER-REQUIREMENT.jsonl':''.join(json.dumps(x,ensure_ascii=False,sort_keys=True)+'\n' for x in ledger),
        'ACTUAL-C0-REPLAYS.json':json.dumps(replays,ensure_ascii=False,indent=2)+'\n',
        '35-SCENARIOS-OLD-RECEIVED.json':json.dumps(comparisons,ensure_ascii=False,indent=2)+'\n'}

def main():
    p=argparse.ArgumentParser();p.add_argument('--write',action='store_true');p.add_argument('--check',action='store_true');a=p.parse_args()
    for name,text in outputs().items():
        path=OUT/name
        if a.write:path.parent.mkdir(parents=True,exist_ok=True);path.write_text(text)
        if a.check:assert path.read_text()==text,'Stale independent reception: '+name
    print(json.dumps({'requirements':583,'scenarios':35,'old_divergences':7,'received_divergences':0,'actual_replays':3,'status':'CANDIDAT NON APPROUVE'}))

if __name__=='__main__':main()
