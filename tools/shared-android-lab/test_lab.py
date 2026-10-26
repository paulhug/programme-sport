import argparse
import hashlib
import json
from pathlib import Path
import sys
import tempfile
import unittest
from unittest.mock import patch
import lab
import host

SOURCE = 'a' * 40
CERT = 'b' * 64


def protocol(test, code=0, source=SOURCE, final=True, sdk='false'):
    klass, method = test.split('#')
    return (f'INSTRUMENTATION_STATUS: class={klass}\nINSTRUMENTATION_STATUS: test={method}\n'
            'INSTRUMENTATION_STATUS_CODE: 1\n'
            f'INSTRUMENTATION_STATUS: lab_source={source}\nINSTRUMENTATION_STATUS: lab_samsung={sdk}\nINSTRUMENTATION_STATUS_CODE: 2\n'
            f'INSTRUMENTATION_STATUS: class={klass}\nINSTRUMENTATION_STATUS: test={method}\n'
            f'INSTRUMENTATION_STATUS_CODE: {code}\n' + ('INSTRUMENTATION_CODE: -1\n' if final else ''))


class ProtocolTest(unittest.TestCase):
    def test_only_exact_completed_test_and_runtime_source_pass(self):
        wanted = lab.SCENARIOS['identity']
        self.assertEqual('passed', lab.parse_instrumentation(protocol(wanted), wanted, SOURCE)['status'])
        bad = [protocol(wanted, code=-2), protocol(wanted, code=-3), protocol(wanted, code=-4),
               protocol(wanted, final=False), protocol(wanted, source='c'*40), protocol(wanted, sdk='true'),
               protocol(lab.SCENARIOS['row-guide']), protocol(wanted)*2, 'OK (0 tests)\nINSTRUMENTATION_CODE: -1\n']
        for text in bad:
            with self.subTest(text=text):
                self.assertNotEqual('passed', lab.parse_instrumentation(text, wanted, SOURCE)['status'])

    def test_logs_keep_exception_type_and_location_but_not_payload(self):
        text = protocol(lab.SCENARIOS['identity'], code=-2) + '''INSTRUMENTATION_STATUS: stream=Alice personal health data
INSTRUMENTATION_STATUS: stack=java.lang.AssertionError: confidential token
 at com.programmesport.adaptive.SharedLabDeviceTest.sourceIdentity(SharedLabDeviceTest.kt:17)
'''
        parsed = lab.parse_instrumentation(text, lab.SCENARIOS['identity'], SOURCE)
        value = json.dumps(parsed)
        self.assertNotIn('Alice', value); self.assertNotIn('confidential', value)
        self.assertIn('AssertionError', value);self.assertIn('SharedLabDeviceTest.kt', value)

    def test_request_cannot_carry_commands_paths_or_unapproved_classes(self):
        with tempfile.TemporaryDirectory() as d:
            path = Path(d)/'request.json'
            base = dict(schema=1, source_sha=SOURCE, agent='Code', scenarios=['row-guide'])
            lab.save(path, base);self.assertEqual(['identity','row-guide'], lab.selection(lab.request(path)))
            for change in [{'command':'adb shell pm clear'}, {'scenarios':['../../any']},
                           {'scenarios':['row-guide','row-guide']}, {'agent':'$(whoami)'}, {'source_sha':'main'}]:
                lab.save(path, dict(base, **change))
                with self.assertRaises(lab.LabError):lab.request(path)

    def test_process_timeout_is_bounded_and_retains_partial_output(self):
        result = lab.command([sys.executable, '-u', '-c', 'import time; print("start"); time.sleep(60)'], timeout=.3)
        self.assertEqual('timeout', result['stop']);self.assertIn('start',result['text']);self.assertLess(result['seconds'],5)

    def test_zero_exit_with_skipped_junit_is_not_a_pass(self):
        with tempfile.TemporaryDirectory() as d:
            with self.assertRaises(lab.LabError): host.junit(d, 'MyTest')
            Path(d,'TEST-x.xml').write_text('<testsuite><testcase classname="MyTest" name="example" time="1"><skipped/></testcase></testsuite>')
            self.assertEqual('skipped',host.junit(d,'MyTest')[0]['status'])
            with self.assertRaises(lab.LabError):host.junit(d,'DifferentTest')

    def test_partition_keeps_fragile_classes_first_and_each_class_once(self):
        for area in host.AREAS:
            p = host.plan(area, 2)
            self.assertEqual([c for _,c in host.FRAGILE], [x['class'] for x in p['fragile']])
            assigned = [(x['task'],x['class']) for shard in p['shards'] for x in shard]
            self.assertCountEqual(host.AREAS[area], assigned)
        self.assertEqual(set(), host.safe_events('token=value\nCI_TEST_EVENT {"kind":"start","test":"Secret PII"}')[0].keys()-{'kind'})


