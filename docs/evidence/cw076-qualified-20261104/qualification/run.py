#!/usr/bin/env python3
"""Parent-owned CW076 grouped test/typecheck/Lint runner; no device execution."""
from pathlib import Path
import datetime,json,os,subprocess
from frozen import ROOT,BASE,sha,validate
p=Path(__file__).resolve().parent;assert not (p/'phase2-command.json').exists(),'Never overwrite invocation evidence'
for n,h in json.loads((p/'runner-inputs.json').read_text()).items():assert sha(p/n)==h,n
for n,h in json.loads((p/'external-inputs.json').read_text()).items():assert sha(Path(n))==h,n
before=json.loads((p/'source-before.json').read_text());validate(before)
receipt=json.loads((p/'reception.json').read_text())
for row in receipt['patches']:assert sha(Path(row['path']))==row['sha256'],row['path']
sdk=Path('/workspace/sport-cache/samsung-health-data-1.1.0.aar');sdkExpected=json.loads((p/'sdk-before.json').read_text());assert sha(sdk)==sdkExpected['sha256']
selection=json.loads((p/'targeted-selection.json').read_text())['phase2'];assert len(selection['engine-core'])==8 and len(selection['app-ui'])==24
cmd=['bash','/workspace/qualification-source19/gradle-source19.sh','-I','/workspace/qualification-source19/test-home.init.gradle','--continue','--dependency-verification=strict','--no-build-cache']
for module,classes in selection.items():
 cmd.append(':'+module+':'+('testDebugUnitTest' if module=='app-ui' else 'test'))
 for c in classes:cmd.extend(['--tests',c])
cmd.extend([':app-ui:compileDebugAndroidTestKotlin',':app-ui:lintDebug']);(p/'phase2-command.json').write_text(json.dumps(cmd,indent=2));validate(before)
with (p/'phase2.log').open('wb') as log:
 process=subprocess.Popen(cmd,cwd=ROOT,stdout=log,stderr=subprocess.STDOUT);state={'source':BASE,'sourceFingerprint':before['fingerprint'],'runnerPid':os.getpid(),'wrapperPid':process.pid,'startedUtc':datetime.datetime.now(datetime.timezone.utc).isoformat()};(p/'runner-state.json').write_text(json.dumps(state,indent=2));print(json.dumps(state),flush=True);code=process.wait()
try:validate(before);unchanged=True
except AssertionError:unchanged=False
record={'exitCode':code,'source':BASE,'sourceFingerprint':before['fingerprint'],'inputsUnchanged':unchanged,'sdkUnchanged':sha(sdk)==sdkExpected['sha256'],'finishedUtc':datetime.datetime.now(datetime.timezone.utc).isoformat(),'capturedBy':'parent subprocess.wait, persisted independently of tool session'};temp=p/'phase2-exit.json.tmp';temp.write_text(json.dumps(record,indent=2));temp.replace(p/'phase2-exit.json');print(json.dumps(record),flush=True);raise SystemExit(code)
