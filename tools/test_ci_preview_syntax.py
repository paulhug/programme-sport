"""Exercise the real workflow/source identity shell, not a simulated guard."""
import os
from pathlib import Path
import subprocess
import tempfile
import textwrap
import unittest
from check_ci_supply_chain import run_scripts


class PreviewIdentityTests(unittest.TestCase):
    def normalize(self, changes):
        text = (Path(__file__).resolve().parents[1]/'.github/workflows/build-preview.yml').read_text()
        script = textwrap.dedent(next(s for s in run_scripts(text) if 'case "$GITHUB_EVENT_NAME"' in s))
        with tempfile.TemporaryDirectory() as directory:
            output = Path(directory)/'output'
            env = dict(os.environ, GITHUB_EVENT_NAME='push', GITHUB_SHA='a'*40,
                       GITHUB_REF='refs/heads/codex/convergence-experience-20261102',
                       HEAD_COMMIT_MESSAGE='Request [d56-preview-acceptance]', GITHUB_OUTPUT=str(output),
                       REQUEST_SOURCE_REF='', REQUEST_DIAGNOSTIC='', REQUEST_VALIDATION_ONLY='',
                       REQUEST_PUBLISH_RELEASE='', REQUEST_SDK_BLOB='')
            result = subprocess.run(['bash', '-c', script], env={**env, **changes}, capture_output=True)
            values = dict(line.split('=', 1) for line in output.read_text().splitlines()) if output.exists() else {}
            return result.returncode, values

    def test_push_request_has_explicit_safe_defaults_and_requires_marker_and_branch(self):
        code, values = self.normalize({})
        self.assertEqual(0, code)
        self.assertEqual(dict(source_ref='a'*40, diagnostic='none', validation_only='false',
                              publish_release='false', sdk_blob='cc5663cca21cae8b2acf1f0558b98d3bb574bbb8'), values)
        for changes in ({'HEAD_COMMIT_MESSAGE': 'ordinary receipt update'},
                        {'GITHUB_REF': 'refs/heads/main'}, {'GITHUB_REF': 'refs/tags/example'},
                        {'GITHUB_EVENT_NAME': 'pull_request'}, {'GITHUB_SHA': 'bad-sha'}):
            with self.subTest(changes=changes):
                self.assertNotEqual(0, self.normalize(changes)[0])

    def test_dispatch_requires_source_and_preserves_explicit_boolean_strings(self):
        request = dict(GITHUB_EVENT_NAME='workflow_dispatch', REQUEST_SOURCE_REF='a'*40,
                       REQUEST_DIAGNOSTIC='none', REQUEST_VALIDATION_ONLY='false', REQUEST_PUBLISH_RELEASE='false')
        code, values = self.normalize(request)
        self.assertEqual(0, code)
        self.assertEqual('false', values['validation_only'])
        for changes in ({'REQUEST_SOURCE_REF': ''}, {'REQUEST_SOURCE_REF': 'a\nvalidation_only=true'},
                        {'REQUEST_VALIDATION_ONLY': ''}, {'REQUEST_VALIDATION_ONLY': 'not-bool'}):
            with self.subTest(changes=changes):
                self.assertNotEqual(0, self.normalize({**request, **changes})[0])

    def test_normalized_push_source_still_must_equal_real_checkout(self):
        text=(Path(__file__).resolve().parents[1]/'.github/workflows/build-preview.yml').read_text()
        script=next(s for s in run_scripts(text) if 'source_ref doit désigner le HEAD exact' in s)
        with tempfile.TemporaryDirectory() as directory:
            root=Path(directory)
            (root/'app-ui').mkdir()
            (root/'app-ui/build.gradle.kts').write_text('versionName="synthetic"\nversionCode=1\n')
            subprocess.run(['git','init','--quiet',str(root)],check=True)
            subprocess.run(['git','-C',str(root),'-c','user.name=Synthetic','-c','user.email=test@example.invalid',
                            'commit','--quiet','--allow-empty','-m','synthetic'],check=True)
            actual=subprocess.check_output(['git','-C',str(root),'rev-parse','HEAD'],text=True).strip()
            for source in (actual, 'b'*40):
                code, normalized=self.normalize({'GITHUB_SHA':source})
                self.assertEqual(0,code)
                env={**os.environ,'GITHUB_SHA':source,'SOURCE_REF':normalized['source_ref'],
                     'GITHUB_STEP_SUMMARY':str(root/'summary')}
                result=subprocess.run(['bash','-c',script],cwd=root,env=env,capture_output=True)
                self.assertEqual(0 if source==actual else 1,result.returncode)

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