class SourceResourceIntegrityTest(unittest.TestCase):
    def test_source_catalogue_matches_pinned_sha256_before_android_build(self):
        directory = lab.ROOT / 'content' / 'src' / 'main' / 'resources'
        source = (directory / 'base-fr.json').read_bytes()
        expected = (directory / 'base-fr.sha256').read_text(encoding='ascii').strip()
        self.assertEqual(
            expected, hashlib.sha256(source).hexdigest(),
            'base-fr.json bytes differ from the pinned digest; check Windows CRLF checkout, do not change the digest'
        )


class VisualAdmissionChainTest(unittest.TestCase):
    def test_visual_admission_chain_keeps_exact_git_bytes(self):
        # A clean git status is not enough with Windows core.autocrlf: the working
        # bytes may differ from the Git objects, breaking runtime SHA-256 links.
        root = lab.ROOT / 'exercise-visual-2027' / 'src' / 'main' / 'resources'
        registry = root / 'illustration-review-2027.json'
        first = registry.read_bytes()
        files = [
            'illustration-admissions-lcl25.json',
            'illustration-admissions-lcl30.json',
            'illustration-admissions-lcl31.json',
            'illustration-admissions-lcl32.json',
            'illustration-admissions-lcl33.json',
            'illustration-admissions-lcl34.json',
            'illustration-admissions-lcl36.json',
            'illustration-guide-admissions-lcl37.json',
        ]
        for name in files:
            next_bytes = (root / name).read_bytes()
            meta = json.loads(next_bytes.decode('utf-8'))
            self.assertEqual(
                hashlib.sha256(first).hexdigest(), meta['historicalRegisterSha256'],
                f'{name}: source bytes differ from signed admission predecessor; '
                'repair checkout LF bytes, never recalculate approval hashes'
            )
            first = next_bytes


class ApkSignerOutputTest(unittest.TestCase):
    def test_one_verified_signer_accepts_numbered_and_windows_v2_formats(self):
        reports = [
            f'Signer #1 certificate SHA-256 digest: {CERT}',
            f'V2 Signer: certificate SHA-256 digest: {CERT}',
            f'V1 Signer: certificate SHA-256 digest: {CERT}\n'
            f'V2 Signer: certificate SHA-256 digest: {CERT}',
        ]
        for report in reports:
            with self.subTest(report=report):
                self.assertEqual(CERT, lab.verified_signer_certificate(report))

    def test_missing_unknown_duplicate_or_conflicting_signers_are_refused(self):
        reports = [
            'Verified using v2 scheme (APK Signature Scheme v2): true',
            f'Signer #1 certificate SHA-256 digest: {CERT}\n'
            f'Signer #2 certificate SHA-256 digest: {CERT}',
            f'V2 Signer: certificate SHA-256 digest: {CERT}\n'
            f'V3 Signer: certificate SHA-256 digest: {"c" * 64}',
            f'V2 Signer: certificate SHA-256 digest: {CERT}\n'
            f'V2 Signer: certificate SHA-256 digest: {CERT}',
            f'V2 Signer #2: certificate SHA-256 digest: {CERT}',
            f'V2 Signer: certificate SHA-256 digest: {CERT[:-1]}',
        ]
        for report in reports:
            with self.subTest(report=report):
                with self.assertRaises(lab.LabError):
                    lab.verified_signer_certificate(report)


class DeviceOrchestrationTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory();self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.home = self.root/'home';(self.home/'.android').mkdir(parents=True)
        # Metadata-only unit fixture files, never real ADB keys or APKs; never passed to ADB.
        for name in ('adbkey','adbkey.pub'):(self.home/'.android'/name).touch()
        self.app = self.root/'app.fixture';self.app.write_bytes(b'UNIT-TEST-NOT-AN-APK')
        self.tests = self.root/'tests.fixture';self.tests.write_bytes(b'UNIT-TEST-NOT-AN-APK')
        self.meta = dict(package=lab.APP, version_code='58',version_name='0.48.0',certificate=CERT,debuggable=True,instrumentation=[])
        self.tmeta = dict(self.meta,package=lab.TEST_APP,instrumentation=[dict(name='androidx.test.runner.AndroidJUnitRunner',target=lab.APP)])
        self.req=self.root/'request.json';lab.save(self.req,dict(schema=1,source_sha=SOURCE,agent='Codex',scenarios=['row-guide','rdl-guide']))
        self.bundle=self.root/'bundle.json';lab.save(self.bundle,dict(schema=1,source_sha=SOURCE,samsung_enabled=False,official_samsung_sdk_sha256=None,
            app=dict(self.meta,sha256=lab.digest(self.app)),tests=dict(self.tmeta,sha256=lab.digest(self.tests))))
        self.args=argparse.Namespace(request=str(self.req),approve_request=lab.digest(self.req),approve_bundle=lab.digest(self.bundle),
            bundle=str(self.bundle),app=str(self.app),tests=str(self.tests),certificate=CERT,serial='UNIT-SERIAL',out=str(self.root/'run'),
            state=str(self.root/'state'),adb='adb',apkanalyzer='apkanalyzer',apksigner='apksigner')
        self.calls=[];self.existing=False;self.bad_source=False;self.timeout=False;self.bad_cleanup=False;self.bad_usb=False
        self.enter=patch.object(Path,'home',return_value=self.home);self.enter.start();self.addCleanup(self.enter.stop)
        meta=patch.object(lab,'apk_metadata',side_effect=lambda p,*_:self.meta if str(p)==str(self.app) else self.tmeta)
        meta.start();self.addCleanup(meta.stop)
        fake=patch.object(lab,'command',side_effect=self.command);fake.start();self.addCleanup(fake.stop)
        env=patch.dict('os.environ',{},clear=True);env.start();self.addCleanup(env.stop)

    def command(self,args,**kwargs):
        self.calls.append([str(x) for x in args]);text='';code=0;stop=None
        if 'devices' in args:text='UNIT-SERIAL device product:x model:SM_G996B transport_id:1\n' # Windows: no usb field
        elif 'get-serialno' in args:text='NOT-THE-APPROVED-USB' if self.bad_usb else 'UNIT-SERIAL'
        elif 'getprop' in args:
            text={'ro.product.manufacturer':'samsung','ro.product.model':'SM-G996B','ro.build.version.sdk':'35',
                  'ro.build.version.release':'15','ro.build.version.oneui':'70000','ro.build.version.security_patch':'2026-10-01'}[args[-1]]
        elif 'battery' in args:text='  level: 80\n  temperature: 280\n  status: 2\n'
        elif 'path' in args:text='package:/data/app/owned.apk\n' if self.existing else '';code=0 if self.existing else 1
        elif 'install' in args:text='Success\n'
        elif 'instrument' in args:
            wanted=args[args.index('class')+1];text=protocol(wanted,source='c'*40 if self.bad_source else SOURCE)
            if self.timeout:stop='timeout';code=-9
        elif 'pidof' in args:
            text='123\n' if self.bad_cleanup else '';code=0 if self.bad_cleanup else 1
        if kwargs.get('binary'):return dict(code=0,stop=None,seconds=.01,data=b'\x89PNG\r\n\x1a\nUNIT')
        return dict(code=code,stop=stop,seconds=.01,text=text)

    def receipt(self):return json.loads(Path(self.args.out,'receipt.json').read_text())

    def test_fresh_install_exact_classes_and_capture_with_no_permissions(self):
        lab.run_device(self.args)
        r=self.receipt();self.assertEqual('passed',r['status']);self.assertEqual(3,len(r['cases']));self.assertEqual(2,len(r['captures']))
        calls='\n'.join(' '.join(c) for c in self.calls)
        for forbidden in ('pm grant','pm clear','uninstall','screencap','logcat','bugreport',' install -r'):
            self.assertNotIn(forbidden,calls)
        self.assertIn(['adb', '-H', 'localhost', '-P', '5037', '-d', 'get-serialno'], self.calls)
        self.assertFalse((Path(self.args.state)/'device.lock').exists())
        self.assertNotIn('UNIT-SERIAL',json.dumps(r))

    def test_navigation_back_is_real_activity_without_global_capture(self):
        """One newly approved native journey; identity is still a mandatory source gate."""
        lab.save(self.req, dict(schema=1, source_sha=SOURCE, agent='Codex',
                                scenarios=['navigation-back']))
        self.args.approve_request = lab.digest(self.req)
        self.assertEqual(['identity', 'navigation-back'],
                         lab.selection(lab.request(self.req)))
        lab.run_device(self.args)
        receipt = self.receipt()
        self.assertEqual('passed', receipt['status'])
        self.assertEqual(['identity', 'navigation-back'],
                         [case['scenario'] for case in receipt['cases']])
        self.assertEqual([], receipt['captures'])
        calls = '\n'.join(' '.join(call) for call in self.calls)
        for forbidden in ('exec-out', 'screencap', 'logcat', 'bugreport',
                          'pm clear', 'uninstall', 'pm grant', 'install -r'):
            self.assertNotIn(forbidden, calls)

    def test_wrong_usb_serial_fails_before_install(self):
        self.bad_usb=True
        with self.assertRaisesRegex(lab.LabError, 'USB transport required'):
            lab.run_device(self.args)
        self.assertFalse(any('install' in c for c in self.calls))
        self.assertEqual('failed', self.receipt()['status'])
        self.assertFalse((Path(self.args.state)/'device.lock').exists())

    def test_existing_install_never_replaced_or_cleared(self):
        self.existing=True
        with self.assertRaises(lab.LabError):lab.run_device(self.args)
        self.assertFalse(any('install' in c for c in self.calls))
        self.assertEqual('failed',self.receipt()['status'])

    def test_wrong_runtime_source_stops_before_any_journey(self):
        self.bad_source=True
        with self.assertRaises(lab.LabError):lab.run_device(self.args)
        self.assertEqual(1,len(self.receipt()['cases']));self.assertTrue(self.receipt()['target_stopped'])

    def test_timeout_stops_owned_target_and_never_turns_green(self):
        self.timeout=True
        with self.assertRaises(lab.LabError):lab.run_device(self.args)
        r=self.receipt();self.assertEqual('failed',r['status']);self.assertEqual('timeout',r['cases'][0]['stop'])
        self.assertTrue(any('force-stop' in c for c in self.calls))

    def test_cleanup_failure_is_not_success(self):
        self.bad_cleanup=True
        with self.assertRaises(lab.LabError):lab.run_device(self.args)
        self.assertEqual('failed_cleanup',self.receipt()['status'])

    def test_certificate_or_approval_mismatch_never_contacts_phone(self):
        for key,value in [('certificate','d'*64),('certificate',lab.PREVIEW_CERT),('approve_bundle','0'*64),('approve_request','0'*64)]:
            old=getattr(self.args,key);setattr(self.args,key,value)
            with self.assertRaises(lab.LabError):lab.run_device(self.args)
            self.assertEqual([],self.calls);setattr(self.args,key,old)

    def test_missing_adb_host_key_never_starts_server(self):
        (self.home/'.android/adbkey').unlink()
        with self.assertRaises(lab.LabError):lab.run_device(self.args)
        self.assertEqual([],self.calls)

    def test_busy_lab_never_contacts_phone(self):
        state=Path(self.args.state);state.mkdir();(state/'device.lock').write_text('owned')
        with self.assertRaises(FileExistsError):lab.run_device(self.args)
        self.assertEqual([],self.calls)


