import unittest
from outdoor_ci_scope import needs_native,WORKFLOW

class OutdoorCiScopeTest(unittest.TestCase):
    def test_documentary_synchronize_does_not_rebuild_apks(self):
        self.assertFalse(needs_native('synchronize',True,['HANDOFF.md','KNOWN_ISSUES.md','docs/evidence/outdoor/RECEPTION.md']))
    def test_every_original_native_input_still_requires_qualification(self):
        for path in [WORKFLOW,'app-ui/src/main/example.kt','app-ui/src/androidTest/example.kt','connectors/src/main/example.kt','tools/native-durability/ui_platform.py']:
            self.assertTrue(needs_native('synchronize',True,[path]))
    def test_missing_history_and_initial_or_reopened_pr_never_skip_native(self):
        self.assertTrue(needs_native('synchronize',False,[]))
        self.assertTrue(needs_native('opened',True,[]))
        self.assertTrue(needs_native('reopened',True,[]))
