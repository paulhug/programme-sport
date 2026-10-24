import json
import os
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest
from ci_gradle_watch import Evidence
from check_preview_pipeline import inspect
from preview_test_receipt import validate, export_report, MODULES

ROOT = Path(__file__).resolve().parents[1]
WATCH = ROOT/'tools/ci_gradle_watch.py'


def event(kind, **kwargs):
    return 'CI_TEST_EVENT ' + json.dumps(dict(kind=kind, task=':app-ui:testDebugUnitTest', test='Synthetic#case', **kwargs))


class WatchTests(unittest.TestCase):
    def run_process(self, lines, sleep=0, code=0, budget=2, stall=1, mode='diagnostic', delay=0):
        with tempfile.TemporaryDirectory() as directory:
            child='import time,sys\n' + ''.join('print('+repr(line)+',flush=True)\n'+f'time.sleep({delay})\n' for line in lines)
            child+=f'time.sleep({sleep});sys.exit({code})\n'
            # Separate interpreter exercises actual process-group signals and pipe draining.
            driver=('import sys;sys.path.insert(0,'+repr(str(ROOT/'tools'))+');'
                    'from ci_gradle_watch import monitor;'
                    'sys.exit(monitor('+repr([sys.executable,'-u','-c',child])+','+repr(directory)+','+repr(mode)+
                    f',budget={budget},stall={stall},failure_grace=0.15,term_grace=0.15))')
            result=subprocess.run([sys.executable,'-c',driver],capture_output=True,timeout=5)
            report=json.loads(Path(directory,'result.json').read_text())
            journal=Path(directory,'events.jsonl').read_text()
            log=Path(directory,'gradle.log').read_text()
            return result,report,journal,log

    def test_first_failure_then_hung_worker_stops_quickly(self):
        lines=[event('start'),event('end',result='FAILURE',exceptions=['java.lang.AssertionError'])]
        result,report,journal,log=self.run_process(lines,sleep=10)
        self.assertNotEqual(0,result.returncode)
        self.assertEqual('assertion-failure',report['cause'])
        self.assertEqual('failed-test-stop-deadline',report['interruption'])
        self.assertLess(report['elapsedSeconds'],2)
        self.assertIn('Synthetic#case',journal)
        self.assertIn('FAILURE',log)
        self.assertFalse(report['gateComplete'])

    def test_active_test_stall_is_not_an_assertion(self):
        result,report,_,_=self.run_process([event('start')],sleep=10,stall=0.15)
        self.assertEqual('test-stalled',report['cause'])
        self.assertEqual('Synthetic#case',report['unfinishedTests'][0]['test'])
        self.assertNotEqual(0,result.returncode)

    def test_total_budget_before_tests(self):
        _,report,_,_=self.run_process(['> Task :app-ui:compileDebugKotlin'],sleep=10,budget=0.15)
        self.assertEqual('command-timeout',report['cause'])
        self.assertEqual(':app-ui:compileDebugKotlin',report['lastTask'])

    def test_task_timeout_hung_shutdown(self):
        _,report,_,_=self.run_process(['> Task :app-ui:testDebugUnitTest','Timeout has been exceeded'],sleep=10)
        self.assertEqual('task-timeout',report['cause'])
        self.assertEqual('task-timeout-stop-deadline',report['interruption'])

    def test_compose_timeout_is_not_assertion(self):
        _,report,_,_=self.run_process([event('end',result='FAILURE',exceptions=['androidx.compose.ui.test.ComposeTimeoutException'])],code=1)
        self.assertEqual('test-timeout',report['cause'])

    def test_compile_and_lint_failures_distinct(self):
        for mode,task,cause in (('full',':app-ui:compileDebugKotlin','compilation-failure'),
                                ('lint',':app-ui:lintPreview','lint-failure')):
            with self.subTest(mode=mode):
                _,report,_,_=self.run_process(['> Task '+task+' FAILED'],code=1,mode=mode)
                self.assertEqual(cause,report['cause'])

    def test_success_preserves_all_completed_tests_and_does_not_attest_gate(self):
        result,report,journal,_=self.run_process([event('start'),event('end',result='SUCCESS',exceptions=[])])
        self.assertEqual(0,result.returncode)
        self.assertEqual('success',report['cause'])
        self.assertEqual([],report['unfinishedTests'])
        self.assertEqual(2,len(journal.splitlines()))
        self.assertFalse(report['gateComplete'])

    def test_zero_exit_with_unfinished_test_is_not_success(self):
        result,report,_,_=self.run_process([event('start')])
        self.assertNotEqual(0,result.returncode)
        self.assertEqual('incomplete-test-evidence',report['cause'])

    def test_failure_event_cannot_be_hidden_by_zero_exit(self):
        # The full gate must reach a later failing case beyond diagnostic's grace,
        # and still reject the process even if its exit code falsely claims success.
        later=lambda line: line.replace('Synthetic#case','Synthetic#later')
        result,report,journal,_=self.run_process([
            event('start'),event('end',result='FAILURE',exceptions=['Exception']),
            later(event('start')),later(event('end',result='FAILURE',exceptions=['Exception'])),
        ],mode='full',delay=0.1)
        self.assertEqual(1,result.returncode)
        self.assertEqual('test-failure',report['cause'])
        self.assertIsNone(report['interruption'])
        self.assertEqual([],report['unfinishedTests'])
        self.assertEqual(4,len(journal.splitlines()))
        self.assertEqual(2,sum(json.loads(line).get('result')=='FAILURE' for line in journal.splitlines()))


