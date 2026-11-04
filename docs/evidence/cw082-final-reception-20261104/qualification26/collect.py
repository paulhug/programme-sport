#!/usr/bin/env python3
"""Collect one completed targeted phase. Never executes Gradle or changes source."""
import argparse,collections,datetime,hashlib,json,re,shutil,subprocess
from pathlib import Path
import xml.etree.ElementTree as ET
p=argparse.ArgumentParser();p.add_argument('--phase',choices=['phase1','phase2','harness'],required=True);p.add_argument('--run-root',type=Path,required=True);p.add_argument('--source',type=Path,default=Path('/workspace/reception-guard'));p.add_argument('--command-file');p.add_argument('--exit-file');p.add_argument('--log-file');a=p.parse_args()
e=a.run_root.resolve();src=a.source.resolve();phase=a.phase
commandfile=e/(a.command_file or ('command.json' if phase=='harness' else phase+'-command.json'))
exitfile=e/(a.exit_file or ('exit.json' if phase=='harness' else phase+'-exit.json'))
if not exitfile.is_file():raise SystemExit('Persistent process-exit evidence missing; do not collect running invocation')
exitdata=json.loads(exitfile.read_text());code=next((exitdata[k] for k in ['exitCode','exit_code','returncode','code'] if k in exitdata),None)
assert isinstance(code,int),'Unknown exit record schema: '+str(exitdata)
log=e/(a.log_file or phase+'.log');text=re.sub(r'\x1b\[[0-?]*[ -/]*[@-~]','',log.read_text(errors='replace'));terminal=re.findall(r'^BUILD (SUCCESSFUL|FAILED) in .+$',text,re.M);assert terminal,'Terminal build line absent'
# Actual persisted argv defines scope: an app-only reprise never claims old core results.
command=json.loads(commandfile.read_text());assert isinstance(command,list)
expected={};active=None
for i,token in enumerate(command):
 if re.fullmatch(r':[^:]+:(test|testDebugUnitTest)',token):active=token.split(':')[1];expected.setdefault(active,[])
 elif token.startswith(':'):active=None
 elif token=='--tests':
  assert active and i+1<len(command),'Test filter without scoped module';expected[active].append(command[i+1])
assert expected and all(expected.values()),'Every targeted host task must have explicit class filters'
assert all(len(v)==len(set(v)) for v in expected.values()),'Duplicate class filters'
before=json.loads((e/'source-before.json').read_text());assert exitdata.get('source')==before['head'],'Exit record source differs';start=commandfile.stat().st_mtime-2
out=e/(phase+'-evidence')
if (out/'SUMMARY.json').exists():raise SystemExit('Evidence already archived; refusing overwrite. Use a distinct run-root for a new invocation.')
out.mkdir(exist_ok=True)
def sha(f):return hashlib.sha256(f.read_bytes()).hexdigest()
def git(*args):return subprocess.check_output(['git','-C',str(src),*args],text=True).strip()
inputs={n:sha(src/n) if (src/n).is_file() else None for n in before['inputs']};changed=[n for n,h in inputs.items() if before['inputs'][n]!=h]
after={'head':git('rev-parse','HEAD'),'tree':git('rev-parse','HEAD^{tree}'),'gitStatus':git('status','--porcelain','--untracked-files=normal'),'inputs':inputs,'changedInputs':changed};(out/'source-after.json').write_text(json.dumps(after,indent=2));sourceok=not changed and not after['gitStatus'] and after['head']==before['head'] and after['tree']==before['tree']
sdk=json.loads((e/'sdk-before.json').read_text());sourceok=sourceok and hashlib.sha256(Path(sdk['path']).read_bytes()).hexdigest()==sdk['sha256'] and exitdata.get('sdkUnchanged') is True
states={}
for line in text.splitlines():
 m=re.match(r'^> Task (:\S+?)(?: (UP-TO-DATE|FAILED|SKIPPED|FROM-CACHE|NO-SOURCE))?\s*$',line)
 if m:states[m[1]]=m[2] or 'EXECUTED'
modules=[];totals=collections.Counter();failures=[];skips=[];allowed=['EXECUTED','UP-TO-DATE','FROM-CACHE']
for module,classes in expected.items():
 task=':'+module+':'+('testDebugUnitTest' if module=='app-ui' else 'test');state=states.get(task,'NOT_OBSERVED');folder=Path('/tmp/qualification-cw082-read-ahead-final-temp')/'junit'/module;observed={};stale=[];extra=[]
 for f in sorted(folder.glob('TEST-*.xml')):
  root=ET.parse(f).getroot();name=root.get('name');fresh=f.stat().st_mtime>=start
  if name not in classes:
   if fresh:extra.append(name)
   continue
  if not fresh:stale.append(name);continue
  assert name not in observed,'Duplicate suite '+name
  dest=out/'junit'/module/f.name;dest.parent.mkdir(parents=True,exist_ok=True);shutil.copy2(f,dest)
  row={'class':name,'xml':str(dest.relative_to(out)),'fresh':fresh,'retainedByGradle':not fresh}
  for k in ['tests','failures','errors','skipped']:row[k]=int(root.get(k,0));totals[k]+=row[k]
  observed[name]=row
  for c in root.findall('testcase'):
   for n in c.findall('failure')+c.findall('error'):failures.append({'class':name,'case':c.get('name'),'type':n.get('type'),'message':n.get('message')})
   for n in c.findall('skipped'):skips.append({'class':name,'case':c.get('name'),'type':n.get('type'),'message':n.get('message')})
 missing=sorted(set(classes)-set(observed));passing=state=='EXECUTED' and not missing and not extra and all(not any(x[k] for k in ['failures','errors','skipped']) for x in observed.values());modules.append({'module':module,'task':task,'taskOutcome':state,'expectedClasses':classes,'observed':list(observed.values()),'missingClasses':missing,'staleExcluded':stale,'unexpectedFreshClasses':extra,'passing':passing})
