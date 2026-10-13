"""Exercise the real workflow/source identity shell, not a simulated guard."""
import os
from pathlib import Path
import subprocess
import tempfile
import unittest
from check_ci_supply_chain import run_scripts


class PreviewIdentityTests(unittest.TestCase):
    def test_workflow_source_and_ref_identity(self):
        root=Path(__file__).resolve().parents[1]
        text=(root/'.github/workflows/build-preview.yml').read_text()
        script=next(s for s in run_scripts(text) if 'test "$WORKFLOW_SHA"' in s)
        with tempfile.TemporaryDirectory() as directory:
            ref='refs/heads/chatgpt/samsung-health-android-043'
            repo='paulhug/programme-sport'
            env=dict(os.environ,GITHUB_SHA='a'*40,WORKFLOW_SHA='a'*40,GITHUB_REF=ref,
                     GITHUB_REPOSITORY=repo,WORKFLOW_REF=repo+'/.github/workflows/build-preview.yml@'+ref,
                     GITHUB_STEP_SUMMARY=directory+'/summary')
            cases=({}, {'WORKFLOW_SHA':'b'*40},
                   {'WORKFLOW_REF':repo+'/.github/workflows/build-preview.yml@refs/heads/chatgpt/samsung-health-integration-043'})
            for changed in cases:
                with self.subTest(changed=changed):
                    result=subprocess.run(['bash','-c',script],env={**env,**changed},capture_output=True)
                    self.assertEqual(0 if not changed else 1,result.returncode)


if __name__=='__main__': unittest.main()
