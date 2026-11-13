import copy
import json
import os
from pathlib import Path
from unittest.mock import patch
import subprocess
import sys
import tempfile
import unittest
from ci_gradle_watch import Evidence
from check_preview_pipeline import inspect
from preview_test_receipt import validate, export_report, MODULES
import preview_test_receipt as receipts

ROOT = Path(__file__).resolve().parents[1]
WATCH = ROOT/'tools/ci_gradle_watch.py'


def event(kind, **kwargs):
    return 'CI_TEST_EVENT ' + json.dumps(dict(kind=kind, task=':app-ui:testDebugUnitTest', test='Synthetic#case', **kwargs))


class WatchTests(unittest.TestCase):
    def test_targeted_collects_later_failures_and_never_attests_full(self):
        later=lambda line: line.replace('Synthetic#case','Synthetic#later')
        _,report,journal,_=self.run_process([
            event('start'),event('end',result='FAILURE',exceptions=['Exception']),
            later(event('start')),later(event('end',result='SUCCESS',exceptions=[]))],
            mode='targeted',delay=0.1)
        self.assertEqual('targeted',report['scope'])
        self.assertFalse(report['gateComplete'])
        self.assertIsNone(report['interruption'])
        self.assertEqual(4,len(journal.splitlines()))
        import ci_gradle_watch
        with patch.object(sys,'argv',['watch','--mode','targeted','--output','SYNTHETIC','--','synthetic']), \
                patch.object(ci_gradle_watch,'monitor',return_value=0) as monitored:
            self.assertEqual(0,ci_gradle_watch.main())
            self.assertEqual(3600,monitored.call_args.kwargs['budget'])
            self.assertEqual(300,monitored.call_args.kwargs['stall'])
        self.assertIn("'targeted'",(ROOT/'tools/ci-test-observer.gradle').read_text())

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


    def test_samsung_delta_has_its_own_scope_and_collects_later_failures(self):
        later=lambda line: line.replace('Synthetic#case','Synthetic#later')
        _,report,journal,_=self.run_process([
            event('start'),event('end',result='FAILURE',exceptions=['Exception']),
            later(event('start')),later(event('end',result='FAILURE',exceptions=['Exception']))],
            mode='samsung-delta',delay=0.1)
        self.assertEqual('samsung-delta',report['scope'])
        self.assertIsNone(report['interruption'])
        self.assertEqual(4,len(journal.splitlines()))
        import ci_gradle_watch
        with patch.object(sys,'argv',['watch','--mode','samsung-delta','--output','SYNTHETIC','--','synthetic']), \
                patch.object(ci_gradle_watch,'monitor',return_value=0) as monitored:
            self.assertEqual(0,ci_gradle_watch.main())
            self.assertEqual(3600,monitored.call_args.kwargs['budget'])
            self.assertEqual(300,monitored.call_args.kwargs['stall'])
        self.assertIn("'samsung-delta'",(ROOT/'tools/ci-test-observer.gradle').read_text())


