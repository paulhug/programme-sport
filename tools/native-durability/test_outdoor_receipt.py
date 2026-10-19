import copy
import importlib.util
from pathlib import Path
import unittest

spec=importlib.util.spec_from_file_location('outdoor_receipt',Path(__file__).with_name('outdoor_receipt.py'))
module=importlib.util.module_from_spec(spec);spec.loader.exec_module(module)

class OutdoorReceiptTest(unittest.TestCase):
    def setUp(self):
        self.sha='a'*40;self.apks={'app-ui-debug.apk':'b'*64,'app-ui-debug-androidTest.apk':'c'*64}
        self.expected=module.expected_cases()
        self.report={'git_head':self.sha,'apks':self.apks,'environment':{'ro.kernel.qemu':'1'},'results':[]}
        for phase,methods in self.expected.items():
            self.report['results'].append(dict(phase=phase,instrumentation_complete=True,process_crashed=False,timed_out=False,
                cases=[{'class':cls,'test':test,'status':'PASSED'} for cls,test in methods]))
        for phase,how in [('death-kill-host','kill'),('death-revoke-host','revoke')]:
            self.report['results'].append(dict(phase=phase,event=dict(writer_pid='123',writer_pid_alive_after=False,service_after=False,how=how)))
    def validate(self,r=None):return module.validate(self.report if r is None else r,self.sha,self.expected,self.apks)
    def test_exact_source_inventory_and_two_real_death_events_are_required(self):
        result=self.validate()
        self.assertEqual(15,result['execution_count']);self.assertEqual(14,result['distinct_method_count'])
        self.assertEqual(2,result['process_death_events']);self.assertFalse(result['writer_terminal_success_claimed'])
    def test_empty_or_missing_method_never_passes_even_with_terminal_success(self):
        self.report['results'][0]['cases']=[]
        with self.assertRaises(ValueError):self.validate()
    def test_wrong_sha_apk_or_physical_environment_is_rejected(self):
        for key,value in [('git_head','d'*40),('apks',{}),('environment',{'ro.hardware':'physical'})]:
            with self.subTest(key=key):
                r=copy.deepcopy(self.report);r[key]=value
                with self.assertRaises(ValueError):self.validate(r)
    def test_ignored_assumed_failed_or_crashed_is_not_a_success(self):
        for status in ('IGNORED','ASSUMPTION_FAILED','FAILED','ERROR'):
            r=copy.deepcopy(self.report);r['results'][0]['cases'][0]['status']=status
            with self.subTest(status=status):
                with self.assertRaises(ValueError):self.validate(r)
        self.report['results'][0]['process_crashed']=True
        with self.assertRaises(ValueError):self.validate()
    def test_duplicate_phase_or_method_and_absent_reader_are_rejected(self):
        for mutate in (lambda r:r['results'].append(r['results'][0]),
            lambda r:r['results'][0]['cases'].append(r['results'][0]['cases'][0]),
            lambda r:r['results'].pop(5)):
            r=copy.deepcopy(self.report);mutate(r)
            with self.assertRaises(ValueError):self.validate(r)
    def test_writer_alive_or_service_restarted_never_becomes_validated_process_death(self):
        for field in ('writer_pid_alive_after','service_after'):
            r=copy.deepcopy(self.report);r['results'][-1]['event'][field]=True
            with self.assertRaises(ValueError):self.validate(r)

if __name__=='__main__':unittest.main()
