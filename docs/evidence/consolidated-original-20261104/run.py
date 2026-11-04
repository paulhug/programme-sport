#!/usr/bin/env python3
"""Parent-owned final nine-module consolidated run; no physical tests."""
import argparse,datetime,hashlib,json,os,re,shutil,subprocess
from pathlib import Path
p=argparse.ArgumentParser();p.add_argument('source_sha');p.add_argument('--root-go',action='store_true',required=True);p.add_argument('--include-native',action='store_true');p.add_argument('--include-lint',action='store_true');a=p.parse_args();root=Path('/workspace/reception-guard');out=Path(__file__).resolve().parent
assert re.fullmatch('[0-9a-f]{40}',a.source_sha)
def sha(f):return hashlib.sha256(f.read_bytes()).hexdigest()
def git(*args):return subprocess.check_output(['git','-C',str(root),*args],text=True).strip()
assert git('rev-parse','HEAD')==a.source_sha and not git('status','--porcelain','--untracked-files=normal'),'Exact received clean source required'
assert not (out/'command.json').exists(),'Never overwrite invocation evidence'
modules=['domain-model','engine-core','content','experience-2027','exercise-visual-2027','editorial-2027','connectors','data-local','app-ui']
free=shutil.disk_usage(root).free;assert free>=512*1024*1024,'Below512MiB free; root must recover generated space before running'
(out/'disk-before.json').write_text(json.dumps({'freeBytes':free,'minimumStartBytes':512*1024*1024,'limits':'Start check only; does not guarantee peak build space.'},indent=2))
sdk=Path('/workspace/sport-cache/samsung-health-data-1.1.0.aar');assert sha(sdk)=='f5d3d83cf00b97d0bb1b1db4da076e861eb1c3e6e704d89a34e68909d2f38654'
(out/'sdk-before.json').write_text(json.dumps({'path':str(sdk),'bytes':sdk.stat().st_size,'sha256':sha(sdk)},indent=2))
old=json.loads(Path('/workspace/qualification-baseline-f03/source-before.json').read_text())['inputs'];names=set(old)|set(git('ls-files').splitlines());inputs={n:sha(root/n) for n in sorted(names) if not n.startswith('docs/') and (root/n).is_file() and (n in old or '/src/' in n or n.endswith('build.gradle.kts') or n.endswith('gradle.lockfile') or n in ['settings.gradle.kts','gradle/verification-metadata.xml'])}
(out/'source-before.json').write_text(json.dumps({'head':a.source_sha,'tree':git('rev-parse','HEAD^{tree}'),'inputs':inputs},indent=2))
cmd=['bash','/workspace/qualification-source19/gradle-source19.sh','-I','/workspace/qualification-source19/test-home.init.gradle','--continue','--dependency-verification=strict','--no-build-cache']
for module in modules:cmd.append(':'+module+':'+('testDebugUnitTest' if module in ['app-ui','connectors','data-local'] else 'test'))
if a.include_native:cmd.append(':app-ui:compileDebugAndroidTestKotlin')
if a.include_lint:cmd.append(':app-ui:lintDebug')
(out/'command.json').write_text(json.dumps(cmd,indent=2))
assert git('rev-parse','HEAD')==a.source_sha and not git('status','--porcelain','--untracked-files=normal')
for n,h in inputs.items():assert sha(root/n)==h,n
with (out/'consolidated.log').open('wb') as log:
 process=subprocess.Popen(cmd,cwd=root,stdout=log,stderr=subprocess.STDOUT);state={'source':a.source_sha,'runnerPid':os.getpid(),'wrapperPid':process.pid,'startedUtc':datetime.datetime.now(datetime.timezone.utc).isoformat(),'inputCount':len(inputs)};(out/'runner-state.json').write_text(json.dumps(state,indent=2));print(json.dumps(state),flush=True);code=process.wait()
record={'exitCode':code,'source':a.source_sha,'finishedUtc':datetime.datetime.now(datetime.timezone.utc).isoformat(),'sdkUnchanged':sha(sdk)==json.loads((out/'sdk-before.json').read_text())['sha256'],'capturedBy':'parent subprocess.wait, persisted independently of tool session'};temp=out/'exit.json.tmp';temp.write_text(json.dumps(record,indent=2));temp.replace(out/'exit.json');print(json.dumps(record),flush=True);raise SystemExit(code)
