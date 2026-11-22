#!/usr/bin/env python3
"""Build a corrected composite by exact class/case replacement; full red is immutable."""
from pathlib import Path
import collections,hashlib,json,xml.etree.ElementTree as ET,zipfile
p=Path(__file__).resolve().parent;full=Path('/workspace/qualification-consolidated-final');original=json.loads((full/'SUMMARY.json').read_text());frozen=json.loads((p/'source-frozen.json').read_text());corrections=json.loads((p/'source-corrections.json').read_text())
def sha(f):return hashlib.sha256(f.read_bytes()).hexdigest()
def xmlcases(path,module,source,kind):
 root=ET.parse(path).getroot();result={}
 for c in root.findall('testcase'):
  key=(module,c.get('classname',root.get('name')),c.get('name'));assert key not in result,key
  status='failed' if c.find('failure') is not None or c.find('error') is not None else 'skipped' if c.find('skipped') is not None else 'passed';result[key]={'status':status,'source':source,'kind':kind,'evidence':str(path),'xmlSha256':sha(path)}
 return result
cases={}
for m in original['modules']:
 for report in m['reports']:
  data=xmlcases(full/report['file'],m['module'],original['source'],'original-full-fresh' if report['fresh'] else 'original-Gradle-retained');assert not set(cases)&set(data);cases.update(data)
originalCount=len(cases);assert originalCount==original['observedHostCases']['tests'];replacements=[]
def replace(module,name,replay,proof):
 old={k:v for k,v in cases.items() if k[:2]==(module,name)};assert old,'Original class absent: '+name;assert set(old)==set(replay),'Replacement identity set differs: '+name;assert all(v['status']=='passed' for v in replay.values()),'Replay not all passing';
 for k in old:del cases[k]
 assert not set(cases)&set(replay);cases.update(replay);replacements.append({'module':module,'class':name,'cases':len(old),'removedOriginalStatuses':dict(collections.Counter(v['status'] for v in old.values())),'proof':proof})
# Pure JUnit CLI replays retain the original actual production JAR/class provenance.
for module,name,folder,idfield in [('engine-core','com.programmesport.regional.RegionalMapTest','regional-map-overview-evidence','discoveredCases'),('app-ui','com.programmesport.adaptive.CloudReceptionContractTest','cloud-paid-continuation-evidence','patchedCases')]:
 root=Path('/workspace')/folder;j=json.loads((root/'SUMMARY.json').read_text());ids=json.loads((root/'case-identities.json').read_text());cliInputs=json.loads((root/'inputs-before.json').read_text())['inputs'];sourceName=name.rsplit('.',1)[1]+'.kt';cliTestHashes=[h for n,h in cliInputs.items() if n.endswith('/'+sourceName)];assert len(cliTestHashes)==1;receivedTest=module+'/src/test/kotlin/'+name.replace('.','/')+'.kt';assert frozen['inputs'][receivedTest]==cliTestHashes[0],'CLI patched test differs from received source';run=j['patchedCli'];assert run['compileExitCode']==run['testExitCode']==run['failures']==run['errors']==0;assert ids['exactSameSet'] is True and not ids['duplicates'];names=ids[idfield];assert len(names)==len(set(names))==run['tests'];replay={}
 for identity in names:
  classname,method=identity.split('#',1);assert classname==name;key=(module,name,method);replay[key]={'status':'passed','source':original['source'],'kind':'patched-test-only-CLI','evidence':str(root/'SUMMARY.json'),'summarySha256':sha(root/'SUMMARY.json'),'caseDiscoverySha256':sha(root/'case-identities.json')}
 replace(module,name,replay,str(root))
for phase in ['phase1','phase2']:
 root=p/(phase+'-evidence');j=json.loads((root/'SUMMARY.json').read_text());assert j['gatePassed'] is True and j['source']==frozen['head']
 for m in j['modules']:
  for suite in m['observed']:replace(m['module'],suite['class'],xmlcases(root/suite['xml'],m['module'],j['source'],phase+'-Robolectric'),str(root))
# Exactly six reviewed visual production files changed; all other source/build inputs match.
permitted=set(corrections['permittedProductionChanges']);assert len(permitted)==6
fullInputs=json.loads((full/'source-before.json').read_text())['inputs'];assert set(fullInputs)==set(frozen['inputs'])
changed={n for n,h in frozen['inputs'].items() if fullInputs[n]!=h};assert changed==set(corrections['changedInputs']);assert {n for n in changed if '/src/main/' in n}==permitted
phase2after=json.loads((p/'phase2-evidence/source-after.json').read_text());assert phase2after['head']==frozen['head'] and phase2after['inputs']==frozen['inputs'] and not phase2after['gitStatus']
pins=json.loads((p/'pre-repair-cli-runtime-pins.json').read_text());checks={}
for n,h in pins['unchangedRequiredJars'].items():checks[n]=sha(Path(n))==h
with zipfile.ZipFile(pins['originalAppJar']) as z:
 for name,h in pins['cloudClassEntries'].items():checks['appJarEntry:'+name]=hashlib.sha256(z.read(name)).hexdigest()==h
assert all(checks.values()),'Core/cloud binary provenance differs after visual changes'
assert len(cases)==originalCount
counts=collections.Counter(v['status'] for v in cases.values());allowed={(x['module'],x['class'],x['case']) for x in json.loads((full/'expected-opt-in-skips.json').read_text())};actualskip={k for k,v in cases.items() if v['status']=='skipped'};assert actualskip<=allowed
result={'originalFull':{'source':original['source'],'actualExitCode':original['exitCode'],'counts':original['observedHostCases'],'verdict':'Original full remains FAILED; this composite does not change its execution result.'},'correctedSource':frozen['head'],'sourceInputCount':len(frozen['inputs']),'compositeCases':len(cases),'compositeCounts':dict(counts),'classReplacements':replacements,'changedProductionInputs':sorted(permitted),'otherSourceBuildInputsBitIdentical':True,'coreCloudRuntimePinsMatch':True,'runtimePinCount':len(checks),'nativeAndLintEvidence':str(p/'phase2-evidence'),'deviceCasesExecuted':0,'gatePassed':not counts['failed'] and actualskip<=allowed,'limits':['Composite combines original full fresh/retained observations and exact-class CLI/Robolectric replacements; it is not a new full run on corrected SHA.','Only six named visual production source files changed; their cold Guide and actual consumers were requalified. All other source/build inputs and specified core/cloud runtime binaries are hash-identical.','Six original opt-in skipped cases remain skipped and are not included in passed count.','Earlier39cloud or311targeted cases are not added again.'],'caseProvenance':[{'module':k[0],'class':k[1],'case':k[2],**v} for k,v in sorted(cases.items())]};(p/'corrected-composite.json').write_text(json.dumps(result,indent=2));print(json.dumps({k:result[k] for k in ['correctedSource','compositeCases','compositeCounts','runtimePinCount','gatePassed']}))
