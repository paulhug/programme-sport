"""Export actual executed test identities, not compilation or historical totals."""
import hashlib,json,os,shutil,xml.etree.ElementTree as ET
from pathlib import Path
root=Path('build/reports/codex-beta-native/host');root.mkdir(parents=True,exist_ok=True)
expected={
'engine-core':('test',{'TrajectorySimulatorTest','TrajectorySimulatorV2Test','TrajectorySimulatorV3Test','TrajectoryAdoptionMoveFreshnessTest','TrajectoryP6PerformanceTest','SportPlannerCivilTimePolicyTest','SportPlannerP5CommitmentsTest'}),
'experience-2027':('test',{'P6ComparisonContinuityTest','SimulationFutureAdapterTest','FutureArmCorrespondanceTest','LifeTimelineTest'}),
'app-ui':('testDebugUnitTest',{'TrajectorySimulationControllerTest','P6FunctionalJourneyTest','P6SurfaceCaptureTest','SimulationP6JourneyTest','FunctionalConvergencePrivacyTest','WeeklyActionsP4Test','TimelineP5ContinuityTest'})}
phases=[];identities=set()
for module,(folder,classes) in expected.items():
    suites=[]
    for path in sorted(Path(module+'/build/test-results/'+folder).glob('TEST-*.xml')):
        xml=ET.fromstring(path.read_bytes());name=xml.attrib['name']
        row=dict(name=name,**{k:int(xml.attrib[k]) for k in ('tests','failures','errors','skipped')},cases=[c.attrib['name'] for c in xml.findall('testcase')],junit_sha256=hashlib.sha256(path.read_bytes()).hexdigest())
        assert row['tests']>0 and row['failures']==row['errors']==row['skipped']==0,row
        assert row['tests']==len(row['cases']),row
        for case in row['cases']:
            key=(module,name,case);assert key not in identities,key;identities.add(key)
        shutil.copyfile(path,root/(module+'-'+path.name));suites.append(row)
    assert {s['name'].split('.')[-1] for s in suites}==classes,(module,suites)
    phases.append(dict(module=module,tests=sum(s['tests'] for s in suites),suites=suites))
shutil.copyfile('engine-core/build/reports/p6-functional/performance.json',root/'performance.json')
captures=Path('app-ui/build/screenshots/p6');assert len(list(captures.glob('*.png')))==12
out=root/'captures';out.mkdir(exist_ok=True)
for path in captures.iterdir():
    if path.suffix in ('.png','.json'):shutil.copyfile(path,out/path.name)
result=dict(source_sha=os.environ['GITHUB_SHA'],phases=phases,tests=len(identities),failures=0,errors=0,skipped=0,
    proof='JVM and Robolectric only; native instrumentation reported separately, not physical Galaxy')
(root/'validation.json').write_text(json.dumps(result,ensure_ascii=False,indent=2)+'\n')
print('P6_HOST_VALIDATION '+json.dumps(result,ensure_ascii=False))