class DiagnosticPolicyTests(unittest.TestCase):
    def setUp(self):
        self.text=(ROOT/'.github/workflows/build-preview.yml').read_text()

    def test_no_diagnostic_receipt_or_filtered_full_gate(self):
        for old,new in (('--mode diagnostic','--mode full'),
                        ("inputs.diagnostic == 'none'",'true'),
                        ('-I tools/ci-test-observer.gradle',''),
                        ('      - name: Attester les tests', '      - run: ./gradlew :app-ui:testDebugUnitTest --tests anything\n      - name: Attester les tests')):
            with self.subTest(old=old): self.assertTrue(inspect(self.text.replace(old,new)))

    def test_observer_policy_is_ci_only_and_keeps_assertions(self):
        script=(ROOT/'tools/ci-test-observer.gradle').read_text()
        for required in ("failFast = (mode == 'diagnostic')",'ignoreFailures = false','Duration.ofMinutes(3)',
                         'beforeTest', 'afterTest', "'build/reports/ci/events'",'projectsEvaluated'):
            self.assertIn(required,script)
        for forbidden in ('exclude ', 'setIncludes', 'enableAssertions = false', 'dryRun = true'):
            self.assertNotIn(forbidden,script)

    def test_diagnostic_on_work_branch_requires_validation_only(self):
        from check_ci_supply_chain import run_scripts
        script=next(s for s in run_scripts(self.text) if 'Release interdite' in s)
        env=dict(os.environ,GITHUB_REF='refs/heads/work/samsung-preview-prevalidation-20261013',
                 SOURCE_REF='a'*40,PUBLISH_RELEASE='false',VALIDATION_ONLY='true',DIAGNOSTIC='both')
        for changes,expected in (({},0),({'VALIDATION_ONLY':'false'},1),({'DIAGNOSTIC':'none'},1),
                                  ({'GITHUB_REF':'refs/heads/main'},1),({'DIAGNOSTIC':'arbitrary'},1)):
            result=subprocess.run(['bash','-c',script],env={**env,**changes},capture_output=True)
            self.assertEqual(expected,result.returncode)

    def test_diagnostic_receipt_rejected_even_with_nine_fake_module_totals(self):
        env=dict(GITHUB_SHA='a'*40,GITHUB_RUN_ID='1',GITHUB_RUN_ATTEMPT='1')
        data=dict(sourceCommit='a'*40,sourceDirty=False,tests=9,modules={
            m:dict(tests=1,failures=0,errors=0,skipped=0) for m in MODULES})
        receipt=json.loads(export_report(data,env));receipt['scope']='diagnostic'
        with self.assertRaises(ValueError): validate(receipt,env)

    def test_diagnostic_observation_cannot_export_full_receipt(self):
        with tempfile.TemporaryDirectory() as d:
            root=Path(d)
            (root/'build/reports/ci/full').mkdir(parents=True)
            (root/'build/reports/ci/full/result.json').write_text(json.dumps({
                'scope':'diagnostic','cause':'success','exitCode':0,'interruption':None,
                'unfinishedTests':[],'firstFailure':None}))
            result=subprocess.run([sys.executable,str(ROOT/'tools/preview_test_receipt.py'),'export'],cwd=d,capture_output=True)
            self.assertNotEqual(0,result.returncode)

    def test_missing_full_observation_cannot_export_receipt(self):
        with tempfile.TemporaryDirectory() as d:
            result=subprocess.run([sys.executable,str(ROOT/'tools/preview_test_receipt.py'),'export'],cwd=d,capture_output=True)
            self.assertNotEqual(0,result.returncode)


if __name__=='__main__': unittest.main()
