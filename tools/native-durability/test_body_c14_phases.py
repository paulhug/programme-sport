"""Host tests for CI. No device, file preparation, ADB or health data."""
import importlib.util
import contextlib
import io
import json
from pathlib import Path
import re
import tempfile
import unittest
from unittest.mock import patch

spec = importlib.util.spec_from_file_location('body_phases', Path(__file__).with_name('body-c14-phases.py'))
module = importlib.util.module_from_spec(spec)
spec.loader.exec_module(module)
SHA = 'a' * 40


def rows():
    return [dict(phase=p, durationNs=17, sourceSha=SHA) for p in sorted(module.PHASES)]


class BodyPhaseContractTest(unittest.TestCase):
    def test_exact_complete_receipt_and_nonmutating_command(self):
        self.assertEqual(set(module.receipt(rows(), SHA)), module.PHASES)
        command = module.command(SHA)
        self.assertIn(module.SELECTOR, command)
        self.assertIn('nativeD20IsolatedFixture true', command)
        self.assertIn(module.CONTRACT, command)
        self.assertNotIn('warm-open-region-phases-v1', command)
        for forbidden in ('pm clear', 'uninstall', 'install ', 'run-as', 'rm ', 'settings put'):
            self.assertNotIn(forbidden, command)

    def test_extra_text_partial_duplicate_source_or_bad_duration_refused(self):
        variants = []
        value = rows(); value[0]['text'] = 'PRIVATE'; variants.append(value)
        variants.append(rows()[:-1])
        value = rows(); value[0] = value[1]; variants.append(value)
        value = rows(); value[0]['sourceSha'] = 'b' * 40; variants.append(value)
        for bad in (True, -1, 0.1, '17', 120_000_000_001):
            value = rows(); value[0]['durationNs'] = bad; variants.append(value)
        for value in variants:
            with self.subTest(value=value):
                with self.assertRaises(ValueError):
                    module.receipt(value, SHA)

    def test_duplicate_json_field_is_refused(self):
        with self.assertRaises(ValueError):
            module.unique_object([('sourceSha', SHA), ('sourceSha', 'b' * 40)])

    def test_unstamped_source_refused_before_printing_command(self):
        for sha in ('0' * 40, 'a' * 8, 'a' * 40 + '; extra'):
            with self.assertRaises(ValueError):
                module.command(sha)

    def test_old_direct_warm_bench_is_not_a_comparable_v2_host_measurement(self):
        value=rows()
        next(row for row in value if row['phase']=='OPEN_KNOWN_FACTS_SEMANTICS')['phase']='OPEN_KNOWN_READINGS_SEMANTICS'
        with self.assertRaises(ValueError):
            module.receipt(value,SHA)

    def test_each_required_causal_order_is_checked_without_ordering_upper_bound_against_first_draw(self):
        for first,later in (
                ('OPEN_KNOWN_FACTS_SEMANTICS','OPEN_INTERACTIVE_DETAILS_SEMANTICS'),
                ('OPEN_MINIMAL_HARDWARE_COMMIT','OPEN_INTERACTIVE_DETAILS_SEMANTICS'),
                ('OPEN_MINIMAL_DRAW_DURATION','OPEN_MINIMAL_HARDWARE_COMMIT'),
                ('REGION_MINIMAL_DRAW_DURATION','REGION_MINIMAL_HARDWARE_COMMIT'),
                ('REGION_MINIMAL_HARDWARE_COMMIT','REGION_HISTORY_SEMANTICS')):
            value=rows();next(row for row in value if row['phase']==first)['durationNs']=18
            with self.subTest(first=first,later=later), self.assertRaises(ValueError):
                module.receipt(value,SHA)
        value=rows()
        next(row for row in value if row['phase']=='OPEN_KNOWN_FACTS_SEMANTICS')['durationNs']=18
        next(row for row in value if row['phase']=='OPEN_INTERACTIVE_DETAILS_SEMANTICS')['durationNs']=19
        # A polling upper bound may observe already-known facts after the GPU commit.
        self.assertEqual(18,module.receipt(value,SHA)['OPEN_KNOWN_FACTS_SEMANTICS'])

    def test_device_status_needs_one_successful_completion_even_after_complete_phase_json(self):
        status='INSTRUMENTATION_STATUS: bodyC14Phases='+json.dumps(rows())+'\n'
        with tempfile.TemporaryDirectory() as directory:
            path=Path(directory)/'synthetic.log'
            path.write_text(status+'INSTRUMENTATION_CODE: -1\n')
            self.assertEqual(module.PHASES,set(module.read(path,SHA)))
            for tail in ('','INSTRUMENTATION_CODE: 0\n','INSTRUMENTATION_CODE: -1\nINSTRUMENTATION_CODE: -1\n',
                         'INSTRUMENTATION_CODE: -1\nINSTRUMENTATION_FAILED: PRIVATE\n',
                         'INSTRUMENTATION_CODE: -1\nINSTRUMENTATION_STATUS: stack=PRIVATE\n'):
                path.write_text(status+tail)
                with self.subTest(tail=tail),self.assertRaises(ValueError):
                    module.read(path,SHA)
            path.write_text(status+status+'INSTRUMENTATION_CODE: -1\n')
            with self.assertRaises(ValueError):module.read(path,SHA)

    def test_cli_refusal_never_echoes_private_message_path_or_payload(self):
        private='SYNTHETIC_PRIVATE_health_note_token_cursor_password'
        with tempfile.TemporaryDirectory() as directory:
            path=Path(directory)/private
            value=rows();value[0]['private']=private
            path.write_text(json.dumps(value))
            stdout=io.StringIO();stderr=io.StringIO()
            with patch('sys.argv',['body-c14-phases.py','compare','--before',str(path),'--before-source',SHA,
                                   '--after',str(path),'--after-source',SHA]):
                with contextlib.redirect_stdout(stdout),contextlib.redirect_stderr(stderr),self.assertRaises(SystemExit) as exit:
                    module.main()
            self.assertEqual(2,exit.exception.code)
            self.assertEqual('',stdout.getvalue())
            self.assertEqual('C14_PHASE_RECEIPT_REFUSED\n',stderr.getvalue())

    def test_android_collector_phase_parity_host_binding_and_real_image_are_required(self):
        root=Path(__file__).resolve().parents[2]
        android=root/'app-ui/src/androidTest/kotlin/com/programmesport/adaptive'
        ledger=(android/'BodyC14PhaseReceipt.kt').read_text()
        enum=ledger.split('enum class Phase {',1)[1].split('}',1)[0]
        self.assertEqual(module.PHASES,set(re.findall(r'\b(?:OPEN|REGION)_[A-Z_]+\b',enum)))
        bench=(android/'NativeDigitalBodyC14PhasesDeviceTest.kt').read_text()
        self.assertIn('rememberBodyFactsRead(snapshot',bench)
        self.assertIn('exists("body-known-facts")',bench)
        self.assertIn('image.frame.hardwareCommitted && image.frame.silhouette && !image.detailsComposed',bench)
        self.assertIn(module.CONTRACT,bench)
        # Three output fields only, no fixture values, region identity, notes or coordinates.
        fields=re.findall(r'\.put\("(\w+)"',bench)
        self.assertEqual(['phase','durationNs','sourceSha'],fields)
        self.assertNotIn('CountDownLatch',bench)  # No artificial atlas delay in a performance receipt.
        body=(root/'app-ui/src/main/kotlin/com/programmesport/adaptive/DigitalBody2027.kt').read_text()
        self.assertIn('frameOwner = sourceOwner',body)
        self.assertIn('listOf(frameOwner, figure, picture, reading, selectionOverlay)',body)


if __name__ == '__main__':
    unittest.main()
