import copy
import importlib.util
import json
import pathlib
import tempfile
import unittest
from unittest.mock import patch

spec = importlib.util.spec_from_file_location('five_existing_runner', pathlib.Path(__file__).with_name('run.py'))
module = importlib.util.module_from_spec(spec)
spec.loader.exec_module(module)

APP = 'com.programmesport.adaptive.d20'
SUITE = 'com.programmesport.adaptive.NativeFiveProcessContinuityDeviceTest'
WRITE = 'writeNativeFiveStateBeforeActualProcessDeath'
READ = 'readNativeFiveStateAfterActualProcessDeath'
RUN = 'SYNTHETIC_five_20261103'
SOURCE = 'f8dbd0e20afd862a32ef957ca11b4e3e6a050526'
READY = 'no_backup/SYNTHETIC-five-continuity-' + RUN + '/ready.json'
RECEIPT = 'files/native-five-continuity-' + RUN + '-receipt.json'
RESULT = 'files/native-platform-results.json'


def request_args():
    return [APP, APP+'.test/androidx.test.runner.AndroidJUnitRunner', SUITE+'#'+WRITE, SUITE+'#'+READ,
            READY, RESULT, ('-e','nativePlatformFixture','true','-e','nativeD20IsolatedFixture','true',
            '-e','nativeD20FiveContinuityFixture','true','-e','nativeFiveContinuityRun',RUN,'-e','nativeSourceSha',SOURCE), RECEIPT]


def fixture():
    checkpoint = dict(source=SOURCE,run=RUN,suite=SUITE,writer_method=WRITE,reader_method=READ,phase='write',
        synthetic=True,committed=True,fixture_admitted=True,auth_status='original_and_state_authenticated',
        atelier_draft_owned=True,atelier_draft_empty_at_checkpoint=True,
        uid=10321,pid=101,process_start_elapsed_ms=1000,checkpoint_elapsed_ms=1500,
        original_enc_sha256='a'*64,state_enc_sha256='b'*64)
    receipt = dict(checkpoint,complete=True,fixture_restored=True,atelier_draft_namespace_restored=True,synthetic_files_removed=True,zero_reset_during_reader=True,
        process_death_confirmed=True,journal_exact=True,benchmark_conditions_exact=True,held_paths_exact=True,
        explicit_resume_verified=True,automatic_resume_observed=False,d42_seals_qualified=False,
        writer_pid=101,writer_process_start_elapsed_ms=1000,reader_pid=202,reader_process_start_elapsed_ms=2000)
    result = dict(level='Android instrumentation',complete=True,run_count=1,failure_count=0,ignored_count=0,process_pid=202,
                  tests=[dict(class_=SUITE,test=READ,status='passed')])
    result['tests'][0]['class'] = result['tests'][0].pop('class_')
    return checkpoint,receipt,result


class FiveClosedRequestTest(unittest.TestCase):
    def test_exact_d20_two_method_request_is_admitted(self):
        request = module.five_continuity_host_request(*request_args())
        self.assertEqual((RUN,SOURCE,SUITE,WRITE,READ),tuple(request[k] for k in ('run','source','suite','writer_method','reader_method')))

    def test_class_wide_other_package_other_runner_and_mismatched_methods_are_refused_before_adb(self):
        changes = [(0,'com.programmesport.adaptive.debug'),(0,'com.programmesport.adaptive'),(1,APP+'.test/OtherRunner'),
                   (2,SUITE),(2,SUITE+'#'+READ),(2,SUITE+'#'+WRITE+'[0]'),(3,SUITE),(3,SUITE+'#'+WRITE),
                   (3,SUITE+'#'+READ+',Other'),(4,'no_backup/../ready.json'),(4,READY.replace(RUN,'a'*65)),
                   (4,READY.replace(RUN,'short')),(5,'files/other.json'),(7,RECEIPT.replace(RUN,'another_run'))]
        for index,value in changes:
            with self.subTest(index=index,value=value):
                args = request_args();args[index] = value
                with self.assertRaises(ValueError): module.five_continuity_host_request(*args)

    def test_duplicate_missing_generic_five_or_injected_phase_flags_are_refused(self):
        good = request_args()[6]
        flags = [good[:-3],good+('-e','durabilityPhase','read'),good+('-e','class','Other'),
                 tuple('nativeD20FiveAmbitionsFixture' if x=='nativeD20FiveContinuityFixture' else x for x in good),
                 tuple('false' if x=='true' else x for x in good),
                 good[:3]+good[:3]+good[6:],good[:-1]+('0'*40,),good[:-1]+('A'*40,),good[:-1]+(None,)]
        for flag in flags:
            args = request_args();args[6] = flag
            with self.assertRaises(ValueError): module.five_continuity_host_request(*args)

    def test_metadata_must_be_bounded_object_without_duplicate_keys(self):
        for raw in ('', '[]', 'null', '{"uid":10321,"uid":10322}', '{"x":"'+'a'*8192+'"}'):
            with self.assertRaises(ValueError): module._five_json(raw)


