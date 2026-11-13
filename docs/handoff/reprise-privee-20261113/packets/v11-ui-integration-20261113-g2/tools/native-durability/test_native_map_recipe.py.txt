"""Synthetic host-only tests. No ADB, APK execution, emulator or GPU evidence."""
import argparse
import copy
import hashlib
import json
from pathlib import Path
import struct
import sys
import tempfile
import unittest
import zlib

sys.path.insert(0,str(Path(__file__).parent))
import native_map_recipe as recipe


def png():
    def chunk(kind,payload):
        return struct.pack('>I',len(payload))+kind+payload+struct.pack('>I',zlib.crc32(kind+payload)&0xffffffff)
    return b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',struct.pack('>IIBBBBB',100,160,8,2,0,0,0))+chunk(b'IDAT',zlib.compress((b'\0'+b'\x80'*300)*160))+chunk(b'IEND',b'')


def xml(*,duplicate=False,has_map=True):
    nodes=f'<node package="{recipe.PACKAGE}" content-desc="Carte Outdoor. SYNTHETIC" bounds="[0,0][100,100]"/>' if has_map else ''
    for label in ('Vue 2D à plat','Vue 3D en perspective'):
        node=f'<node package="{recipe.PACKAGE}" content-desc="{label}" enabled="true" clickable="true" bounds="[0,100][50,150]"/>'
        nodes+=node+(node if duplicate else '')
    return '<hierarchy>'+nodes+'</hierarchy>'


class FakeDevice:
    def __init__(self,apk_sha):
        self.apk_sha=apk_sha;self.qemu='1';self.hardware='ranchu';self.avd='existing-synthetic'
        self.active=True;self.calls=[];self.taps=0;self.interruptions=0;self.returns=0
        self.fail_capture=False;self.fail_tap=False;self.duplicate=False;self.has_map=True;self.replace_during_capture=False;self.window_package=None
    def __call__(self,*args,binary=False):
        self.calls.append(args)
        if args==('get-state',):return 'device\n'
        if args==('shell','getprop','ro.kernel.qemu'):return self.qemu
        if args==('shell','getprop','ro.hardware'):return self.hardware
        if args==('emu','avd','name'):return self.avd+'\nOK\n'
        if args==('shell','pm','path',recipe.PACKAGE):return 'package:/data/app/synthetic/base.apk\n'
        if args[:2]==('shell','sha256sum'):return self.apk_sha+'  /data/app/synthetic/base.apk\n'
        if args==('shell','dumpsys','activity','activities'):
            return 'topResumedActivity=ActivityRecord '+(recipe.PACKAGE if self.active else 'com.android.launcher')+'/MainActivity'
        if args==('shell','dumpsys','window','windows'):
            return 'mCurrentFocus=Window '+(self.window_package or (recipe.PACKAGE if self.active else 'com.android.launcher'))+'/MainActivity'
        if args==('exec-out','uiautomator','dump','/dev/tty'):
            return xml(duplicate=self.duplicate,has_map=self.has_map)+'\nUI hierarchy dumped to: /dev/tty'
        if args==('exec-out','screencap','-p'):
            if self.fail_capture:raise OSError('SYNTHETIC capture unavailable')
            if self.replace_during_capture:self.apk_sha='b'*64
            return png()
        if args[:3]==('shell','input','tap'):
            self.taps+=1
            if self.fail_tap:raise OSError('SYNTHETIC ambiguous action outcome')
            return ''
        if args[:3]==('shell','am','start'):
            self.active=True;self.returns+=1;return ''
        raise AssertionError('Forbidden/unimplemented fake device command: '+repr(args))
    def interrupt(self,viewport):
        assert viewport==(0,0,100,100)
        self.interruptions+=1;self.active=False
        return dict(request='SWIPE_THEN_HOME',input_process_in_flight_at_home=True,sdk_cancel_delivery='UNKNOWN')


