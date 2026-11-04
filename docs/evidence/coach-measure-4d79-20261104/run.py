import subprocess,json,datetime,pathlib,sys,hashlib
root=pathlib.Path('/workspace/reception-guard'); out=pathlib.Path(__file__).parent
assert not(out/'invocation.json').exists()
def git(*args):return subprocess.check_output(['git',*args],cwd=root,text=True).strip()
assert not git('status','--porcelain'), 'clean source required'
source={'sha':git('rev-parse','HEAD'),'tree':git('rev-parse','HEAD^{tree}')}
source['inputs']={p:hashlib.sha256((root/p).read_bytes()).hexdigest() for p in git('ls-files').splitlines() if (root/p).is_file() and ('/src/' in p or p.startswith('tools/native-durability/') or p.endswith(('build.gradle.kts','gradle.lockfile')) or p in ['settings.gradle.kts','gradle/verification-metadata.xml'])}
sdk=pathlib.Path('/workspace/sport-cache/samsung-health-data-1.1.0.aar')
assert hashlib.sha256(sdk.read_bytes()).hexdigest()=='f5d3d83cf00b97d0bb1b1db4da076e861eb1c3e6e704d89a34e68909d2f38654'
source['sdkSha256']=hashlib.sha256(sdk.read_bytes()).hexdigest()
(out/'source-before.json').write_text(json.dumps(source,indent=2))
cmd=['bash', '/workspace/qualification-source19/gradle-source19.sh', '-I', '/workspace/qualification-source19/test-home.init.gradle', '-I', '/workspace/qualification-coach-start-20261104/fresh.init.gradle', '--continue', '--dependency-verification=strict', '--no-build-cache', '--console=plain', ':experience-2027:test', '--tests', 'com.programmesport.experience.training.NextSportSessionStartTest', '--tests', 'com.programmesport.experience.training.NextSportSessionStartForgeryTest', '--tests', 'com.programmesport.experience.training.NextSportSessionBindingTest', ':app-ui:testDebugUnitTest', '--tests', 'com.programmesport.adaptive.NextSportSessionPreviewTest', '--tests', 'com.programmesport.adaptive.NextSportSessionJourneyTest', '--tests', 'com.programmesport.adaptive.NextSportSessionMissingProofTest', '--tests', 'com.programmesport.adaptive.Training2027JourneyTest', '--tests', 'com.programmesport.adaptive.PlanningConcurrentEditJourneyTest', '--tests', 'com.programmesport.adaptive.MeasureLifecycleJourneyTest', '--tests', 'com.programmesport.adaptive.ObservationFormValuesTest', ':app-ui:compileDebugAndroidTestKotlin', ':app-ui:lintDebug']
(out/'invocation.json').write_text(json.dumps({'command':cmd,'started':datetime.datetime.now(datetime.timezone.utc).isoformat(),'source':source['sha']},indent=2))
with (out/'gradle.log').open('wb') as log:
 p=subprocess.Popen(cmd,cwd=root,stdout=log,stderr=subprocess.STDOUT); (out/'process.json').write_text(json.dumps({'runnerPid':__import__('os').getpid(),'gradleWrapperPid':p.pid})); code=p.wait()
unchanged=all((root/p).is_file() and hashlib.sha256((root/p).read_bytes()).hexdigest()==h for p,h in source['inputs'].items())
(out/'exit.json').write_text(json.dumps({'exit':code,'sourceUnchanged':unchanged,'cleanAfter':not bool(git('status','--porcelain')),'sdkUnchanged':hashlib.sha256(sdk.read_bytes()).hexdigest()==source['sdkSha256'],'headAfter':git('rev-parse','HEAD'),'finished':datetime.datetime.now(datetime.timezone.utc).isoformat()},indent=2))
print(json.dumps({'exit':code,'sourceUnchanged':unchanged}));sys.exit(code)
