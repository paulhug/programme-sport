#!/usr/bin/env python3
"""Preserve interrupted/timeout evidence. Never infers PASS from STARTED."""
import argparse,datetime,hashlib,json,re,shutil
from pathlib import Path
p=argparse.ArgumentParser();p.add_argument('--processes-stopped',action='store_true',required=True);a=p.parse_args()
r=Path('/workspace/reception-guard');e=Path('/workspace/qualification-candidate-a');dest=e/'partial-app';dest.mkdir(exist_ok=True)
s=(e/'consolidated.log').read_text(errors='replace');shutil.copy2(e/'consolidated.log',dest/'consolidated.log')
app=s.split('> Task :app-ui:testDebugUnitTest',1)[-1]
started=re.findall(r'^([^\n]+?) > (.+) STARTED$',app,re.M)
failed=re.findall(r'^([^\n]+?) > (.+) FAILED$',app,re.M)
for folder in ['app-ui/build/test-results/testDebugUnitTest','app-ui/build/reports/tests/testDebugUnitTest']:
 src=r/folder
 if src.exists():shutil.copytree(src,dest/folder,dirs_exist_ok=True)
summary={'collectedAtUtc':datetime.datetime.now(datetime.timezone.utc).isoformat(),'startedEntries':len(started),'startedClasses':sorted({c for c,_ in started}),'explicitFailureEntries':[{'class':c,'case':t} for c,t in failed],'xmlCount':len(list((dest/'app-ui/build/test-results/testDebugUnitTest').glob('TEST-*.xml'))),'passingCasesInferredFromStarted':0,'limits':['Partial execution: STARTED does not mean completed or passing.','Preserved Gradle binary streams may allow later result recovery; no binary interpretation is claimed.','Any selection of unexecuted cases must use completed results, not STARTED alone.']}
(dest/'SUMMARY.json').write_text(json.dumps(summary,indent=2));manifest={str(f.relative_to(dest)):hashlib.sha256(f.read_bytes()).hexdigest() for f in dest.rglob('*') if f.is_file() and f.name!='files-sha256.json'};(dest/'files-sha256.json').write_text(json.dumps(manifest,indent=2));print(json.dumps(summary))
