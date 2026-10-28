"""Read-only C0 inventory and coverage. No application import, dispatch, dose or journal access."""
from __future__ import annotations
import argparse
import hashlib
import json
import os
from pathlib import Path
import re
import subprocess
import sys
from collections import Counter
from jsonschema import Draft202012Validator

ROOT = Path(__file__).resolve().parents[2]
PROPOSAL = Path('proposals/le-chemin/c0-v1')
REPORT_DIR = Path('docs/le-chemin/c0')
ALLOWED = ('proposals/le-chemin/c0-v1/', 'tools/le_chemin_c0/', 'docs/le-chemin/c0/')
METHOD_ROLES = {'GENERATOR', 'SPECIALIZED_GENERATOR', 'PEDAGOGICAL_GENERATOR', 'PREPARER'}
EXPECTED = {'qualities': 10, 'exercises': 203, 'tests': 15, 'sports': 9}
UNITS = {'s','m','m_per_s','W','J','bpm','kg','kgf','N','kg_per_kg','rep','count','deg','degC','percent','ordinal'}
ANDROID_BASELINE = 'd573d71a645661e553c64b207223de9f4dc141ce'
PROTOCOL_UNITS = {'secondes':'s', 'répétitions':'rep', 'mètres':'m', 'navettes':'count'}
REQUIRED_OWNERS = {'Engine','Coach','RunningPrograms','RunSessionsOnDemand','GripPrograms',
    'HyroxPrograms','HyroxChain','BrickPrograms','LongDistanceCalibration','SessionOnDemand',
    'SwimSchool','CombatTraining','MultisportContract','WorkoutStudio','PrescriptionPlanning',
    'SportPlanner','AdaptiveRoadmapEngine','RaceFeasibility','TrajectorySimulator',
    'BenchmarkPlanning','AssessmentBatteryEngine','FirstAssessment','AquaticLearning'}

class InvalidProposal(ValueError):
    pass

def require(condition, message):
    if not condition:
        raise InvalidProposal(message)

