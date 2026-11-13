#!/usr/bin/env python3
"""Freeze the future clean CW081 footway-order source and exact28 contracts. Never invokes Gradle."""
import argparse,json,subprocess,hashlib,re,collections
from pathlib import Path
p=argparse.ArgumentParser();p.add_argument('source');a=p.parse_args();root=Path('/workspace/reception-guard');out=Path(__file__).resolve().parent
assert re.fullmatch('[0-9a-f]{40}',a.source)
assert a.source!='6ba1387b17f7b9b6ee4d760cf10dad8eef8f64c1','Do not freeze current6ba; receive Claude docs and footway supplement first'
def git(*args):return subprocess.check_output(['git','-C',str(root),*args],text=True).strip()
def sha(f):return hashlib.sha256(f.read_bytes()).hexdigest()
assert git('rev-parse','HEAD')==a.source and not git('status','--porcelain','--untracked-files=normal')
assert not (out/'source-frozen.json').exists(),'Never replace a source freeze'
scope=json.loads((out/'scope-draft.json').read_text());assert not scope.get('pending'),'Final patch contracts not yet received'
receipt=json.loads((out/'received-footway-contract.json').read_text())
assert sha(root/receipt['source'])==receipt['testSourceSha256'],'Received footway test differs from the authorized supplement'
phantom=json.loads((out/'received-phantom-contract.json').read_text())
assert sha(root/phantom['source'])==phantom['testSourceSha256'],'Received Phantom helper differs from reviewed patch'
scope.update(frozen=True,source=a.source,phase2={},sourceFiles={})
for c in scope['contracts']:
 s=(root/c['source']).read_text();actual=re.findall(r'@Test\b(?:(?!@Test).)*?\bfun\s+(\w+)\s*\(',s,re.S)
 assert collections.Counter(actual)==collections.Counter(c['declaredTestMethods']),c['class']
 scope['phase2'].setdefault(c['module'],[]).append(c['class']);scope['sourceFiles'][c['class']]=c['source']
assert sum(len(c['declaredTestMethods'])*c['sdkMultiplicity'] for c in scope['contracts'])==28
assert {m:sum(len(c['declaredTestMethods'])*c['sdkMultiplicity'] for c in scope['contracts'] if c['module']==m) for m in ['engine-core','app-ui']}=={'engine-core':14,'app-ui':14}
old=json.loads(Path('/workspace/qualification-cw081-final/source-before.json').read_text())['inputs'];names=set(old)|set(git('ls-files').splitlines());inputs={n:sha(root/n) for n in sorted(names) if not n.startswith('docs/') and (root/n).is_file() and (n in old or '/src/' in n or n.startswith('tools/native-durability/') or n.endswith('build.gradle.kts') or n.endswith('gradle.lockfile') or n in ['settings.gradle.kts','gradle/verification-metadata.xml'])}
sdk=Path('/workspace/sport-cache/samsung-health-data-1.1.0.aar');assert sha(sdk)=='f5d3d83cf00b97d0bb1b1db4da076e861eb1c3e6e704d89a34e68909d2f38654'
(out/'scope.json').write_text(json.dumps(scope,indent=2));(out/'source-frozen.json').write_text(json.dumps({'head':a.source,'tree':git('rev-parse','HEAD^{tree}'),'inputs':inputs},indent=2));(out/'sdk-frozen.json').write_text(json.dumps({'path':str(sdk),'bytes':sdk.stat().st_size,'sha256':sha(sdk)},indent=2))
(out/'runner-inputs.json').write_text(json.dumps({str(out/n):sha(out/n) for n in ['run.py','collect.py','scope.json','scope-draft.json','prepare-root.py','disk-policy.json','fresh-reports.init.gradle','received-footway-contract.json','received-phantom-contract.json']},indent=2));print(json.dumps({'source':a.source,'inputCount':len(inputs),'declaredCases':sum(len(c['declaredTestMethods'])*c['sdkMultiplicity'] for c in scope['contracts']),'frozen':True}))
