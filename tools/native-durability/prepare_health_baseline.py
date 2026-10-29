#!/usr/bin/env python3
"""Freeze the production baseline; overlay only the identical test driver used after optimisation."""
import argparse,hashlib,json,subprocess
from pathlib import Path
BASE='639134f661fec5709cd2462e1b89d66a48dd8a03'
FILES=(
 'app-ui/src/androidTest/kotlin/com/programmesport/adaptive/NativeFineHistoryFixture.kt',
 'app-ui/src/androidTest/kotlin/com/programmesport/adaptive/NativePlatformDurabilityTest.kt',
 'app-ui/src/androidTest/kotlin/com/programmesport/adaptive/NativeFunctionalConvergenceTest.kt',
 'tools/native-durability/accelerated.py','tools/native-durability/ui_platform.py',
 'tools/native-durability/phase_costs.py','tools/native-durability/test_phases.py',
)
def prepare(root,destination):
    root=root.resolve();destination=destination.resolve()
    assert not destination.exists(),'Refuse replacing a worktree'
    sha=subprocess.check_output(['git','rev-parse','HEAD'],cwd=root,text=True).strip()
    subprocess.run(['git','worktree','add','--detach',str(destination),BASE],cwd=root,check=True)
    rows={}
    for name in FILES:
        data=subprocess.check_output(['git','show',sha+':'+name],cwd=root)
        (destination/name).write_bytes(data);rows[name]=hashlib.sha256(data).hexdigest()
    changed=set(subprocess.check_output(['git','diff','--name-only',BASE],cwd=destination,text=True).splitlines())
    assert changed<=set(FILES)
    assert not any('/src/main/' in name for name in changed)
    return dict(schema=1,production_sha=BASE,test_driver_sha=sha,test_driver_sha256=rows,
        runtime_diff=[],classification='BASELINE_PRODUCTION_WITH_CURRENT_TEST_ONLY_OVERLAY')
if __name__=='__main__':
    p=argparse.ArgumentParser(description=__doc__);p.add_argument('--destination',required=True,type=Path);p.add_argument('--output',required=True,type=Path);a=p.parse_args()
    receipt=prepare(Path(__file__).resolve().parents[2],a.destination)
    a.output.parent.mkdir(parents=True,exist_ok=True);a.output.write_text(json.dumps(receipt,indent=2)+'\n')
