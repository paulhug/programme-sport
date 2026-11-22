#!/usr/bin/env python3
"""Root integration only. Default is read-only verification; --apply is explicit.
No commit/reset/stash/Gradle/network. On failure, preserve partial application.
"""
import argparse,datetime,hashlib,json,os,pathlib,stat,subprocess,sys
BASE='792d4d0fced927445af0071383cedd4016de0faa'
TARGETS={'debugCompileClasspath','debugUnitTestCompileClasspath','debugAndroidTestCompileClasspath','previewCompileClasspath','releaseCompileClasspath'}
CHECK_NAMES={'sameLockfiles','onlyAppLockMayChange','otherConfigurationsAndHistoryPreserved','allFiveTargetsResolved','noNewCoordinateVersion','existingTargetModuleVersionsUnchanged','noNonTargetMembershipAddedOrRemoved'}
def sha(data):return hashlib.sha256(data).hexdigest()
def require(ok,message):
 if not ok:raise RuntimeError(message)
def git(root,*args,data=None,check=True):
 p=subprocess.run(['git','-C',str(root),*args],input=data,stdout=subprocess.PIPE,stderr=subprocess.PIPE)
 if check and p.returncode:raise RuntimeError('git '+args[0]+': '+p.stderr.decode(errors='replace').strip())
 return p.stdout if check else p

def names(root,*args):return set(x for x in git(root,*args).decode().split('\0') if x)
def safe_name(name):
 p=pathlib.PurePosixPath(name);require(not p.is_absolute() and '..' not in p.parts and p.parts and p.parts[0]!='.git','Unsafe manifest path')
 return name
def content(root,name):
 p=root/name
 require(p.is_file() and not p.is_symlink(),'Missing/non-regular file: '+name)
 cursor=p.parent
 while cursor!=root:
  require(not cursor.is_symlink(),'Symlink ancestor: '+name);cursor=cursor.parent
 return p.read_bytes()
def selected(n):
 return bool(n) and not n.startswith('docs/') and ('/src/' in n or n.startswith(('src/','buildSrc/','build-logic/','gradle/')) or n.endswith(('.gradle','.gradle.kts','.lockfile')) or n in ['gradle.properties','gradlew','gradlew.bat','settings.gradle.kts','local.properties'])
def input_hashes(root,overrides):
 paths=names(root,'ls-files','-z','--cached','--others','--exclude-standard')|set(overrides)
 paths={n for n in paths if selected(n) and (n in overrides or (root/n).is_file())}
 if (root/'local.properties').is_file():paths.add('local.properties')
 return {n:sha(overrides[n] if n in overrides else content(root,n)) for n in sorted(paths)}
def locks_parse(rows):
 result={};coordinates=set()
 for name,data in rows.items():
  configs={}
  for line in data.decode().splitlines():
   if not line or line.startswith('#'):continue
   coord,sep,cs=line.partition('=');require(bool(sep),'Malformed lock row: '+name)
   if coord!='empty':coordinates.add(coord)
   for c in filter(None,cs.split(',')):configs.setdefault(c,set()).add(coord)
  result[name]={'sha256':sha(data),'configurations':configs}
 return result,coordinates
def locks_check(before_raw,after_raw):
 old,bc=locks_parse(before_raw);new,nc=locks_parse(after_raw);require('app-ui/gradle.lockfile' in old and 'app-ui/gradle.lockfile' in new,'App lock missing')
 b=old['app-ui/gradle.lockfile']['configurations'];n=new['app-ui/gradle.lockfile']['configurations']
 other=all(b.get(c,set())==n.get(c,set()) for c in (set(b)|set(n))-TARGETS)
 def versions(values):
  d={}
  for value in values:
   if value!='empty':module,_,version=value.rpartition(':');d.setdefault(module,set()).add(version)
  return d
 version_ok=True;changes={}
 for c in sorted(TARGETS):
  bv,nv=versions(b.get(c,set())),versions(n.get(c,set()))
  version_ok &= all(bv[m]==nv[m] for m in set(bv)&set(nv))
  changes[c]={'added':sorted(n.get(c,set())-b.get(c,set())),'removed':sorted(b.get(c,set())-n.get(c,set()))}
 checks={'sameLockfiles':set(old)==set(new),'onlyAppLockMayChange':all(k=='app-ui/gradle.lockfile' or old.get(k,{}).get('sha256')==v['sha256'] for k,v in new.items()),'otherConfigurationsAndHistoryPreserved':other,'allFiveTargetsResolved':TARGETS<=set(n),'noNewCoordinateVersion':nc<=bc,'existingTargetModuleVersionsUnchanged':bool(version_ok),'noNonTargetMembershipAddedOrRemoved':other}
 require(set(checks)==CHECK_NAMES and all(checks.values()),'Seven lock-scope checks failed: '+str(checks))
 return {'checks':checks,'targetMembershipChanges':changes}

