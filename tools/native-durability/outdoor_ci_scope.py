#!/usr/bin/env python3
"""PR path filters are cumulative; qualify code pushes, preserve documentary receipts."""
import json
import os
import re
import subprocess

PREFIXES=('app-ui/src/main/','app-ui/src/androidTest/','connectors/src/main/','tools/native-durability/')
WORKFLOW='.github/workflows/outdoor-reliability.yml'

def needs_native(action, previous_valid, paths, prefixes=PREFIXES, workflow=WORKFLOW):
    # An absent/unreadable prior revision must never suppress qualification.
    return action!='synchronize' or not previous_valid or any(p==workflow or p.startswith(prefixes) for p in paths)

def main(prefixes=PREFIXES, workflow=WORKFLOW):
    source=os.environ['SOURCE_SHA']
    if not re.fullmatch(r'[0-9a-f]{40}',source):raise ValueError('Invalid source identity')
    if subprocess.check_output(['git','rev-parse','HEAD'],text=True).strip()!=source:raise ValueError('Unexpected checkout')
    previous=os.environ.get('PREVIOUS_SHA','');valid=bool(re.fullmatch(r'[0-9a-f]{40}',previous))
    paths=[]
    if valid:
        try:paths=[p for p in subprocess.check_output(['git','diff','--name-only','-z',previous,source,'--'],text=True).split('\0') if p]
        except subprocess.CalledProcessError:valid=False
    native=needs_native(os.environ.get('PR_ACTION',''),valid,paths,prefixes,workflow)
    with open(os.environ['GITHUB_OUTPUT'],'a') as output:output.write('native='+str(native).lower()+'\n')
    print(json.dumps(dict(source_sha=source,native_required=native,previous_revision_available=valid)))

if __name__=='__main__':main()