class RecipeTest(unittest.TestCase):
    def setUp(self):
        self.tmp=tempfile.TemporaryDirectory();self.addCleanup(self.tmp.cleanup)
        self.root=Path(self.tmp.name);self.apk=self.root/'synthetic.apk';self.apk.write_bytes(b'SYNTHETIC not an APK')
        self.args=argparse.Namespace(serial='emulator-5554',avd='existing-synthetic',source='a'*40,
            apk=self.apk,apk_sha256=hashlib.sha256(self.apk.read_bytes()).hexdigest(),certificate=recipe.CERT,
            apksigner='unused-host-fake',output=self.root/'captures',command='init',step=None,recover=None,settle_seconds=0)
        self.device=FakeDevice(self.args.apk_sha256)
        self.expected_dex=[]
    def dex(self,apk,expected):
        self.expected_dex.append(expected)
        if expected!={'SOURCE_REVISION':'a'*40,'APPLICATION_ID':recipe.PACKAGE}:raise ValueError('SYNTHETIC source differs')
    def execute(self):
        return recipe.execute(self.args,self.device,read_signer=lambda *a:[recipe.CERT],read_dex=self.dex)
    def init(self):return self.execute()
    def step(self,name,recover=None):
        self.args.command='step';self.args.step=name;self.args.recover=recover
        return self.execute()
    def session(self):return recipe.read_json(self.args.output/'session.json')
    def baseline(self):self.init();self.step('baseline')

    def test_phone_and_implicit_serial_fail_before_any_device_command(self):
        for value in ('R58M123','', 'emulator-5554;adb'):
            self.args.serial=value
            with self.subTest(value=value),self.assertRaises(ValueError):self.execute()
        self.assertEqual([],self.device.calls)

    def test_serial_name_alone_never_bypasses_qemu_hardware_and_exact_avd(self):
        for field,bad in (('qemu','0'),('hardware','samsungexynos'),('avd','another-existing-profile')):
            old=getattr(self.device,field);setattr(self.device,field,bad)
            with self.subTest(field=field),self.assertRaises(ValueError):self.init()
            setattr(self.device,field,old)
        self.assertFalse(self.args.output.exists())

    def test_local_hash_and_source_refused_before_device_access(self):
        self.args.apk_sha256='b'*64
        with self.assertRaisesRegex(ValueError,'Local APK'):self.init()
        self.assertEqual([],self.device.calls)
        self.args.apk_sha256=self.device.apk_sha;self.args.source='c'*40
        with self.assertRaisesRegex(ValueError,'source differs'):self.init()
        self.assertEqual([],self.device.calls)

    def test_wrong_multiple_or_unpinned_certificate_refused(self):
        for values in (['b'*64],[recipe.CERT,recipe.CERT],[]):
            with self.subTest(values=values),self.assertRaises(ValueError):
                recipe.execute(self.args,self.device,read_signer=lambda *a:values,read_dex=self.dex)
        self.assertEqual([],self.device.calls)
        self.args.certificate='b'*64
        with self.assertRaises(ValueError):self.init()

    def test_installed_apk_mismatch_never_installs_or_creates_output(self):
        self.device.apk_sha='b'*64
        with self.assertRaisesRegex(ValueError,'Installed APK'):self.init()
        self.assertFalse(self.args.output.exists())
        self.assertFalse(any('install' in c or 'pm clear' in c for c in self.device.calls))

    def test_complete_sequence_has_distinct_app_map_and_provenance_receipts_but_no_gpu_pass(self):
        self.init()
        for step in recipe.STEPS:
            result=self.step(step)
            self.assertEqual('NOT_EVALUATED',result['gpu_verdict'])
            self.assertFalse(result['automatic_visual_pass'])
            directory=self.args.output/Path(self.session()['completed'][-1]['receipt']).parent
            app=recipe.read_json(directory/'app-receipt.json');map_=recipe.read_json(directory/'map-receipt.json')
            self.assertIs(step!='interrupted',app['preview_foreground'])
            self.assertEqual('REQUIRES_INSPECTION',map_['extrusion_pixels'])
            self.assertEqual('UNVERIFIED',map_['native_backend'])
            self.assertEqual(result['provenance']['source'],'a'*40)
            self.assertEqual(result['provenance']['certificate_sha256'],recipe.CERT)
        self.assertEqual((3,1,1),(self.device.taps,self.device.interruptions,self.device.returns))
        self.assertIsNone(self.session()['pending'])
        with self.assertRaises(ValueError):self.step('flat-return')

    def test_order_and_duplicate_steps_are_not_silently_replayed(self):
        self.init()
        with self.assertRaisesRegex(ValueError,'next step'):self.step('inclined')
        self.step('baseline')
        with self.assertRaisesRegex(ValueError,'next step'):self.step('baseline')
        self.assertEqual(0,self.device.taps)

    def test_capture_failure_resumes_capture_without_replaying_returned_tap(self):
        self.baseline();self.device.fail_capture=True
        with self.assertRaises(OSError):self.step('flat')
        self.assertEqual('RETURNED',self.session()['pending']['action_status'])
        self.assertEqual(1,self.device.taps)
        self.device.fail_capture=False
        with self.assertRaisesRegex(ValueError,'explicit recovery'):self.step('flat')
        self.step('flat','capture-current')
        self.assertEqual(1,self.device.taps)
        self.assertEqual(['baseline','flat'],[r['step'] for r in self.session()['completed']])
        self.assertEqual(1,len(list((self.args.output/'flat').glob('*/incomplete.json'))))

    def test_uncertain_action_needs_explicit_retry_not_capture_or_implicit_replay(self):
        self.baseline();self.device.fail_tap=True
        with self.assertRaises(OSError):self.step('flat')
        with self.assertRaisesRegex(ValueError,'outcome unknown'):self.step('flat','capture-current')
        self.assertEqual(1,self.device.taps)
        self.device.fail_tap=False;self.step('flat','retry-action')
        self.assertEqual(2,self.device.taps)

    def test_resume_refuses_changed_installed_apk_and_does_not_touch_ui(self):
        self.baseline();self.device.apk_sha='b'*64
        with self.assertRaisesRegex(ValueError,'Installed APK'):self.step('flat')
        self.assertEqual(0,self.device.taps)
        self.assertEqual(1,len(self.session()['completed']))

    def test_modified_pixels_or_receipt_chain_refused_before_ui_action(self):
        self.baseline()
        directory=self.args.output/Path(self.session()['completed'][0]['receipt']).parent
        (directory/'display.png').write_bytes(b'SYNTHETIC altered')
        with self.assertRaisesRegex(ValueError,'Evidence modified'):self.step('flat')
        self.assertEqual(0,self.device.taps)

    def test_missing_map_or_ambiguous_control_is_incomplete_never_selected_by_first_match(self):
        self.baseline();self.device.duplicate=True
        with self.assertRaisesRegex(ValueError,'One enabled exact'):self.step('flat')
        self.assertEqual(0,self.device.taps)
        self.device.duplicate=False;self.device.has_map=False
        with self.assertRaisesRegex(ValueError,'actual exposed map'):self.step('flat','retry-action')
        self.assertEqual(1,len(self.session()['completed']))

    def test_unrelated_app_cannot_supply_baseline_pixels(self):
        self.init();self.device.active=False
        with self.assertRaisesRegex(ValueError,'Existing app'):self.step('baseline')
        self.assertEqual([],self.session()['completed'])

    def test_apk_replaced_during_pixels_is_not_admitted_under_old_provenance(self):
        self.init();self.device.replace_during_capture=True
        with self.assertRaisesRegex(ValueError,'Installed APK'):self.step('baseline')
        self.assertEqual([],self.session()['completed'])
        self.assertIsNotNone(self.session()['pending'])
        self.assertTrue(list((self.args.output/'baseline').glob('*/incomplete.json')))

    def test_recovered_capture_keeps_original_action_receipt_without_claiming_sdk_cancel(self):
        self.baseline();self.device.fail_capture=True
        with self.assertRaises(OSError):self.step('flat')
        attempt=self.session()['pending']['attempt']
        self.device.fail_capture=False;self.step('flat','capture-current')
        directory=self.args.output/Path(self.session()['completed'][-1]['receipt']).parent
        action=recipe.read_json(directory/'action-receipt.json')
        self.assertTrue(action['recovered_capture']);self.assertEqual(attempt,action['action_attempt'])
        self.assertFalse(action['observation']['ui_selection_is_gpu_proof'])
        self.assertEqual(1,self.device.taps)

    def test_system_dialog_cannot_masquerade_as_resumed_app_pixels(self):
        self.init();self.device.window_package='com.android.permissioncontroller'
        with self.assertRaisesRegex(ValueError,'Existing app'):self.step('baseline')
        self.assertEqual([],self.session()['completed'])

    def test_old_resumed_stack_does_not_override_top_resumed_launcher(self):
        def call(*args):
            if args==('shell','dumpsys','activity','activities'):
                return 'mResumedActivity=ActivityRecord '+recipe.PACKAGE+'/MainActivity\ntopResumedActivity=ActivityRecord com.android.launcher/MainActivity'
            raise AssertionError('Must reject before window read')
        self.assertFalse(recipe.foreground(call))

    def test_output_and_stage_symlinks_refused(self):
        other=self.root/'other';other.mkdir();self.args.output.symlink_to(other,target_is_directory=True)
        with self.assertRaisesRegex(ValueError,'symlink'):self.init()
        self.args.output.unlink();self.init()
        (self.args.output/'baseline').symlink_to(other,target_is_directory=True)
        with self.assertRaisesRegex(ValueError,'symlink'):self.step('baseline')

    def test_new_driver_or_provenance_cannot_resume_old_session(self):
        self.baseline();state=self.session();state['provenance']['driver_sha256']='b'*64
        recipe.write_json(self.args.output/'session.json',state)
        with self.assertRaisesRegex(ValueError,'provenance/driver'):self.step('flat')
        self.assertEqual(0,self.device.taps)


if __name__=='__main__':unittest.main()
