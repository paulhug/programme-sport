#!/usr/bin/env python3
"""Collect six existing opt-in host exports; not a visual admission or device gate."""
from pathlib import Path
import argparse,collections,datetime,hashlib,json,re,shutil,subprocess,xml.etree.ElementTree as ET
p=argparse.ArgumentParser();p.add_argument('--run-root',type=Path,required=True);p.add_argument('--source',type=Path,default=Path('/workspace/reception-guard'));p.add_argument('--log-file',default='opt-in.log');a=p.parse_args();root=a.source.resolve();run=a.run_root.resolve();out=run/'evidence';assert not out.exists(),'Never overwrite archived proof'
def sha(f):return hashlib.sha256(f.read_bytes()).hexdigest()
def git(*args):return subprocess.check_output(['git','-C',str(root),*args],text=True).strip()
expected=json.loads(Path('/workspace/qualification-consolidated-final/expected-opt-in-skips.json').read_text());wanted={(x['module'],x['class'],x['case']) for x in expected if x['module']=='app-ui'};assert len(wanted)==5
before=json.loads((run/'source-before.json').read_text());exitdata=json.loads((run/'exit.json').read_text());assert exitdata['source']==before['head'];command=json.loads((run/'command.json').read_text());filters=[command[i+1] for i,x in enumerate(command) if x=='--tests'];assert set(filters)=={c+'.'+n for _,c,n in wanted} and len(filters)==5,'Actual five-method argv differs'
text=(run/a.log_file).read_text(errors='replace');terminal=re.findall(r'^BUILD (SUCCESSFUL|FAILED) in .+$',text,re.M);assert terminal,'Persistent exit exists but terminal log absent'
start=(run/'command.json').stat().st_mtime-2;out.mkdir();cases={};suiteRows=[];totals=collections.Counter()
actualFolders={'app-ui':root/'app-ui/build/test-results/testDebugUnitTest'}
for module in ['app-ui']:
 for f in actualFolders[module].glob('TEST-*.xml'):
  assert f.stat().st_mtime>=start,'Stale opt-in XML';r=ET.parse(f).getroot();dest=out/'junit'/module/f.name;dest.parent.mkdir(parents=True,exist_ok=True);shutil.copy2(f,dest)
  suiteRows.append({'module':module,'class':r.get('name'),'xml':str(dest.relative_to(out)),'sha256':sha(dest),'observedOriginalXml':str(f)})
  for c in r.findall('testcase'):
   key=(module,c.get('classname',r.get('name')),c.get('name'));assert key in wanted and key not in cases,key;status='failed' if c.find('failure') is not None or c.find('error') is not None else 'skipped' if c.find('skipped') is not None else 'passed';totals[status]+=1;cases[key]={'status':status,'xml':str(dest.relative_to(out))}
assert set(cases)==wanted,'Missing opt-in cases'
changed=[n for n,h in before['inputs'].items() if not (root/n).is_file() or sha(root/n)!=h];after={'head':git('rev-parse','HEAD'),'tree':git('rev-parse','HEAD^{tree}'),'gitStatus':git('status','--porcelain','--untracked-files=normal'),'changedInputs':changed};sourceok=not changed and not after['gitStatus'] and after['head']==before['head'] and after['tree']==before['tree'];sdk=json.loads((run/'sdk-before.json').read_text());sdkok=sha(Path(sdk['path']))==sdk['sha256']=='f5d3d83cf00b97d0bb1b1db4da076e861eb1c3e6e704d89a34e68909d2f38654'
exports=[];screens=root/'app-ui/build/screenshots';files=[f for f in screens.glob('empty-*') if f.is_file()]+[f for f in (screens/'grid').rglob('*') if f.is_file()]
for f in files:
 if f.stat().st_mtime<start:continue
 d=out/'exports/screenshots'/f.relative_to(screens);d.parent.mkdir(parents=True,exist_ok=True);shutil.copy2(f,d);exports.append({'kind':'PNG' if f.suffix.lower()=='.png' else 'semantic-tree','path':str(d.relative_to(out)),'bytes':d.stat().st_size,'sha256':sha(d)})
exportCounts=dict(collections.Counter(x['kind'] for x in exports));checks={'actualExitZero':exitdata['exitCode']==0,'terminalSuccess':terminal[-1]=='SUCCESSFUL','exactFiveAppCasesAllPassing':len(cases)==5 and totals['passed']==5,'sourceAndSdkUnchanged':sourceok and sdkok,'screensAndTreesExist':exportCounts.get('PNG',0)>=59 and exportCounts.get('semantic-tree',0)>=59,'exportsNonempty':all(x['bytes']>0 for x in exports)}
summary={'source':before['head'],'exitCode':exitdata['exitCode'],'gatePassed':all(checks.values()),'checks':checks,'reportProvenance':{m:str(folder) for m,folder in actualFolders.items()},'reportLocationNote':'Default central app XML used deliberately; original paths recorded before copying into receipt.','hostCases':dict(totals),'suites':suiteRows,'cases':[{'module':k[0],'class':k[1],'case':k[2],**v} for k,v in sorted(cases.items())],'exportCounts':exportCounts,'exports':exports,'sourceInputCount':len(before['inputs']),'deviceCasesExecuted':0,'limits':['Five existing app opt-in host export tests only; no aesthetic approval, new illustration admission or physical result.','Candidate3D was not rerun; its existing one-case pass and SVG exports remain separately archived.','Five app identities only; Candidate one is separate. No6528-case product rerun.'],'collectedAtUtc':datetime.datetime.now(datetime.timezone.utc).isoformat()}
for n in ['source-before.json','sdk-before.json','command.json','exit.json','prior-captures.json','environment-overrides.json','runtime-retention.json','source-frozen.json','allowed-nonruntime-deltas.json',a.log_file]:shutil.copy2(run/n,out/n)
(out/'source-after.json').write_text(json.dumps(after,indent=2));(out/'SUMMARY.json').write_text(json.dumps(summary,indent=2));(out/'files-sha256.json').write_text(json.dumps({str(f.relative_to(out)):sha(f) for f in out.rglob('*') if f.is_file() and f.name!='files-sha256.json'},indent=2));print(json.dumps({k:summary[k] for k in ['source','exitCode','gatePassed','hostCases','exportCounts','checks']}))
