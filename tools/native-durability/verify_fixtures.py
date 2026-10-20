#!/usr/bin/env python3
"""Refuser une recette native incomplète avant adb ; jamais une preuve d'exécution."""
import argparse
import hashlib
import json
from pathlib import Path
import zipfile

ROOT=Path(__file__).resolve().parents[2]
FIXTURES={
    'library':'data-local/build/outputs/apk/androidTest/debug/data-local-debug-androidTest.apk',
    'application':'app-ui/build/outputs/apk/debug/app-ui-debug.apk',
    'application_tests':'app-ui/build/outputs/apk/androidTest/debug/app-ui-debug-androidTest.apk',
}

def verify(root):
    rows=[]
    for role,relative in FIXTURES.items():
        path=Path(root)/relative
        if path.is_symlink() or not path.is_file():raise ValueError('APK interne requis absent : '+role)
        try:
            with zipfile.ZipFile(path) as archive:
                if not {'AndroidManifest.xml','classes.dex'}<=set(archive.namelist()):raise ValueError('APK interne incomplet : '+role)
        except zipfile.BadZipFile:raise ValueError('APK interne invalide : '+role) from None
        digest=hashlib.sha256()
        with path.open('rb') as stream:
            for chunk in iter(lambda:stream.read(1024*1024),b''):digest.update(chunk)
        rows.append(dict(role=role,octets=path.stat().st_size,sha256=digest.hexdigest()))
    return dict(classification='APK_INPUTS_ONLY_NOT_INSTRUMENTATION',fixtures=rows)

if __name__=='__main__':
    p=argparse.ArgumentParser(description=__doc__);p.add_argument('--output',required=True,type=Path);a=p.parse_args()
    receipt=verify(ROOT);a.output.parent.mkdir(parents=True,exist_ok=True)
    a.output.write_text(json.dumps(receipt,ensure_ascii=False,indent=2)+'\n');print(json.dumps(receipt,ensure_ascii=False))
