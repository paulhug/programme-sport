#!/usr/bin/env python3
"""Prepare disjoint targeted selections from received patches; never starts Gradle."""
import hashlib,json,re,subprocess
from pathlib import Path
m=Path('/workspace/baseline-correction-evidence/received-manifest.json');receipt=json.loads(m.read_text());r=Path(receipt['worktree']);base=receipt['base']
phase1={'engine-core':['SessionActionSafetyRefusalTest','WeeklyCapabilityTest','CwEngines002GoldenTest'],'app-ui':['ActivityCourseBindingTest','AmbitionAdoptionTest','BackupConvergenceSafetyTest','RestoreHealthConsentSafetyTest','AppModelJournalRecoveryTest','AmbitionPlannedSessionSafetyTest','EncryptedBackupIntegrationTest','AmbitionRevisionControllerTest']}
changed=subprocess.check_output(['git','-C',str(r),'diff','--name-only',base],text=True).splitlines();untracked=subprocess.check_output(['git','-C',str(r),'ls-files','--others','--exclude-standard'],text=True).splitlines()
selected={};hashes={}
for n in sorted(set(changed+untracked)):
 if '/src/test/' not in n or not n.endswith('Test.kt'):continue
 f=r/n
 if not f.is_file():continue
 text=f.read_text();package=re.search(r'^package\s+([\w.]+)',text,re.M)
 if not package:continue
 selected.setdefault(n.split('/')[0],{})[f.stem]=package[1]+'.'+f.stem;hashes[n]=hashlib.sha256(f.read_bytes()).hexdigest()
for module,names in phase1.items():
 for name in names:
  paths=list((r/module/'src/test').rglob(name+'.kt'));assert len(paths)==1,(module,name)
  text=paths[0].read_text();package=re.search(r'^package\s+([\w.]+)',text,re.M)[1];selected.setdefault(module,{})[name]=package+'.'+name
# Explicit reviewed visual admission coverage supports the two updated accounting fixtures.
for name in ['D35B6AdmissionTest']:
 f=next((r/'exercise-visual-2027/src/test').rglob(name+'.kt'));package=re.search(r'^package\s+([\w.]+)',f.read_text(),re.M)[1];selected.setdefault('exercise-visual-2027',{})[name]=package+'.'+name
p1={module:[selected[module][name] for name in names] for module,names in phase1.items()}
p2={module:sorted(full for short,full in classes.items() if short not in phase1.get(module,[])) for module,classes in selected.items()};p2={k:v for k,v in p2.items() if v}
assert not {c for v in p1.values() for c in v}&{c for v in p2.values() for c in v}
result={'base':base,'receiptSha256':hashlib.sha256(m.read_bytes()).hexdigest(),'phase1':p1,'phase2':p2,'changedTestInputs':hashes,'phase1AdditionalTasks':[':app-ui:compileDebugAndroidTestKotlin',':app-ui:lintDebug'],'limits':['Selection reflects received manifest and overlay at preparation time; regenerate after final correction receipt.','No host tests, compilation, Lint or device execution performed by this script.']}
out=m.parent/'targeted-selection.json';out.write_text(json.dumps(result,indent=2));print(json.dumps({'out':str(out),'phase1Classes':sum(map(len,p1.values())),'phase2Classes':sum(map(len,p2.values()))}))
