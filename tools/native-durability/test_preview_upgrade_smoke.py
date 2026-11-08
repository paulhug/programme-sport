import importlib.util
import json
from pathlib import Path
import unittest

spec = importlib.util.spec_from_file_location('preview_upgrade_smoke', Path(__file__).with_name('preview_upgrade_smoke.py'))
module = importlib.util.module_from_spec(spec)
spec.loader.exec_module(module)


class UpgradeRequestTest(unittest.TestCase):
    def good(self):
        return dict(old_artifact_id='12', new_artifact_id='34', old_apk_sha256='a'*64,
                    new_apk_sha256='b'*64, old_source='c'*40, new_source='d'*40)

    def test_exact_request_survives_without_shell_interpretation(self):
        self.assertEqual(self.good(), module.request(json.dumps(self.good())))

    def test_rejects_injection_wrong_types_unknown_duplicate_and_same_source(self):
        for key, value in [('old_artifact_id', '12;touch /tmp/unwanted'), ('new_artifact_id', 34),
                           ('old_source', 'HEAD'), ('new_source', 'c'*40), ('other', 'extra')]:
            case = self.good()
            case[key] = value
            with self.subTest(key=key), self.assertRaises(ValueError):
                module.request(json.dumps(case))
        with self.assertRaises(ValueError):
            module.request('{"old_source":"a","old_source":"b"}')

    def test_consent_click_stays_inside_actual_map_card(self):
        card = '<node><node text="' + module.CONSENT_PROMPT + '"/><node><node text="Autoriser" enabled="true" bounds="[20,40][100,80]"/></node></node>'
        xml = '<hierarchy><node text="Autoriser" enabled="true" bounds="[0,0][10,10]"/>' + card + '</hierarchy>'
        self.assertEqual((60, 60), module.consent_point(xml))
        self.assertIsNone(module.consent_point('<hierarchy><node text="Autoriser"/></hierarchy>'))
        for changed in (card.replace('enabled="true"', 'enabled="false"'),
                        card.replace('[20,40][100,80]', '[20,40][20,80]'),
                        card.replace('</node></node>', '<node text="Autoriser"/></node></node>')):
            with self.assertRaises(ValueError):
                module.consent_point('<hierarchy>' + changed + '</hierarchy>')

    def test_activity_identity_detects_same_process_activity_recreation(self):
        component = module.PACKAGE + '/.MainActivity'
        before = 'mResumedActivity: ActivityRecord{abc123 u0 ' + component + ' t12}'
        identity = module.resumed_identity('1234\n', before)
        duplicate = before + '\n topResumedActivity: ActivityRecord{abc123 u0 ' + component + ' t12}'
        self.assertEqual(identity, module.resumed_identity('1234', duplicate))
        self.assertNotEqual(identity, module.resumed_identity('1234', before.replace('abc123', 'def456')))
        self.assertNotEqual(identity, module.resumed_identity('1235', before))
        for pid, activity in [('1234 1235', before), ('', before), ('1234', before.replace(module.PACKAGE, 'other.package')),
                              ('1234', before + '\n' + before.replace('abc123', 'def456')),
                              ('1234', before + '\n' + before.replace('mResumedActivity', 'topResumedActivity').replace(module.PACKAGE, 'foreign.package'))]:
            with self.assertRaises(ValueError):
                module.resumed_identity(pid, activity)

    def test_smoke_graph_excludes_all_normal_producer_jobs(self):
        workflow = Path(__file__).resolve().parents[2] / '.github/workflows/build-preview.yml'
        text = workflow.read_text()
        self.assertIn("preflight:\n    if: ${{ inputs.upgrade_smoke == '' }}", text)
        self.assertIn("always() && inputs.upgrade_smoke == ''", text)
        smoke = text.split('\n  upgrade-smoke:', 1)[1]
        self.assertNotIn('gradlew', smoke)
        self.assertNotIn('secrets.', smoke)
        self.assertIn('actions: read', smoke)
