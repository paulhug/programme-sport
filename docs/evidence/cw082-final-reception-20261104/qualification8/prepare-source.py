#!/usr/bin/env python3
"""Freeze received CW082 sources and closed contracts. Never invokes Gradle."""
import argparse,json,subprocess,hashlib,re,collections
from pathlib import Path
p=argparse.ArgumentParser();p.add_argument('source');a=p.parse_args();root=Path('/workspace/reception-guard');out=Path(__file__).resolve().parent
assert re.fullmatch('[0-9a-f]{40}',a.source)
def git(*args):return subprocess.check_output(['git','-C',str(root),*args],text=True).strip()
def sha(f):return hashlib.sha256(f.read_bytes()).hexdigest()
assert git('rev-parse','HEAD')==a.source and not git('status','--porcelain','--untracked-files=normal')
assert not (out/'source-frozen.json').exists(),'Never replace a source freeze'
scope=json.loads((out/'scope-draft.json').read_text());assert not scope.get('pending'),'Final patch contracts not yet received'
receipt=json.loads((out/'received-fixes-contract.json').read_text())
for name,digest in receipt['receivedSources'].items(): assert sha(root/name)==digest,name
assert sum(len(c['declaredTestMethods'])*c['sdkMultiplicity'] for c in scope['contracts'])==8
parent=json.loads(Path('/workspace/qualification-cw082-read-ahead-final/source-before.json').read_text())
changed=[n for n,h in parent['inputs'].items() if not (root/n).is_file() or sha(root/n)!=h]
assert set(changed)==set(receipt['receivedSources']),'Unexpected production/test deltas: '+str(changed)
(out/'parent-retention.json').write_text(json.dumps({'parentSource':parent['head'],'childSource':a.source,'changedInputs':changed,'parent26RetainedAtOriginalSource':True,'parentMainIdenticalExceptOutdoorRecordingService':True,'readAheadSevenSourcesUnchanged':True,'noGlobalFullGateClaimed':True},indent=2))
scope.update(frozen=True,source=a.source,phase2={},sourceFiles={})
for c in scope['contracts']:
 s=(root/c['source']).read_text();actual=re.findall(r'@Test\b(?:(?!@Test).)*?\bfun\s+(\w+)\s*\(',s,re.S)
 assert collections.Counter(actual)==collections.Counter(c['declaredTestMethods']),c['class']
 scope['phase2'].setdefault(c['module'],[]).append(c['class']);scope['sourceFiles'][c['class']]=c['source']
old=json.loads(Path('/workspace/qualification-cw081-final/source-before.json').read_text())['inputs'];names=set(old)|set(git('ls-files').splitlines());inputs={n:sha(root/n) for n in sorted(names) if not n.startswith('docs/') and (root/n).is_file() and (n in old or '/src/' in n or n.startswith('tools/native-durability/') or n.endswith('build.gradle.kts') or n.endswith('gradle.lockfile') or n in ['settings.gradle.kts','gradle/verification-metadata.xml'])}
sdk=Path('/workspace/sport-cache/samsung-health-data-1.1.0.aar');assert sha(sdk)=='f5d3d83cf00b97d0bb1b1db4da076e861eb1c3e6e704d89a34e68909d2f38654'
(out/'scope.json').write_text(json.dumps(scope,indent=2));(out/'source-frozen.json').write_text(json.dumps({'head':a.source,'tree':git('rev-parse','HEAD^{tree}'),'inputs':inputs},indent=2));(out/'sdk-frozen.json').write_text(json.dumps({'path':str(sdk),'bytes':sdk.stat().st_size,'sha256':sha(sdk)},indent=2))
(out/'runner-inputs.json').write_text(json.dumps({str(out/n):sha(out/n) for n in ['run.py','collect.py','scope.json','prepare-source.py','disk-policy.json','fresh-reports.init.gradle','received-fixes-contract.json']},indent=2));print(json.dumps({'source':a.source,'inputCount':len(inputs),'declaredCases':sum(len(c['declaredTestMethods'])*c['sdkMultiplicity'] for c in scope['contracts']),'frozen':True}))
