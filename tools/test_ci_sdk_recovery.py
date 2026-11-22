import base64
import json
import os
from pathlib import Path
import re
import subprocess
import tempfile
import unittest
from unittest.mock import patch

from ci_sdk_recovery import CLASSES, TASK, run
from ci_v11_regressions import result_dir


class SdkRecoveryTests(unittest.TestCase):
    def execute(self, change=None, code=0, observation_change=None):
        with tempfile.TemporaryDirectory() as directory:
            output = Path(directory) / 'sdk-recovery'
            identity = dict(sourceCommit='a'*40, runId='123', runAttempt='2')
            def fake(command, check, env):
                self.assertFalse(check)
                self.assertEqual(str(output/'events'), env['SPORT_CI_TEST_EVENT_DIR'])
                self.assertEqual(list(CLASSES), [command[i+1] for i, arg in enumerate(command) if arg=='--tests'])
                self.assertEqual(6, len(CLASSES))
                self.assertTrue(all('*' not in name for name in CLASSES))
                self.assertIn('tools/ci_gradle_watch.py', command)
                self.assertEqual('targeted', command[command.index('--mode')+1])
                for flag in ('-PrequireSamsungSdk=true', '--dependency-verification=strict', '--no-daemon', '--no-build-cache'):
                    self.assertIn(flag, command)
                self.assertNotIn('--continue', command)
                script = (output / 'selection.gradle').read_text()
                self.assertIn('failFast = true', script)
                payload = json.loads(base64.b64decode(re.search(r"decode\('([^']+)'\)", script)[1]))
                self.assertEqual({TASK}, set(payload))
                self.assertEqual(list(CLASSES), payload[TASK]['classes'])
                self.assertEqual(str(result_dir(output, TASK)), payload[TASK]['xml'])
                xml = result_dir(output, TASK)
                xml.mkdir(parents=True)
                for name in CLASSES:
                    (xml / ('TEST-'+name+'.xml')).write_text(
                        '<testsuite name="'+name+'" tests="1" failures="0" errors="0" skipped="0">'
                        '<testcase name="synthetic" classname="'+name+'"/></testsuite>')
                if change:
                    change(xml)
                observed = dict(identity, scope='targeted', exitCode=code, cause='success' if code==0 else 'test-failure',
                                interruption=None, unfinishedTests=[])
                observed.update(observation_change or {})
                path = output / 'observation/result.json'
                path.parent.mkdir()
                path.write_text(json.dumps(observed))
                return subprocess.CompletedProcess(command, code)
            with patch.dict(os.environ, dict(GITHUB_SHA=identity['sourceCommit'], GITHUB_RUN_ID='123', GITHUB_RUN_ATTEMPT='2')):
                with patch('ci_sdk_recovery.subprocess.run', side_effect=fake) as runner:
                    status = run(output)
            return status, json.loads((output / 'receipt.json').read_text()), runner.call_count

    def test_exact_six_classes_bounded_command_and_isolated_xml(self):
        self.assertEqual(tuple('com.programmesport.adaptive.'+name for name in (
            'HealthConnectDailyAggregationJourneyTest','HealthConnectDensePaginationTest',
            'HealthConnectHistoryRevocationTest','HealthSessionJourneyTest',
            'SamsungNavigationJourneyTest','SamsungUpgradeJourneyTest')), CLASSES)
        status, receipt, calls = self.execute()
        self.assertEqual((0, True, 1), (status, receipt['gateComplete'], calls))
        self.assertEqual(set(CLASSES), set(receipt['suites']))
        self.assertEqual('sdk-recovery', receipt['scope'])
        self.assertEqual(('a'*40, '123', '2'), tuple(receipt[k] for k in ('sourceCommit','runId','runAttempt')))

    def test_every_expected_suite_is_required(self):
        for name in CLASSES:
            with self.subTest(name=name):
                status, receipt, _ = self.execute(lambda xml: (xml/('TEST-'+name+'.xml')).unlink())
                self.assertEqual(1, status)
                self.assertFalse(receipt['gateComplete'])

    def test_failure_error_skip_and_empty_testcase_cannot_attest(self):
        for element in ('failure', 'error', 'skipped', 'empty'):
            def corrupt(xml):
                path = xml/('TEST-'+CLASSES[0]+'.xml')
                value = path.read_text()
                value = value.replace('/></testsuite>', '><'+element+'/></testcase></testsuite>') if element!='empty' else re.sub(r'<testcase[^>]*/>', '', value)
                path.write_text(value)
            with self.subTest(element=element):
                self.assertEqual(1, self.execute(corrupt)[0])

    def test_unexpected_and_duplicate_suites_are_rejected(self):
        for duplicate in (False, True):
            def extra(xml):
                text = (xml/('TEST-'+CLASSES[0]+'.xml')).read_text()
                (xml/'TEST-extra.xml').write_text(text if duplicate else text.replace(CLASSES[0], 'synthetic.Extra'))
            with self.subTest(duplicate=duplicate):
                self.assertEqual(1, self.execute(extra)[0])

    def replay(self, second_code):
        with tempfile.TemporaryDirectory() as directory:
            output = Path(directory) / 'sdk-recovery'
            identity = dict(sourceCommit='a'*40, runId='123', runAttempt='2')
            calls = []
            def suite(xml, name, failed):
                xml.mkdir(parents=True, exist_ok=True)
                (xml / ('TEST-'+name+'.xml')).write_text(
                    '<testsuite name="'+name+'" tests="1" failures="'+('1' if failed else '0')+'" errors="0" skipped="0">'
                    '<testcase name="synthetic" classname="'+name+'">'+('<failure message="load"/>' if failed else '')+'</testcase></testsuite>')
            def fake(command, check, env):
                calls.append(command)
                retry = len(calls) == 2
                base = output / 'isolated-retry' if retry else output
                names = [command[i+1] for i, arg in enumerate(command) if arg == '--tests']
                for name in names:
                    suite(result_dir(base, TASK), name, (name == CLASSES[0]) and (not retry or second_code != 0))
                code = second_code if retry else 1
                path = base / 'observation/result.json'
                path.parent.mkdir(parents=True)
                path.write_text(json.dumps(dict(identity, scope='targeted', exitCode=code,
                    cause='success' if code == 0 else 'test-failure', interruption=None, unfinishedTests=[])))
                return subprocess.CompletedProcess(command, code)
            with patch.dict(os.environ, dict(GITHUB_SHA=identity['sourceCommit'], GITHUB_RUN_ID='123', GITHUB_RUN_ATTEMPT='2')):
                with patch('ci_sdk_recovery.subprocess.run', side_effect=fake):
                    status = run(output)
            if len(calls) == 2:
                self.assertIn('forkEvery = 1L', (output / 'isolated-retry' / 'selection.gradle').read_text())
                self.assertIn('failFast = true', (output / 'isolated-retry' / 'selection.gradle').read_text())
                self.assertEqual([CLASSES[0]], [calls[1][i+1] for i, a in enumerate(calls[1]) if a == '--tests'])
            return status, json.loads((output / 'receipt.json').read_text()), len(calls)

    def test_a_load_failure_is_replayed_once_alone_and_must_pass(self):
        status, receipt, calls = self.replay(0)
        self.assertEqual((0, True, 2), (status, receipt['gateComplete'], calls))
        self.assertEqual({TASK: [CLASSES[0]]}, receipt['firstAttemptFailures'])
        self.assertEqual(1, receipt['observation']['exitCode'])

    def test_a_suite_failing_twice_stays_red(self):
        status, receipt, calls = self.replay(1)
        self.assertEqual((1, False, 2), (status, receipt['gateComplete'], calls))

    def test_failed_process_never_passes_even_with_green_xml_and_preserves_observation(self):
        status, receipt, calls = self.execute(code=1)
        self.assertEqual((1, False, 1), (status, receipt['gateComplete'], calls))
        self.assertEqual(1, receipt['observation']['exitCode'])

    def test_other_sha_run_attempt_and_interrupted_observer_cannot_attest(self):
        for change in ({'sourceCommit':'b'*40}, {'runId':'124'}, {'runAttempt':'1'},
                       {'scope':'full'}, {'cause':'test-failure'}, {'interruption':'deadline'},
                       {'unfinishedTests':[{'test':'synthetic'}]}, {'exitCode':1}):
            with self.subTest(change=change):
                self.assertEqual(1, self.execute(observation_change=change)[0])

    def test_old_directory_is_never_reused(self):
        with tempfile.TemporaryDirectory() as directory, patch('ci_sdk_recovery.subprocess.run') as runner:
            path = Path(directory)/'old'; path.mkdir()
            (path/'receipt.json').write_text('old evidence')
            with self.assertRaises(FileExistsError):
                run(path)
            runner.assert_not_called()
            self.assertEqual('old evidence', (path/'receipt.json').read_text())

    def test_missing_identity_never_starts_gradle(self):
        with tempfile.TemporaryDirectory() as directory, patch.dict(os.environ, {}, clear=True), patch('ci_sdk_recovery.subprocess.run') as runner:
            path = Path(directory)/'new'
            self.assertEqual(1, run(path))
            runner.assert_not_called()
            self.assertFalse(json.loads((path/'receipt.json').read_text())['gateComplete'])

    def test_missing_observation_keeps_failure_receipt_without_exception_message(self):
        with tempfile.TemporaryDirectory() as directory, patch.dict(os.environ, dict(GITHUB_SHA='a'*40, GITHUB_RUN_ID='1', GITHUB_RUN_ATTEMPT='1')):
            with patch('ci_sdk_recovery.subprocess.run', return_value=subprocess.CompletedProcess([], 1)):
                path=Path(directory)/'new'
                self.assertEqual(1, run(path))
                receipt=json.loads((path/'receipt.json').read_text())
                self.assertEqual('FileNotFoundError', receipt['failureType'])
                self.assertFalse(receipt['gateComplete'])

    def test_changed_init_contract_cannot_silently_drop_fail_fast(self):
        with tempfile.TemporaryDirectory() as directory, patch.dict(os.environ, dict(GITHUB_SHA='a'*40, GITHUB_RUN_ID='1', GITHUB_RUN_ATTEMPT='1')):
            with patch('ci_sdk_recovery.init_script', return_value='changed hook'), patch('ci_sdk_recovery.subprocess.run') as runner:
                path=Path(directory)/'new'
                self.assertEqual(1, run(path))
                runner.assert_not_called()

    def test_events_override_preserves_observer_default_for_all_other_phases(self):
        script=(Path(__file__).resolve().parent/'ci-test-observer.gradle').read_text()
        self.assertIn("System.getenv('SPORT_CI_TEST_EVENT_DIR') ?: 'build/reports/ci/events'", script)
        self.assertIn('gradle.rootProject.file(eventPath)', script)
        self.assertIn('ignoreFailures = false', script)


if __name__=='__main__':
    unittest.main()
