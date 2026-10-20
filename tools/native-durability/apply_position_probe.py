#!/usr/bin/env python3
"""Surcouche de test éphémère et épinglée ; aucune qualification du HEAD par ce diagnostic."""
import argparse
import hashlib
import json
from pathlib import Path
import subprocess

ROOT=Path(__file__).resolve().parents[2]
FILE='app-ui/src/androidTest/kotlin/com/programmesport/adaptive/NativePlatformDurabilityTest.kt'

def apply(root,manifest_path,patch_path,output):
    root=Path(root);manifest=json.loads(Path(manifest_path).read_text());patch=Path(patch_path)
    if manifest.get('schema')!=1 or manifest.get('classification')!='DIAGNOSTIC_ONLY_NOT_HEAD_QUALIFICATION' or manifest.get('file')!=FILE:
        raise ValueError('Surcouche non admise')
    def git(*args):return subprocess.check_output(['git',*args],cwd=root,text=True).strip()
    if git('status','--porcelain','--untracked-files=no'):raise ValueError('Arbre suivi déjà modifié')
    if hashlib.sha256(patch.read_bytes()).hexdigest()!=manifest.get('patch_sha256'):raise ValueError('Patch différent')
    if git('hash-object',FILE)!=manifest.get('before_blob'):raise ValueError('Test source différent : aucun report flou')
    stats=[line.split('\t',2) for line in git('apply','--numstat',str(patch.resolve())).splitlines()]
    if len(stats)!=1 or stats[0][2]!=FILE or stats[0][1]!='0':raise ValueError('Seuls des marqueurs additifs dans le test admis sont autorisés')
    subprocess.run(['git','apply','--check',str(patch.resolve())],cwd=root,check=True)
    subprocess.run(['git','apply',str(patch.resolve())],cwd=root,check=True)
    if git('diff','--name-only').splitlines()!=[FILE] or git('hash-object',FILE)!=manifest.get('after_blob'):
        raise ValueError('Surcouche différente de la source relue')
    receipt=dict(manifest,git_head=git('rev-parse','HEAD'),production_unchanged=True,qualified_head=False)
    output=Path(output);output.parent.mkdir(parents=True,exist_ok=True)
    output.write_text(json.dumps(receipt,ensure_ascii=False,indent=2)+'\n')
    print(json.dumps(receipt,ensure_ascii=False))
    return receipt

if __name__=='__main__':
    p=argparse.ArgumentParser(description=__doc__);p.add_argument('--output',required=True,type=Path);a=p.parse_args()
    apply(ROOT,Path(__file__).with_name('probes')/'position-checks.json',Path(__file__).with_name('probes')/'position-checks.patch',a.output)
