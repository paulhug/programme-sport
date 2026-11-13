#!/usr/bin/env python3
"""Runtime evidence of expanded Gradle arguments from the reviewed indirect command."""
from pathlib import Path
import datetime,json,os,sys
from frozen import sha
p=Path(__file__).resolve().parent
assert os.environ.get('D47_RUN_TOKEN')==sha(p/'source-before.json'),'Only frozen runner may launch this command'
record={'argv':['bash',str(p/'gradle-source19.sh'),*sys.argv[1:]],'recordedAtUtc':datetime.datetime.now(datetime.timezone.utc).isoformat(),'launcherSha256':sha(p/'gradle-source19.sh'),'qualifierSha256':sha(p/'qualify-d47-regional-targets.sh'),'frozenFingerprint':json.loads((p/'source-before.json').read_text())['fingerprint']}
with (p/'actual-command.json').open('x') as f:json.dump(record,f,indent=2);f.write('\n')
os.execv('/bin/bash',['bash',str(p/'gradle-source19.sh'),*sys.argv[1:]])
