import importlib.util
from pathlib import Path
import unittest

spec=importlib.util.spec_from_file_location('external_ui',Path(__file__).with_name('external_ui.py'))
module=importlib.util.module_from_spec(spec);spec.loader.exec_module(module)

class ExternalUiTest(unittest.TestCase):
    def test_only_the_focused_pixel_launcher_anr_is_recoverable(self):
        self.assertEqual('PIXEL_LAUNCHER',module.focused_error('mCurrentFocus=Window{0 u0 Application Not Responding: com.google.android.apps.nexuslauncher}', 'fixture.debug'))
        self.assertIsNone(module.focused_error('Window{Application Not Responding: com.google.android.apps.nexuslauncher}', 'fixture.debug'))
        self.assertEqual('OTHER_APP',module.focused_error('mCurrentFocus=Window{0 u0 Application Not Responding: com.google.android.apps.nexuslauncher.other}', 'fixture.debug'))

    def test_target_error_is_never_a_launcher_recovery(self):
        for label in ['Not Responding','Error']:
            self.assertEqual('TARGET_APP',module.focused_error('mCurrentFocus=Window{0 u0 Application '+label+': fixture.debug}', 'fixture.debug'))
        self.assertEqual('OTHER_APP',module.focused_error('mCurrentFocus=Window{0 u0 Application Error: other.app}', 'fixture.debug'))

    def test_physical_devices_never_start_the_monitor(self):
        calls=[]
        m=module.ExternalUiMonitor(lambda *a,**kw:calls.append(a),dict(emulator='0',hardware='samsung'),'fixture.debug')
        m.start();m.stop();self.assertIsNone(m.thread);self.assertEqual([],calls)

    def test_target_anr_is_recorded_but_not_closed(self):
        calls=[]
        def call(*args,**kw):
            calls.append(args);m.stop_event.set()
            return 'mCurrentFocus=Window{0 u0 Application Not Responding: fixture.debug}'
        m=module.ExternalUiMonitor(call,dict(emulator='1',hardware='ranchu'),'fixture.debug')
        m._run()
        self.assertTrue(m.metadata['target_error_seen'])
        self.assertFalse(any('force-stop' in a for a in calls))

    def test_launcher_recovery_exports_only_reason_category(self):
        calls=[]
        def call(*args,**kw):
            calls.append(args)
            if 'window' in args:return 'mCurrentFocus=Window{0 u0 Application Not Responding: com.google.android.apps.nexuslauncher}'
            if 'lastanr' in args:return 'Input dispatching timed out PRIVATE fixture value'
            m.stop_event.set();return ''
        m=module.ExternalUiMonitor(call,dict(emulator='1',hardware='ranchu'),'fixture.debug')
        m._run()
        self.assertEqual(1,m.metadata['launcher_anr_recoveries'])
        self.assertEqual('INPUT_DISPATCH',m.metadata['reason_kind'])
        self.assertNotIn('PRIVATE',str(m.metadata))
        self.assertIn(('shell','am','force-stop',module.LAUNCHER),calls)
