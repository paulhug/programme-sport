#!/usr/bin/env python3
"""Collect only this indirect invocation, using runtime expanded argv and fresh JUnit evidence."""
from pathlib import Path
import collections,datetime,json,re,shutil,xml.etree.ElementTree as ET
from frozen import ROOT,BASE,sha,validate
p=Path(__file__).resolve().parent;out=p/'evidence';assert not out.exists(),'Never overwrite archived evidence'
for n,h in json.loads((p/'runner-inputs.json').read_text()).items():assert sha(p/n)==h,'Runner changed: '+n
before=json.loads((p/'source-before.json').read_text());exitdata=json.loads((p/'exit.json').read_text());runtime=json.loads((p/'actual-command.json').read_text());command=json.loads((p/'command.json').read_text());selection=json.loads((p/'targeted-selection.json').read_text())
assert command==['bash',str(p/'qualify-d47-regional-targets.sh'),str(p/'source-before.json'),str(ROOT),str(p/'received-manifest.json')],'Indirect command provenance mismatch'
assert runtime['qualifierSha256']==sha(p/'qualify-d47-regional-targets.sh')
assert runtime['launcherSha256']==sha(p/'gradle-source19.sh')
assert runtime['frozenFingerprint']==before['fingerprint']==exitdata['sourceFingerprint']
assert exitdata['source']==before['head']==BASE
argv=runtime['argv'];assert argv[:2]==['bash',str(p/'gradle-source19.sh')]
expected={};active=None
for i,t in enumerate(argv):
 if re.fullmatch(r':[^:]+:(test|testDebugUnitTest)',t):active=t.split(':')[1];expected[active]=[]
 elif t.startswith(':'):active=None
 elif t=='--tests':assert active;expected[active].append(argv[i+1])
assert expected=={'app-ui':selection['app-ui']},'Expanded actual Gradle filters differ from pinned one replaced app class'
assert len(expected['app-ui'])==1
assert ':app-ui:lintDebug' in argv and ':app-ui:compileDebugAndroidTestKotlin' not in argv and ':engine-core:test' not in argv
text=re.sub(r'\x1b\[[0-?]*[ -/]*[@-~]','',(p/'qualification.log').read_text(errors='replace'))
terminal=re.findall(r'^BUILD (SUCCESSFUL|FAILED) in .+$',text,re.M)
states={}
for l in text.splitlines():
 m=re.match(r'^> Task (:\S+?)(?: (UP-TO-DATE|FAILED|SKIPPED|FROM-CACHE|NO-SOURCE))?\s*$',l)
 if m:states[m[1]]=m[2] or 'EXECUTED'
out.mkdir();totals=collections.Counter();modules=[];failures=[];skips=[];start=exitdata['startedEpoch']-2
for module,classes in expected.items():
 task=':'+module+':'+('testDebugUnitTest' if module=='app-ui' else 'test');folder=ROOT/module/'build/test-results'/task.rsplit(':',1)[-1];observed={};extra=[];stale=[]
 for f in sorted(folder.glob('TEST-*.xml')):
  xml=ET.parse(f).getroot();name=xml.get('name');fresh=f.stat().st_mtime>=start
  if name not in classes:
   if fresh:extra.append(name)
   continue
  if not fresh:stale.append(name);continue
  assert name not in observed
  dest=out/'junit'/module/f.name;dest.parent.mkdir(parents=True,exist_ok=True);shutil.copy2(f,dest)
  row={'class':name,'xml':str(dest.relative_to(out)),'sha256':sha(dest)}
  for k in ['tests','failures','errors','skipped']:row[k]=int(xml.get(k,0));totals[k]+=row[k]
  observed[name]=row
  for case in xml.findall('testcase'):
   for e in case.findall('failure')+case.findall('error'):failures.append({'class':name,'case':case.get('name'),'type':e.get('type'),'message':e.get('message')})
   if case.find('skipped') is not None:skips.append({'class':name,'case':case.get('name')})
 missing=sorted(set(classes)-set(observed));passing=not missing and not extra and not stale and states.get(task) in ['EXECUTED','UP-TO-DATE','FROM-CACHE'] and all(x['tests']>0 and x['failures']==x['errors']==x['skipped']==0 for x in observed.values())
 modules.append({'module':module,'task':task,'taskOutcome':states.get(task,'NOT_OBSERVED'),'expectedClasses':classes,'observed':list(observed.values()),'missingClasses':missing,'unexpectedFreshClasses':extra,'staleExcluded':stale,'passing':passing})
