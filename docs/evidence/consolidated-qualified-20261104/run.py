#!/usr/bin/env python3
"""Parent-owned repair runner: cold Guide worker, archive, then consumers+Lint."""
from pathlib import Path
import argparse,datetime,hashlib,json,os,shutil,subprocess,sys,re
p=argparse.ArgumentParser();p.add_argument('source_sha');p.add_argument('--root-go',action='store_true',required=True);a=p.parse_args();root=Path('/workspace/reception-guard');out=Path(__file__).resolve().parent
assert re.fullmatch('[0-9a-f]{40}',a.source_sha)
for n,h in json.loads((out/'runner-inputs.json').read_text()).items():assert hashlib.sha256((out/n).read_bytes()).hexdigest()==h,n
for n,h in json.loads((out/'external-inputs.json').read_text()).items():assert hashlib.sha256(Path(n).read_bytes()).hexdigest()==h,n
frozen=json.loads((out/'source-frozen.json').read_text());assert a.source_sha==frozen['head'],'Only received frozen source is authorized'
scope=json.loads((out/'scope.json').read_text());assert scope['frozen'] is True and scope['source']==a.source_sha,'Final scope/source must be frozen before any write'
def sha(f):return hashlib.sha256(f.read_bytes()).hexdigest()
def git(*args):return subprocess.check_output(['git','-C',str(root),*args],text=True).strip()
def verify():
 assert git('rev-parse','HEAD')==a.source_sha and not git('status','--porcelain','--untracked-files=normal'),'Clean pinned source required'
 for n,h in before['inputs'].items():assert sha(root/n)==h,n
 assert sha(sdk)==sdkhash
assert git('rev-parse','HEAD')==a.source_sha and not git('status','--porcelain','--untracked-files=normal');assert not (out/'source-before.json').exists(),'Never overwrite repair evidence'
sdk=Path('/workspace/sport-cache/samsung-health-data-1.1.0.aar');sdkhash=sha(sdk);assert sdkhash=='f5d3d83cf00b97d0bb1b1db4da076e861eb1c3e6e704d89a34e68909d2f38654'
old=json.loads(Path('/workspace/qualification-baseline-f03/source-before.json').read_text())['inputs'];names=set(old)|set(git('ls-files').splitlines());inputs={n:sha(root/n) for n in sorted(names) if not n.startswith('docs/') and (root/n).is_file() and (n in old or '/src/' in n or n.endswith('build.gradle.kts') or n.endswith('gradle.lockfile') or n in ['settings.gradle.kts','gradle/verification-metadata.xml'])};before={'head':a.source_sha,'tree':git('rev-parse','HEAD^{tree}'),'inputs':inputs};assert before==frozen,'Frozen complete input set differs';(out/'source-before.json').write_text(json.dumps(before,indent=2));(out/'sdk-before.json').write_text(json.dumps({'path':str(sdk),'sha256':sdkhash,'bytes':sdk.stat().st_size},indent=2));(out/'disk-before.json').write_text(json.dumps({'freeBytes':shutil.disk_usage(root).free},indent=2))
scope=json.loads((out/'scope.json').read_text());assert scope['frozen'] is True,'Final defensive visual patch and test scope not frozen';selection=scope['selection'];(out/'targeted-selection.json').write_text(json.dumps(selection,indent=2))
for phase,modules in selection.items():
 verify();cmd=['bash','/workspace/qualification-source19/gradle-source19.sh','-I','/workspace/qualification-source19/test-home.init.gradle','--continue','--dependency-verification=strict','--no-build-cache',':app-ui:testDebugUnitTest']
 for c in modules['app-ui']:assert (root/'app-ui/src/test/kotlin'/Path(c.replace('.','/')+'.kt')).is_file(),c;cmd.extend(['--tests',c])
 if phase=='phase2':cmd.extend([':app-ui:compileDebugAndroidTestKotlin',':app-ui:lintDebug'])
 (out/(phase+'-command.json')).write_text(json.dumps(cmd,indent=2))
 with (out/(phase+'.log')).open('wb') as log:
  process=subprocess.Popen(cmd,cwd=root,stdout=log,stderr=subprocess.STDOUT);(out/(phase+'-runner-state.json')).write_text(json.dumps({'source':a.source_sha,'runnerPid':os.getpid(),'wrapperPid':process.pid,'startedUtc':datetime.datetime.now(datetime.timezone.utc).isoformat()},indent=2));code=process.wait()
 record={'exitCode':code,'source':a.source_sha,'finishedUtc':datetime.datetime.now(datetime.timezone.utc).isoformat(),'sdkUnchanged':sha(sdk)==sdkhash,'capturedBy':'parent subprocess.wait, persisted independently of tool session'};temp=out/(phase+'-exit.json.tmp');temp.write_text(json.dumps(record,indent=2));temp.replace(out/(phase+'-exit.json'));print(json.dumps({'phase':phase,**record}),flush=True)
 # Archive the first class before another app:test task may replace its XML.
 collect=subprocess.call([sys.executable,str(out/'collect.py'),'--run-root',str(out),'--phase',phase,'--source',str(root)])
 assert collect==0,'Collector failed; do not start next phase'
 summary=json.loads((out/(phase+'-evidence')/'SUMMARY.json').read_text())
 if not summary['gatePassed']:raise SystemExit(code or 1)
verify();print('Both repair phases archived with explicit provenance; no device execution',flush=True)
