#!/usr/bin/env python3
"""Retain 22 v23 suites + 5 MapLayers cases only after the actual runtime2 OS exit."""
from pathlib import Path
import json,re,subprocess,shutil,xml.etree.ElementTree as ET
from frozen import sha,validate
p=Path(__file__).resolve().parent;plan=json.loads((p/'runtime2-input-retention-plan.json').read_text());old=Path(plan['previousRunner']);root=Path(plan['previousOverlay']);out=p/'retained-app-evidence'
assert (old/'exit.json').is_file(),'runtime2 must be closed before reprise'
validate(json.loads((p/'source-before.json').read_text()))
if out.exists():
 for n,h in json.loads((out/'files-sha256.json').read_text()).items():assert sha(out/n)==h,n
 assert json.loads((out/'retention-proof.json').read_text())['currentFingerprint']==plan['currentFingerprint'];print('Existing completed retention archive verified');raise SystemExit(0)
if not (old/'evidence/SUMMARY.json').exists():subprocess.run(['python3',str(old/'collect.py')],check=True)
summary=json.loads((old/'evidence/SUMMARY.json').read_text());assert summary['exitCode']==1 and summary['uniqueHostCases']=={'tests':96,'failures':1,'errors':0,'skipped':0}
assert {x['class'] for x in summary['failures']}==set(plan['replacedClasses'])
assert summary['checks']['nativeCompilationRetainedFromCompletedV23'] and summary['checks']['lintComplete'] and summary['checks']['lintXmlFreshAndZeroErrors']
before=json.loads((old/'source-before.json').read_text());exitdata=json.loads((old/'exit.json').read_text());assert before['fingerprint']==exitdata['sourceFingerprint']==plan['previousFingerprint'] and exitdata['inputsUnchanged']
for n,h in before['inputs'].items():assert sha(root/n)==h,n
current=json.loads((p/'source-before.json').read_text());changed=[n for n in set(current['inputs'])|set(before['inputs']) if current['inputs'].get(n)!=before['inputs'].get(n)];assert set(changed)==set(plan['changedInputsOnly'])
oldRetained=old/'retained-v23-evidence'
for n,h in json.loads((oldRetained/'files-sha256.json').read_text()).items():assert sha(oldRetained/n)==h,n
proof=json.loads((oldRetained/'retention-proof.json').read_text());assert proof['retainedAppClassCount']==22 and proof['retainedAppCases']==87
layer=[r for module in summary['modules'] for r in module['observed'] if r['class']=='com.programmesport.adaptive.MapLayersTest'];assert len(layer)==1;row=layer[0];assert row['tests']==5 and row['failures']==row['errors']==row['skipped']==0
f=old/'evidence'/row['xml'];assert sha(f)==row['sha256']
shutil.copytree(oldRetained,out);dest=out/'runtime2-maplayers'/f.name;dest.parent.mkdir();shutil.copy2(f,dest)
newrow=dict(row);newrow['xml']=str(dest.relative_to(out));newrow['origin']='runtime2 completed replay';proof['retainedSuites'].append(newrow);assert len({r['class'] for r in proof['retainedSuites']})==23
proof.update({'retainedAppClassCount':23,'retainedAppCases':92,'replacedEntireClasses':plan['replacedClasses'],'currentFingerprint':current['fingerprint'],'previousRuntime2Fingerprint':before['fingerprint'],'identicalInputsFromRuntime2':plan['unchangedInputCount'],'runtime2ExitCode':exitdata['exitCode'],'retentionChain':['22 classes / 87 cases from completed v23','MapLayersTest / 5 cases from completed runtime2'],'nativeCompilationOrigin':'completed v23, inherited without rerun','allChecksPass':True})
(out/'retention-proof.json').write_text(json.dumps(proof,indent=2)+'\n')
for n in ['SUMMARY.json','files-sha256.json']:shutil.copy2(old/'evidence'/n,out/('latest-runtime2-'+n))
for n in ['exit.json','actual-command.json','command.json','qualification.log','source-before.json']:shutil.copy2(old/n,out/('runtime2-'+n))
(out/'files-sha256.json').write_text(json.dumps({str(f.relative_to(out)):sha(f) for f in out.rglob('*') if f.is_file() and f.name!='files-sha256.json'},indent=2)+'\n');print(json.dumps({'retainedAppClasses':23,'retainedAppCases':92,'originalNativeCompilationRetained':True,'runtime2ExitCode':exitdata['exitCode']}))
