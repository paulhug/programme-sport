#!/usr/bin/env python3
"""Parent-owned five app export replay; preserves prior captures, no Candidate3D rerun."""
from pathlib import Path
import argparse,datetime,hashlib,json,os,re,shutil,subprocess
p=argparse.ArgumentParser();p.add_argument('source_sha');p.add_argument('--root-go',action='store_true',required=True);a=p.parse_args();root=Path('/workspace/reception-guard');out=Path(__file__).resolve().parent
assert re.fullmatch('[0-9a-f]{40}',a.source_sha)
for n,h in json.loads((out/'runner-inputs.json').read_text()).items():assert hashlib.sha256((out/n).read_bytes()).hexdigest()==h,n
frozen=json.loads((out/'source-frozen.json').read_text());assert a.source_sha==frozen['head'],'Only frozen received source may run'
def sha(f):return hashlib.sha256(f.read_bytes()).hexdigest()
def git(*args):return subprocess.check_output(['git','-C',str(root),*args],text=True).strip()
for n,h in json.loads((out/'allowed-nonruntime-deltas.json').read_text())['ciToolingSha256'].items():assert sha(root/n)==h,n
assert git('rev-parse','HEAD')==a.source_sha and not git('status','--porcelain','--untracked-files=normal');assert not (out/'source-before.json').exists(),'Refusing evidence overwrite'
sdk=Path('/workspace/sport-cache/samsung-health-data-1.1.0.aar');sdkhash=sha(sdk);assert sdkhash=='f5d3d83cf00b97d0bb1b1db4da076e861eb1c3e6e704d89a34e68909d2f38654';assert shutil.disk_usage(root).free>=512*1024*1024,'Need root space review before replay'
old=json.loads(Path('/workspace/qualification-baseline-f03/source-before.json').read_text())['inputs'];names=set(old)|set(git('ls-files').splitlines());inputs={n:sha(root/n) for n in sorted(names) if not n.startswith('docs/') and (root/n).is_file() and (n in old or '/src/' in n or n.endswith('build.gradle.kts') or n.endswith('gradle.lockfile') or n in ['settings.gradle.kts','gradle/verification-metadata.xml'])};before={'head':a.source_sha,'tree':git('rev-parse','HEAD^{tree}'),'inputs':inputs};assert before==frozen,'Frozen complete inputs differ';(out/'source-before.json').write_text(json.dumps(before,indent=2));(out/'sdk-before.json').write_text(json.dumps({'path':str(sdk),'sha256':sdkhash,'bytes':sdk.stat().st_size},indent=2))
prior=json.loads(Path('/workspace/qualification-consolidated-repairs/source-frozen.json').read_text())['inputs'];assert set(inputs)==set(prior)
changes=[n for n in inputs if inputs[n]!=prior[n]];allowed=['app-ui/src/test/kotlin/com/programmesport/adaptive/EmptyStatesTourCaptureTest.kt','app-ui/src/test/kotlin/com/programmesport/adaptive/GridFinishTourCaptureTest.kt'];assert set(changes)==set(allowed),'Only the two host-export test sources may differ from7a runtime inputs';(out/'runtime-retention.json').write_text(json.dumps({'runtimeSource':'7a434f8f5808093b8e28a5d55e3da5f7b967a6f4','currentSource':a.source_sha,'changedSourceInputs':changes,'allRuntimeProductionBuildInputsIdentical':True},indent=2))
# Preserve generated old empty/grid captures before creating new outputs. No deletion or links.
screens=root/'app-ui/build/screenshots';priorDir=out/'prior-captures';priorDir.mkdir();preserved=[]
for f in sorted(screens.glob('empty-*')):
 if not f.is_file():continue
 dest=priorDir/f.name;preserved.append({'from':str(f),'to':str(dest),'sha256':sha(f),'bytes':f.stat().st_size});shutil.move(str(f),str(dest))
grid=screens/'grid'
if grid.exists():
 for f in sorted(grid.rglob('*')):
  if f.is_file():preserved.append({'from':str(f),'to':str(priorDir/'grid'/f.relative_to(grid)),'sha256':sha(f),'bytes':f.stat().st_size})
 shutil.move(str(grid),str(priorDir/'grid'))
(out/'prior-captures.json').write_text(json.dumps(preserved,indent=2));(out/'disk-before.json').write_text(json.dumps({'freeBytes':shutil.disk_usage(root).free},indent=2))
expected=json.loads(Path('/workspace/qualification-consolidated-final/expected-opt-in-skips.json').read_text());app=[x for x in expected if x['module']=='app-ui'];assert len(app)==5
cmd=['bash','/workspace/qualification-source19/gradle-source19.sh','-I','/workspace/qualification-source19/test-home.init.gradle','--continue','--dependency-verification=strict','--no-build-cache',':app-ui:testDebugUnitTest']
for x in app:cmd.extend(['--tests',x['class']+'.'+x['case']])
(out/'command.json').write_text(json.dumps(cmd,indent=2));env=os.environ.copy();env.update({'EMPTY_TOUR':'1','GRID_TOUR':'1'});env.pop('CANDIDATE3D_DIR',None);(out/'environment-overrides.json').write_text(json.dumps({'EMPTY_TOUR':'1','GRID_TOUR':'1','CANDIDATE3D_DIR':'unset'},indent=2))
assert git('rev-parse','HEAD')==a.source_sha and not git('status','--porcelain','--untracked-files=normal')
for n,h in inputs.items():assert sha(root/n)==h,n
with (out/'opt-in.log').open('wb') as log:
 process=subprocess.Popen(cmd,cwd=root,env=env,stdout=log,stderr=subprocess.STDOUT);state={'source':a.source_sha,'runnerPid':os.getpid(),'wrapperPid':process.pid,'startedUtc':datetime.datetime.now(datetime.timezone.utc).isoformat()};(out/'runner-state.json').write_text(json.dumps(state,indent=2));print(json.dumps(state),flush=True);code=process.wait()
record={'exitCode':code,'source':a.source_sha,'finishedUtc':datetime.datetime.now(datetime.timezone.utc).isoformat(),'capturedBy':'parent subprocess.wait, persisted independently of tool session'};tmp=out/'exit.json.tmp';tmp.write_text(json.dumps(record,indent=2));tmp.replace(out/'exit.json');print(json.dumps(record),flush=True);raise SystemExit(code)
