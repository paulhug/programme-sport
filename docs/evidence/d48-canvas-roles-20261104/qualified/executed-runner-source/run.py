#!/usr/bin/env python3
"""Parent-owned D48 Canvas production compile, native typecheck and Lint; no JUnit/device execution."""
from pathlib import Path
import argparse,datetime,hashlib,json,os,re,shutil,subprocess
p=argparse.ArgumentParser();p.add_argument('source_sha');p.add_argument('--root-go',action='store_true',required=True);p.add_argument('--source',type=Path,default=Path('/workspace/reception-guard'));a=p.parse_args();r=a.source.resolve();out=Path(__file__).resolve().parent
assert re.fullmatch('[0-9a-f]{40}',a.source_sha)
frozen=json.loads((out/'source-frozen.json').read_text());assert a.source_sha==frozen['head'],'Only reviewed frozen Canvas source may run'
for n,h in json.loads((out/'runner-inputs.json').read_text()).items():assert hashlib.sha256(Path(n).read_bytes()).hexdigest()==h,n
def git(*args):return subprocess.check_output(['git','-C',str(r),*args],text=True).strip()
def sha(f):return hashlib.sha256(f.read_bytes()).hexdigest()
assert git('rev-parse','HEAD')==a.source_sha and not git('status','--porcelain','--untracked-files=normal'),'Exact clean source required'
assert not (out/'command.json').exists(),'Refusing evidence overwrite'
assert shutil.disk_usage(r).free>=384*1024*1024,'Root authorized start minimum384MiB'
sdk=Path('/workspace/sport-cache/samsung-health-data-1.1.0.aar');assert sha(sdk)=='f5d3d83cf00b97d0bb1b1db4da076e861eb1c3e6e704d89a34e68909d2f38654','Official Samsung AAR differs'
tracked=git('ls-files').splitlines();old=json.loads(Path('/workspace/qualification-baseline-f03/source-before.json').read_text())['inputs'];names={n for n in set(old)|set(tracked) if not n.startswith('docs/') and ('/src/' in n or n in old or n.endswith('build.gradle.kts') or n.endswith('gradle.lockfile') or n in ['settings.gradle.kts','gradle/verification-metadata.xml']) and (r/n).is_file()};inputs={n:sha(r/n) for n in sorted(names)}
assert {'head':a.source_sha,'tree':git('rev-parse','HEAD^{tree}'),'inputs':inputs}==frozen,'Frozen complete input set differs'
parent=json.loads(Path('/workspace/qualification-d48-final/source-frozen.json').read_text());assert set(parent['inputs'])==set(inputs);changed=[n for n,h in inputs.items() if parent['inputs'][n]!=h];assert changed==['app-ui/src/main/kotlin/com/programmesport/adaptive/NativeMap.kt'],'Only reviewed Canvas paint source may change from35-case parent'
(out/'source-retention.json').write_text(json.dumps({'parentSource':parent['head'],'source':a.source_sha,'changedInputs':changed,'onlyPaintColorWidthRememberChanged':'Reviewed patch4ef9fe29; no geometry/anchor or source change outside NativeMap','parent35NotReplayed':True},indent=2))
(out/'source-before.json').write_text(json.dumps({'head':a.source_sha,'tree':git('rev-parse','HEAD^{tree}'),'inputs':inputs,'sdk':{'path':str(sdk),'sha256':sha(sdk),'bytes':sdk.stat().st_size}},indent=2))
cmd=['bash','/workspace/qualification-source19/gradle-source19.sh','--continue','--dependency-verification=strict','--no-build-cache',':app-ui:compileDebugKotlin',':app-ui:compileDebugAndroidTestKotlin',':app-ui:lintDebug'];(out/'command.json').write_text(json.dumps(cmd,indent=2))
assert git('rev-parse','HEAD')==a.source_sha and not git('status','--porcelain','--untracked-files=normal')
for n,h in inputs.items():assert sha(r/n)==h,n
with (out/'native.log').open('wb') as log:
 process=subprocess.Popen(cmd,cwd=r,stdout=log,stderr=subprocess.STDOUT);(out/'runner-state.json').write_text(json.dumps({'source':a.source_sha,'runnerPid':os.getpid(),'wrapperPid':process.pid,'startedUtc':datetime.datetime.now(datetime.timezone.utc).isoformat(),'inputs':len(inputs)},indent=2));code=process.wait()
record={'exitCode':code,'source':a.source_sha,'finishedUtc':datetime.datetime.now(datetime.timezone.utc).isoformat(),'capturedBy':'parent subprocess.wait, persisted independently of tool session'};tmp=out/'exit.json.tmp';tmp.write_text(json.dumps(record,indent=2));tmp.replace(out/'exit.json');print(json.dumps(record),flush=True);raise SystemExit(code)
