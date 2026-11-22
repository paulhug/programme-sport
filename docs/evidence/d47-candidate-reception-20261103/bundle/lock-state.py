#!/usr/bin/env python3
"""Snapshot/verify only; never writes a Gradle lockfile or starts Gradle."""
import argparse,hashlib,json,subprocess
from pathlib import Path
TARGETS={'debugCompileClasspath','debugUnitTestCompileClasspath','debugAndroidTestCompileClasspath','previewCompileClasspath','releaseCompileClasspath'}
p=argparse.ArgumentParser();p.add_argument('mode',choices=['snapshot','verify']);p.add_argument('--repo',type=Path,required=True);p.add_argument('--out',type=Path,required=True);p.add_argument('--before',type=Path);a=p.parse_args();repo=a.repo.resolve()
def git(*v):return subprocess.check_output(['git','-C',str(repo),*v])
paths=git('ls-files','--cached','--others','--exclude-standard','-z','--','*.lockfile').decode().split('\0');paths=sorted(set(x for x in paths if x))
rows={};all_coordinates=set()
for name in paths:
 f=repo/name;data=f.read_bytes();configs={}
 for line in data.decode().splitlines():
  if not line or line.startswith('#'):continue
  coordinate,sep,cs=line.partition('=')
  if not sep:raise ValueError('Invalid Gradle lock row: '+name)
  if coordinate!='empty':all_coordinates.add(coordinate)
  for c in filter(None,cs.split(',')):configs.setdefault(c,set()).add(coordinate)
 rows[name]={'sha256':hashlib.sha256(data).hexdigest(),'configurations':{c:sorted(v) for c,v in configs.items()}}
current={'head':git('rev-parse','HEAD').decode().strip(),'lockfiles':rows,'coordinates':sorted(all_coordinates)}
if a.mode=='snapshot':
 a.out.write_text(json.dumps(current,indent=2));print(json.dumps({'snapshot':str(a.out),'lockfiles':len(rows)}));raise SystemExit()
assert a.before is not None,'--before required for verify'
before=json.loads(a.before.read_text());old=before['lockfiles'];checks={};changes={}
checks['sameLockfiles']=set(old)==set(rows)
checks['onlyAppLockMayChange']=all(name=='app-ui/gradle.lockfile' or old.get(name,{}).get('sha256')==row['sha256'] for name,row in rows.items())
assert 'app-ui/gradle.lockfile' in old and 'app-ui/gradle.lockfile' in rows
oldapp=old['app-ui/gradle.lockfile']['configurations'];newapp=rows['app-ui/gradle.lockfile']['configurations'];configs=set(oldapp)|set(newapp)
checks['otherConfigurationsAndHistoryPreserved']=all(oldapp.get(c,[])==newapp.get(c,[]) for c in configs-TARGETS)
checks['allFiveTargetsResolved']=TARGETS.issubset(newapp)
checks['noNewCoordinateVersion']=set(current['coordinates']).issubset(before['coordinates'])
versions_ok=True
for c in sorted(TARGETS):
 b=set(oldapp.get(c,[]));n=set(newapp.get(c,[]));changes[c]={'added':sorted(n-b),'removed':sorted(b-n)}
 def versions(coords):
  d={}
  for x in coords:
   if x=='empty':continue
   module,_,version=x.rpartition(':');d.setdefault(module,set()).add(version)
  return d
 bv=versions(b);nv=versions(n)
 for module in set(bv)&set(nv):
  if bv[module]!=nv[module]:versions_ok=False
checks['existingTargetModuleVersionsUnchanged']=versions_ok
checks['noNonTargetMembershipAddedOrRemoved']=checks['otherConfigurationsAndHistoryPreserved']
report={'passed':all(checks.values()),'checks':checks,'targetMembershipChanges':changes,'beforeSource':before['head'],'afterSource':current['head'],'after':current,
        'policy':'Only selected compile membership may change; other lockfiles/configurations/history and existing versions must remain unchanged. No lockfile rewritten by this checker.'}
a.out.write_text(json.dumps(report,indent=2));print(json.dumps({'passed':report['passed'],'checks':checks,'report':str(a.out)}));raise SystemExit(0 if report['passed'] else 1)
