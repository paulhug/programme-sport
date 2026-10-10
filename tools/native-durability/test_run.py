import importlib.util
import pathlib
import unittest
import json
import subprocess
import tempfile

spec=importlib.util.spec_from_file_location('native_runner',pathlib.Path(__file__).with_name('run.py'))
module=importlib.util.module_from_spec(spec);spec.loader.exec_module(module)

class ProofClassificationTest(unittest.TestCase):
    def test_adb_success_or_compile_is_not_a_native_proof(self):
        for case in ({}, {'exit_code':0}, {'level':'Robolectric','run_count':1,'failure_count':0,'tests':[{'status':'passed'}]}):
            with self.assertRaises(ValueError):module.classify(case)
    def test_skipped_failed_empty_and_missing_cases_are_rejected(self):
        for tests,count in (([],0),([{'status':'skipped'}],1),([{'status':'failed'}],1),([{}],1)):
            with self.assertRaises(ValueError):module.classify({'level':'Android instrumentation','complete':True,'run_count':count,'failure_count':0,'tests':tests})
    def test_case_count_mismatch_cannot_qualify(self):
        with self.assertRaises(ValueError):module.classify({'level':'Android instrumentation','complete':True,'run_count':2,'failure_count':0,'tests':[{'status':'passed'}]})
    def test_interrupted_run_cannot_qualify_even_if_completed_cases_passed(self):
        for complete in (False,None):
            with self.assertRaises(ValueError):module.classify({'level':'Android instrumentation','complete':complete,'run_count':1,'failure_count':0,'tests':[{'status':'passed'}]})
    def test_ignored_tests_cannot_hide_behind_passing_cases(self):
        with self.assertRaises(ValueError):module.classify({'level':'Android instrumentation','complete':True,'run_count':1,'failure_count':0,'ignored_count':1,'tests':[{'status':'passed'}]})
    def test_real_instrumentation_pass_is_accepted(self):
        self.assertEqual('VALIDÉ INSTRUMENTATION',module.classify({'level':'Android instrumentation','complete':True,'run_count':2,'failure_count':0,'tests':[{'status':'passed'},{'status':'passed'}]}))

    def test_another_passing_selection_cannot_qualify(self):
        result={'level':'Android instrumentation','complete':True,'run_count':1,'failure_count':0,
                'tests':[{'class':'Fixture','test':'old','status':'passed'}]}
        module.classify(result) # the old guard accepted this unrelated green run
        with self.assertRaises(ValueError):module.validate_selection(result,['Fixture#new'])
        with self.assertRaises(ValueError):module.validate_selection(result,['AnotherFixture'])

    def test_missing_duplicate_or_unidentified_selected_cases_are_rejected(self):
        good={'class':'Fixture','test':'one'}
        for tests in ([good],[good,good],[{'class':'Fixture'}],[]):
            with self.assertRaises(ValueError):module.validate_selection({'tests':tests},['Fixture#one','Fixture#two'])

    def test_exact_methods_and_whole_class_are_accepted(self):
        result={'tests':[{'class':'Fixture','test':'one'},{'class':'Fixture','test':'two'}]}
        module.validate_selection(result,['Fixture#one','Fixture#two'])
        module.validate_selection(result,['Fixture'])

    def test_timeout_preserves_partial_output_stops_only_fixture_and_cannot_pass(self):
        calls=[]
        failure=subprocess.TimeoutExpired(['synthetic-runner'],3,output=b'SYNTHETIC partial output')
        def call(*args,**kwargs):
            calls.append(args)
            if len(calls)==1:raise failure
            return '1' if args==('shell','getprop','sys.boot_completed') else ''
        with tempfile.TemporaryDirectory() as directory:
            output=pathlib.Path(directory)
            with self.assertRaises(subprocess.TimeoutExpired):module.instrument(call,output,'synthetic.fixture',['synthetic-runner'],3)
            self.assertEqual('SYNTHETIC partial output',(output/'instrumentation.txt').read_text())
            self.assertEqual(('shell','am','force-stop','synthetic.fixture'),calls[1])
            result=json.loads((output/'timeout.json').read_text())
            self.assertFalse(result['complete']);self.assertTrue(result['fixture_main_pid_absent'])
            with self.assertRaises(ValueError):module.classify(result)

    def test_failed_fixture_stop_does_not_hide_original_timeout(self):
        failure=subprocess.TimeoutExpired(['synthetic-runner'],3)
        count=0
        def call(*args,**kwargs):
            nonlocal count
            count+=1
            if count==1:raise failure
            raise RuntimeError('SYNTHETIC stop refused')
        with tempfile.TemporaryDirectory() as directory:
            output=pathlib.Path(directory)
            with self.assertRaises(subprocess.TimeoutExpired) as caught:module.instrument(call,output,'synthetic.fixture',['synthetic-runner'],3)
            self.assertIs(failure,caught.exception)
            result=json.loads((output/'timeout.json').read_text())
            self.assertTrue(result['fixture_stop_failed']);self.assertFalse(result['fixture_main_pid_absent'])

if __name__=='__main__':unittest.main()
