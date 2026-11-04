import copy
import json
import os
from pathlib import Path
import subprocess
import tempfile
import unittest
from check_preview_pipeline import inspect, jobs, SIGN_IF, MODULE_TASKS
from preview_test_receipt import validate, export_report, MODULES

ROOT = Path(__file__).resolve().parents[1]


class PreviewPipelineTests(unittest.TestCase):
    def setUp(self):
        self.text = (ROOT / '.github/workflows/build-preview.yml').read_text()

    def reject(self, old, new):
        self.assertIn(old, self.text)
        self.assertTrue(inspect(self.text.replace(old, new)))

    def test_current_pipeline(self):
        self.assertEqual([], inspect(self.text))

    def test_signature_cannot_ignore_any_gate_or_validation_only(self):
        for term in ("needs.preflight.result == 'success'", "needs.lint.result == 'success'",
                     "needs.tests.result == 'success'", 'inputs.validation_only == false',
                     'inputs.publish_release == false', "inputs.diagnostic == 'none'"):
            with self.subTest(term=term):
                self.reject(term, 'true')
        self.reject(SIGN_IF, '${{ always() }}')
        self.reject('needs: [preflight, lint, tests]', 'needs: tests')

    def test_final_visa_is_required_before_signing(self):
        self.reject('tools/verify_private_final_review.py --expected-sha "$GITHUB_SHA" --expected-ref "$GITHUB_REF"', 'echo no-visa')
        self.reject('if: inputs.validation_only == false', 'if: false')

    def test_tests_and_lint_remain_independent(self):
        self.reject('needs: preflight', 'needs: [preflight, lint]')
        self.reject(':app-ui:lintPreview ', ':app-ui:lintDebug ')

    def test_each_module_is_required(self):
        for task in MODULE_TASKS:
            with self.subTest(task=task):
                self.reject(task, ':placeholder:test')
        self.reject('--continue ', '')

    def test_full_export_opt_ins_cannot_be_missing_or_disabled(self):
        for key, value in (('CANDIDATE3D_DIR', '${{ runner.temp }}/preview-synthetic-review/candidate3d'),
                           ('EMPTY_TOUR', "'1'"), ('GRID_TOUR', "'1'")):
            with self.subTest(key=key):
                self.reject('          ' + key + ': ' + value + '\n', '')
                self.reject('          ' + key + ': ' + value, '          ' + key + ': disabled')
        # Moving the opt-ins to another step/job is insufficient.
        self.reject('      - name: Gate complet V2, Run52 et non-régressions', '      - name: Unrelated step')

    def test_full_review_exports_must_remain_in_existing_artifact(self):
        for path in ('app-ui/build/screenshots/empty-*', 'app-ui/build/screenshots/grid/**',
                     '${{ runner.temp }}/preview-synthetic-review/candidate3d/**'):
            with self.subTest(path=path):
                self.reject('            ' + path + '\n', '')

    def test_validation_cannot_receive_signing_secret(self):
        self.reject('  lint:\n', '  lint:\n    env:\n      KEY: ${{ secrets.SPORT_PREVIEW_STORE_PASSWORD }}\n')
        self.reject('permissions:\n', 'env:\n  KEY: ${{ secrets.SPORT_PREVIEW_KEYSTORE_BASE64 }}\npermissions:\n')

    def test_provenance_and_sdk_guards_cannot_be_removed(self):
        for old in ('test "$WORKFLOW_SHA" = "$GITHUB_SHA"', 'test "$resolved" = "$GITHUB_SHA"',
                    'tools/check_repository.py --history --output', 'tools/prepare_samsung_ci_sdk.py',
                    'tools/preview_test_receipt.py import'):
            with self.subTest(guard=old):
                self.reject(old, 'echo removed')

    def test_bash_syntax_every_run_block(self):
        from check_ci_supply_chain import run_scripts
        for script in run_scripts(self.text):
            result = subprocess.run(['bash', '-n'], input=script, text=True, capture_output=True)
            self.assertEqual(0, result.returncode, result.stderr)

    def test_dispatch_guard_rejects_wrong_branch_and_release(self):
        from check_ci_supply_chain import run_scripts
        script = next(s for s in run_scripts(self.text) if 'Release interdite' in s)
        baseline = dict(os.environ, GITHUB_REF='refs/heads/codex/convergence-experience-20261102',
                        SOURCE_REF='a'*40, PUBLISH_RELEASE='false',DIAGNOSTIC='none',VALIDATION_ONLY='true')
        for changes, expected in (({},0), ({'PUBLISH_RELEASE':'true'},1),
                                  ({'GITHUB_REF':'refs/heads/codex/studio-coach-20261020'},1),
                                  ({'GITHUB_REF':'refs/heads/chatgpt/samsung-health-integration-043'},1),
                                  ({'GITHUB_REF':'refs/heads/chatgpt/samsung-health-android-043'},1), ({'SOURCE_REF':''},1)):
            result = subprocess.run(['bash','-c',script], env={**baseline,**changes}, capture_output=True)
            self.assertEqual(expected,result.returncode)

    def test_summary_never_claims_delivery_for_failed_or_skipped_build(self):
        from check_ci_supply_chain import run_scripts
        script = next(s for s in run_scripts(self.text) if '| Contrôle | Résultat |' in s)
        for status in ('failure','skipped','cancelled','success'):
            with tempfile.TemporaryDirectory() as d:
                env = dict(os.environ, GITHUB_STEP_SUMMARY=d+'/summary', PREFLIGHT='success',
                           LINT='success',TESTS='success',DELIVERY=status,VALIDATION_ONLY='false',DIAGNOSTIC_MODE='none',DIAGNOSTIC_RESULT='skipped')
                subprocess.run(['bash','-c',script],env=env,check=True)
                summary=Path(d+'/summary').read_text()
                self.assertEqual(status=='success','APK signé et vérifié livré' in summary)


