#!/usr/bin/env python3
"""Parent-owned durable targeted runner. Starts Gradle only when explicitly invoked."""
import argparse,datetime,hashlib,json,os,re,subprocess
from pathlib import Path
p=argparse.ArgumentParser();p.add_argument('source_sha');p.add_argument('--source',type=Path,default=Path('/workspace/reception-guard'));a=p.parse_args();r=a.source.resolve();out=Path(__file__).resolve().parent
assert re.fullmatch('[0-9a-f]{40}',a.source_sha),'Exact40 source SHA required'
def git(*args):return subprocess.check_output(['git','-C',str(r),*args],text=True).strip()
assert git('rev-parse','HEAD')==a.source_sha,'Source HEAD differs'
assert not git('status','--porcelain','--untracked-files=normal'),'Source must be clean'
assert not (out/'phase2-command.json').exists(),'Run already prepared/executed; refusing to overwrite evidence'
original=Path('/workspace/qualification-baseline-f03/targeted-selection.json');selection=json.loads(original.read_text());expected={m:list(cs) for m,cs in selection['phase2'].items()}
assert sum(map(len,expected.values()))==54,'Review changed phase2 scope'
extra='com.programmesport.adaptive.EncryptedBackupIntegrationTest';assert extra not in expected.get('app-ui',[]);expected.setdefault('app-ui',[]).append(extra)
assert len({c for cs in expected.values() for c in cs})==55
for module,classes in expected.items():
 for c in classes:assert (r/module/'src/test/kotlin'/Path(c.replace('.','/')+'.kt')).is_file(),c
selection['phase2']=expected;selection['retainedCore090']=['com.programmesport.SessionActionSafetyRefusalTest','com.programmesport.WeeklyCapabilityTest','com.programmesport.CwEngines002GoldenTest'];selection['currentSource']=a.source_sha;selection['limits']=['Core3 and the other seven passing phase1 app classes are retained separately, not executed here.','EncryptedBackupIntegrationTest is repeated because its fixture changed after two observed failures.']
(out/'targeted-selection.json').write_text(json.dumps(selection,indent=2))
old=json.loads(Path('/workspace/qualification-baseline-f03/source-before.json').read_text());tracked=git('ls-files').splitlines();names=set(old['inputs'])|{n for n in tracked if '/src/' in n or n.endswith('build.gradle.kts') or n.endswith('gradle.lockfile') or n in ['settings.gradle.kts','gradle/verification-metadata.xml']};names={n for n in names if (r/n).is_file()}
inputs={n:hashlib.sha256((r/n).read_bytes()).hexdigest() for n in sorted(names)};before={'head':a.source_sha,'tree':git('rev-parse','HEAD^{tree}'),'inputs':inputs};(out/'source-before.json').write_text(json.dumps(before,indent=2))
cmd=['bash','/workspace/qualification-source19/gradle-source19.sh','-I','/workspace/qualification-source19/test-home.init.gradle','--continue','--dependency-verification=strict','--no-build-cache']
for module,classes in expected.items():
 cmd.append(':'+module+':'+('testDebugUnitTest' if module=='app-ui' else 'test'))
 for c in classes:cmd.extend(['--tests',c])
cmd.extend([':app-ui:compileDebugAndroidTestKotlin',':app-ui:lintDebug']);(out/'phase2-command.json').write_text(json.dumps(cmd,indent=2))
assert git('rev-parse','HEAD')==a.source_sha and not git('status','--porcelain','--untracked-files=normal'),'Source changed during preparation'
for n,h in inputs.items():assert hashlib.sha256((r/n).read_bytes()).hexdigest()==h,n
with (out/'phase2.log').open('wb') as log:
 process=subprocess.Popen(cmd,cwd=r,stdout=log,stderr=subprocess.STDOUT)
 state={'source':a.source_sha,'runnerPid':os.getpid(),'gradleWrapperPid':process.pid,'startedUtc':datetime.datetime.now(datetime.timezone.utc).isoformat(),'inputCount':len(inputs),'selectedClasses':55};(out/'runner-state.json').write_text(json.dumps(state,indent=2));print(json.dumps(state),flush=True)
 code=process.wait()
record={'exitCode':code,'source':a.source_sha,'finishedUtc':datetime.datetime.now(datetime.timezone.utc).isoformat(),'capturedBy':'parent subprocess.wait, persisted independently of tool session'};temp=out/'phase2-exit.json.tmp';temp.write_text(json.dumps(record,indent=2));temp.replace(out/'phase2-exit.json');print(json.dumps(record),flush=True)
raise SystemExit(code)
