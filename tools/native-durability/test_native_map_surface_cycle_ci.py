"""Parser/control unit tests only; synthetic inputs are never calibration/native evidence."""
import copy,json,unittest
from unittest import mock
from pathlib import Path
import native_map_surface_cycle_ci as subject


def receipt():
    names=['PRODUCTION_VIEW_FOUND','HARNESS_GET_MAP_ASYNC_ENTER','HARNESS_GET_MAP_ASYNC_RETURN',
           'FIRST_BEFORE_DETACH','FIRST_DETACHED','FIRST_REATTACHED','SECOND_BEFORE_DETACH','SECOND_DETACHED','SECOND_REATTACHED','HARNESS_MAP_READY_CALLBACK']
    events=[]
    for i,name in enumerate(names):
        detached=name in ('FIRST_DETACHED','SECOND_DETACHED')
        events.append(dict(stage=name,elapsedNs=i*1_000_000,view=42,parent=None if detached else 77,
            attached=not detached,shown=not detached,width=320,height=616,hardware=True,textureAvailable=not detached,lifecycle='RESUMED'))
    return dict(classification='NON_REPRODUCTION',delayMs=0,cycleCount=2,setup=None,failureClass=None,
        productionCallbackSeparatelyObserved=False,appCallbackObservation='UNKNOWN',appCallbackElapsedNs=None,
        harnessCallbackElapsedNs=10_000_000,testPid=100,mainPid=100,events=events,createdDelta=1,destroyedDelta=0,
        qemuPropertyVerified=True,api=35,hardware='ranchu',abi=['x86_64'])


def stream(data,ending='OK (1 test)'):
    return 'INSTRUMENTATION_STATUS: nativeMapSurfaceCycleReceipt='+json.dumps(data,separators=(',',':'))+'\n'+ending+'\nINSTRUMENTATION_CODE: -1\n'


class SurfaceCycleParserTest(unittest.TestCase):
    def test_valid_trial_only_reports_non_reproduction(self):
        self.assertEqual('NON_REPRODUCTION',subject.classify(stream(receipt()),expected_delay=0)[0])
    def test_second_condition_requires_exact_delay(self):
        d=receipt();d['delayMs']=25
        self.assertEqual('NON_REPRODUCTION',subject.classify(stream(d),expected_delay=25)[0])
        self.assertEqual('INFRA',subject.classify(stream(d),expected_delay=0)[0])
    def test_ready_before_cycle_never_becomes_pass_even_with_junit_ok(self):
        d=receipt();d.update(classification='INCONCLUSIVE',setup='HARNESS_READY_BEFORE_REQUIRED_CYCLES',cycleCount=0)
        self.assertEqual('INCONCLUSIVE',subject.classify(stream(d),expected_delay=0)[0])
    def test_delay_overrun_is_inconclusive_not_product_red(self):
        d=receipt();d.update(classification='INCONCLUSIVE',setup='SECOND_CYCLE_OUTSIDE_0_TO_50_MS_OR_PARENT_CHANGED',cycleCount=1)
        self.assertEqual('INCONCLUSIVE',subject.classify(stream(d,'INSTRUMENTATION_STATUS_CODE: -4'),expected_delay=0)[0])
    def test_claimed_success_outside_fifty_ms_is_infra(self):
        d=receipt()
        for e in d['events'][6:]:e['elapsedNs']+=51_000_000
        self.assertEqual('INFRA',subject.classify(stream(d),expected_delay=0)[0])
    def test_valid_timeout_requires_real_failure_footer_and_no_callback(self):
        d=receipt();d.update(classification='CANDIDATE_RED_REQUIRES_REVIEW',harnessCallbackElapsedNs=None)
        d['events']=d['events'][:-1]
        self.assertEqual('CANDIDATE_RED_REQUIRES_REVIEW',subject.classify(stream(d,'FAILURES!!!\nINSTRUMENTATION_STATUS_CODE: -2'),expected_delay=0)[0])
        self.assertEqual('INFRA',subject.classify(stream(d),expected_delay=0)[0])
    def test_invalid_cycle_setup_never_becomes_a_candidate_red(self):
        for field,value in [('shown',False),('hardware',False),('width',0),('height',0),('lifecycle','DESTROYED')]:
            for stage in ('FIRST_BEFORE_DETACH','FIRST_REATTACHED','SECOND_BEFORE_DETACH','SECOND_REATTACHED'):
                with self.subTest(field=field,stage=stage):
                    d=receipt();d.update(classification='CANDIDATE_RED_REQUIRES_REVIEW',harnessCallbackElapsedNs=None)
                    d['events']=d['events'][:-1]
                    next(e for e in d['events'] if e['stage']==stage)[field]=value
                    self.assertEqual('INFRA',subject.classify(stream(d,'FAILURES!!!\nINSTRUMENTATION_STATUS_CODE: -2'),expected_delay=0)[0])

    def test_retired_callback_or_other_owner_cannot_pass(self):
        for field,value in [('attached',False),('shown',False),('width',0),('lifecycle','DESTROYED'),('parent',99)]:
            with self.subTest(field=field):
                d=receipt();d['events'][-1][field]=value
                self.assertEqual('INFRA',subject.classify(stream(d),expected_delay=0)[0])
    def test_duplicate_conflict_or_logcat_only_not_admitted(self):
        d=receipt();s=stream(d)
        self.assertEqual('INFRA',subject.classify(s+s,expected_delay=0)[0])
        self.assertEqual('INFRA',subject.classify(s+'INSTRUMENTATION_STATUS: nativeComposeMapReadySmokeReceipt={}\n',expected_delay=0)[0])
        self.assertEqual('INFRA',subject.classify('OK (1 test)\n',json.dumps(d),expected_delay=0)[0])
        self.assertEqual('INFRA',subject.classify(s+'MAP_SURFACE_CYCLE {}\n',expected_delay=0)[0])
    def test_no_fake_app_observation_pid_or_types(self):
        for field,value in [('productionCallbackSeparatelyObserved',True),('appCallbackObservation','PASS'),('appCallbackElapsedNs',1),('mainPid',101),('cycleCount',True),('harnessCallbackElapsedNs','1'),('qemuPropertyVerified',False),('api',34),('hardware','physical')]:
            with self.subTest(field=field):
                d=receipt();d[field]=value
                self.assertEqual('INFRA',subject.classify(stream(d),expected_delay=0)[0])
    def test_junit_payload_injection_crash_or_double_success_not_admitted(self):
        for footer in ['', 'OK (1 test)\nFAILURES!!!','OK (1 test)\nOK (1 test)','OK (1 test)\nINSTRUMENTATION_STATUS_CODE: -1']:
            self.assertEqual('INFRA',subject.classify(stream(receipt(),footer),expected_delay=0)[0])
    def test_duplicate_json_key_not_admitted(self):
        s=stream(receipt()).replace('"mainPid":100','"mainPid":100,"mainPid":100')
        self.assertEqual('INFRA',subject.classify(s,expected_delay=0)[0])
    def test_missing_calibration_stops_before_build_or_emulator(self):
        with mock.patch.object(subject.api35,'prerequisite',return_value={}),mock.patch.object(subject.api35,'read_tracked',side_effect=ValueError('MISSING_ORIGINAL_API35')),mock.patch.object(subject,'execute') as execute:
            with self.assertRaisesRegex(ValueError,'MISSING_ORIGINAL_API35'):subject.main([])
            execute.assert_not_called()

if __name__=='__main__':unittest.main()