try:after=validate(before);sourceok=True
except AssertionError as e:after={'error':str(e)};sourceok=False
(out/'source-after.json').write_text(json.dumps(after,indent=2)+'\n')
lintFiles=[];lintErrors=[]
for f in (ROOT/'app-ui/build/reports').glob('lint-results-debug.*'):
 if f.stat().st_mtime>=start:
  dest=out/'lint'/f.name;dest.parent.mkdir(exist_ok=True);shutil.copy2(f,dest);lintFiles.append(str(dest.relative_to(out)))
  if f.suffix=='.xml':
   lintErrors=[dict(i.attrib) for i in ET.parse(f).getroot().findall('issue') if i.get('severity') in ['Error','Fatal']]
lintXmlPresent='lint/lint-results-debug.xml' in lintFiles
coreReceipt=json.loads((p/'retained-core-evidence'/'retention-proof.json').read_text())
assert coreReceipt['retainedCases']==23 and coreReceipt['allChecksPass'] is True
retainedRoot=p/'retained-app-evidence'
for n,h in json.loads((retainedRoot/'files-sha256.json').read_text()).items():assert sha(retainedRoot/n)==h,n
retained=json.loads((retainedRoot/'retention-proof.json').read_text());assert retained['allChecksPass'] and retained['retainedAppClassCount']==23
newClasses=set(expected['app-ui']);keptClasses={r['class'] for r in retained['retainedSuites']}
assert not newClasses & keptClasses and newClasses==set(retained['replacedEntireClasses'])
assert newClasses | keptClasses==set(retained['allOriginalAppClasses']) and len(newClasses | keptClasses)==24
originalSummary=json.loads((retainedRoot/'original-collected-SUMMARY.json').read_text())
latestSummary=json.loads((retainedRoot/'latest-runtime2-SUMMARY.json').read_text())
assert originalSummary['checks']['nativeCompilationComplete'] and originalSummary['checks']['lintComplete'] and originalSummary['checks']['lintXmlFreshAndZeroErrors']
assert {f['class'] for f in latestSummary['failures']}==newClasses
currentCounts=dict(totals)
for row in retained['retainedSuites']:
 for key in ['tests','failures','errors','skipped']:totals[key]+=row[key]
checks={'actualExitZero':exitdata['exitCode']==0,'terminalSuccess':bool(terminal) and terminal[-1]=='SUCCESSFUL','sourceInputsUnchanged':sourceok and exitdata.get('inputsUnchanged') is True,'runtimeArgvMatchesPinnedOneClass':True,'allOneReplayedClassPassing':all(m['passing'] for m in modules),'nativeCompilationRetainedFromCompletedV23':retained['nativeCompilationRetained'],'all24AppClassesAggregatedWithoutDuplicates':True,'aggregateAppCasesExactly96':totals['tests']==96,'lintComplete':states.get(':app-ui:lintDebug') in ['EXECUTED','UP-TO-DATE','FROM-CACHE'],'lintXmlFreshAndZeroErrors':lintXmlPresent and not lintErrors,'retained23CoreCasesProven':True}
summary={'source':BASE,'sourceFingerprint':before['fingerprint'],'exitCode':exitdata['exitCode'],'gatePassed':all(checks.values()),'checks':checks,'selectionFromRuntimeExpandedArgv':expected,'uniqueHostCases':dict(totals),'replayedHostCases':currentCounts,'retainedAppClassCount':23,'aggregateAppClassCount':24,'aggregateHostCasesIncludingRetainedCore':{'tests':totals['tests']+23,'failures':totals['failures'],'errors':totals['errors'],'skipped':totals['skipped']},'retainedAppProof':retained,'modules':modules,'failures':failures,'skips':skips,'deviceTestsExecuted':0,'retainedCoreCasesNotRerun':23,'retainedCoreProof':coreReceipt,'lintFiles':lintFiles,'lintErrors':lintErrors,'collectedAtUtc':datetime.datetime.now(datetime.timezone.utc).isoformat()}
shutil.copytree(retainedRoot,out/'retained-v23-evidence')
shutil.copytree(p/'retained-core-evidence',out/'retained-core-evidence')
for n in ['source-before.json','runner-inputs.json','targeted-selection.json','received-manifest.json','command.json','actual-command.json','exit.json','qualification.log','invocation-started.json']:shutil.copy2(p/n,out/n)
(out/'SUMMARY.json').write_text(json.dumps(summary,indent=2)+'\n');hashes={str(f.relative_to(out)):sha(f) for f in out.rglob('*') if f.is_file()};(out/'files-sha256.json').write_text(json.dumps(hashes,indent=2)+'\n');print(json.dumps({k:summary[k] for k in ['source','exitCode','gatePassed','checks','uniqueHostCases']},indent=2))
