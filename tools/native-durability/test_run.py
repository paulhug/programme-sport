import importlib.util
import pathlib
import unittest
import json
import subprocess
import tempfile

spec=importlib.util.spec_from_file_location('native_runner',pathlib.Path(__file__).with_name('run.py'))
module=importlib.util.module_from_spec(spec);spec.loader.exec_module(module)

class LargeBackupProcessReceiptTest(unittest.TestCase):
    def request(self):
        app='com.programmesport.adaptive.d20';run='SYNTHETIC_test'
        return [app,app+'.test/androidx.test.runner.AndroidJUnitRunner',
            'com.programmesport.adaptive.NativeLargeSportBackupTest#authenticated416EventsSurviveActualHostProcessDeath',
            f'no_backup/SYNTHETIC-large-backup-{run}/ready.json','files/native-platform-results.json',
            ('-e','nativePlatformFixture','true','-e','nativeD20IsolatedFixture','true',
             '-e','nativeSourceSha','a'*40,'-e','nativeD20LargeBackupFixture','true','-e','nativeLargeBackupRun',run),
            f'files/native-large-backup-{run}-receipt.json']

    def test_only_closed_d20_process_request_is_admitted(self):
        self.assertEqual(('SYNTHETIC_test','a'*40,'no_backup/SYNTHETIC-large-backup-SYNTHETIC_test'),
            module.large_backup_host_request(*self.request()))

    def test_personal_package_generic_class_and_path_escape_are_refused(self):
        for index,value in ((0,'com.programmesport.adaptive.debug'),(2,'com.programmesport.adaptive.NativeLargeSportBackupTest'),
                            (3,'no_backup/../ready.json'),(6,'files/another-run.json')):
            request=self.request();request[index]=value
            with self.assertRaises(ValueError):module.large_backup_host_request(*request)

    def test_missing_duplicate_or_injected_flags_are_refused(self):
        for flags in (self.request()[5][:-3], self.request()[5]+('-e','class','Other'),
                      tuple('false' if value=='true' else value for value in self.request()[5])):
            request=self.request();request[5]=flags
            with self.assertRaises(ValueError):module.large_backup_host_request(*request)

    def fixture(self):
        checkpoint = dict(source='a'*40, run='SYNTHETIC_test', method='authenticated416EventsSurviveActualHostProcessDeath',
            committed_rows=416, heads=4, plain_bytes=54*1024*1024, encrypted_bytes=54*1024*1024+61,
            plain_sha256='b'*64, encrypted_sha256='c'*64, expected_sha256='d'*64, journal_sha256='e'*64,
            pid=10001, process_start_elapsed_ms=100, checkpoint_elapsed_ms=1000)
        receipt = dict(checkpoint, complete=True, synthetic=True, process_death_confirmed=True, synthetic_files_removed=True,
            native_sqlcipher_verified=True, two_connections_reopened=True, auth_staging_restore_retry_verified=True,
            writer_pid=10001, writer_process_start_elapsed_ms=100, reader_pid=10002, reader_process_start_elapsed_ms=1200)
        return checkpoint, receipt, {'process_pid':10002}

    def test_complete_native_receipt_with_new_pid_and_birth_is_accepted(self):
        module.validate_large_backup_process_receipt(*self.fixture())

    def test_recreation_same_pid_same_birth_and_mismatched_listener_are_rejected(self):
        for changes in ({'reader_pid':10001}, {'reader_process_start_elapsed_ms':100},
                        {'reader_process_start_elapsed_ms':999}, {'writer_pid':10003}):
            checkpoint, receipt, result = self.fixture()
            receipt.update(changes)
            with self.assertRaises(ValueError):module.validate_large_backup_process_receipt(checkpoint,receipt,result)
        checkpoint, receipt, result = self.fixture()
        result['process_pid']=10009
        with self.assertRaises(ValueError):module.validate_large_backup_process_receipt(checkpoint,receipt,result)

    def test_stale_source_journal_or_run_cannot_qualify_the_checkpoint(self):
        for key in ('source','run','journal_sha256','encrypted_sha256'):
            checkpoint, receipt, result = self.fixture()
            receipt[key]='stale'
            with self.assertRaises(ValueError):module.validate_large_backup_process_receipt(checkpoint,receipt,result)

    def test_host_size_and_complete_flags_cannot_substitute_native_authentication(self):
        for changes in ({'complete':False},{'native_sqlcipher_verified':False},{'auth_staging_restore_retry_verified':False},
                        {'process_death_confirmed':False},{'synthetic_files_removed':False}):
            checkpoint, receipt, result = self.fixture()
            receipt.update(changes)
            with self.assertRaises(ValueError):module.validate_large_backup_process_receipt(checkpoint,receipt,result)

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
