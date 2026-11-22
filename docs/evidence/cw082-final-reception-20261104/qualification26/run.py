#!/usr/bin/env python3
"""Parent-owned CW082 camera read-ahead targeted26 qualification after root GO."""
import argparse,datetime,hashlib,json,os,re,shutil,subprocess,fcntl
from pathlib import Path
p=argparse.ArgumentParser();p.add_argument('source_sha');p.add_argument('--root-go',action='store_true',required=True);a=p.parse_args();root=Path('/workspace/reception-guard');bundle=Path(__file__).resolve().parent;out=bundle
assert re.fullmatch('[0-9a-f]{40}',a.source_sha)
def sha(f):return hashlib.sha256(f.read_bytes()).hexdigest()
def git(*args):return subprocess.check_output(['git','-C',str(root),*args],text=True).strip()
assert git('rev-parse','HEAD')==a.source_sha and not git('status','--porcelain','--untracked-files=normal'),'Exact received clean source required'
assert not (out/'phase2-command.json').exists(),'Never overwrite invocation evidence'
assert not any((out/n).exists() for n in ['junit','html','binary']),'Never reuse previous targeted reports'
with open('/tmp/experience2027-gradle.lock','a') as admission:
 try:fcntl.flock(admission.fileno(),fcntl.LOCK_EX|fcntl.LOCK_NB)
 except BlockingIOError:raise SystemExit('Another Gradle owner is active; do not touch its output')
 fcntl.flock(admission.fileno(),fcntl.LOCK_UN)
for n,h in json.loads((out/'runner-inputs.json').read_text()).items():assert hashlib.sha256(Path(n).read_bytes()).hexdigest()==h,n
frozen=json.loads((out/'source-frozen.json').read_text());assert a.source_sha==frozen['head']
scope=json.loads((bundle/'scope.json').read_text());assert scope['frozen'] is True,'Author test scope and received source not frozen';assert scope['source']==a.source_sha;(out/'scope.json').write_text(json.dumps(scope,indent=2));expected=scope['phase2'];assert expected and all(expected.values())
for module,classes in expected.items():
 for c in classes:assert (root/scope['sourceFiles'][c]).is_file(),c
free=shutil.disk_usage(root).free;assert free>=384*1024*1024,'Below384MiB free; root must recover generated space before running'
(out/'disk-before.json').write_text(json.dumps({'freeBytes':free,'minimumStartBytes':384*1024*1024,'limits':'Start check only; does not guarantee peak build space.'},indent=2))
sdk=Path('/workspace/sport-cache/samsung-health-data-1.1.0.aar');assert sha(sdk)=='f5d3d83cf00b97d0bb1b1db4da076e861eb1c3e6e704d89a34e68909d2f38654'
(out/'sdk-before.json').write_text(json.dumps({'path':str(sdk),'bytes':sdk.stat().st_size,'sha256':sha(sdk)},indent=2))
old=json.loads(Path('/workspace/qualification-cw081-final/source-before.json').read_text())['inputs'];names=set(old)|set(git('ls-files').splitlines());inputs={n:sha(root/n) for n in sorted(names) if not n.startswith('docs/') and (root/n).is_file() and (n in old or '/src/' in n or n.startswith('tools/native-durability/') or n.endswith('build.gradle.kts') or n.endswith('gradle.lockfile') or n in ['settings.gradle.kts','gradle/verification-metadata.xml'])}
assert {'head':a.source_sha,'tree':git('rev-parse','HEAD^{tree}'),'inputs':inputs}==frozen,'Frozen source set changed'
(out/'source-before.json').write_text(json.dumps({'head':a.source_sha,'tree':git('rev-parse','HEAD^{tree}'),'inputs':inputs},indent=2))
cmd=['bash','/workspace/qualification-source19/gradle-source19.sh','-I','/workspace/qualification-source19/test-home.init.gradle','--continue','--dependency-verification=strict','--no-build-cache','--console=plain','-I',str(out/'fresh-reports.init.gradle')]
for module,classes in expected.items():
 cmd.append(':'+module+':'+('testDebugUnitTest' if module=='app-ui' else 'test'))
 for c in classes:cmd.extend(['--tests',c])
cmd.extend(scope.get('extraTasks',[]));(out/'phase2-command.json').write_text(json.dumps(cmd,indent=2))
assert git('rev-parse','HEAD')==a.source_sha and not git('status','--porcelain','--untracked-files=normal')
for n,h in inputs.items():assert sha(root/n)==h,n
temp=Path('/tmp/qualification-cw082-read-ahead-final-temp')
assert not temp.exists(),'Never reuse the targeted temporary directory'
temp.mkdir()
env={**os.environ,'CW082_READ_AHEAD_RECEIPT':str(temp),'TMPDIR':str(temp)}
(out/'volumes.json').write_text(json.dumps({'temporaryPath':str(temp),'temporaryFreeBytes':shutil.disk_usage(temp).free,'workspaceFreeBytes':shutil.disk_usage(root).free,'limits':'Start inventory only; no peak guarantee'},indent=2))
with (out/'phase2.log').open('wb') as log:
 process=subprocess.Popen(cmd,cwd=root,stdout=log,stderr=subprocess.STDOUT,env=env);state={'source':a.source_sha,'runnerPid':os.getpid(),'wrapperPid':process.pid,'startedUtc':datetime.datetime.now(datetime.timezone.utc).isoformat(),'inputCount':len(inputs)};(out/'runner-state.json').write_text(json.dumps(state,indent=2));print(json.dumps(state),flush=True);code=process.wait()
record={'exitCode':code,'source':a.source_sha,'finishedUtc':datetime.datetime.now(datetime.timezone.utc).isoformat(),'sdkUnchanged':sha(sdk)==json.loads((out/'sdk-before.json').read_text())['sha256'],'capturedBy':'parent subprocess.wait, persisted independently of tool session'};temp=out/'phase2-exit.json.tmp';temp.write_text(json.dumps(record,indent=2));temp.replace(out/'phase2-exit.json');print(json.dumps(record),flush=True);raise SystemExit(code)
