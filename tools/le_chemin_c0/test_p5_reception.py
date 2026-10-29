import unittest
from unittest.mock import patch
import report

class P5ReceptionTest(unittest.TestCase):
    def test_stale_p5_production_is_refused(self):
        original=report.digest
        with patch.object(report,'digest',side_effect=lambda p:'0'*64 if p==report.ROOT/'app-ui/src/main/kotlin/com/programmesport/adaptive/TimelineHealthBand.kt' else original(p)):
            with self.assertRaisesRegex(report.InvalidProposal,'P5 fingerprint mismatch'):
                report.runtime_protection(report.ROOT,report.ANDROID_BASELINE)
    def test_previous_health_receipt_is_not_rewritten(self):
        import subprocess
        self.assertEqual((report.ROOT/report.HEALTH_CONTEXT).read_bytes(),subprocess.check_output(['git','-C',str(report.ROOT),'show',report.P5_BASELINE+':'+str(report.HEALTH_CONTEXT)]))
