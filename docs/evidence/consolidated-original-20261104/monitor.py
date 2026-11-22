#!/usr/bin/env python3
"""Read-only progress extraction; STARTED never counts as PASS. No daemon/Gradle."""
from pathlib import Path
import datetime,json,re,shutil,xml.etree.ElementTree as ET
p=Path(__file__).resolve().parent;r=Path('/workspace/reception-guard');log=p/'consolidated.log'
if not log.exists():raise SystemExit('Run has not started')
s=log.read_text(errors='replace');start=(p/'command.json').stat().st_mtime-2;current=None;events=[];lines=s.splitlines()
for i,line in enumerate(lines):
 t=re.match(r'^> Task (:[^:]+:(?:test|testDebugUnitTest))(?: |$)',line)
 if t:current=t[1]
 if re.match(r'^.+ > .+ FAILED$',line):
  cause=next((x.strip() for x in lines[i+1:i+8] if x.strip()),None);events.append({'taskContext':current,'testDisplay':line[:-7],'cause':cause})
compile_errors=[l for l in lines if l.startswith('e: ')];fresh=[];xmlissues=[]
for module,kind in [('domain-model','test'),('engine-core','test'),('content','test'),('experience-2027','test'),('exercise-visual-2027','test'),('editorial-2027','test'),('connectors','testDebugUnitTest'),('data-local','testDebugUnitTest'),('app-ui','testDebugUnitTest')]:
 for f in (r/module/'build/test-results'/kind).glob('TEST-*.xml'):
  if f.stat().st_mtime<start:continue
  try:root=ET.parse(f).getroot()
  except ET.ParseError as e:xmlissues.append({'path':str(f),'error':str(e)});continue
  if int(root.get('failures',0))+int(root.get('errors',0)):
   for c in root.findall('testcase'):
    for n in c.findall('failure')+c.findall('error'):fresh.append({'module':module,'class':c.get('classname',root.get('name')),'case':c.get('name'),'type':n.get('type'),'message':n.get('message')})
old=json.loads((p/'progress.json').read_text()) if (p/'progress.json').exists() else {};known={json.dumps(x,sort_keys=True) for x in old.get('logFailures',[])};new=[x for x in events if json.dumps(x,sort_keys=True) not in known]
result={'observedAtUtc':datetime.datetime.now(datetime.timezone.utc).isoformat(),'logFailures':events,'newLogFailures':new,'compileErrors':compile_errors,'freshXmlFailures':fresh,'xmlParseIssuesWhileRunActive':xmlissues,'lastLines':lines[-8:],'terminal':re.findall(r'^BUILD (?:SUCCESSFUL|FAILED) in .+$',s,re.M),'persistentExitPresent':(p/'exit.json').exists(),'freeMiB':round(shutil.disk_usage(r).free/1048576,1),'limits':'Progress only; no completion or passing verdict inferred from STARTED.'};(p/'progress.json').write_text(json.dumps(result,indent=2));print(json.dumps({'newFailures':new,'compileErrors':compile_errors,'freshXmlFailureCount':len(fresh),'freeMiB':result['freeMiB'],'terminal':result['terminal'],'persistentExitPresent':result['persistentExitPresent'],'lastLines':result['lastLines']}))