class FiveNativeMetadataTest(unittest.TestCase):
    def setUp(self): self.request = module.five_continuity_host_request(*request_args())

    def test_exact_authenticated_writer_and_distinct_post_commit_reader_are_accepted(self):
        checkpoint,receipt,result = fixture()
        module.validate_five_continuity_checkpoint(checkpoint,self.request,10321)
        module.validate_five_continuity_process_receipt(checkpoint,receipt,result)

    def test_wrong_source_run_phase_actor_uid_commit_authentication_and_birth_are_refused(self):
        changes = [('source','a'*40),('run','another_run'),('suite',SUITE+'Other'),('writer_method',READ),('reader_method',WRITE),
                   ('phase','read'),('synthetic',False),('committed',False),('fixture_admitted',False),('auth_status','unchecked'),
                   ('uid',10322),('uid',True),('pid',True),('pid',0),('process_start_elapsed_ms',0),
                   ('process_start_elapsed_ms',True),('checkpoint_elapsed_ms',999),('original_enc_sha256','bad'),('state_enc_sha256','C'*64)]
        for key,value in changes:
            checkpoint,_,_ = fixture();checkpoint[key] = value
            with self.subTest(key=key,value=value),self.assertRaises(ValueError):
                module.validate_five_continuity_checkpoint(checkpoint,self.request,10321)

    def test_missing_or_false_draft_ownership_and_cleanup_cannot_qualify(self):
        for key in ('atelier_draft_owned','atelier_draft_empty_at_checkpoint'):
            for value in (False,None,1):
                checkpoint,_,_=fixture();checkpoint[key]=value
                with self.subTest(key=key,value=value),self.assertRaises(ValueError):
                    module.validate_five_continuity_checkpoint(checkpoint,self.request,10321)
        for key in ('atelier_draft_owned','atelier_draft_namespace_restored'):
            for value in (False,None,1):
                checkpoint,receipt,result=fixture();receipt[key]=value
                with self.subTest(key=key,value=value),self.assertRaises(ValueError):
                    module.validate_five_continuity_process_receipt(checkpoint,receipt,result)

    def test_another_run_source_ciphertext_uid_or_listener_cannot_qualify_a_receipt(self):
        for key in ('source','run','suite','writer_method','reader_method','uid','original_enc_sha256','state_enc_sha256'):
            checkpoint,receipt,result = fixture();receipt[key] = 'another'
            with self.subTest(key=key),self.assertRaises(ValueError): module.validate_five_continuity_process_receipt(checkpoint,receipt,result)
        checkpoint,receipt,result = fixture();result['process_pid'] = 203
        with self.assertRaises(ValueError): module.validate_five_continuity_process_receipt(checkpoint,receipt,result)

    def test_recreation_or_new_pid_with_same_or_precommit_birth_cannot_qualify(self):
        for changes in ({'reader_pid':101},{'reader_pid':True},{'reader_process_start_elapsed_ms':1000},
                        {'reader_process_start_elapsed_ms':1499},{'writer_pid':99},{'writer_process_start_elapsed_ms':999}):
            checkpoint,receipt,result = fixture();receipt.update(changes)
            with self.assertRaises(ValueError): module.validate_five_continuity_process_receipt(checkpoint,receipt,result)

    def test_missing_assertions_initial_restoration_and_implicit_resume_are_never_green(self):
        true_flags = ('synthetic','fixture_admitted','complete','fixture_restored','synthetic_files_removed','zero_reset_during_reader','process_death_confirmed',
                      'journal_exact','benchmark_conditions_exact','held_paths_exact','explicit_resume_verified')
        for key in true_flags:
            for value in (False,None,1):
                checkpoint,receipt,result = fixture();receipt[key] = value
                with self.subTest(key=key,value=value),self.assertRaises(ValueError):
                    module.validate_five_continuity_process_receipt(checkpoint,receipt,result)
        for key in ('d42_seals_qualified','automatic_resume_observed'):
            for value in (True,None,0):
                checkpoint,receipt,result = fixture();receipt[key] = value
                with self.assertRaises(ValueError): module.validate_five_continuity_process_receipt(checkpoint,receipt,result)


