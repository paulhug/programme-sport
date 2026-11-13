#!/usr/bin/env python3
import hashlib,json,subprocess,sys
from pathlib import Path
p=Path(__file__).resolve().parent;root=Path(sys.argv[1] if len(sys.argv)>1 else '/workspace/d47-overlay-792-ignfixture');base='792d4d0fced927445af0071383cedd4016de0faa'
def git(*args):return subprocess.check_output(['git','-C',str(root),*args])
assert git('rev-parse','HEAD').decode().strip()==base
rows=json.loads((p/'patch-inputs.json').read_text());files={}
for r in rows:
 data=Path(r['path']).read_bytes();assert hashlib.sha256(data).hexdigest()==r['sha256']
 for l in data.decode().splitlines():
  if l.startswith('diff --git a/'):
   name=l.split(' b/',1)[1];files.setdefault(name,[]).append(r['origin'])
  elif l.startswith('+++ b/'):
   name=l[6:].split('\t')[0]
   if r['origin'] not in files.setdefault(name,[]):files[name].append(r['origin'])
changed=git('diff','--name-only','HEAD').decode().splitlines();assert set(changed)<=files.keys(),set(changed)-files.keys()
untracked=git('ls-files','--others','--exclude-standard').decode().splitlines();unexpected=set(untracked)-files.keys()-{'.d47-combined-overlay-receipt.json'};assert not unexpected,unexpected
entries=[]
for name,origins in sorted(files.items()):
 f=root/name;assert f.is_file(),name
 entries.append({'path':name,'kind':'build-lock' if name.endswith('gradle.lockfile') else 'production' if '/src/main/' in name or name.endswith('.gradle.kts') else 'test-or-documentation','sha256':hashlib.sha256(f.read_bytes()).hexdigest(),'origins':origins})
baseProd={}
for l in git('ls-tree','-r',base).decode().splitlines():
 meta,name=l.split('\t',1)
 if '/src/main/' in name and meta.split()[1]=='blob':baseProd[name]=meta.split()[2]
names=[n for n in baseProd if n not in files]
result=subprocess.run(['git','-C',str(root),'hash-object','--stdin-paths'],input=('\n'.join(names)+'\n').encode(),stdout=subprocess.PIPE,check=True).stdout.decode().splitlines()
assert len(names)==len(result)
assert all(baseProd[n]==h for n,h in zip(names,result)), 'Production outside D47 differs'
manifest={'base':base,'worktree':str(root),'patches':rows,'files':entries,'unchangedProductionOutsideLots':len(names),'outsideLotsProductionByteIdentical':True,'trackedChangesOutsideLots':[],'testClasses':[n[:-3].split('/kotlin/')[-1].replace('/','.') for n in files if n.endswith('Test.kt')],'gradleRun':False,'centralModified':False}
(p/'received-manifest.json').write_text(json.dumps(manifest,indent=2)+'\n');print(json.dumps({'files':len(entries),'productionFiles':sum(x['kind']=='production' for x in entries),'unchangedProduction':len(names),'tests':manifest['testClasses'],'manifestSHA256':hashlib.sha256((p/'received-manifest.json').read_bytes()).hexdigest()},indent=2))
