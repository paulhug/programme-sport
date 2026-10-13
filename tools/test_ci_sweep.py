import json
import os
from pathlib import Path
import subprocess
import tempfile
import unittest
from unittest.mock import patch
from ci_sweep_report import collect
from check_preview_pipeline import inspect, jobs, MODULE_TASKS
from preview_test_receipt import validate, export_report, MODULES
import test_ci_gradle_watch as watch_tests
from test_ci_gradle_watch import event

ROOT = Path(__file__).resolve().parents[1]


class SweepTests(unittest.TestCase):
    def test_failures_do_not_start_fail_fast_stop_timer(self):
        result, report, journal, _ = watch_tests.WatchTests().run_process([
            event('end', result='FAILURE', exceptions=['AssertionError']),
            event('end', result='FAILURE', exceptions=['IllegalStateException']),
        ], sleep=0.4, mode='sweep', code=1)
        self.assertEqual(1, result.returncode)
        self.assertIsNone(report['interruption'])
        self.assertEqual('sweep', report['scope'])
        self.assertFalse(report['gateComplete'])
        self.assertEqual(2, len(journal.splitlines()))
        self.assertGreaterEqual(report['elapsedSeconds'], 0.4)

    def test_sweep_still_stops_real_hang_after_ordinary_failure(self):
        _, report, _, _ = watch_tests.WatchTests().run_process([
            event('end', result='FAILURE', exceptions=['AssertionError']), event('start')
        ], sleep=10, stall=0.3, mode='sweep')
        self.assertEqual('active-test-deadline', report['interruption'])
        self.assertEqual(1, len(report['unfinishedTests']))

    def test_sweep_still_has_total_budget(self):
        _, report, _, _ = watch_tests.WatchTests().run_process([], sleep=10, budget=0.2, mode='sweep')
        self.assertEqual('command-timeout', report['cause'])

    def test_inventory_preserves_multiple_failures_xml_and_unfinished(self):
        with tempfile.TemporaryDirectory() as tmp:
            root=Path(tmp); output=root/'build/reports/ci/sweep';output.mkdir(parents=True)
            events=[dict(kind='task-start',task=':app-ui:testDebugUnitTest')]
            for test in ('AudioTest#a', 'HealthTest#b'):
                events += [dict(kind='start',task=':app-ui:testDebugUnitTest',test=test),
                    dict(kind='end',task=':app-ui:testDebugUnitTest',test=test,result='FAILURE',details=[{'message':'detail'}])]
            events += [dict(kind='start',task=':app-ui:testDebugUnitTest',test='Hung#c')]
            (output/'events.jsonl').write_text('\n'.join(map(json.dumps,events)))
            xml=root/'app-ui/build/test-results/testDebugUnitTest';xml.mkdir(parents=True)
            (xml/'TEST-Audio.xml').write_text('<testsuite><testcase classname="AudioTest" name="a"><failure type="AssertionError" message="actual != expected">trace</failure></testcase></testsuite>')
            (xml/'TEST-broken.xml').write_text('<testsuite>')
            report=collect(root)
            self.assertEqual(2,report['observedExecuted'])
            self.assertEqual(2,len(report['failures']))
            self.assertEqual(1,len(report['unfinishedTests']))
            self.assertEqual(8,len(report['modulesWithoutTaskStart']))
            self.assertEqual('trace',report['failures'][0]['junit'][0]['stack'])
            self.assertTrue(report['evidenceIssues'])
            self.assertFalse(report['gateComplete'])

    def test_sweep_cannot_supply_delivery_receipt(self):
        env=dict(GITHUB_SHA='a'*40,GITHUB_RUN_ID='1',GITHUB_RUN_ATTEMPT='1')
        data=dict(sourceCommit='a'*40,sourceDirty=False,tests=9,modules={m:dict(tests=1,failures=0,errors=0,skipped=0) for m in MODULES})
        receipt=json.loads(export_report(data,env));receipt['scope']='sweep'
        with self.assertRaises(ValueError): validate(receipt,env)

    def test_workflow_sweep_is_separate_and_complete(self):
        text=(ROOT/'.github/workflows/build-preview.yml').read_text()
        self.assertEqual([],inspect(text))
        for old,new in (('--continue',''),('--mode sweep','--mode full'),
                        ("always() && inputs.diagnostic == 'sweep'",'success()')):
            self.assertTrue(inspect(text.replace(old,new)))
        j=jobs(text)
        self.assertNotIn('--continue',j['tests'])
        self.assertNotIn('secrets.SPORT_PREVIEW',j['diagnostic'])
        for task in MODULE_TASKS:self.assertIn(task,j['diagnostic'])
        script=(ROOT/'tools/ci-test-observer.gradle').read_text()
        self.assertIn("if (mode == 'sweep') {\n                failFast = false",script)
        self.assertIn('ignoreFailures = false',script)

    def test_candidate_guard_rejects_product_delta_and_stale_parent(self):
        from check_ci_supply_chain import run_scripts
        text=(ROOT/'.github/workflows/build-preview.yml').read_text()
        script=next(s for s in run_scripts(text) if 'git diff --name-only' in s)
        with tempfile.TemporaryDirectory() as tmp:
            root=Path(tmp)
            def git(*args):
                return subprocess.check_output(['git', '-c', 'user.name=CI Test', '-c', 'user.email=ci@example.invalid', *args], cwd=tmp, stderr=subprocess.DEVNULL, text=True).strip()
            git('init');(root/'seed').write_text('base');git('add','.');git('commit','-m','base')
            base=git('rev-parse','HEAD')
            ref='refs/remotes/origin/chatgpt/samsung-health-android-043'
            git('update-ref',ref,base)
            (root/'tools').mkdir();(root/'tools/ci_gradle_watch.py').write_text('instrumentation')
            git('add','.');git('commit','-m','CI only')
            env=dict(os.environ,GITHUB_REF='refs/heads/work/samsung-diagnostic-sweep-candidate-20261013',GITHUB_STEP_SUMMARY=tmp+'/summary')
            def run():return subprocess.run(['bash','-c',script],cwd=tmp,env=env,capture_output=True).returncode
            self.assertEqual(0,run())
            (root/'product.kt').write_text('forbidden');git('add','product.kt');git('commit','--amend','--no-edit')
            self.assertNotEqual(0,run())
            git('update-ref',ref,git('rev-parse','HEAD'))
            self.assertNotEqual(0,run())

    def test_dispatch_sweep_on_work_never_allows_signing(self):
        from check_ci_supply_chain import run_scripts
        text=(ROOT/'.github/workflows/build-preview.yml').read_text()
        script=next(s for s in run_scripts(text) if 'Release interdite' in s)
        env=dict(os.environ,GITHUB_REF='refs/heads/work/samsung-diagnostic-sweep-20261013',
            SOURCE_REF='a'*40,DIAGNOSTIC='sweep',VALIDATION_ONLY='true',PUBLISH_RELEASE='false')
        for change,expected in (({},0),({'VALIDATION_ONLY':'false'},1),({'PUBLISH_RELEASE':'true'},1),({'DIAGNOSTIC':'none'},1)):
            result=subprocess.run(['bash','-c',script],env={**env,**change},capture_output=True)
            self.assertEqual(expected,result.returncode)


if __name__ == '__main__': unittest.main()
