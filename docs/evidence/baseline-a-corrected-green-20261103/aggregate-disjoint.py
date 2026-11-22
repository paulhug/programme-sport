#!/usr/bin/env python3
"""Aggregate selected superseding results; original full red remains separate."""
from pathlib import Path
import argparse,collections,hashlib,json,xml.etree.ElementTree as ET
p=argparse.ArgumentParser();p.add_argument('--replay-root',type=Path);a=p.parse_args()
root=Path(__file__).resolve().parent
replayed=set()
if a.replay_root:
 replay_summary=json.loads((a.replay_root/'phase2-evidence/SUMMARY.json').read_text())
 replayed={x['class'] for m in replay_summary['modules'] for x in m['observed']}
 assert len(replayed)==9,'Expected nine superseding modified UI classes'
sources=[('retained-core-090',Path('/workspace/qualification-baseline-corrected/phase1-evidence'),lambda module,name:module=='engine-core'),('retained-app-f03',Path('/workspace/qualification-baseline-f03/phase1-evidence'),lambda module,name:module=='app-ui' and not name.endswith('.EncryptedBackupIntegrationTest')),('corrected-phase2',root/'phase2-evidence',lambda module,name:name not in replayed)]
if a.replay_root:sources.append(('superseding-nine-ui',a.replay_root/'phase2-evidence',lambda module,name:True))
cases={};classes={};counts=collections.Counter();groups=[]
for label,path,accept in sources:
 j=json.loads((path/'SUMMARY.json').read_text());g=collections.Counter();selected=[]
 for m in j['modules']:
  for suite in m['observed']:
   if not accept(m['module'],suite['class']):continue
   classkey=(m['module'],suite['class']);assert classkey not in classes,('Repeated class',classkey);classes[classkey]=label
   f=path/suite['xml'];xml=ET.parse(f).getroot();selected.append(suite['class'])
   for c in xml.findall('testcase'):
    key=(m['module'],c.get('classname',suite['class']),c.get('name'));assert key not in cases,('Duplicate identity',key)
    status='failed' if c.find('failure') is not None or c.find('error') is not None else 'skipped' if c.find('skipped') is not None else 'passed'
    cases[key]={'group':label,'source':j['source'],'status':status,'xml':str(f),'xmlSha256':hashlib.sha256(f.read_bytes()).hexdigest()};counts[status]+=1;g[status]+=1
 groups.append({'group':label,'source':j['source'],'classes':selected,'classCount':len(selected),'caseCounts':dict(g),'evidence':str(path)})
hpath=Path('/workspace/qualification-host-directory-sync-errno/harness-evidence');h=json.loads((hpath/'SUMMARY.json').read_text())
assert h['uniqueHostCases']=={'tests':10,'failures':0,'errors':0,'skipped':0}
result={'selectedDisjointCases':len(cases),'counts':dict(counts),'classCount':len(classes),'groups':groups,'harnessSeparate':{'source':h['source'],'cases':h['uniqueHostCases'],'evidence':str(hpath),'includedInDisjointCaseCount':False},'originalFullHistorical':{'source':'0ff02a7782e1760e6453a63df1155f81eb4627ac','tests':6438,'failures':120,'skipped':6,'verdict':'FAILED; unchanged historical evidence, never replaced by this targeted aggregation'},'limits':['Results combine explicitly selected classes across sources; this is not a new full-suite run on the latest source.','Core10 are retained from090; app31 fromf03 exclude superseded EncryptedBackup class.','Harness10 are separate and not added to the disjoint product-test total.','Repeated whole-class results are excluded before counting; duplicate method identities within selected results are rejected.'],'caseProvenance':[{'module':k[0],'class':k[1],'case':k[2],**v} for k,v in cases.items()]}
output=root/('disjoint-aggregation-ui-replayed.json' if a.replay_root else 'disjoint-aggregation.json')
output.write_text(json.dumps(result,indent=2));print(json.dumps({k:result[k] for k in ['selectedDisjointCases','counts','classCount']}))
