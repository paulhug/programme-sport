#!/usr/bin/env python3
"""Receive exact reviewed patches in a clean isolated checkout; no build or commit."""
import hashlib,json,subprocess,sys
from pathlib import Path
root=Path(sys.argv[1] if len(sys.argv)>1 else '/workspace/baseline-correction-overlay')
evidence=Path(__file__).resolve().parent
rows=json.loads((evidence/'patch-inputs.json').read_text())
def git(*args):return subprocess.check_output(['git','-C',str(root),*args],text=True).strip()
assert git('rev-parse','HEAD')=='0ff02a7782e1760e6453a63df1155f81eb4627ac'
assert not git('status','--porcelain'), 'Refuse to overwrite existing work'
for r in rows:
 assert hashlib.sha256(Path(r['path']).read_bytes()).hexdigest()==r['sha256'],r['path']
files={};applied=[]
for r in rows:
 subprocess.run(['git','-C',str(root),'apply','--check',r['path']],check=True)
 subprocess.run(['git','-C',str(root),'apply',r['path']],check=True)
 applied.append(r)
 for line in Path(r['path']).read_text().splitlines():
  if line.startswith('+++ b/'):
   name=line[6:].split('\t')[0]; files.setdefault(name,[]).append(r['path'])
subprocess.run(['git','-C',str(root),'diff','--check'],check=True)
manifest={'base':git('rev-parse','HEAD'),'worktree':str(root),'patches':applied,'files':[],'overlaps':{n:ps for n,ps in files.items() if len(ps)>1}}
for n,ps in sorted(files.items()):
 p=root/n;kind='production' if '/src/main/' in n else 'test'
 manifest['files'].append({'path':n,'kind':kind,'sha256':hashlib.sha256(p.read_bytes()).hexdigest(),'patches':ps})
manifest['additionalRegressionClasses']=['com.programmesport.visual.D35B6AdmissionTest','com.programmesport.WeeklyCapabilityTest','com.programmesport.chemin.c4.D44UltraSupervisionTest']
manifest['testClasses']=[n[:-3].split('/kotlin/')[-1].replace('/','.') for n in files if n.endswith('Test.kt')]
(evidence/'received-manifest.json').write_text(json.dumps(manifest,indent=2)+'\n')
print(json.dumps({'patches':len(rows),'files':len(files),'overlaps':manifest['overlaps'],'testClasses':manifest['testClasses']},indent=2))
