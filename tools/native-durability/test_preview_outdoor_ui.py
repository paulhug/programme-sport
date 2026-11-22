"""Synthetic host guard checks; these are not native Outdoor evidence."""
import os
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch
import xml.etree.ElementTree as ET

from preview_outdoor_ui import AVD, CERT, PACKAGE, Incomplete, PreviewOutdoorUi, journal_count


def journal(count=0, query='', sport='Tous les sports', empty=True):
    tree = ET.Element('hierarchy')
    for text in ('Ton histoire sportive, activité par activité.', f'{count} activités trouvées',
                 sport, *(['Aucune activité enregistrée'] if empty else [])):
        ET.SubElement(tree, 'node', package=PACKAGE, text=text)
    ET.SubElement(tree, 'node', package=PACKAGE, text=query, attrib={'class': 'android.widget.EditText'})
    return tree


class PreviewOutdoorSafetyTest(unittest.TestCase):
    def test_empty_filtered_results_cannot_admit_a_recording_or_deletion(self):
        self.assertEqual(0, journal_count(journal()))
        for tree in (journal(query='SYNTHETIC'), journal(sport='Course'), journal(empty=False)):
            with self.assertRaises(Incomplete):
                journal_count(tree)

    def test_phone_and_other_avd_are_rejected_before_any_ui_mutation(self):
        environment = dict(GITHUB_ACTIONS='true', GITHUB_REPOSITORY='paulhug/programme-sport',
                           PUBLISH_RELEASE='false', VALIDATION_ONLY='true', DIAGNOSTIC='none')
        for qemu, avd in (('0', AVD), ('1', 'preview-upgrade'), ('1', 'preview-first-consent'), ('1', 'preview-assistant')):
            commands = []
            def device(*args):
                commands.append(args)
                if args == ('shell', 'getprop', 'ro.kernel.qemu'):
                    return qemu
                if args == ('emu', 'avd', 'name'):
                    return avd+'\nOK\n'
                raise AssertionError('No further command may be sent to an unowned device')
            with patch.dict(os.environ, environment), self.assertRaises(ValueError):
                PreviewOutdoorUi(device, device, AVD, package=PACKAGE, certificate=CERT,
                                 output=Path(tempfile.gettempdir())/'SYNTHETIC-refused')
            self.assertFalse(any('input' in cmd or 'install' in cmd for cmd in commands))

    def test_nonempty_or_unobservable_journal_stops_before_recording(self):
        # Exercise the actual run boundary with a refused baseline; no ADB fake
        # invents a passing Outdoor flow or a rendering result.
        driver = object.__new__(PreviewOutdoorUi)
        driver.report = dict(complete=False, status='INCOMPLETE')
        driver.journal = lambda: 1
        driver.capture = lambda phase: None
        driver.ui = None  # Any attempted recording gesture would fail this test.
        report = driver.run()
        self.assertFalse(report['complete'])
        self.assertIn('not empty', report['reason'])


if __name__ == '__main__':
    unittest.main()
