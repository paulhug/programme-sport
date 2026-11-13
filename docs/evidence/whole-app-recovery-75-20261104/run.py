import subprocess,json,datetime,pathlib,sys,hashlib
root=pathlib.Path('/workspace/reception-guard'); out=pathlib.Path(__file__).parent
assert not(out/'invocation.json').exists()
def git(*args):return subprocess.check_output(['git',*args],cwd=root,text=True).strip()
assert not git('status','--porcelain'), 'clean source required'
source={'sha':git('rev-parse','HEAD'),'tree':git('rev-parse','HEAD^{tree}')}
source['inputs']={p:hashlib.sha256((root/p).read_bytes()).hexdigest() for p in git('ls-files').splitlines() if '/src/' in p and (root/p).is_file()}
(out/'source-before.json').write_text(json.dumps(source,indent=2))
cmd=['bash','/workspace/qualification-source19/gradle-source19.sh','-I','/workspace/qualification-source19/test-home.init.gradle','-I',str(out/'fresh.init.gradle'),'--continue','--dependency-verification=strict','--no-build-cache','--console=plain',':connectors:testDebugUnitTest','--tests','com.programmesport.HealthAutoReaderTest',':experience-2027:test','--tests','com.programmesport.experience.chapters.ChaptersTest','--tests','com.programmesport.experience.chapters.ChaptersTestRecordComparabilityTest','--tests','com.programmesport.experience.chapters.ChaptersEmptyYearTest',':engine-core:test','--tests','com.programmesport.AssistantOrchestratorTest',':app-ui:testDebugUnitTest','--tests','com.programmesport.adaptive.PlanningConcurrentEditJourneyTest','--tests','com.programmesport.adaptive.NextSportSessionPreviewTest','--tests','com.programmesport.adaptive.NextSportSessionJourneyTest','--tests','com.programmesport.adaptive.Training2027JourneyTest','--tests','com.programmesport.adaptive.AssistantErrorAnnouncementTest']
(out/'invocation.json').write_text(json.dumps({'command':cmd,'started':datetime.datetime.now(datetime.timezone.utc).isoformat(),'source':source['sha']},indent=2))
with (out/'gradle.log').open('wb') as log:
 p=subprocess.Popen(cmd,cwd=root,stdout=log,stderr=subprocess.STDOUT); (out/'process.json').write_text(json.dumps({'runnerPid':__import__('os').getpid(),'gradleWrapperPid':p.pid})); code=p.wait()
unchanged=all((root/p).is_file() and hashlib.sha256((root/p).read_bytes()).hexdigest()==h for p,h in source['inputs'].items())
(out/'exit.json').write_text(json.dumps({'exit':code,'sourceUnchanged':unchanged,'headAfter':git('rev-parse','HEAD'),'finished':datetime.datetime.now(datetime.timezone.utc).isoformat()},indent=2))
print(json.dumps({'exit':code,'sourceUnchanged':unchanged}));sys.exit(code)
