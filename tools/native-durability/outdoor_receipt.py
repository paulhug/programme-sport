#!/usr/bin/env python3
"""Exécute le banc Outdoor existant sur l'AVD jetable puis exige ses reçus exacts."""
import argparse
from collections import Counter
import hashlib
import importlib.util
import json
from pathlib import Path
import re
import subprocess
import sys

ROOT=Path(__file__).resolve().parents[2]
PKG='com.programmesport.adaptive.'
PHASE_CLASSES={
    'journal':'OutdoorJournalDeviceTest','denied':'OutdoorLocationDeniedDeviceTest',
    'service':'OutdoorLocationServiceDeviceTest','guidance':'OutdoorGuidanceDeviceTest',
    'guidance-service':'OutdoorGuidanceServiceDeviceTest',
}
PHASES='journal,denied,service,death-kill,death-revoke,guidance,guidance-service'

def expected_cases(root=ROOT):
    expected={}
    for phase,name in PHASE_CLASSES.items():
        path=root/'app-ui/src/androidTest/kotlin/com/programmesport/adaptive'/f'{name}.kt'
        names=re.findall(r'@Test\s+fun\s+(\w+)\s*\(',path.read_text())
        if not names or len(names)!=len(set(names)):raise ValueError('Inventaire Outdoor vide ou ambigu')
        expected[phase]={(PKG+name,test) for test in names}
    for phase in ('death-kill-reader','death-revoke-reader'):
        expected[phase]={(PKG+'OutdoorProcessDeathDeviceTest','reader')}
    return expected

def validate(report,source_sha,expected,apk_hashes):
    if report.get('git_head')!=source_sha:raise ValueError('SHA Outdoor différent')
    if report.get('apks')!=apk_hashes:raise ValueError('APK de banc différent')
    env=report.get('environment') or {}
    if env.get('ro.kernel.qemu')!='1' and env.get('ro.boot.qemu')!='1' and env.get('ro.hardware') not in ('ranchu','goldfish'):
        raise ValueError('Ce reçu ne provient pas de l’émulateur jetable')
    rows=report.get('results',[])
    labels=Counter(row.get('phase') for row in rows)
    wanted=set(expected)|{'death-kill-host','death-revoke-host'}
    if set(labels)!=wanted or any(value!=1 for value in labels.values()):raise ValueError('Phases Outdoor incomplètes ou dupliquées')
    total=0;distinct=set()
    for row in rows:
        phase=row['phase']
        if phase.endswith('-host'):
            event=row.get('event',{})
            if not str(event.get('writer_pid','')).isdigit() or int(event['writer_pid'])<=0 or event.get('writer_pid_alive_after') is not False or event.get('service_after') is not False:
                raise ValueError('Arrêt réel du processus/service non démontré')
            if event.get('how')!=('kill' if phase=='death-kill-host' else 'revoke'):raise ValueError('Cause d’arrêt différente')
            continue
        if row.get('instrumentation_complete') is not True or row.get('timed_out') is not False or row.get('process_crashed') is not False:
            raise ValueError('Instrumentation Outdoor non terminale')
        cases=row.get('cases',[])
        actual=[(case.get('class'),case.get('test')) for case in cases]
        if set(actual)!=expected[phase] or len(actual)!=len(expected[phase]) or any(case.get('status')!='PASSED' for case in cases):
            raise ValueError('Méthode absente, répétée, ignorée ou en échec')
        total+=len(cases);distinct.update(actual)
    return dict(source_sha=source_sha,level='Android instrumentation Outdoor',complete=True,
        execution_count=total,distinct_method_count=len(distinct),failure_count=0,ignored_count=0,
        process_death_events=2,writer_terminal_success_claimed=False,Galaxy_physique='NON TESTÉ')

def digest(path):
    with path.open('rb') as stream:return hashlib.file_digest(stream,'sha256').hexdigest()

def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--adb',required=True);parser.add_argument('--serial',required=True)
    parser.add_argument('--timeout',required=True,type=int);parser.add_argument('--output',required=True,type=Path)
    args=parser.parse_args();args.output.mkdir(parents=True,exist_ok=True)
    source=subprocess.check_output(['git','rev-parse','HEAD'],cwd=ROOT,text=True).strip()
    expected=expected_cases()
    apks={name:digest(ROOT/'app-ui/build/outputs'/suffix/name) for name,suffix in (
        ('app-ui-debug.apk',Path('apk/debug')),('app-ui-debug-androidTest.apk',Path('apk/androidTest/debug')))}
    # Le banc Grok refuse l'appareil physique avant toute installation. L'AVD est possédé par accelerated.py/KVM.
    subprocess.run([sys.executable,'tools/grok-instrumented/run.py','--adb',args.adb,'--serial',args.serial,
        '--phases',PHASES,'--boot-timeout','120','--output',str(args.output)],cwd=ROOT,check=True,timeout=args.timeout)
    result=validate(json.loads((args.output/'results.json').read_text()),source,expected,apks)
    # Vérification post-exécution des APK effectivement installés, en plus des empreintes du reçu Grok.
    spec=importlib.util.spec_from_file_location('native_receipt_runner',Path(__file__).with_name('run.py'))
    module=importlib.util.module_from_spec(spec);spec.loader.exec_module(module)
    def call(*parts):return subprocess.check_output([args.adb,'-s',args.serial,*parts],text=True,timeout=60)
    for package,name in (('com.programmesport.adaptive.debug','app-ui-debug.apk'),('com.programmesport.adaptive.debug.test','app-ui-debug-androidTest.apk')):
        if module.installed_apk_hash(call,package)!=apks[name]:raise ValueError('APK réellement installé différent')
    result['apk_sha256']=apks
    (args.output/'outdoor-strict-receipt.json').write_text(json.dumps(result,ensure_ascii=False,indent=2)+'\n')
    print(json.dumps(result,ensure_ascii=False))

if __name__=='__main__':main()
