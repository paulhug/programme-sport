from pathlib import Path
import subprocess,json,datetime,hashlib,re,os
root=Path('/workspace/reception-guard');out=Path(__file__).parent;source='7a434f8f5808093b8e28a5d55e3da5f7b967a6f4'
def git(*a):return subprocess.check_output(['git','-C',str(root),*a],text=True).strip()
def sha(p):return hashlib.sha256(p.read_bytes()).hexdigest()
assert git('rev-parse','HEAD')==source and not git('status','--porcelain')
assert json.loads((out/'graph-exit.json').read_text())['exitCode']==0
names=re.findall(r'^(:[^\s]+) SKIPPED$',(out/'graph.log').read_text(),re.M)
assert names and names[-1]==':app-ui:dexBuilderDebugAndroidTest'
for name in names:assert not re.search(r'validateSigning|write.*Signing|:sign|:assemble|:install|:connected|keystore|:packageDebug(?:AndroidTest)?$',name,re.I),name
before=json.loads(Path('/workspace/qualification-consolidated-repairs/source-before.json').read_text())
for n,h in before['inputs'].items():assert sha(root/n)==h,n
assert not (out/'dex-command.json').exists()
cmd=['bash','/workspace/qualification-source19/gradle-source19.sh','--dependency-verification=strict','--no-build-cache',':app-ui:dexBuilderDebugAndroidTest']
(out/'dex-command.json').write_text(json.dumps(cmd,indent=2))
with (out/'dex-build.log').open('wb') as log:
 proc=subprocess.Popen(cmd,cwd=root,stdout=log,stderr=subprocess.STDOUT)
 (out/'dex-runner-state.json').write_text(json.dumps({'source':source,'runnerPid':os.getpid(),'wrapperPid':proc.pid,'startedUtc':datetime.datetime.now(datetime.timezone.utc).isoformat(),'signingTasksInCheckedGraph':False,'profile':'Debug AndroidTest intermediate DEX only; not D20 APK'},indent=2))
 code=proc.wait()
unchanged=git('rev-parse','HEAD')==source and not git('status','--porcelain') and all(sha(root/n)==h for n,h in before['inputs'].items())
record={'exitCode':code,'source':source,'inputsUnchanged':unchanged,'finishedUtc':datetime.datetime.now(datetime.timezone.utc).isoformat(),'apkBuilt':False,'signingRequested':False,'deviceTestsExecuted':0,'capturedBy':'parent subprocess.wait persisted independently of tool session'}
(out/'dex-exit.json').write_text(json.dumps(record,indent=2));print(json.dumps(record));raise SystemExit(code)
