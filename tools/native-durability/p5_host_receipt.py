"""Actual filtered JUnit results; compilation is never counted as execution."""
import hashlib,json,os,shutil,xml.etree.ElementTree as ET
from pathlib import Path
root=Path('build/reports/codex-beta-native/host');root.mkdir(parents=True,exist_ok=True)
phases=[]
for module,folder in [('engine-core','test'),('experience-2027','test'),('app-ui','testDebugUnitTest')]:
    suites=[]
    for path in sorted(Path(module+'/build/test-results/'+folder).glob('TEST-*.xml')):
        xml=ET.fromstring(path.read_bytes())
        row=dict(name=xml.attrib['name'],**{k:int(xml.attrib[k]) for k in ('tests','failures','errors','skipped')},cases=[c.attrib['name'] for c in xml.findall('testcase')],junit_sha256=hashlib.sha256(path.read_bytes()).hexdigest())
        assert row['tests']>0 and row['failures']==row['errors']==row['skipped']==0,row
        shutil.copyfile(path,root/(module+'-'+path.name));suites.append(row)
    assert suites,module
    expected={'engine-core':26,'experience-2027':11,'app-ui':31}[module]
    assert sum(s['tests'] for s in suites)==expected,(module,suites)
    phases.append(dict(module=module,tests=sum(s['tests'] for s in suites),suites=suites))
result=dict(source_sha=os.environ['GITHUB_SHA'],phases=phases,tests=sum(p['tests'] for p in phases),failures=0,errors=0,skipped=0,native='Separate actual instrumentation receipt; no physical Galaxy')
(root/'validation.json').write_text(json.dumps(result,ensure_ascii=False,indent=2)+'\n')
print('P5_HOST_VALIDATION '+json.dumps(result,ensure_ascii=False))
