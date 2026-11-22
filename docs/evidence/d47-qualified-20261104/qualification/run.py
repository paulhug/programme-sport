#!/usr/bin/env python3
"""Single explicit D47 invocation; preserves real process exit and refuses changed inputs."""
from pathlib import Path
import datetime,hashlib,json,os,subprocess,sys,time
from frozen import ROOT,BASE,sha,validate
p=Path(__file__).resolve().parent
before=json.loads((p/'source-before.json').read_text());validate(before)
for n,h in json.loads((p/'runner-inputs.json').read_text()).items():assert sha(p/n)==h,'Runner changed: '+n
subprocess.run(['python3',str(p/'retain-runtime2.py')],check=True)
command=['bash',str(p/'qualify-d47-regional-targets.sh'),str(p/'source-before.json'),str(ROOT),str(p/'received-manifest.json')]
assert len(command)==5
with (p/'invocation-started.json').open('x') as f:json.dump({'source':BASE,'startedAtUtc':datetime.datetime.now(datetime.timezone.utc).isoformat(),'sourceFingerprint':before['fingerprint']},f,indent=2)
(p/'command.json').write_text(json.dumps(command,indent=2)+'\n')
started=time.time();environment=os.environ.copy();environment['D47_RUN_TOKEN']=sha(p/'source-before.json')
with (p/'qualification.log').open('xb') as log:
 result=subprocess.run(command,cwd=ROOT,env=environment,stdout=log,stderr=subprocess.STDOUT)
exitdata={'exitCode':result.returncode,'source':BASE,'sourceFingerprint':before['fingerprint'],'startedEpoch':started,'finishedEpoch':time.time(),'finishedAtUtc':datetime.datetime.now(datetime.timezone.utc).isoformat(),'provenance':'subprocess.run operating-system wait status; no parsed log inference'}
(p/'exit.json').write_text(json.dumps(exitdata,indent=2)+'\n')
try:after=validate(before);exitdata['inputsUnchanged']=True
except AssertionError as error:exitdata['inputsUnchanged']=False;exitdata['sourceValidationError']=str(error)
(p/'exit.json').write_text(json.dumps(exitdata,indent=2)+'\n')
print(json.dumps(exitdata));sys.exit(result.returncode if result.returncode else (0 if exitdata['inputsUnchanged'] else 97))