def digest(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()

def git(root, *args):
    env = dict(os.environ)
    for key in ('GIT_DIR', 'GIT_WORK_TREE', 'GIT_INDEX_FILE'):
        env.pop(key, None)
    env['GIT_OPTIONAL_LOCKS'] = '0'
    return subprocess.check_output(['git', '-C', str(root), *args], env=env, text=True).strip()

def unique(rows, key, label):
    ids = [r[key] for r in rows]
    require(len(ids) == len(set(ids)), f'{label}: duplicate identifier')
    return {r[key]: r for r in rows}

def load(root=ROOT):
    read = lambda name: json.loads((root / PROPOSAL / name).read_text())
    baseline = read('baseline-android.json')
    require(baseline['source_sha'] == ANDROID_BASELINE, 'The qualified Android baseline cannot be replaced by C0')
    require(baseline['pack_path'] == 'content/src/main/resources/base-fr.json', 'Unexpected pack path')
    require(baseline['knowledge_path'] == 'content/src/main/resources/knowledge-fr.json', 'Unexpected knowledge path')
    pack = json.loads((root / baseline['pack_path']).read_text())
    return {'baseline': baseline, 'pack': pack, 'ontology': read('ontology.proposal.json'),
            'bindings': read('bindings.proposal.json'), 'registry': read('solver-registry.proposal.json'),
            'schema': read('proposal.schema.json')}

def unchanged_runtime(root, baseline):
    """All changes must stay in three non-runtime C0 directories, including untracked files."""
    git(root, 'cat-file', '-e', baseline + '^{commit}')
    changed = git(root, 'diff', '--no-ext-diff', '--name-only', baseline).splitlines()
    untracked = git(root, 'ls-files', '--others', '--exclude-standard').splitlines()
    unexpected = sorted(n for n in set(changed + untracked) if not n.startswith(ALLOWED))
    require(not unexpected, 'Protected Android/runtime or existing file changed: ' + ', '.join(unexpected))
    return {'baseline_sha': baseline, 'protected_changes': unexpected,
            'policy': 'Only proposals/le-chemin/c0-v1, tools/le_chemin_c0 and docs/le-chemin/c0 may differ.'}

def validate(data, root=ROOT, protect=True):
    schema = data['schema']
    Draft202012Validator.check_schema(schema)
    for name in ('ontology', 'bindings', 'registry'):
        validator = Draft202012Validator({'$ref': '#/$defs/' + name, '$defs': schema['$defs']})
        errors = sorted(validator.iter_errors(data[name]), key=lambda e: str(e.path))
        require(not errors, f'{name}: ' + '; '.join(e.message for e in errors[:4]))
    base, pack, ontology, bindings, registry = (data[k] for k in ('baseline','pack','ontology','bindings','registry'))
    require(base['source_sha'] == ANDROID_BASELINE, 'The qualified Android baseline cannot be replaced by C0')
    require(ontology['baseline_android_sha'] == base['source_sha'], 'Different Android baseline')
    for field, hash_field in (('pack_path','pack_sha256'), ('knowledge_path','knowledge_sha256')):
        require(digest(root / base[field]) == base[hash_field], 'Source content changed: ' + base[field])
    for collection, count in EXPECTED.items():
        require(len(pack[collection]) == count, f'Unexpected source inventory {collection}; explicitly review the new source')
    capacities = unique(ontology['capacities'], 'id', 'capacities')
    families = unique(ontology['families'], 'id', 'families')
    require(35 <= len(capacities) <= 45, 'Ontology must stay near forty capacities')
    zones = {z for e in pack['exercises'] for z in e['zones']}
    for cap in capacities.values():
        require(cap['family_id'] in families, 'Unknown family: ' + cap['id'])
        require(set(cap['indicator_unit_ids']) <= UNITS, 'Unknown indicator unit: ' + cap['id'])
        require(set(cap['body_location_ids']) <= zones, 'Unknown body location: ' + cap['id'])
    def capacity_link(link):
        require(link['capacity_id'] in capacities, 'Dangling capacity: ' + link['capacity_id'])
        cap = capacities[link['capacity_id']]
        for key, value in link.get('facets', {}).items():
            require(value in cap['facets'].get(key, []), 'Undeclared facet: ' + link['capacity_id'] + '/' + key)
    collections = [('quality_compatibility','qualities','quality_id'), ('exercises','exercises','exercise_id'),
                   ('tests','tests','test_id'), ('sports','sports','sport_id')]
    for target, source, key in collections:
        actual = unique(bindings[target], key, target)
        expected = unique(pack[source], 'id', source)
        require(actual.keys() == expected.keys(), f'{target}: missing={sorted(expected.keys()-actual.keys())}, extra={sorted(actual.keys()-expected.keys())}')
        for ident, binding in actual.items():
            original = expected[ident]
            if target == 'quality_compatibility':
                require(binding['capacity_ids'], 'Unattached quality: ' + ident)
                require(set(binding['capacity_ids']) <= capacities.keys(), 'Dangling quality compatibility')
                require(binding['legacy_parameters'] == {k:original[k] for k in ('hc','hf','softDays','hardHours')}, 'Legacy recovery parameters changed')
            else:
                require(binding['capacity_links'], 'Unattached source: ' + ident)
                for link in binding['capacity_links']:
                    capacity_link(link)
                if target in ('exercises','sports'):
                    require(binding['source_direct'] == original['direct'], 'Changed legacy direct attachment: ' + ident)
                    require(binding['source_fatigue'] == original['fatigue'], 'Changed legacy fatigue weights: ' + ident)
                if target == 'exercises':
                    require(binding['source_transfers'] == original['transfers'], 'Invented transfer weight: ' + ident)
                    require(binding['source_zones'] == original['zones'] and binding['source_type'] == original['type'], 'Changed exercise source: ' + ident)
                elif target == 'tests':
                    require((binding['source_metric'],binding['source_unit'],binding['source_version'],binding['guided']) ==
                            (original['metric'],original['unit'],original.get('version'),bool(original.get('guided'))), 'Changed test protocol: ' + ident)
                    for link in binding['capacity_links']:
                        if link['assessment_kind'] == 'QUALIFIED_PROTOCOL':
                            require(binding['guided'] and bool(original.get('instruction')), 'No identified guided protocol: ' + ident)
                            cap = capacities[link['capacity_id']]
                            require(PROTOCOL_UNITS[original['unit']] in cap['indicator_unit_ids'], 'Protocol unit cannot directly measure this indicator: ' + ident)
                            exercise_id = original['guided']['exercise']
                            exercise = next(e for e in bindings['exercises'] if e['exercise_id'] == exercise_id)
                            require(any(e['capacity_id']==cap['id'] for e in exercise['capacity_links']), 'Protocol exercise is not attached to the claimed capacity')
                elif target == 'sports':
                    require(binding['source_qualities'] == original['qualities'], 'Changed sport weights: ' + ident)
    owners = unique(registry['solvers'], 'id', 'solvers')
    require(REQUIRED_OWNERS <= {s['owner']['symbol'] for s in owners.values()}, 'Existing owner omitted from C0 inventory')
    builders = {p.stem for p in (root/'engine-core/src/main/kotlin/com/programmesport').glob('*Programs.kt')
                if re.search(r'\bfun\s+build\s*\(', p.read_text())}
    require(builders <= {s['owner']['symbol'] for s in owners.values()}, 'Existing specialized programme builder omitted')
    for item in owners.values():
        owner = item['owner']; path = root / owner['path']
        require(re.fullmatch(r'engine-core/src/main/kotlin/com/programmesport/[A-Za-z0-9_/]+\.kt',owner['path']), 'Owner must reference existing core')
        require(path.is_file() and digest(path) == owner['sha256'], 'Owner fingerprint mismatch: ' + item['id'])
        text = path.read_text()
        require(re.search(r'\b(?:class|object)\s+' + re.escape(owner['symbol']) + r'\b', text), 'Unknown owner symbol')
        require(re.search(r'\bfun\s+' + re.escape(owner['entry_point']) + r'\s*\(', text), 'Unknown owner entry point')
        require(item['source_revision'] == base['source_sha'], 'Unpinned owner revision')
        require(item['counts_as_method'] == (item['role'] in METHOD_ROLES), 'A reader/gate/container cannot count as a method')
        require(item['supports'] or item['applies_to_all_capacities'], 'Unattached solver')
        require(item['qualification_test_paths'], 'No technical qualification anchor')
        for test in item['qualification_test_paths']:
            require(re.fullmatch(r'engine-core/src/test/kotlin/com/programmesport/[A-Za-z0-9_/]+\.kt',test) and (root/test).is_file(), 'Missing qualification anchor: ' + test)
        for support in item['supports']:
            capacity_link(support)
    protection = unchanged_runtime(root, base['source_sha']) if protect else None
    return protection

def coverage(data, root=ROOT):
    ontology, bindings, registry = (data[k] for k in ('ontology','bindings','registry'))
    rows = []
    for cap in sorted(ontology['capacities'], key=lambda c:c['id']):
        cid = cap['id']
        methods = [dict(solver_id=s['id'], **edge) for s in registry['solvers'] if s['counts_as_method']
                   for edge in s['supports'] if edge['capacity_id'] == cid and edge['support_kind'] != 'STRUCTURAL']
        qualified_methods = [m for m in methods if m['support_kind'] == 'QUALIFIED_SCOPED']
        tests = [dict(test_id=t['test_id'], **edge) for t in bindings['tests']
                 for edge in t['capacity_links'] if edge['capacity_id'] == cid]
        qualified_tests = [t for t in tests if t['assessment_kind'] == 'QUALIFIED_PROTOCOL']
        shared = sorted({m['scope_id'] for m in qualified_methods} & {t['scope_id'] for t in qualified_tests})
        status = 'COUVERTE' if shared else ('PARTIELLE' if methods or tests else 'SANS_METHODE_OU_TEST_FIABLE')
        gaps = []
        if not qualified_methods: gaps.append('NO_QUALIFIED_SCOPED_METHOD')
        if not qualified_tests: gaps.append('NO_QUALIFIED_PACK_PROTOCOL')
        if qualified_methods and qualified_tests and not shared: gaps.append('METHOD_TEST_SCOPE_MISMATCH')
        exercises = sorted({e['exercise_id'] for e in bindings['exercises'] if any(x['capacity_id']==cid for x in e['capacity_links'])})
        if not exercises: gaps.append('NO_EXERCISE_ATTACHMENT')
        support_only = [{'solver_id':s['id'],'role':s['role']} for s in registry['solvers']
                        if not s['counts_as_method'] and (s['applies_to_all_capacities'] or any(x['capacity_id']==cid for x in s['supports']))]
        rows.append({'capacity_id':cid,'label_fr':cap['label_fr'],'family_id':cap['family_id'],'status':status,
                     'covered_scope_ids':shared,'method_support':methods,'assessment_support':tests,
                     'support_only_owners':support_only,'exercise_ids':exercises,'gap_codes':gaps})
    paths = {data['baseline']['pack_path'], data['baseline']['knowledge_path']}
    paths.update({'build.gradle.kts','tools/le_chemin_c0/report.py','tools/le_chemin_c0/compile_contract.py',
                  'tools/le_chemin_c0/requirements.txt',str(PROPOSAL/'SolverRegistry.proposal.kt')})
    paths.update(str(PROPOSAL/name) for name in ('ontology.proposal.json','bindings.proposal.json','solver-registry.proposal.json','proposal.schema.json','baseline-android.json'))
    for solver in registry['solvers']:
        paths.add(solver['owner']['path']);paths.update(solver['qualification_test_paths'])
    return {'schema_version':1,'proposal_status':'AWAITING_CLAUDE','runtime_enabled':False,
            'baseline_android_sha':data['baseline']['source_sha'],
            'inventory':{**{k:len(data['pack'][k]) for k in EXPECTED},'capacities':len(rows),'registered_existing_owners':len(registry['solvers']),'new_versioned_method_records':0},
            'statuses':dict(sorted(Counter(r['status'] for r in rows).items())),
            'reliability_definition_fr':'Fiabilité opérationnelle bornée : protocole du pack identifié et chaîne logicielle existante. Aucune certification clinique, efficacité scientifique générale ou mesure réelle de la personne n’est affirmée.',
            'coverage_rule_fr':'COUVERTE exige une méthode existante qualifiée et un protocole qualifié partageant exactement un périmètre. PARTIELLE indique seulement un support incomplet ou indirect. Un exercice, une lecture, un placeur ou une garde seuls ne couvrent jamais une capacité.',
            'source_sha256':{p:digest(root/p) for p in sorted(paths)},'capacities':rows}

def markdown(report):
    counts = report['inventory']; text = ['# C0 — rapport de couverture reproductible (proposition)', '',
        'Statut : **AWAITING_CLAUDE**. Données documentaires, aucun branchement dans l’application.', '',
        f"Base Android préservée : `{report['baseline_android_sha']}`.", '',
        f"Inventaire : {counts['capacities']} capacités ; {counts['qualities']}/{counts['qualities']} qualités, {counts['exercises']}/{counts['exercises']} exercices, {counts['tests']}/{counts['tests']} tests, {counts['sports']}/{counts['sports']} sports rattachés ; {counts['registered_existing_owners']} propriétaires existants référencés ; **0 nouveau programme, 0 méthode de dose ajoutée**.", '',
        report['coverage_rule_fr'], '', report['reliability_definition_fr'], '',
        'Les méthodes existantes restent dans leur code actuel. Aucun enregistrement `Method` versionné au sens de C5 n’est inventé par C0 ; le registre proposé les distingue des solveurs historiques.', '',
        '| État | Capacités |','|---|---:|']
    text += [f'| {key} | {value} |' for key,value in report['statuses'].items()]
    text += ['', '| Capacité | État | Périmètres couverts | Exercices liés | Lacunes démontrées |', '|---|---|---|---:|---|']
    for row in report['capacities']:
        text.append(f"| `{row['capacity_id']}` · {row['label_fr']} | {row['status']} | {', '.join(row['covered_scope_ids']) or '—'} | {len(row['exercise_ids'])} | {', '.join(row['gap_codes']) or '—'} |")
    text += ['', '## Lecture des lacunes', '',
        '- `NO_QUALIFIED_SCOPED_METHOD` : aucun solveur prescriptif qualifié pour ce périmètre dans l’inventaire versionné ; les proxys restent visibles dans le JSON.',
        '- `NO_QUALIFIED_PACK_PROTOCOL` : aucun des 15 tests du pack ne mesure un indicateur comparable de cette capacité dans le périmètre demandé.',
        '- `METHOD_TEST_SCOPE_MISMATCH` : méthode et test existent mais leurs périmètres ne correspondent pas ; aucune couverture n’est fusionnée artificiellement.',
        '- `NO_EXERCISE_ATTACHMENT` : absence de rattachement proposé, distincte d’une preuve d’impossibilité physiologique.', '',
        'Les champs `method_support`, `assessment_support` et `exercise_ids` du JSON donnent les identifiants exhaustifs, la nature directe/indirecte, les limites et les empreintes des sources. Les 203 lignes d’exercice conservent intégralement leurs anciens transferts : aucun poids fin n’est fabriqué.', '',
        'Reproduire : `python tools/le_chemin_c0/report.py --check` ; régénérer : `python tools/le_chemin_c0/report.py --write`.', '']
    return '\n'.join(text)

def rendered(data, root=ROOT):
    result = coverage(data, root)
    return {'COVERAGE.json':json.dumps(result,ensure_ascii=False,indent=2)+'\n',
            'COVERAGE.md':markdown(result),'ATTACHMENTS.md':attachments_markdown(data)}

def attachments_markdown(data):
    def cell(text):return str(text).replace('|','\\|').replace('\n',' ')
    def targets(links):
        combined = {}
        for edge in links:combined.setdefault(edge['capacity_id'],set()).add(edge.get('relation',edge.get('assessment_kind')))
        return '; '.join('`'+cid+'` ('+', '.join(sorted(kinds))+')' for cid,kinds in sorted(combined.items()))
    pack,bindings=data['pack'],data['bindings']
    out=['# C0 — rattachement exhaustif proposé','',
         '**AWAITING_CLAUDE.** Tous les liens ci-dessous sont documentaires. Les liens hérités sont des proxys ; les liens curatés restent non relus. Aucun score ou poids fin n’est déduit. Les paramètres exacts sont conservés dans `bindings.proposal.json`.','',
         '## Qualités','', '| Qualité existante | Compatibilité proposée (aucune conversion) |','|---|---|']
    names={q['id']:q['name'] for q in pack['qualities']}
    for row in sorted(bindings['quality_compatibility'],key=lambda r:r['quality_id']):
        out.append('| `'+row['quality_id']+'` · '+cell(names[row['quality_id']])+' | '+', '.join('`'+c+'`' for c in row['capacity_ids'])+' |')
    out+=['','## Exercices — 203/203','', '| Exercice du pack | Liens proposés |','|---|---|']
    names={e['id']:e['fr'] for e in pack['exercises']}
    for row in sorted(bindings['exercises'],key=lambda r:r['exercise_id']):
        out.append('| `'+row['exercise_id']+'` · '+cell(names[row['exercise_id']])+' | '+targets(row['capacity_links'])+' |')
    out+=['','## Tests — 15/15','', '| Protocole | Unité source | Liens et nature |','|---|---|---|']
    for row in sorted(bindings['tests'],key=lambda r:r['test_id']):
        out.append('| `'+row['test_id']+'` | '+cell(row['source_unit'])+' | '+targets(row['capacity_links'])+' |')
    out+=['','## Sports — 9/9','', '| Sport du pack | Liens proposés |','|---|---|']
    for row in sorted(bindings['sports'],key=lambda r:r['sport_id']):out.append('| `'+row['sport_id']+'` | '+targets(row['capacity_links'])+' |')
    out+=['','## Propriétaires existants — 23','', '| Identifiant documentaire | Rôle actuel | Point d’entrée | Compte comme méthode |','|---|---|---|---|']
    for row in sorted(data['registry']['solvers'],key=lambda r:r['id']):
        owner=row['owner'];out.append('| `'+row['id']+'` | '+row['role']+' | `'+owner['symbol']+'.'+owner['entry_point']+'` | '+('oui, selon périmètre et nature du support' if row['counts_as_method'] else 'non')+' |')
    return '\n'.join(out)+'\n'

def main(argv=None):
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--write',action='store_true');parser.add_argument('--check',action='store_true')
    parser.add_argument('--report-dir',type=Path,default=ROOT/REPORT_DIR)
    args=parser.parse_args(argv)
    data=load();validate(data)
    outputs=rendered(data)
    if args.write:
        args.report_dir.mkdir(parents=True,exist_ok=True)
        for name,text in outputs.items():(args.report_dir/name).write_text(text)
    if args.check:
        for name,text in outputs.items():
            path=args.report_dir/name
            require(path.is_file() and path.read_text()==text,'Stale generated report: '+str(path))
    report=json.loads(outputs['COVERAGE.json'])
    print(json.dumps({'inventory':report['inventory'],'statuses':report['statuses'],'protected_runtime':'UNCHANGED'},ensure_ascii=False))
    return 0

if __name__=='__main__':
    try:sys.exit(main())
    except InvalidProposal as error:
        print(str(error),file=sys.stderr);sys.exit(2)
