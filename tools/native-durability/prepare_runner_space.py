#!/usr/bin/env python3
"""Prérequis disque du runner GitHub jetable ; seul .NET inutilisé est admissible."""
import argparse
import json
import os
from pathlib import Path
import shutil
import tempfile

TARGET=Path('/usr/share/dotnet')
MINIMUM_FREE=8*1024**3

def reclaim(workspace):
    if os.environ.get('GITHUB_ACTIONS')!='true' or os.environ.get('RUNNER_ENVIRONMENT')!='github-hosted':
        raise RuntimeError('Nettoyage réservé au runner GitHub hébergé jetable')
    workspace=Path(workspace)
    def spaces():return dict(workspace=shutil.disk_usage(workspace).free,temporary=shutil.disk_usage(tempfile.gettempdir()).free)
    before=spaces();removed=False
    if min(before.values())<MINIMUM_FREE:
        for ancestor in (TARGET,*TARGET.parents):
            if ancestor.is_symlink():raise ValueError('Refus de suivre un lien de la cible .NET')
        if TARGET.exists():
            if not TARGET.is_dir():raise ValueError('La cible .NET n’est pas un répertoire')
            shutil.rmtree(TARGET);removed=True
    after=spaces()
    return dict(scope='runner GitHub hébergé jetable, seul /usr/share/dotnet inutilisé',
        beforeBytes=before,afterBytes=after,requiredFreeBytes=MINIMUM_FREE,dotnetRemoved=removed,
        ready=min(after.values())>=MINIMUM_FREE,androidSdkTouched=False,userDataTouched=False)

if __name__=='__main__':
    p=argparse.ArgumentParser(description=__doc__);p.add_argument('--output',required=True,type=Path);a=p.parse_args()
    receipt=reclaim(Path.cwd());a.output.parent.mkdir(parents=True,exist_ok=True)
    a.output.write_text(json.dumps(receipt,ensure_ascii=False,indent=2)+'\n');print(json.dumps(receipt,ensure_ascii=False))
    if not receipt['ready']:raise RuntimeError('Capacité insuffisante après nettoyage borné : aucun boot ni nouvelle tentative')
