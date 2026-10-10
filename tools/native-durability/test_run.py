import importlib.util
import pathlib
import unittest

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

if __name__=='__main__':unittest.main()
