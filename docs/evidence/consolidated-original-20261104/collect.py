#!/usr/bin/env python3
"""Collect the one parent-owned candidate invocation; never starts Gradle/tests."""
import argparse, collections, datetime, hashlib, json, re, shutil, subprocess
import xml.etree.ElementTree as ET
from pathlib import Path

MODULES = [('domain-model','test'),('engine-core','test'),('content','test'),
 ('experience-2027','test'),('exercise-visual-2027','test'),('editorial-2027','test'),
 ('connectors','testDebugUnitTest'),('data-local','testDebugUnitTest'),('app-ui','testDebugUnitTest')]
p=argparse.ArgumentParser()
result=p.add_mutually_exclusive_group(required=True)
result.add_argument('--exit-code',type=int,help='Actual final exec exit code captured by the execution tool')
result.add_argument('--terminal-log-only',action='store_true',help='Execution session lost: terminal Gradle outcome observed, OS exit code unavailable')
p.add_argument('--source',type=Path,default=Path('/workspace/reception-guard'))
p.add_argument('--evidence',type=Path,default=Path('/workspace/qualification-consolidated-final'))
a=p.parse_args();src=a.source.resolve();out=a.evidence.resolve()
before_path=out/'source-before.json';before=json.loads(before_path.read_text());inputs=before['inputs'];assert isinstance(inputs,dict)
persistent=json.loads((out/'exit.json').read_text());assert persistent['source']==before['head']
assert a.exit_code==persistent['exitCode'],'Collector must use actual persisted OS exit'
command=json.loads((out/'command.json').read_text());native_requested=':app-ui:compileDebugAndroidTestKotlin' in command;lint_requested=':app-ui:lintDebug' in command
raw=(out/'consolidated.log').read_text(errors='replace')
text=re.sub(r'\x1b\[[0-?]*[ -/]*[@-~]','',raw)
# Snapshot was written immediately before the invocation. A small tolerance handles filesystem timestamp resolution.
start=before_path.stat().st_mtime-2
terminal=re.findall(r'^BUILD (SUCCESSFUL|FAILED) in .+$',text,re.MULTILINE)
if a.terminal_log_only and not terminal:
 raise SystemExit('Refusing collection: terminal Gradle outcome absent; invocation may still be active')
states={}
for line in text.splitlines():
 m=re.match(r'^> Task (:\S+?)(?: (UP-TO-DATE|FAILED|SKIPPED|FROM-CACHE|NO-SOURCE))?\s*$',line)
 if m:states[m[1]]=m[2] or 'EXECUTED'

def sha(path):
 with path.open('rb') as f:return hashlib.file_digest(f,'sha256').hexdigest()
def git(*args):return subprocess.check_output(['git','-C',str(src),*args],text=True).strip()
current={};missing=[]
for name in inputs:
 f=src/name
 if f.is_file():current[name]=sha(f)
 else:missing.append(name)
changed=[n for n,h in current.items() if h!=inputs[n]]
after={'head':git('rev-parse','HEAD'),'tree':git('rev-parse','HEAD^{tree}'),'inputs':current,
 'missingInputs':missing,'changedInputs':changed,'gitStatus':git('status','--porcelain','--untracked-files=normal')}
(out/'source-after.json').write_text(json.dumps(after,indent=2))
sdk=json.loads((out/'sdk-before.json').read_text());sdk_ok=sha(Path(sdk['path']))==sdk['sha256'] and persistent.get('sdkUnchanged') is True
source_ok=sdk_ok and not missing and not changed and not after['gitStatus'] and after['head']==before['head'] and after['tree']==before['tree']
modules=[];totals=collections.Counter();seen=set();failures=[];skip_details=[]
for module,kind in MODULES:
 task=':'+module+':'+kind;state=states.get(task,'NOT_OBSERVED');folder=src/module/'build/test-results'/kind
 report={'module':module,'task':task,'taskOutcome':state,'reports':[],'staleReportsExcluded':[],
         'tests':0,'failures':0,'errors':0,'skipped':0,'xmlProblems':[],'duplicateDisplayNames':[]}
 for f in sorted(folder.glob('TEST-*.xml')):
  fresh=f.stat().st_mtime>=start;reused=state in ('UP-TO-DATE','FROM-CACHE')
  if not fresh and not reused:
   report['staleReportsExcluded'].append(f.name);continue
  dest=out/'junit'/module/f.name;dest.parent.mkdir(parents=True,exist_ok=True);shutil.copy2(f,dest)
  try:root=ET.parse(f).getroot()
  except ET.ParseError as e:
   report['xmlProblems'].append({'file':f.name,'problem':str(e)});continue
  row={'file':str(dest.relative_to(out)),'class':root.attrib.get('name'),
       'timestamp':root.attrib.get('timestamp'),'fresh':fresh,'retainedByGradle':not fresh and reused}
  for key in ('tests','failures','errors','skipped'):
   value=int(root.attrib.get(key,0));row[key]=value;report[key]+=value
  report['reports'].append(row)
  for case in root.findall('testcase'):
   key=(module,case.attrib.get('classname',root.attrib.get('name')),case.attrib.get('name'))
   if key in seen:report['duplicateDisplayNames'].append(key)
   seen.add(key)
   for node in case.findall('skipped'):
    skip_details.append({'module':module,'class':key[1],'case':key[2],'type':node.attrib.get('type'),'message':node.attrib.get('message'),'xml':str(dest.relative_to(out))})
   for node in list(case.findall('failure'))+list(case.findall('error')):
    failures.append({'module':module,'class':key[1],'case':key[2],
                     'type':node.attrib.get('type'),'message':node.attrib.get('message'),
                     'xml':str(dest.relative_to(out))})
 complete=state in ('EXECUTED','UP-TO-DATE','FROM-CACHE') and bool(report['reports']) and not report['xmlProblems']
 if state=='NO-SOURCE':complete=True
 report['complete']=complete
 report['passing']=complete and not any(report[k] for k in ('failures','errors','skipped'))
 modules.append(report)
 for key in ('tests','failures','errors','skipped'):totals[key]+=report[key]