class ReceiptTests(unittest.TestCase):
    def setUp(self):
        self.env={'GITHUB_SHA':'a'*40,'GITHUB_RUN_ID':'123','GITHUB_RUN_ATTEMPT':'2'}
        self.data={'sourceCommit':'a'*40,'sourceDirty':False,'tests':len(MODULES),'evidence':'synthetic',
                   'modules':{m:dict(tests=1,failures=0,errors=0,skipped=0) for m in MODULES}}

    def test_roundtrip_and_compact_output(self):
        raw=export_report(self.data,self.env)
        self.assertNotIn('\n',raw)
        self.assertLess(len(raw),8192)
        validate(json.loads(raw),self.env)

    def test_wrong_sha_run_or_attempt(self):
        data=json.loads(export_report(self.data,self.env))
        for key in ('sourceCommit','runId','runAttempt'):
            changed=copy.deepcopy(data);changed[key]='wrong'
            with self.subTest(key=key),self.assertRaises(ValueError): validate(changed,self.env)

    def test_absent_failed_skipped_zero_and_invalid_counts(self):
        data=json.loads(export_report(self.data,self.env))
        for key,value in (('tests',0),('failures',1),('errors',1),('skipped',1),('tests',True),('tests',-1)):
            changed=copy.deepcopy(data);changed['modules']['app-ui'][key]=value
            with self.subTest(key=key,value=value),self.assertRaises(ValueError): validate(changed,self.env)
        del data['modules']['app-ui']
        with self.assertRaises(ValueError): validate(data,self.env)

    def test_dirty_or_inconsistent_report(self):
        for key,value in (('sourceDirty',True),('tests',123)):
            data=copy.deepcopy(self.data);data[key]=value
            with self.assertRaises(ValueError): export_report(data,self.env)

    def test_missing_receipt_fails_closed_before_signing(self):
        result=subprocess.run(['python3',str(ROOT/'tools/preview_test_receipt.py'),'import'],
                              env={**os.environ,**self.env,'TEST_REPORT':''},capture_output=True)
        self.assertNotEqual(0,result.returncode)


if __name__ == '__main__': unittest.main()
