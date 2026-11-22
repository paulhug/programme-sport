import copy
import json
import os
from pathlib import Path
import subprocess
import tempfile
import textwrap
import unittest
from unittest.mock import patch
from check_preview_pipeline import inspect, jobs, SIGN_IF, MODULE_TASKS, NORMAL_IF, SMOKE_IF
from preview_test_receipt import validate, export_report, MODULES

ROOT = Path(__file__).resolve().parents[1]


class PreviewPipelineTests(unittest.TestCase):
    def setUp(self):
        self.text = (ROOT / '.github/workflows/build-preview.yml').read_text()

    def reject(self, old, new):
        self.assertIn(old, self.text)
        self.assertTrue(inspect(self.text.replace(old, new)))

    def test_native_push_and_apk_build_have_distinct_non_cancelling_lanes(self):
        group=next(line.strip() for line in self.text.splitlines() if line.strip().startswith('group: preview-'))
        push="github.event_name == 'push' && github.ref == 'refs/heads/codex/convergence-experience-20261102' && contains(github.event.head_commit.message, '[d56-avd-smoke]')"
        expected="group: preview-${{ github.ref }}-${{ (inputs.upgrade_smoke != '' || ("+push+")) && 'upgrade' || 'build' }}"
        self.assertEqual(expected,group,'A native marker push must not queue behind the APK build lane')
        self.assertIn('cancel-in-progress: false',self.text.split('concurrency:',1)[1].split('jobs:',1)[0])

    def test_upgrade_smoke_cannot_enter_build_or_write_scope(self):
        self.reject("if: ${{ " + NORMAL_IF + " }}", "if: ${{ always() }}")
        self.reject('      actions: read', '      actions: write')
        self.reject('run: python3 tools/native-durability/preview_upgrade_smoke.py',
                    'run: ./gradlew :app-ui:assemblePreview')

    def test_current_pipeline(self):
        self.assertEqual([], inspect(self.text))

    def test_six_causal_sdk_classes_gate_the_unchanged_cohort_before_v11(self):
        command = 'python3 tools/ci_sdk_recovery.py --output build/reports/ci/sdk-recovery'
        body = jobs(self.text)['tests']
        self.assertLess(body.index(command), body.index('        id: receipt\n'))
        self.assertLess(body.index('        id: receipt\n'), body.index('python3 tools/ci_v11_regressions.py'))
        for old, new in ((command, 'echo omitted'),
                         ('        id: sdk-recovery\n', '        id: sdk-recovery\n        continue-on-error: true\n'),
                         ('        id: sdk-recovery\n', '        id: sdk-recovery\n        if: false\n'),
                         (command, command+' || true'),
                         ('        id: receipt\n', '        id: receipt\n        if: always()\n'),
                         ('        id: receipt\n', '        id: receipt\n        continue-on-error: true\n')):
            with self.subTest(old=old, new=new):
                self.reject(old, new)
        # Move the same intact phase after the cohort: a present but late gate is invalid.
        start = self.text.index('      - name: Valider les six régressions SDK causales')
        end = self.text.index('      - name: Attester les tests Samsung', start)
        phase = self.text[start:end]
        moved = self.text[:start]+self.text[end:]
        point = moved.index('      - name: Régressions V1.1')
        self.assertTrue(inspect(moved[:point]+phase+moved[point:]))

    def test_push_is_bound_to_one_branch_one_receipt_and_an_explicit_marker(self):
        for old, new in (
            ("branches: ['codex/convergence-experience-20261102']", "branches: ['main']"),
            ("      - 'docs/evidence/private-final/claude-review.json'", "      - 'docs/**'"),
            ("*'[d56-preview-acceptance]'*) ;;", "*) ;;"),
            ('source_ref="$GITHUB_SHA"', 'source_ref=main'),
            ('sdk_blob=cc5663cca21cae8b2acf1f0558b98d3bb574bbb8', 'sdk_blob=unverified'),
            ("validation_only=false", "validation_only=true"),
            ("publish_release=false", "publish_release=true"),
            ("github.event_name == 'workflow_dispatch' &&", "true &&"),
        ):
            with self.subTest(old=old):
                self.reject(old, new)

    def test_push_smoke_cannot_bypass_parser_scope_or_reach_producers(self):
        for old, new in (
            (NORMAL_IF, "inputs.upgrade_smoke == ''"),
            (SMOKE_IF, "${{ always() }}"),
            ('run: python3 tools/native-durability/preview_push_smoke.py', 'run: echo unvalidated'),
            ('SOURCE_REF: ${{ steps.push-request.outputs.source || inputs.source_ref }}', 'SOURCE_REF: ${{ github.sha }}'),
            ('UPGRADE_SMOKE: ${{ steps.push-request.outputs.request || inputs.upgrade_smoke }}', 'UPGRADE_SMOKE: ${{ github.event.head_commit.message }}'),
            ("PUBLISH_RELEASE: ${{ github.event_name == 'push' && 'false' || inputs.publish_release }}", 'PUBLISH_RELEASE: true'),
            ("VALIDATION_ONLY: ${{ github.event_name == 'push' && 'true' || inputs.validation_only }}", 'VALIDATION_ONLY: false'),
            ("DIAGNOSTIC: ${{ github.event_name == 'push' && 'none' || inputs.diagnostic }}", 'DIAGNOSTIC: coach'),
            ("      - 'tools/native-durability/preview_push_smoke.py'", "      - 'tools/**'"),
        ):
            with self.subTest(old=old):
                self.reject(old, new)

    def test_signature_cannot_ignore_any_gate_or_validation_only(self):
        for term in ("needs.preflight.result == 'success'", "needs.lint.result == 'success'",
                     "needs.tests.result == 'success'", "needs.preflight.outputs.validation_only == 'false'",
                     "needs.preflight.outputs.publish_release == 'false'", "needs.preflight.outputs.diagnostic == 'none'"):
            with self.subTest(term=term):
                self.reject(term, 'true')
        self.reject(SIGN_IF, '${{ always() }}')
        self.reject('needs: [preflight, lint, tests]', 'needs: tests')

    def test_explicit_d56_construction_purpose_is_required_before_signing(self):
        self.reject('tools/verify_private_final_review.py --expected-sha "$GITHUB_SHA" --expected-ref "$GITHUB_REF" --purpose d56-preview-acceptance', 'echo no-visa')
        self.reject("if: steps.request.outputs.validation_only == 'false'", 'if: false')

    def test_tests_and_lint_remain_independent(self):
        self.reject('needs: preflight', 'needs: [preflight, lint]')
        self.reject(':app-ui:lintPreview ', ':app-ui:lintDebug ')

    def test_only_the_official_samsung_delta_can_run_after_the_local_full(self):
        for task in MODULE_TASKS:
            if task != ':app-ui:testDebugUnitTest':
                self.assertNotIn(task, self.text)
        for proof in ('app-ui/src/samsungTest/kotlin', 'connectors/src/samsungHealthTest/kotlin',
                      "'-PrequireSamsungSdk=true'", "command.extend(['--tests', selector])",
                      'seen != set(selectors)', "scope='samsung-delta'", "sdkMode='officialSamsung'",
                      "modules={'app-ui': counts}", 'subprocess.run(command, check=True)'):
            with self.subTest(proof=proof):
                self.reject(proof, 'removed-proof')
        self.reject("'--continue'", "'--fail-fast'")
        self.reject("'tools/ci_gradle_watch.py', '--mode', 'samsung-delta'", "'unbounded-command'")

    def test_changed_v11_regressions_are_required_after_sdk_without_replacing_its_evidence(self):
        for proof in ('python3 tools/ci_v11_regressions.py',
                      '--base 3ed8b75733221fbdbcbf584eb6e6795042c47602',
                      '--output build/reports/ci/v11-targeted',
                      '--sdk-xml app-ui/build/test-results/testDebugUnitTest',
                      '--sdk-observation build/reports/ci/samsung-delta/result.json --run'):
            with self.subTest(proof=proof):
                self.reject(proof, 'removed-proof')

    def test_full_evidence_cannot_be_relabelled_as_current_ci(self):
        self.reject("scope='samsung-delta'", "scope='full'")
        self.reject('tools/preview_test_receipt.py import-d56', 'tools/preview_test_receipt.py import')

    def test_samsung_delta_uses_its_explicit_observation_mode(self):
        command = "'tools/ci_gradle_watch.py', '--mode', 'samsung-delta'"
        self.assertIn(command, self.text)
        for mode in ('full', 'diagnostic'):
            with self.subTest(mode=mode):
                self.reject(command, "'tools/ci_gradle_watch.py', '--mode', '" + mode + "'")

    def test_real_workflow_delta_script_checks_samsung_and_the_requested_synthetic_views(self):
        from check_ci_supply_chain import run_scripts
        shell = textwrap.dedent(next(s for s in run_scripts(self.text) if "<<'PY_DELTA'" in s))
        script = shell.split("<<'PY_DELTA'\n", 1)[1].rsplit('\nPY_DELTA', 1)[0]
        for omit_suite, omit_capture, empty_capture, omit_sdk in (
                (False, False, False, False), (True, False, False, False),
                (False, True, False, False), (False, False, True, False), (False, False, False, True)):
            with self.subTest(omit_suite=omit_suite, omit_capture=omit_capture,
                              empty_capture=empty_capture), tempfile.TemporaryDirectory() as directory:
                root = Path(directory)
                for source, name in (('app-ui/src/samsungTest/kotlin', 'FirstTest'),
                                     ('connectors/src/samsungHealthTest/kotlin', 'SecondTest')):
                    if omit_sdk:
                        continue
                    path = root / source / (name + '.kt')
                    path.parent.mkdir(parents=True)
                    path.write_text('package synthetic\nclass ' + name + ' { @Test fun check() {} }\n')
                env = dict(GITHUB_SHA='a'*40, GITHUB_RUN_ID='123', GITHUB_RUN_ATTEMPT='1',
                           GITHUB_OUTPUT=str(root/'output'), D57_CAPTURES_DIR=str(root/'captures'))
                def execute_delta(command, check):
                    self.assertTrue(check)
                    self.assertIn('-PrequireSamsungSdk=true', command)
                    selected = [command[i+1] for i, arg in enumerate(command) if arg == '--tests']
                    self.assertEqual(['synthetic.FirstTest', 'synthetic.SecondTest',
                                      'com.programmesport.adaptive.HealthSyncReadablePageTest',
                                      'com.programmesport.adaptive.DigitalBodySilhouetteTouchJourneyTest',
                                      'com.programmesport.adaptive.OutdoorDepartureRetentionTest',
                                      'com.programmesport.adaptive.OutdoorMap2027JourneyTest',
                                      'com.programmesport.adaptive.HealthSyncVisibleFamiliesTest',
                                      'com.programmesport.adaptive.MapLibreSearchCameraUpdatesTest',
                                      'com.programmesport.adaptive.OutdoorCameraTargetTest',
                                      'com.programmesport.adaptive.NativeMapCameraPresentationTest',
                                      'com.programmesport.adaptive.HealthClosedDiagnosticJourneyTest'], selected)
                    xml = root/'app-ui/build/test-results/testDebugUnitTest'
                    xml.mkdir(parents=True)
                    for name in selected[:1] if omit_suite else selected:
                        (xml/('TEST-'+name+'.xml')).write_text(
                            '<testsuite name="'+name+'" tests="1" failures="0" errors="0" skipped="0"/>')
                    observation = root/'build/reports/ci/samsung-delta/result.json'
                    observation.parent.mkdir(parents=True)
                    observation.write_text('{}')
                    captures = root/'captures'
                    captures.mkdir()
                    for state in ('current', 'late', 'review', 'stopped', 'page'):
                        for theme in ('light', 'dark'):
                            if omit_capture and (state, theme) == ('page', 'dark'):
                                continue
                            (captures/('synthetic-jvm-d57-'+state+'-'+theme+'.png')).write_bytes(
                                b'' if empty_capture and (state, theme) == ('page', 'dark') else
                                b'SYNTHETIC fixture: artifact boundary only, not an image qualification')
                previous = os.getcwd()
                try:
                    os.chdir(root)
                    with patch.dict(os.environ, env), patch.object(subprocess, 'run', side_effect=execute_delta), \
                            patch.object(subprocess, 'check_output', return_value=''):
                        if omit_suite or omit_capture or empty_capture or omit_sdk:
                            with self.assertRaisesRegex(ValueError, 'Missing' if omit_sdk else 'Incomplete'):
                                exec(compile(script, 'workflow-samsung-delta', 'exec'), {})
                        else:
                            exec(compile(script, 'workflow-samsung-delta', 'exec'), {})
                            output = (root/'output').read_text()
                            self.assertTrue(output.endswith('\n'))
                            report = json.loads(output.removeprefix('report='))
                            self.assertEqual('samsung-delta', report['scope'])
                            self.assertEqual('officialSamsung', report['sdkMode'])
                            self.assertEqual(11, report['modules']['app-ui']['tests'])
                            self.assertEqual('a'*40, report['sourceCommit'])
                finally:
                    os.chdir(previous)

    def test_validation_cannot_receive_signing_secret(self):
        self.reject('  lint:\n', '  lint:\n    env:\n      KEY: ${{ secrets.SPORT_PREVIEW_STORE_PASSWORD }}\n')
        self.reject('permissions:\n', 'env:\n  KEY: ${{ secrets.SPORT_PREVIEW_KEYSTORE_BASE64 }}\npermissions:\n')

    def test_provenance_and_sdk_guards_cannot_be_removed(self):
        for old in ('test "$WORKFLOW_SHA" = "$GITHUB_SHA"', 'test "$resolved" = "$GITHUB_SHA"',
                    'tools/check_repository.py --history --output', 'tools/prepare_samsung_ci_sdk.py',
                    'tools/preview_test_receipt.py import-d56'):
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
                self.assertEqual(status=='success','APK de recette D-56 signé et vérifié, réception propriétaire en attente' in summary)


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