class DiagnosticPolicyTests(unittest.TestCase):
    def setUp(self):
        self.text=(ROOT/'.github/workflows/build-preview.yml').read_text()

    def test_no_diagnostic_receipt_or_filtered_full_gate(self):
        for old,new in (('--mode diagnostic','--mode full'),
                        ("needs.preflight.outputs.diagnostic == 'none'",'true'),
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


class D56ReceiptReuseTests(unittest.TestCase):
    def setUp(self):
        self.env={'GITHUB_SHA':'b'*40,'GITHUB_RUN_ID':'123','GITHUB_RUN_ATTEMPT':'2'}
        observed={'scope':'full','cause':'success','exitCode':0,'interruption':None,
                  'unfinishedTests':[],'firstFailure':None,'sourceCommit':None,'runId':None,'runAttempt':None}
        self.full={'origin':'local','scope':'full','sourceCommit':'a'*40,'sourceDirty':False,
                   'sdkMode':'withoutSamsung','runId':None,'runAttempt':None,'tests':9,
                   'modules':{m:dict(tests=1,failures=0,errors=0,skipped=0) for m in MODULES},
                   'observation':observed,'rawSha256':{'observation':'c'*64,'summary':'d'*64}}
        self.review={'status':'APPROVED_WITH_CONDITIONS','scope':'PREVIEW_ACCEPTANCE_BUILD',
                     'reviewed_source_sha':'a'*40,'delivery_conditions':[
                         {'condition':'full_once_on_reviewed_source','status':'PASSED','evidence':self.full}]}
        self.delta={'origin':'github-actions','scope':'samsung-delta','sourceCommit':'b'*40,
                    'sourceDirty':False,'sdkMode':'officialSamsung','runId':'123','runAttempt':'2','tests':2,
                    'modules':{'app-ui':dict(tests=2,failures=0,errors=0,skipped=0)},
                    'observation':dict(observed,scope='samsung-delta',sourceCommit='b'*40,runId='123',runAttempt='2')}

    def test_original_local_full_is_not_relabelled_as_the_consumer_or_summed_with_delta(self):
        before=copy.deepcopy(self.review)
        result=receipts.reuse_report(self.review,self.delta,self.env)
        self.assertEqual(before,self.review)
        self.assertEqual(self.full,result['fullLocal'])
        self.assertEqual(self.delta,result['samsungDelta'])
        self.assertEqual({'sourceCommit':'b'*40,'runId':'123','runAttempt':'2'},result['consumer'])
        self.assertEqual('d56-preview-acceptance',result['scope'])
        self.assertNotIn('tests',result)
        self.assertIsNone(result['fullLocal']['runId'])
        self.assertIsNone(result['fullLocal']['observation']['sourceCommit'])

    def test_pending_wrong_source_sdk_or_forged_ci_origin_is_refused(self):
        for key,value in [('origin','github-actions'),('scope','diagnostic'),('sourceCommit','b'*40),
                          ('sourceDirty',True),('sdkMode','officialSamsung'),('runId','123'),('runAttempt','2')]:
            review=copy.deepcopy(self.review);review['delivery_conditions'][0]['evidence'][key]=value
            with self.subTest(key=key),self.assertRaises(ValueError): receipts.reuse_report(review,self.delta,self.env)
        for key,value in [('status','RUNNING'),('condition','other')]:
            review=copy.deepcopy(self.review);review['delivery_conditions'][0][key]=value
            with self.subTest(key=key),self.assertRaises(ValueError): receipts.reuse_report(review,self.delta,self.env)
        review=copy.deepcopy(self.review);review['delivery_conditions'][0]['evidence']['rawSha256']['summary']=''
        with self.assertRaises(ValueError): receipts.reuse_report(review,self.delta,self.env)

    def test_full_counts_observation_and_samsung_delta_are_independently_required(self):
        for target in ['full','delta']:
            for key,value in [('tests',0),('tests',True),('failures',1),('errors',1),('skipped',1)]:
                review=copy.deepcopy(self.review);delta=copy.deepcopy(self.delta)
                data=review['delivery_conditions'][0]['evidence'] if target=='full' else delta
                data['modules']['app-ui'][key]=value
                with self.subTest(target=target,key=key),self.assertRaises(ValueError): receipts.reuse_report(review,delta,self.env)
            for key,value in [('cause','test-failure'),('exitCode',False),('interruption','timeout'),('unfinishedTests',[{}])]:
                review=copy.deepcopy(self.review);delta=copy.deepcopy(self.delta)
                data=review['delivery_conditions'][0]['evidence'] if target=='full' else delta
                data['observation'][key]=value
                with self.subTest(target=target,key=key),self.assertRaises(ValueError): receipts.reuse_report(review,delta,self.env)
        for key,value in [('sourceCommit','a'*40),('sdkMode','withoutSamsung'),('runId',None),('runAttempt','1')]:
            delta=copy.deepcopy(self.delta);delta[key]=value
            with self.subTest(key=key),self.assertRaises(ValueError): receipts.reuse_report(self.review,delta,self.env)
        delta=copy.deepcopy(self.delta);delta['modules']['connectors']=dict(tests=1,failures=0,errors=0,skipped=0)
        with self.assertRaises(ValueError): receipts.reuse_report(self.review,delta,self.env)


    def test_cli_consumes_the_existing_review_and_keeps_original_unknown_github_identity(self):
        with tempfile.TemporaryDirectory() as directory:
            root=Path(directory)
            review=root/'claude-review.json';review.write_text(json.dumps(self.review))
            env={**os.environ,**self.env,'TEST_REPORT':json.dumps(self.delta)}
            result=subprocess.run([sys.executable,str(ROOT/'tools/preview_test_receipt.py'),
                                   'import-d56','--review',str(review)],cwd=root,env=env,capture_output=True)
            self.assertEqual(0,result.returncode,result.stderr)
            report=json.loads((root/'build/beta/test-summary.json').read_text())
            self.assertEqual(self.full,report['fullLocal'])
            self.assertEqual(self.delta,report['samsungDelta'])
            self.assertEqual(self.review,json.loads(review.read_text()))
            # The strict historical path must still refuse a local Full with null run IDs.
            local=copy.deepcopy(self.full)
            with self.assertRaises(ValueError): validate(local,self.env)

    def test_forged_totals_missing_module_or_observation_source_are_refused(self):
        for mode in ('total','module','observation'):
            review=copy.deepcopy(self.review)
            full=review['delivery_conditions'][0]['evidence']
            if mode=='total': full['tests']+=1
            elif mode=='module': del full['modules']['domain-model']
            else: full['observation']['sourceCommit']='b'*40
            with self.subTest(mode=mode),self.assertRaises(ValueError): receipts.reuse_report(review,self.delta,self.env)
        delta=copy.deepcopy(self.delta);delta['observation']['runAttempt']='1'
        with self.assertRaises(ValueError): receipts.reuse_report(self.review,delta,self.env)


    def cancelled_d51_review(self):
        review=copy.deepcopy(self.review)
        source='72192b951a17f6c86569715feb5cdf235a566bbc'
        review['reviewed_source_sha']=source
        full=review['delivery_conditions'][0]['evidence']
        full['sourceCommit']=source
        # Counts and checksum pins match the unique original run. Other fixture values
        # remain synthetic; this is never a received operator attestation.
        totals={'domain-model':121,'engine-core':2606,'content':6,'experience-2027':634,
                'exercise-visual-2027':178,'editorial-2027':40,'connectors':214,'data-local':46,'app-ui':2776}
        full['modules']={name:dict(tests=count,failures=3 if name=='app-ui' else 0,errors=0,skipped=0)
                         for name,count in totals.items()}
        full['tests']=6621
        names=[
            'BenchmarkHealthAccessibilityJourneyTest#ambiguousCoursesLeaveManualResultReachableAndPreservedAtLargeDark360',
            'BenchmarkHealthJourneyTest#lateMeasuresRequireAnExplicitUseAndNeverReplaceManualOrCorrectedInput',
            'BenchmarkHealthPersistenceJourneyTest#explicitlyConfirmedFractionalHealthDistanceSurvivesRealJournalCloseAndReopen']
        full['nonblockingFailures']=[{'test':'com.programmesport.adaptive.'+name,
                                     'classification':'cancelled_D51_test_expectation'} for name in names]
        full['observation'].update(gateComplete=False,cause='assertion-failure',exitCode=1,
            firstFailure={'kind':'end','test':full['nonblockingFailures'][0]['test'],'result':'FAILURE',
                          'exceptions':['java.lang.AssertionError'],'task':':app-ui:testDebugUnitTest','time':0})
        full['rawSha256']={'observation':'5ade81e281bb83af3caf87d33e8e641128f0babf833d9050561a85c9c689ceef',
                          'log':'c308c61ad4ab7cf8a7013e8c61ff22eef23b6970e67adda2ce1bfe47c31824f5'}
        return review

    def test_exact_cancelled_d51_expectations_are_admitted_without_turning_the_raw_full_green(self):
        review=self.cancelled_d51_review();before=copy.deepcopy(review)
        result=receipts.reuse_report(review,self.delta,self.env)
        full=result['fullLocal']
        self.assertEqual(before,review)
        self.assertEqual(before['delivery_conditions'][0]['evidence'],full)
        self.assertEqual(3,full['modules']['app-ui']['failures'])
        self.assertEqual(1,full['observation']['exitCode'])
        self.assertEqual('assertion-failure',full['observation']['cause'])
        self.assertIsNone(full['observation']['sourceCommit'])
        with self.assertRaises(ValueError): validate(full,self.env)

    def test_d51_classification_is_not_an_open_exception_for_other_sources_or_failures(self):
        for change in ('fourth','unknown','duplicate','classification','source','sdk','missingClassification',
                       'otherModule','error','skip','fourFailures','wrongFirst','wrongExit','wrongCause',
                       'unfinished','interruption','observedSource','greenGate','missingLog'):
            review=self.cancelled_d51_review();full=review['delivery_conditions'][0]['evidence']
            if change=='fourth': full['nonblockingFailures'].append({'test':'other','classification':'cancelled_D51_test_expectation'})
            elif change=='unknown': full['nonblockingFailures'][1]['test']='other'
            elif change=='duplicate': full['nonblockingFailures'][1]=full['nonblockingFailures'][0]
            elif change=='classification': full['nonblockingFailures'][1]['classification']='environment'
            elif change=='source': full['sourceCommit']=review['reviewed_source_sha']='b'*40
            elif change=='sdk': full['sdkMode']='officialSamsung'
            elif change=='missingClassification': del full['nonblockingFailures']
            elif change=='otherModule': full['modules']['content']['failures']=1
            elif change=='error': full['modules']['app-ui']['errors']=1
            elif change=='skip': full['modules']['app-ui']['skipped']=1
            elif change=='fourFailures': full['modules']['app-ui']['failures']=4
            elif change=='wrongFirst': full['observation']['firstFailure']['test']='other'
            elif change=='wrongExit': full['observation']['exitCode']=2
            elif change=='wrongCause': full['observation']['cause']='test-failure'
            elif change=='unfinished': full['observation']['unfinishedTests']=[{}]
            elif change=='interruption': full['observation']['interruption']='timeout'
            elif change=='observedSource': full['observation']['sourceCommit']=full['sourceCommit']
            elif change=='greenGate': full['observation']['gateComplete']=True
            elif change=='missingLog': full['rawSha256']={'observation':'c'*64,'summary':'d'*64}
            with self.subTest(change=change),self.assertRaises(ValueError): receipts.reuse_report(review,self.delta,self.env)


    def test_cancelled_d51_cli_reports_raw_failure_without_rewriting_it(self):
        review=self.cancelled_d51_review()
        with tempfile.TemporaryDirectory() as directory:
            root=Path(directory);path=root/'claude-review.json';path.write_text(json.dumps(review))
            result=subprocess.run([sys.executable,str(ROOT/'tools/preview_test_receipt.py'),
                                   'import-d56','--review',str(path)],cwd=root,
                                  env={**os.environ,**self.env,'TEST_REPORT':json.dumps(self.delta)},capture_output=True)
            self.assertEqual(0,result.returncode,result.stderr)
            self.assertIn(b'Full remains FAILED: 3 failures, exitCode=1, cause=assertion-failure',result.stdout)
            report=json.loads((root/'build/beta/test-summary.json').read_text())
            self.assertEqual(review['delivery_conditions'][0]['evidence'],report['fullLocal'])
            self.assertEqual(review,json.loads(path.read_text()))


    def test_recipe_scope_never_accepts_a_final_delivery_review_or_another_full_run(self):
        review=self.cancelled_d51_review()
        review['scope']='FINAL_PRIVATE_DELIVERY'
        with self.assertRaises(ValueError): receipts.reuse_report(review,self.delta,self.env)
        for name in ('observation','log'):
            review=self.cancelled_d51_review()
            review['delivery_conditions'][0]['evidence']['rawSha256'][name]='f'*64
            with self.subTest(hash=name),self.assertRaises(ValueError): receipts.reuse_report(review,self.delta,self.env)


if __name__=='__main__': unittest.main()