extras={};lint={}
if ':app-ui:lintDebug' in command:
 for task in [':app-ui:compileDebugAndroidTestKotlin',':app-ui:lintDebug']:
  if task in command:extras[task]=states.get(task,'NOT_OBSERVED')
 for f in (src/'app-ui/build/reports').glob('lint-results-debug.*'):
  if f.stat().st_mtime>=start or any(states.get(t) in ['UP-TO-DATE','FROM-CACHE'] for t in [':app-ui:lintDebug',':app-ui:lintReportDebug']):
   d=out/'lint'/f.name;d.parent.mkdir(exist_ok=True);shutil.copy2(f,d)
 sarif=out/'lint/lint-results-debug.sarif'
 if sarif.exists():
  levels=collections.Counter(x.get('level','warning') for run in json.loads(sarif.read_text()).get('runs',[]) for x in run.get('results',[]));lint={'levels':dict(levels),'retainedReports':any(f.stat().st_mtime<start for f in (src/'app-ui/build/reports').glob('lint-results-debug.*')),'taskOutcomes':{t:states.get(t,'NOT_OBSERVED') for t in [':app-ui:lintDebug',':app-ui:lintReportDebug',':app-ui:lintAnalyzeDebug']}}
 else:lint={'reportMissing':True}
for f in [e/'prepare-source.py',e/'run.py',e/'collect.py',e/'runner-inputs.json',e/'source-frozen.json',e/'sdk-frozen.json',e/'scope-draft.json',e/'fresh-reports.init.gradle',e/'received-read-ahead-contract.json',log,exitfile,commandfile,e/'source-before.json',e/'sdk-before.json',e/'disk-before.json',e/'runner-state.json',e/'scope.json',e/'disk-policy.json']:
 shutil.copy2(f,out/f.name)
if (e/'targeted-selection.json').is_file():shutil.copy2(e/'targeted-selection.json',out/'targeted-selection.json')
checks={'actualExitZero':code==0,'terminalSuccess':terminal[-1]=='SUCCESSFUL','sourceUnchanged':sourceok,'allExpectedClassesPassing':all(m['passing'] for m in modules),'extraTasksComplete':all(s in allowed for s in extras.values()),'lintZeroErrors':':app-ui:lintDebug' not in command or (not lint.get('reportMissing',False) and lint.get('levels',{}).get('error',0)==0)}
caseContractProblems=[]
for m in modules:
 for row in m['observed']:
  contract=next(x for x in json.loads((e/'scope.json').read_text())['contracts'] if x['module']==m['module'] and x['class']==row['class'])
  xml=ET.parse(out/row['xml']).getroot();names=[c.get('name') for c in xml.findall('testcase')];actual=collections.Counter(re.sub(r'\[\d+\]$','',n) for n in names);wanted=collections.Counter({n:contract['sdkMultiplicity'] for n in contract['declaredTestMethods']})
  if actual!=wanted or len(names)!=len(set(names)):caseContractProblems.append({'class':row['class'],'expected':dict(wanted),'actual':dict(actual)})
checks['sourceMethodContractsMatchActualJUnit']=not caseContractProblems
checks['exactly26FreshHostCases']=totals.get('tests',0)==26 and all(row['fresh'] for m in modules for row in m['observed'])
checks['exactModuleCaseTotals']={m['module']:sum(row['tests'] for row in m['observed']) for m in modules}=={'experience-2027':13,'app-ui':13}
summary={'source':before['head'],'phase':phase,'selectionFromActualCommand':expected,'exitCode':code,'exitProvenance':'persistent-runner-record','terminalOutcome':terminal[-1],'gatePassed':all(checks.values()),'checks':checks,'uniqueHostCases':dict(totals),'modules':modules,'failures':failures,'skips':skips,'extraTasks':extras,'lint':lint,'deviceTestsExecuted':0,'globalP4AdmissionGranted':False,'caseContractProblems':caseContractProblems,'nativeCollectorExecuted':False,'scope':'CW082 read-ahead26 fresh host cases; native typecheck and Lint actual outcomes only','sourceInputCount':len(inputs),'collectedAtUtc':datetime.datetime.now(datetime.timezone.utc).isoformat()};(out/'SUMMARY.json').write_text(json.dumps(summary,indent=2));manifest={str(f.relative_to(out)):sha(f) for f in out.rglob('*') if f.is_file() and f.name!='files-sha256.json'};(out/'files-sha256.json').write_text(json.dumps(manifest,indent=2));print(json.dumps({k:summary[k] for k in ['source','phase','exitCode','gatePassed','checks','uniqueHostCases']}))
