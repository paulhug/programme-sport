import copy
import tempfile
import unittest
from pathlib import Path
import xml.etree.ElementTree as ET

from audit_apk_security import manifest_checks
from audit_merged_manifest import ANDROID as A, audit, tree

ROOT = Path(__file__).resolve().parents[1]


class MergedManifestPolicyTest(unittest.TestCase):
    def setUp(self):
        # Public source + explicit synthetic dependency merge. Real merged output is
        # measured separately; the test never labels this fixture a compiled APK.
        self.directory = tempfile.TemporaryDirectory()
        self.addCleanup(self.directory.cleanup)
        self.root = Path(self.directory.name)
        self.manifest = self.root / 'AndroidManifest.xml'
        self.xml = self.root / 'xml'
        self.xml.mkdir()
        for filename in ['network_security_config.xml', 'data_extraction_rules.xml']:
            (self.xml / filename).write_bytes((ROOT / 'app-ui/src/main/res/xml' / filename).read_bytes())
        self.node = ET.parse(ROOT / 'app-ui/src/main/AndroidManifest.xml').getroot()
        package = 'com.programmesport.adaptive.preview'
        self.node.set('package', package)
        for child in list(self.node):
            if child.get('{http://schemas.android.com/tools}node') == 'remove':
                self.node.remove(child)
        ET.SubElement(self.node, 'uses-sdk', {A+'minSdkVersion': '34', A+'targetSdkVersion': '37'})
        own = package + '.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION'
        for permission in ['android.permission.ACCESS_NETWORK_STATE', 'android.permission.WAKE_LOCK', 'android.permission.RECEIVE_BOOT_COMPLETED',
                           # com.google.mlkit:genai-prompt:1.0.0-beta5/AndroidManifest.xml (existing Nano client).
                           'com.google.android.apps.aicore.service.BIND_SERVICE', own]:
            ET.SubElement(self.node, 'uses-permission', {A+'name': permission})
        ET.SubElement(self.node, 'permission', {A+'name': own, A+'protectionLevel': 'signature'})
        app = self.node.find('application')
        for child in list(app):
            if child.get('{http://schemas.android.com/tools}node') == 'remove':
                app.remove(child)
        for child in app:
            for attr in ['name', 'targetActivity']:
                value = child.get(A+attr)
                if value and value.startswith('.'):
                    child.set(A+attr, 'com.programmesport.adaptive' + value)
        components = [
            ('receiver', 'androidx.profileinstaller.ProfileInstallReceiver', True, 'android.permission.DUMP'),
            ('service', 'androidx.work.impl.background.systemjob.SystemJobService', True, 'android.permission.BIND_JOB_SERVICE'),
            ('receiver', 'androidx.work.impl.utils.ForceStopRunnable$BroadcastReceiver', False, None),
            ('receiver', 'androidx.work.impl.background.systemalarm.RescheduleReceiver', False, None),
        ]
        for kind, name, exported, permission in components:
            attrs = {A+'name': name, A+'exported': str(exported).lower(), A+'directBootAware': 'false'}
            if permission:
                attrs[A+'permission'] = permission
            ET.SubElement(app, kind, attrs)

    def check(self):
        ET.ElementTree(self.node).write(self.manifest, encoding='utf-8')
        return audit(self.manifest, self.xml)

    def test_shared_apk_policy_accepts_reviewed_synthetic_merge(self):
        self.assertTrue(self.check()['passed'])
        self.assertTrue(all(c['passed'] for c in manifest_checks(tree(self.node))))

    def test_unexpected_transitive_permission_and_export_fail(self):
        original = copy.deepcopy(self.node)
        for permission in ['android.permission.ACCESS_BACKGROUND_LOCATION',
                           'com.google.android.apps.aicore.service.BIND_SERVICE_EXTRA',
                           'com.google.android.apps.aicore.service.UNREVIEWED_SERVICE',
                           'synthetic.permission.UNKNOWN']:
            with self.subTest(permission=permission):
                self.node = copy.deepcopy(original)
                ET.SubElement(self.node, 'uses-permission', {A+'name': permission})
                report = self.check()
                self.assertFalse(report['passed'])
                self.assertFalse(next(c['passed'] for c in report['checks'] if c['check'] == 'permissions_allowlist'))
        self.node = original
        ET.SubElement(self.node.find('application'), 'provider', {A+'name': 'synthetic.Provider', A+'exported': 'true'})
        self.assertFalse(self.check()['passed'])
        self.node.find('application')[-1].attrib.pop(A+'exported')
        self.assertFalse(self.check()['passed'])

    def test_reviewed_widgets_cannot_change_name_type_permission_or_export(self):
        original = copy.deepcopy(self.node)
        for name in ['GlanceSmallWidget', 'GlanceWideWidget']:
            for attr, value in [('name', 'synthetic.OtherWidget'), ('permission', 'android.permission.DUMP'),
                                ('exported', 'false'), ('tag', 'service')]:
                with self.subTest(widget=name, mutation=attr):
                    self.node = copy.deepcopy(original)
                    widget = next(n for n in self.node.find('application')
                                  if n.get(A+'name') == 'com.programmesport.adaptive.' + name)
                    if attr == 'tag':
                        widget.tag = value
                    else:
                        widget.set(A+attr, value)
                    self.assertFalse(self.check()['passed'])
        self.node = copy.deepcopy(original)
        ET.SubElement(self.node.find('application'), 'receiver',
                      {A+'name': 'com.programmesport.adaptive.GlanceThirdWidget', A+'exported': 'true'})
        self.assertFalse(self.check()['passed'])

    def test_widget_update_filters_cannot_admit_other_actions_categories_or_deep_links(self):
        original = copy.deepcopy(self.node)
        for name in ['GlanceSmallWidget', 'GlanceWideWidget']:
            for mutation in ['action', 'extra-action', 'category', 'deep-link', 'extra-filter', 'missing-filter']:
                with self.subTest(widget=name, mutation=mutation):
                    self.node = copy.deepcopy(original)
                    widget = next(n for n in self.node.find('application')
                                  if n.get(A+'name') == 'com.programmesport.adaptive.' + name)
                    intent = widget.find('intent-filter')
                    if mutation == 'action':
                        intent.find('action').set(A+'name', 'synthetic.OPEN')
                    elif mutation == 'extra-action':
                        ET.SubElement(intent, 'action', {A+'name': 'synthetic.OPEN'})
                    elif mutation == 'category':
                        ET.SubElement(intent, 'category', {A+'name': 'android.intent.category.DEFAULT'})
                    elif mutation == 'deep-link':
                        ET.SubElement(intent, 'data', {A+'scheme': 'https'})
                    elif mutation == 'extra-filter':
                        widget.append(copy.deepcopy(intent))
                    else:
                        widget.remove(intent)
                    report = self.check()
                    self.assertFalse(report['passed'])
                    widget_check = next(c for c in report['checks']
                                        if c['check'] == 'glance_widgets_exact_update_intent_only')
                    self.assertFalse(widget_check['passed'])

    def test_active_service_type_and_subtype_cannot_be_generalized(self):
        original = copy.deepcopy(self.node)
        active = next(n for n in self.node.find('application') if n.get(A+'name') == 'com.programmesport.adaptive.ActiveSessionService')
        active.set(A+'foregroundServiceType', 'health')
        self.assertFalse(self.check()['passed'])
        self.node = copy.deepcopy(original)
        active = next(n for n in self.node.find('application') if n.get(A+'name') == 'com.programmesport.adaptive.ActiveSessionService')
        active.remove(active.find('property'))
        self.assertFalse(self.check()['passed'])
        self.node = original
        ET.SubElement(self.node.find('application'), 'service', {A+'name': 'synthetic.OtherTimer', A+'exported': 'false', A+'foregroundServiceType': 'specialUse'})
        self.assertFalse(self.check()['passed'])

    def test_active_service_cannot_be_exported_or_lose_required_permissions(self):
        active = next(n for n in self.node.find('application') if n.get(A+'name') == 'com.programmesport.adaptive.ActiveSessionService')
        active.set(A+'exported', 'true')
        self.assertFalse(self.check()['passed'])
        active.set(A+'exported', 'false')
        notification = next(n for n in self.node.findall('uses-permission') if n.get(A+'name') == 'android.permission.POST_NOTIFICATIONS')
        self.node.remove(notification)
        self.assertFalse(self.check()['passed'])

    def test_outdoor_recording_is_private_location_only_with_exact_permission(self):
        original = copy.deepcopy(self.node)
        recording = next(n for n in self.node.find('application') if n.get(A+'name') == 'com.programmesport.adaptive.OutdoorRecordingService')
        for attr, value in [('exported', 'true'), ('foregroundServiceType', 'health'), ('stopWithTask', 'true')]:
            old = recording.get(A+attr)
            recording.set(A+attr, value)
            self.assertFalse(self.check()['passed'])
            recording.set(A+attr, old)
        permission = next(n for n in self.node.findall('uses-permission') if n.get(A+'name') == 'android.permission.FOREGROUND_SERVICE_LOCATION')
        self.node.remove(permission)
        self.assertFalse(self.check()['passed'])
        self.node = original

    def test_assistant_turn_service_is_private_short_service_only(self):
        turn = next(n for n in self.node.find('application') if n.get(A+'name') == 'com.programmesport.adaptive.AssistantTurnService')
        for attr, value in [('exported', 'true'), ('foregroundServiceType', 'dataSync'), ('stopWithTask', 'false')]:
            old = turn.get(A+attr)
            turn.set(A+attr, value)
            self.assertFalse(self.check()['passed'])
            if old is None: del turn.attrib[A+attr]
            else: turn.set(A+attr, old)
        self.assertTrue(self.check()['passed'])

    def test_backup_cleartext_and_deep_link_are_not_silently_accepted(self):
        app = self.node.find('application')
        for name in ['allowBackup', 'usesCleartextTraffic', 'fullBackupContent']:
            with self.subTest(name=name):
                app.set(A+name, 'true')
                self.assertFalse(self.check()['passed'])
                app.set(A+name, 'false')
        intent = ET.SubElement(app.find('activity'), 'intent-filter')
        ET.SubElement(intent, 'data', {A+'scheme': 'file'})
        self.assertFalse(self.check()['passed'])

    def test_gpx_share_is_the_only_admitted_file_entry(self):
        main = self.node.find('application').find('activity')
        self.assertTrue(main.get(A+'name').endswith('.MainActivity'))
        names = {c['check']: c['passed'] for c in manifest_checks(tree(self.node))}
        self.assertTrue(names['gpx_share_filter_exact'] and names['no_deep_link_or_file_intent_entry'])
        share = [f for f in main.findall('intent-filter') if f.find('action').get(A+'name') == 'android.intent.action.SEND'][0]
        for attrs in [{A+'mimeType': 'image/*'}, {A+'mimeType': 'application/gpx+xml', A+'scheme': 'file'}]:
            with self.subTest(attrs=attrs):
                extra = ET.SubElement(share, 'data', attrs)
                self.assertFalse({c['check']: c['passed'] for c in manifest_checks(tree(self.node))}['no_deep_link_or_file_intent_entry'])
                share.remove(extra)
        view = ET.SubElement(share, 'action', {A+'name': 'android.intent.action.VIEW'})
        self.assertFalse({c['check']: c['passed'] for c in manifest_checks(tree(self.node))}['no_deep_link_or_file_intent_entry'])
        share.remove(view)

    def test_user_ca_and_device_transfer_include_fail(self):
        p = self.xml / 'network_security_config.xml'
        original = p.read_text()
        p.write_text(original.replace('src="system"', 'src="user"'))
        self.assertFalse(self.check()['passed'])
        p.write_text(original)
        p = self.xml / 'data_extraction_rules.xml'
        p.write_text(p.read_text().replace('</device-transfer>', '<include domain="database" path="."/></device-transfer>'))
        self.assertFalse(self.check()['passed'])


if __name__ == '__main__':
    unittest.main()