def main():
 p=argparse.ArgumentParser(description=__doc__)
 p.add_argument('--central',type=pathlib.Path,default=pathlib.Path('/workspace/reception-guard'))
 p.add_argument('--bundle',type=pathlib.Path,required=True)
 p.add_argument('--qualification',type=pathlib.Path,required=True)
 p.add_argument('--manifest-sha256',required=True,help='Explicit Root-reviewed 64-character SHA256 pin')
 p.add_argument('--report-dir',type=pathlib.Path)
 p.add_argument('--apply',action='store_true',help='Root only, after actual positive D47 gate; never run by a delegated agent')
 a=p.parse_args();root=a.central.resolve(strict=True);bundle=a.bundle.resolve(strict=True);qual=a.qualification.resolve(strict=True)
 require(len(a.manifest_sha256)==64 and all(c in '0123456789abcdef' for c in a.manifest_sha256),'Explicit lowercase manifest SHA256 required')
 reportdir=(a.report_dir or pathlib.Path(__file__).resolve().parent/'reports'/datetime.datetime.now(datetime.timezone.utc).strftime('%Y%m%dT%H%M%S%fZ')).absolute()
 require(not reportdir.resolve().is_relative_to(root),'Report must stay outside central')
 reportdir.mkdir(parents=True,exist_ok=False)
 report={'mode':'apply' if a.apply else 'dry-verify','base':BASE,'central':str(root),'bundle':str(bundle),'qualification':str(qual),'manifestSha256':a.manifest_sha256,'appliedPatches':[],'centralModifiedByThisScript':False,'status':'verifying'}
 def save():
  temp=reportdir/'receipt.json.partial';temp.write_text(json.dumps(report,indent=2)+'\n');temp.replace(reportdir/'receipt.json')
 try:
  raw=(bundle/'received-manifest.json').read_bytes();require(sha(raw)==a.manifest_sha256,'Bundle manifest pin mismatch');m=json.loads(raw)
  require(m['base']==BASE and bool(m['patches']),'Unexpected base or empty patch list')
  require(bool(m['files']),'Empty file scope')
  require(sha((qual/'received-manifest.json').read_bytes())==a.manifest_sha256,'Qualification manifest differs from explicit pin')
  snapshot_raw=(qual/'source-before.json').read_bytes();frozen=json.loads(snapshot_raw)
  require(frozen['head']==BASE and len(frozen['inputs'])==3183,'Wrong frozen base/input count')
  fingerprint=sha(json.dumps({'head':BASE,'inputs':frozen['inputs']},sort_keys=True,separators=(',',':')).encode())
  require(frozen['fingerprint']==fingerprint,'Frozen snapshot fingerprint mismatch')
  report['snapshotSha256']=sha(snapshot_raw);report['frozenInputs']=3183
  expected={safe_name(r['path']):r['sha256'] for r in m['files']};require(len(expected)==len(m['files']),'Duplicate manifest path')
  rows=[];patch_paths=set()
  for index,row in enumerate(m['patches'],1):
   path=bundle/'patches'/pathlib.Path(row['path']).name;data=path.read_bytes()
   require(sha(data)==row['sha256'],'Patch fingerprint mismatch: '+str(index))
   for line in data.decode().splitlines():
    if line.startswith('diff --git a/'):patch_paths.add(safe_name(line.split(' b/',1)[1]))
    if line.startswith(('+++ b/','--- a/')):patch_paths.add(safe_name(line[6:].split('\t')[0]))
   rows.append((path,data,row['sha256']))
  require(patch_paths==set(expected),'Patch path union differs from manifest scope')
  report['patchesVerified']=len(rows);report['scopeFiles']=len(expected)
  report['orderedPatches']=[{'index':i,'name':path.name,'sha256':digest} for i,(path,data,digest) in enumerate(rows,1)]
  require(not git(root,'status','--porcelain','--untracked-files=all'),'Central must be clean')
  head=git(root,'rev-parse','HEAD').decode().strip();require(git(root,'merge-base','--is-ancestor',BASE,head,check=False).returncode==0,'Central is not a descendant of BASE')
  report['centralBeforeHead']=head
  base_tree={}
  for entry in git(root,'ls-tree','-r','-z',BASE).decode().split('\0'):
   if entry:meta,name=entry.split('\t',1);base_tree[name]=meta.split()
  def preimages():
   require(git(root,'rev-parse','HEAD').decode().strip()==head,'Central HEAD changed')
   require(not git(root,'status','--porcelain','--untracked-files=all'),'Central changed before application')
   for name in expected:
    if name in base_tree:
     mode,kind,oid=base_tree[name];require(kind=='blob' and mode in ['100644','100755'],'Unsupported BASE file kind')
     require(content(root,name)==git(root,'cat-file','blob',oid),'BASE preimage mismatch: '+name)
     require(bool((root/name).stat().st_mode & stat.S_IXUSR)==(mode=='100755'),'BASE mode mismatch: '+name)
    else:require(not os.path.lexists(root/name),'New path must be absent: '+name)
  preimages();report['allPreimagesEqualBase']=True
  overlay=pathlib.Path(m['worktree']).resolve(strict=True)
  after={n:content(overlay,n) for n in expected}
  require(all(sha(after[n])==h for n,h in expected.items()),'Qualified overlay after-file hash mismatch')
  require(input_hashes(overlay,{})==frozen['inputs'],'Qualified overlay no longer matches all frozen inputs')
  require(input_hashes(root,after)==frozen['inputs'],'Proposed central state differs from frozen inputs')
  base_locks={n:git(root,'show',BASE+':'+n) for n in base_tree if n.endswith('.lockfile')}
  current_locks=names(root,'ls-files','-z','--cached','--others','--exclude-standard','--','*.lockfile')|{n for n in after if n.endswith('.lockfile')}
  def lock_report(overrides):return locks_check(base_locks,{n:overrides[n] if n in overrides else content(root,n) for n in current_locks})
  report['locks']=lock_report(after)
  require(report['locks']['checks']==m['lockScopeVerification']['checks'],'Lock checks differ from reviewed manifest')
  require(report['locks']['targetMembershipChanges']==m['lockScopeVerification']['targetMembershipChanges'],'Lock membership delta differs from reviewed manifest')
  evidence=qual/'evidence';gate=evidence/'SUMMARY.json'
  ready=False
  if gate.is_file():
   g=json.loads(gate.read_text())
   needed={'actualExitZero','terminalSuccess','sourceInputsUnchanged','runtimeArgvMatchesPinnedOneClass','allOneReplayedClassPassing','nativeCompilationRetainedFromCompletedV23','all24AppClassesAggregatedWithoutDuplicates','aggregateAppCasesExactly96','lintComplete','lintXmlFreshAndZeroErrors','retained23CoreCasesProven'}
   checks=g.get('checks',{})
   ready=(g.get('source')==BASE and g.get('gatePassed') is True and g.get('exitCode')==0 and needed==set(checks) and all(v is True for v in checks.values()))
   if ready:
    require(g['uniqueHostCases']=={'tests':96,'failures':0,'errors':0,'skipped':0} and g['aggregateAppClassCount']==24 and g['retainedAppClassCount']==23 and g['replayedHostCases']=={'tests':4,'failures':0,'errors':0,'skipped':0},'Composite app gate must be 96 cases/24 classes with 23 retained and 4 freshly replayed cases')
    require(g['retainedCoreCasesNotRerun']==23 and g['aggregateHostCasesIncludingRetainedCore']=={'tests':119,'failures':0,'errors':0,'skipped':0},'Composite retained core gate must be 23 cases')
    require(sha((evidence/'received-manifest.json').read_bytes())==a.manifest_sha256,'Green receipt manifest pin mismatch')
    require((evidence/'source-before.json').read_bytes()==snapshot_raw,'Green receipt frozen snapshot mismatch')
    qualified_after=json.loads((evidence/'source-after.json').read_text());actual_exit=json.loads((evidence/'exit.json').read_text())
    require(qualified_after['inputs']==frozen['inputs'] and qualified_after['fingerprint']==frozen['fingerprint']==g['sourceFingerprint'],'Green receipt after-inputs/fingerprint differ')
    require(actual_exit['exitCode']==0 and actual_exit['source']==BASE and actual_exit['inputsUnchanged'] is True and actual_exit['sourceFingerprint']==frozen['fingerprint'],'Persistent OS exit/frozen source gate mismatch')
  report['actualD47GatePassed']=ready;report['preflightVerified']=True;save()
  if not a.apply:
   report['status']='dry-verification-complete-no-application';save()
  else:
   require(ready,'--apply requires actual collected positive D47 evidence; never infer green from compilation')
   preimages();require(input_hashes(root,after)==frozen['inputs'],'Central inputs changed before first patch')
   report['status']='applying';save()
   for index,(path,data,digest) in enumerate(rows,1):
    git(root,'apply','--check','--whitespace=error-all','-',data=data)
    report['centralModifiedByThisScript']=True;save()
    git(root,'apply','--whitespace=error-all','-',data=data)
    report['appliedPatches'].append({'index':index,'sha256':digest,'name':path.name});save()
   require(all(sha(content(root,n))==h for n,h in expected.items()),'Post-application file hash mismatch')
   require(input_hashes(root,{})==frozen['inputs'],'Post-application frozen-input mismatch')
   changed=names(root,'diff','--name-only','-z','HEAD')|names(root,'ls-files','-z','--others','--exclude-standard')
   require(changed<=set(expected),'Changes outside manifest scope: '+str(sorted(changed-set(expected))))
   report['postApplicationLocks']=lock_report({});require(report['postApplicationLocks']==report['locks'],'Post-application lock mismatch')
   git(root,'diff','--check');report['status']='applied-and-verified-not-committed';save()
  print(json.dumps({'status':report['status'],'patches':len(rows),'files':len(expected),'frozenInputs':3183,'gatePassed':ready,'receipt':str(reportdir/'receipt.json')}))
 except BaseException as error:
  report['status']='failed-partial-state-preserved';report['error']=str(error);save()
  print(json.dumps({'status':report['status'],'receipt':str(reportdir/'receipt.json'),'error':str(error)}),file=sys.stderr)
  raise

if __name__=='__main__':main()
