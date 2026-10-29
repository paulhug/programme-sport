"""Read the pinned C1 calculator without modifying C1 or activating runtime code."""
import argparse,importlib.util,json,subprocess,tempfile,hashlib,os
from pathlib import Path
from collections import Counter
ROOT=Path(__file__).resolve().parents[2]
REV='e917de9b16e2d56d6c8bacb8cc1b5991f5c06984'
BASE='tools/assistant-bench/corpus/chemin-c1/'
OUTPUT=ROOT/'docs/le-chemin/c0/C1-COMPATIBILITY.json'
def git_file(path):
    env=dict(os.environ)
    for key in ('GIT_DIR','GIT_WORK_TREE','GIT_INDEX_FILE'):env.pop(key,None)
    env['GIT_OPTIONAL_LOCKS']='0'
    return subprocess.check_output(['git','-C',str(ROOT),'show',REV+':'+path],env=env)
def receipt():
    code=git_file(BASE+'seal_calc.py');cases=git_file(BASE+'ambitions.jsonl')
    with tempfile.TemporaryDirectory(prefix='c0-c1-readonly-') as td:
        file=Path(td)/BASE/'seal_calc.py';file.parent.mkdir(parents=True);file.write_bytes(code)
        spec=importlib.util.spec_from_file_location('pinned_c1_calc',file);module=importlib.util.module_from_spec(spec);spec.loader.exec_module(module)
        registries=module.load_registries(repo=ROOT)
        rows=[]
        for line in cases.decode().splitlines():
            case=json.loads(line);value=module.compute_seal_from_case(case,registries=registries)
            rows.append({'case_id':case['id'],'computed_seal':value['computedSeal']})
        probes=[]
        for scope in registries['scopes'].values():
            case={'requiredScopes':[{'scopeId':scope['id'],'capacityId':scope['capacity_id'],'facets':scope['facets'],'determining':True}]}
            result=module.compute_seal_from_case(case,registries=registries)
            assert result['computedSeal']!='CONSTRUIT'
            probes.append({'scope_id':scope['id'],'computed_seal':result['computedSeal'],'scope_status':scope['status']})
        assert all(r['computed_seal']!='CONSTRUIT' for r in rows)
        return {'classification':'READ_ONLY_C1_STRUCTURAL_COMPATIBILITY_NOT_SEMANTIC_REANNOTATION','c1_source_sha':REV,'calculator_sha256':hashlib.sha256(code).hexdigest(),'source_ambitions_sha256':hashlib.sha256(cases).hexdigest(),'scope_count':len(probes),'case_count':len(rows),'seal_counts':dict(sorted(Counter(r['computed_seal'] for r in rows).items())),'cases':rows,'synthetic_registry_probes':probes,'c1_modified':False,'runtime_enabled':False,'dispatch_enabled':False}
def main():
    parser=argparse.ArgumentParser();parser.add_argument('--write',action='store_true');parser.add_argument('--check',action='store_true');args=parser.parse_args()
    text=json.dumps(receipt(),ensure_ascii=False,indent=2)+'\n'
    if args.write:OUTPUT.write_text(text)
    if args.check:assert OUTPUT.read_text()==text,'Stale C1 compatibility receipt'
    print(json.dumps({k:v for k,v in json.loads(text).items() if k not in {'cases','synthetic_registry_probes'}}))
if __name__=='__main__':main()
