#!/usr/bin/env python3
"""Rebuild the exact H4 + two causal fixes in a NEW detached worktree; no merge/build/signing."""
from pathlib import Path
import argparse,hashlib,importlib.util,json,subprocess
HERE=Path(__file__).resolve().parent
spec=importlib.util.spec_from_file_location('restore',HERE/'restore-packet.py');restore=importlib.util.module_from_spec(spec);spec.loader.exec_module(restore)

def packet(name):return {e['original_path']:e for e in restore.INDEX['packets'][name]}
def main():
    p=argparse.ArgumentParser(description=__doc__);p.add_argument('--destination',type=Path,required=True);a=p.parse_args()
    if a.destination.exists():raise ValueError('A new, nonexistent destination is required')
    source=packet('v11-ui-integration-20261113-h4');selection=json.loads(restore.content(source['source-selection.json']))
    selected=[]
    for rel,expected in selection.items():
        entry=source[rel];data=restore.content(entry)
        if hashlib.sha256(data).hexdigest()!=expected['sha256']:raise ValueError('H4 source mismatch: '+rel)
        selected.append((entry,data))
    fixes=[('v11-h4-gpx-fixture-cifix-ready-20261113','app-ui/src/test/kotlin/com/programmesport/adaptive/OutdoorGpxPickerJourneyTest.kt'),
           ('v11-h4-training-host-lint-cifix-ready-20261113','app-ui/src/main/kotlin/com/programmesport/adaptive/Training2027Host.kt')]
    for name,rel in fixes:
        entry=packet(name)[rel];selected.append((entry,restore.content(entry)))
    subprocess.run(['git','worktree','add','--detach',str(a.destination),restore.INDEX['base_commit']],cwd=restore.REPO,check=True)
    for entry,data in selected:restore.write(a.destination,entry['original_path'],data,entry['mode'])
    print(json.dumps({'base':restore.INDEX['base_commit'],'h4_files':len(selection),'causal_fixes':len(fixes),'source_hashes_verified':True,
                      'qualification':'Debug/unit-test compilation PASS; final Lint interrupted; SDK bodies NOT RUN (network block)','destination':str(a.destination)}))
if __name__=='__main__':main()
