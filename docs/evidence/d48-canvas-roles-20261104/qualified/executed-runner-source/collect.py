#!/usr/bin/env python3
"""Collect the completed C18 native typecheck; no JUnit/device claims."""
from pathlib import Path
import collections,hashlib,json,re,shutil,subprocess,xml.etree.ElementTree as ET
p=Path(__file__).resolve().parent;r=Path('/workspace/reception-guard');out=p/'evidence';assert not out.exists(),'Never overwrite evidence'
def sha(f):return hashlib.sha256(f.read_bytes()).hexdigest()
def git(*args):return subprocess.check_output(['git','-C',str(r),*args],text=True).strip()
before=json.loads((p/'source-before.json').read_text());exitdata=json.loads((p/'exit.json').read_text());assert exitdata['source']==before['head'];text=(p/'native.log').read_text(errors='replace');assert re.search(r'^BUILD (SUCCESSFUL|FAILED) in ',text,re.M)
changed=[n for n,h in before['inputs'].items() if not (r/n).is_file() or sha(r/n)!=h];after={'head':git('rev-parse','HEAD'),'tree':git('rev-parse','HEAD^{tree}'),'gitStatus':git('status','--porcelain','--untracked-files=normal'),'changedInputs':changed,'sdkSha256':sha(Path(before['sdk']['path']))};sourceok=not changed and not after['gitStatus'] and all(after[k]==before[k] for k in ['head','tree']) and after['sdkSha256']==before['sdk']['sha256'];states={}
for line in text.splitlines():
 m=re.match(r'^> Task (:\S+?)(?: (UP-TO-DATE|FAILED|SKIPPED|FROM-CACHE|NO-SOURCE))?\s*$',line)
 if m:states[m[1]]=m[2] or 'EXECUTED'
assert not any(re.fullmatch(r':[^:]+:(test|testDebugUnitTest|connected.*)',t) for t in states),'Unexpected execution task'
out.mkdir();start=(p/'command.json').stat().st_mtime-2;levels=collections.Counter();lintfound=False
for f in (r/'app-ui/build/reports').glob('lint-results-debug.*'):
 if f.stat().st_mtime>=start:
  d=out/'lint'/f.name;d.parent.mkdir(exist_ok=True);shutil.copy2(f,d)
  if f.suffix=='.xml':lintfound=True;levels.update(i.get('severity') for i in ET.parse(f).getroot().findall('issue'))
allowed=['EXECUTED','UP-TO-DATE','FROM-CACHE'];checks={'actualExitZero':exitdata['exitCode']==0,'terminalSuccess':'BUILD SUCCESSFUL' in text,'sourceAndSdkUnchanged':sourceok,'productionCompileComplete':states.get(':app-ui:compileDebugKotlin') in allowed,'nativeTypecheckComplete':states.get(':app-ui:compileDebugAndroidTestKotlin') in allowed,'lintComplete':states.get(':app-ui:lintDebug') in allowed,'freshLintZeroErrors':lintfound and levels['Error']==levels['Fatal']==0};summary={'source':before['head'],'exitCode':exitdata['exitCode'],'gatePassed':all(checks.values()),'checks':checks,'lintSeverities':dict(levels),'sourceInputCount':len(before['inputs']),'junitCasesExecuted':0,'deviceCasesExecuted':0,'limits':['Only production Kotlin compilation, AndroidTest Kotlin compilation and Lint requested; Lint may compile JVM test sources, but zero JUnit/device execution requested.', '35 parent tests are retained as their own source receipt, not re-executed or added into a global composite.']}
for n in ['source-before.json','command.json','native.log','exit.json','runner-state.json','source-retention.json','disk-policy.json','parent35-retention.json','reviewed-canvas.patch','source-frozen.json','sdk-frozen.json','runner-inputs.json']:shutil.copy2(p/n,out/n)
(out/'source-after.json').write_text(json.dumps(after,indent=2));(out/'SUMMARY.json').write_text(json.dumps(summary,indent=2));(out/'files-sha256.json').write_text(json.dumps({str(f.relative_to(out)):sha(f) for f in out.rglob('*') if f.is_file() and f.name!='files-sha256.json'},indent=2));print(json.dumps(summary))
