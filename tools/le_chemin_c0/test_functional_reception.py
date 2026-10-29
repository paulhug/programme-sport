"""An authorized functional change must still match its reviewed production bytes."""
from pathlib import Path
import unittest
from unittest.mock import patch
import report

class FunctionalReceiptTest(unittest.TestCase):
    def test_a_stale_production_fingerprint_is_refused(self):
        original = report.digest
        def changed(path):
            return '0'*64 if path == report.ROOT/'data-local/src/main/kotlin/com/programmesport/LocalStore.kt' else original(path)
        with patch.object(report, 'digest', side_effect=changed):
            with self.assertRaisesRegex(report.InvalidProposal, 'Functional fingerprint mismatch'):
                report.runtime_protection(report.ROOT, report.ANDROID_BASELINE)


class HealthReceiptTest(unittest.TestCase):
    def test_stale_health_fingerprint_is_refused(self):
        original=report.digest
        def changed(path):
            return '0'*64 if path==report.ROOT/'data-local/src/main/kotlin/com/programmesport/healtharchive/HealthFineReadSession.kt' else original(path)
        with patch.object(report,'digest',side_effect=changed):
            with self.assertRaisesRegex(report.InvalidProposal,'Health fingerprint mismatch'):
                report.runtime_protection(report.ROOT,report.ANDROID_BASELINE)
    def test_stale_c5_protocol_fingerprint_is_refused(self):
        original=report.digest
        def changed(path):
            return '0'*64 if path==report.ROOT/'docs/chemin/c5/protocoles/protocols.json' else original(path)
        with patch.object(report,'digest',side_effect=changed):
            with self.assertRaisesRegex(report.InvalidProposal,'C5 protocol fingerprint mismatch'):
                report.runtime_protection(report.ROOT,report.ANDROID_BASELINE)