class HostOrchestrationTest(unittest.TestCase):
    def test_first_timeout_has_receipt_and_prevents_later_classes(self):
        with tempfile.TemporaryDirectory() as d:
            root=Path(d);out=root/'receipt'
            args=argparse.Namespace(repo=str(root),source=SOURCE,approve_source=SOURCE,out=str(out),area='graphics')
            with patch.object(lab,'checked',side_effect=[SOURCE,'']), patch.object(lab,'command',return_value={
                'code':-9,'stop':'timeout','seconds':300,'text':'CI_TEST_EVENT {"kind":"start","test":"com.programmesport.adaptive.SessionSwitchHostFindingsTest#example"}\nprivate-value'}) as execute:
                with self.assertRaises(lab.LabError):host.execute(args)
            self.assertEqual(1,execute.call_count)
            argv = [str(x) for x in execute.call_args.args[0]]
            self.assertLess(argv.index(str(root/'tools/ci-test-observer.gradle')), argv.index(str(root/'tools/shared-android-lab/host-tests.gradle')))
            self.assertEqual('full', execute.call_args.kwargs['env']['SPORT_CI_TEST_MODE'])
            receipt=json.loads((out/'receipt.json').read_text())
            self.assertEqual('failed',receipt['status']);self.assertEqual('timeout',receipt['classes'][0]['stop'])
            self.assertNotIn('private-value',json.dumps(receipt));self.assertFalse((root/'build/shared-lab-host.lock').exists())

    def test_duplicate_junit_cannot_qualify(self):
        with tempfile.TemporaryDirectory() as d:
            Path(d,'TEST-x.xml').write_text('<testsuite><testcase classname="MyTest" name="a"/><testcase classname="MyTest" name="a"/></testsuite>')
            with self.assertRaises(lab.LabError):host.junit(d,'MyTest')


if __name__ == "__main__": unittest.main()
