from pathlib import Path
import subprocess,json,datetime,hashlib
root=Path('/workspace/reception-guard');out=Path(__file__).parent;source='7a434f8f5808093b8e28a5d55e3da5f7b967a6f4'
def git(*a):return subprocess.check_output(['git','-C',str(root),*a],text=True).strip()
assert git('rev-parse','HEAD')==source and not git('status','--porcelain')
assert not (out/'graph-command.json').exists()
cmd=['bash','/workspace/qualification-source19/gradle-source19.sh','--dependency-verification=strict','--no-build-cache',':app-ui:dexBuilderDebugAndroidTest','--dry-run']
(out/'graph-command.json').write_text(json.dumps(cmd,indent=2));(out/'source-context.json').write_text(json.dumps({'source':source,'tree':git('rev-parse','HEAD^{tree}'),'apkProduced':False,'signatureRequested':False,'startedUtc':datetime.datetime.now(datetime.timezone.utc).isoformat()},indent=2))
with (out/'graph.log').open('wb') as log:code=subprocess.call(cmd,cwd=root,stdout=log,stderr=subprocess.STDOUT)
result={'exitCode':code,'finishedUtc':datetime.datetime.now(datetime.timezone.utc).isoformat(),'sourceUnchanged':git('rev-parse','HEAD')==source and not git('status','--porcelain'),'executedTaskActions':0,'graphOnly':True};(out/'graph-exit.json').write_text(json.dumps(result,indent=2));print(json.dumps(result));raise SystemExit(code)