class FakeWriter:
    def __init__(self): self.alive = True;self.terminated = False
    def poll(self): return None if self.alive else 0
    def wait(self,timeout):
        if self.alive: raise AssertionError('Fake writer was not stopped')
        return 0
    def terminate(self): self.terminated = True;self.alive = False


class FakeAdb:
    def __init__(self):
        self.checkpoint,self.receipt,self.result = fixture()
        self.writer = FakeWriter();self.calls = [];self.popen_calls = [];self.reader_started = False
        self.marker = 'd20-fixture-v1:'+SOURCE;self.uid = '10321\n';self.exists = False;self.bad_digest = False
    def popen(self,*args,**kwargs): self.popen_calls.append(args);return self.writer
    def call(self,*args,**kwargs):
        self.calls.append(args)
        if len(args)==2 and args[0]=='shell' and args[1].startswith('run-as '+APP+' sh -c '):
            return 'EXISTS' if self.exists else 'ABSENT'
        if args==('shell','run-as',APP,'cat','no_backup/native-d20-isolated-fixture-v1'): return self.marker
        if args==('shell','run-as',APP,'id','-u'): return self.uid
        if args==('shell','run-as',APP,'cat',READY): return json.dumps(self.checkpoint)
        if args[:4]==('shell','run-as',APP,'sha256sum'):
            key = 'original_enc_sha256' if args[4].endswith('/original.enc') else 'state_enc_sha256'
            return ('c'*64 if self.bad_digest else self.checkpoint[key])+'  '+args[4]+'\n'
        if args==('shell','pidof',APP): return '101\n' if self.writer.alive else ''
        if args==('shell','am','force-stop',APP): self.writer.alive = False;return ''
        if args==('shell','run-as',APP,'rm','-f',RESULT): return ''
        if args[:3]==('shell','am','instrument'):
            if args[args.index('class')+1] != SUITE+'#'+READ: raise AssertionError('Unclosed reader')
            if args[args.index('durabilityPhase')+1] != 'read': raise AssertionError('Wrong phase')
            self.reader_started = True;return 'SYNTHETIC instrument complete'
        if args==('shell','run-as',APP,'cat',RESULT): return json.dumps(self.result)
        if args==('shell','run-as',APP,'cat',RECEIPT): return json.dumps(self.receipt)
        raise AssertionError('Unexpected fake ADB call: '+repr(args))
    def run(self,output,**changes):
        args = request_args()
        kwargs = dict(package=args[0],runner=args[1],checkpoint_class=args[2],reader_class=args[3],ready=args[4],
                      result_file=args[5],extra=args[6],five_process_receipt=args[7])
        kwargs.update(changes)
        with patch.object(module.subprocess,'Popen',self.popen):
            module.force_stop(['FAKE_ADB','-s','EXPLICIT_FAKE_SERIAL'],self.call,output,60,**kwargs)
    def stops(self): return [x for x in self.calls if x[:3]==('shell','am','force-stop')]


