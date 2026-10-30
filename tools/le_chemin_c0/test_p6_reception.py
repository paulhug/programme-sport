import unittest
from unittest.mock import patch
import subprocess
import report

class P6ReceptionTest(unittest.TestCase):
    def test_tampered_simulator_controller_is_refused(self):
        original=report.digest
        with patch.object(report,'digest',side_effect=lambda p:'0'*64 if p==report.ROOT/'app-ui/src/main/kotlin/com/programmesport/adaptive/TrajectorySimulationController.kt' else original(p)):
            with self.assertRaisesRegex(report.InvalidProposal,'P6 fingerprint mismatch'):
                report.runtime_protection(report.ROOT,report.ANDROID_BASELINE)
    def test_current_simulator_source_cannot_hide_behind_historical_owner_pin(self):
        original=report.digest
        with patch.object(report,'digest',side_effect=lambda p:'0'*64 if p==report.ROOT/'engine-core/src/main/kotlin/com/programmesport/TrajectorySimulator.kt' else original(p)):
            with self.assertRaisesRegex(report.InvalidProposal,'P6 fingerprint mismatch'):
                report.validate(report.load(),report.ROOT)
    def test_historical_p5_receipt_stays_exact(self):
        self.assertEqual((report.ROOT/report.P5_CONTEXT).read_bytes(),subprocess.check_output(['git','-C',str(report.ROOT),'show',report.P6_BASELINE+':'+str(report.P5_CONTEXT)]))
    def test_p6_does_not_make_ontological_decisions(self):
        import json
        c=json.loads((report.ROOT/report.P6_CONTEXT).read_text())
        self.assertIs(c['runtime_enabled'],False);self.assertIs(c['dispatch_enabled'],False);self.assertEqual('CLOSED',c['C2'])