lint={};lintdir=out/'lint'
for f in (src/'app-ui/build/reports').glob('lint-results-debug.*'):
 if f.stat().st_mtime>=start:
  lintdir.mkdir(exist_ok=True);shutil.copy2(f,lintdir/f.name)
sarif=lintdir/'lint-results-debug.sarif'
if sarif.is_file():
 levels=collections.Counter()
 for run in json.loads(sarif.read_text()).get('runs',[]):
  for result in run.get('results',[]):levels[result.get('level','warning')]+=1
 lint['levels']=dict(levels)
else:lint['reportMissing']=True
lint['requested']=lint_requested
lint['taskOutcome']=states.get(':app-ui:lintDebug','NOT_OBSERVED') if lint_requested else 'NOT_REQUESTED'
native=states.get(':app-ui:compileDebugAndroidTestKotlin','NOT_OBSERVED')
allowed=('EXECUTED','UP-TO-DATE','FROM-CACHE')
allowed_skips={(x['module'],x['class'],x['case']) for x in json.loads((out/'expected-opt-in-skips.json').read_text())}
unexpected_skips=[x for x in skip_details if (x['module'],x['class'],x['case']) not in allowed_skips]
checks={'actualExitZero':a.exit_code==0,'gradleSuccessObserved':'BUILD SUCCESSFUL' in text,
 'sourceAndSdkUnchanged':source_ok,'hostTasksCompleteWithoutFailuresOrUnexpectedSkips':all(x['complete'] and not x['failures'] and not x['errors'] for x in modules) and not unexpected_skips,
 'requestedNativeTypecheckSatisfied':not native_requested or native in allowed,'requestedLintComplete':not lint_requested or (lint['taskOutcome'] in allowed and not lint.get('reportMissing',False)),
 'requestedLintZeroErrors':not lint_requested or (lint.get('levels',{}).get('error',0)==0 and not lint.get('reportMissing',False))}
summary={'source':before['head'],'tree':before['tree'],'exitCode':a.exit_code,'exitCodeProvenance':('execution-tool' if a.exit_code is not None else 'unavailable-after-environment-reload'),
 'terminalLogOutcome':terminal[-1] if terminal else None,'terminalLogIsExitCode':False,'gatePassed':all(checks.values()),
 'checks':checks,'observedHostCases':dict(totals),'modules':modules,'failures':failures,'skipDetails':skip_details,
 'native':{'requested':native_requested,'taskOutcome':native if native_requested else 'NOT_REQUESTED','deviceCasesExecuted':0},'lint':lint,
 'observationProvenance':{'freshXmlCases':sum(r['tests'] for m in modules for r in m['reports'] if r['fresh']), 'gradleRetainedXmlCases':sum(r['tests'] for m in modules for r in m['reports'] if r['retainedByGradle']), 'taskOutcomes':{m['module']:m['taskOutcome'] for m in modules}, 'statement':'Fresh XML and Gradle-retained XML are counted separately; retained cases are not claimed as re-executed at this SHA.'},
 'strictZeroSkips':totals['skipped']==0,'unexpectedSkips':unexpected_skips,'hostCasesPassed':totals['tests']-totals['failures']-totals['errors']-totals['skipped'],
 'sourceInputs':{'before':len(inputs),'after':len(current),'changed':changed,'missing':missing},
 'limits':['Six exact historical opt-in capture cases may remain skipped; they are recorded as skipped, never converted to passed. Any unexpected skipped case fails the consolidated gate.',
           'Host JVM/Robolectric results and native compilation only; no device execution or APK is implied',
           'Older XML is excluded unless this invocation explicitly reports the test task UP-TO-DATE/FROM-CACHE',
           'Completed XML from a failed/interrupted task never makes that module passing'],
 'collectedAtUtc':datetime.datetime.now(datetime.timezone.utc).isoformat()}
(out/'SUMMARY.json').write_text(json.dumps(summary,indent=2))
manifest={str(f.relative_to(out)):sha(f) for f in out.rglob('*') if f.is_file() and f.name!='files-sha256.json'}
(out/'files-sha256.json').write_text(json.dumps(manifest,indent=2))
print(json.dumps({'source':summary['source'],'gatePassed':summary['gatePassed'],
                 'host':dict(totals),'checks':checks,'summary':str(out/'SUMMARY.json')}))