class FiveFakeAdbFlowTest(unittest.TestCase):
    def test_exact_flow_kills_only_d20_then_selects_independent_reader_and_emits_proof(self):
        fake = FakeAdb()
        with tempfile.TemporaryDirectory() as directory:
            output = pathlib.Path(directory);fake.run(output)
            self.assertEqual([('shell','am','force-stop',APP)],fake.stops())
            self.assertTrue(fake.reader_started)
            proof = json.loads((output/'force-stop.json').read_text())
            self.assertTrue(proof['new_reader_process_birth']);self.assertTrue(proof['initial_fixture_restored'])
            self.assertIn(SUITE+'#'+WRITE,fake.popen_calls[0][0])
            self.assertEqual([('shell','run-as',APP,'rm','-f',RESULT)], [x for x in fake.calls if 'rm' in x])

    def test_unapproved_package_or_borrowed_reader_is_rejected_before_any_adb(self):
        for changes in ({'package':'com.programmesport.adaptive.debug'},{'reader_class':SUITE},{'checkpoint_class':SUITE},
                        {'process_receipt':'files/large.json'},{'five_process_receipt':None},
                        {'five_process_receipt':None,'reader_class':None},
                        {'five_process_receipt':None,'reader_class':None,'checkpoint_class':'Other#unknown'}):
            fake = FakeAdb()
            with tempfile.TemporaryDirectory() as directory,self.assertRaises(ValueError): fake.run(pathlib.Path(directory),**changes)
            self.assertEqual([],fake.calls);self.assertEqual([],fake.popen_calls)

    def test_marker_uid_and_existing_run_refusal_do_not_launch_or_kill_any_process(self):
        for attr,value in (('marker','fixture-only'),('marker','d20-fixture-v1:'+SOURCE+'\n'),('uid','9999\n'),('uid','10321\n10322\n'),('exists',True)):
            fake = FakeAdb();setattr(fake,attr,value)
            with tempfile.TemporaryDirectory() as directory,self.assertRaises(ValueError): fake.run(pathlib.Path(directory))
            self.assertEqual([],fake.stops());self.assertEqual([],fake.popen_calls)

    def test_unadmitted_checkpoint_uid_source_auth_or_ciphertext_never_causes_force_stop_even_in_finally(self):
        for key,value in (('uid',10322),('source','a'*40),('fixture_admitted',False),('committed',False),
                          ('auth_status','unchecked'),('process_start_elapsed_ms',0),('checkpoint_elapsed_ms',999)):
            fake = FakeAdb();fake.checkpoint[key] = value
            with tempfile.TemporaryDirectory() as directory,self.assertRaises(ValueError): fake.run(pathlib.Path(directory))
            self.assertEqual([],fake.stops());self.assertFalse(fake.reader_started);self.assertTrue(fake.writer.terminated)
        fake = FakeAdb();fake.bad_digest = True
        with tempfile.TemporaryDirectory() as directory,self.assertRaises(ValueError): fake.run(pathlib.Path(directory))
        self.assertEqual([],fake.stops());self.assertFalse(fake.reader_started)

    def test_wrong_listener_selection_or_unrestored_fixture_cannot_emit_green_proof(self):
        for wrong_selection in (False,True):
            fake = FakeAdb()
            if wrong_selection: fake.result['tests'][0]['test'] = WRITE
            else: fake.receipt['fixture_restored'] = False
            with tempfile.TemporaryDirectory() as directory:
                output = pathlib.Path(directory)
                with self.assertRaises(ValueError): fake.run(output)
                self.assertFalse((output/'force-stop.json').exists())
                self.assertEqual([('shell','am','force-stop',APP)],fake.stops())

    def test_ciphertexts_removed_by_reader_are_never_reread_and_missing_removal_receipt_is_not_green(self):
        fake = FakeAdb()
        with tempfile.TemporaryDirectory() as directory:
            fake.run(pathlib.Path(directory))
        reader_index = next(i for i,c in enumerate(fake.calls) if c[:3]==('shell','am','instrument'))
        self.assertFalse(any('sha256sum' in c or READY in c or any(str(x).endswith('.enc') for x in c)
                             for c in fake.calls[reader_index+1:]))
        fake = FakeAdb();fake.receipt['synthetic_files_removed'] = False
        with tempfile.TemporaryDirectory() as directory:
            output = pathlib.Path(directory)
            with self.assertRaises(ValueError): fake.run(output)
            self.assertFalse((output/'force-stop.json').exists())


if __name__=='__main__': unittest.main()
