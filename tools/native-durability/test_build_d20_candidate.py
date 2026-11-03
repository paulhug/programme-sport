"""D20 builder boundary tests. Synthetic paths/certificates only; no key or APK created."""
import argparse
from contextlib import redirect_stderr, redirect_stdout
import io
import os
from pathlib import Path
import tempfile
import time
import unittest
from unittest.mock import patch

import build_d20_candidate as b


class D20BuilderTest(unittest.TestCase):
    def test_missing_key_refuses_before_any_keytool_or_build(self):
        with patch.object(b, 'run') as run:
            with self.assertRaisesRegex(ValueError, 'HISTORICAL_D20_KEY_NOT_CONFIGURED'):
                b.verify_key(Path('/unused'), {})
            run.assert_not_called()

    def test_wrong_public_certificate_is_not_resigned_or_silently_replaced(self):
        with patch.object(b, 'configured_key', return_value=Path('/outside/existing-store')), \
                patch.object(b, 'tool', return_value='/jdk/bin/keytool'), \
                patch.object(b, 'run', return_value=b'SYNTHETIC public certificate bytes') as run:
            with self.assertRaisesRegex(ValueError, 'CONFIGURED_CERTIFICATE_IS_NOT_HISTORICAL_D20'):
                b.verify_key(Path('/jdk'), {'SPORT_PREVIEW_KEY_ALIAS': 'SYNTHETIC-alias'})
            command = run.call_args.args[0]
            self.assertIn('-exportcert', command)
            self.assertNotIn('-genkeypair', command)
            self.assertEqual(command[-1], 'SPORT_PREVIEW_STORE_PASSWORD')

    def test_oversized_public_certificate_refused(self):
        with patch.object(b, 'configured_key', return_value=Path('/outside/existing-store')), \
                patch.object(b, 'tool', return_value='/jdk/bin/keytool'), \
                patch.object(b, 'run', return_value=b'x' * (128 * 1024 + 1)):
            with self.assertRaisesRegex(ValueError, 'PUBLIC_CERTIFICATE_SIZE_REFUSED'):
                b.verify_key(Path('/jdk'), {'SPORT_PREVIEW_KEY_ALIAS': 'SYNTHETIC-alias'})

    def test_actions_requires_source_and_workflow_to_be_the_same_sha(self):
        source = 'a' * 40
        with patch.object(b, 'run', side_effect=[source.encode(), b'']), patch.dict(os.environ, {
                'GITHUB_ACTIONS': 'true', 'GITHUB_SHA': source, 'GITHUB_WORKFLOW_SHA': 'b' * 40}, clear=True):
            with self.assertRaisesRegex(ValueError, 'SOURCE_WORKFLOW_SHA_DIFFER'):
                b.source_identity(source)

    def test_actions_rejects_an_unreviewed_branch(self):
        source = 'a' * 40
        with patch.object(b, 'run', side_effect=[source.encode(), b'']), patch.dict(os.environ, {
                'GITHUB_ACTIONS': 'true', 'GITHUB_SHA': source, 'GITHUB_WORKFLOW_SHA': source,
                'GITHUB_REF': 'refs/heads/main'}, clear=True):
            with self.assertRaisesRegex(ValueError, 'CENTRAL_BRANCH_REQUIRED'):
                b.source_identity(source)

    def test_source_changes_block_build(self):
        source = 'a' * 40
        with patch.object(b, 'run', side_effect=[source.encode(), b'M tracked-file']):
            with self.assertRaisesRegex(ValueError, 'CLEAN_COMMITTED_SOURCE_REQUIRED'):
                b.source_identity(source)

    def test_apk_selection_refuses_multiple_stale_or_symlinked_outputs(self):
        with tempfile.TemporaryDirectory() as folder:
            directory = Path(folder)
            with self.assertRaisesRegex(ValueError, 'ONE_NEW_REGULAR_APK_REQUIRED'):
                b.select_apk(directory, 0)
            artifact = directory / 'SYNTHETIC.apk'
            artifact.write_text('SYNTHETIC fixture, not an Android package')
            self.assertEqual(artifact, b.select_apk(directory, 0))
            with self.assertRaisesRegex(ValueError, 'STALE_APK_REFUSED'):
                b.select_apk(directory, time.time_ns() + 1_000_000_000)
            extra = directory / 'extra.apk';extra.symlink_to(artifact)
            with self.assertRaisesRegex(ValueError, 'ONE_NEW_REGULAR_APK_REQUIRED'):
                b.select_apk(directory, 0)
            artifact.unlink()
            with self.assertRaisesRegex(ValueError, 'ONE_NEW_REGULAR_APK_REQUIRED'):
                b.select_apk(directory, 0)

    def test_readiness_reports_presence_without_reading_values_or_starting_processes(self):
        out = io.StringIO()
        with patch.dict(os.environ, {}, clear=True), patch.object(b, 'run') as run, \
                patch('sys.argv', ['build_d20_candidate.py', 'readiness']), redirect_stdout(out):
            self.assertEqual(2, b.main())
            run.assert_not_called()
        self.assertIn('"key_configuration_complete": false', out.getvalue())
        self.assertIn('"certificate_checked": false', out.getvalue())

    def test_failed_key_inspection_does_not_echo_captured_tool_output(self):
        out, err = io.StringIO(), io.StringIO()
        with patch.object(b, 'verify_key', side_effect=ValueError('SYNTHETIC private path')), \
                patch('sys.argv', ['build_d20_candidate.py', 'verify-key']), redirect_stdout(out), redirect_stderr(err):
            self.assertEqual(1, b.main())
        self.assertNotIn('SYNTHETIC private path', out.getvalue() + err.getvalue())
        self.assertIn('D20_QA_REFUSED', err.getvalue())

    def test_preflight_cannot_receive_signing_secrets_before_history_scan(self):
        with patch.dict(os.environ, {'SPORT_PREVIEW_KEYSTORE': 'SYNTHETIC-only-presence'}, clear=True), \
                patch.object(b, 'source_identity') as source:
            with self.assertRaisesRegex(ValueError, 'RUN_PREFLIGHT_WITHOUT_SIGNING_VARIABLES'):
                b.preflight(argparse.Namespace(source='a' * 40))
            source.assert_not_called()

    def test_build_cannot_read_key_without_a_successful_preflight_receipt(self):
        with tempfile.TemporaryDirectory() as folder:
            root = Path(folder);output = root / 'build/candidate';output.mkdir(parents=True)
            args = argparse.Namespace(source='a' * 40, output=output)
            with patch.object(b, 'ROOT', root), patch.object(b, 'source_identity'), patch.object(b, 'verify_key') as key:
                with self.assertRaises(FileNotFoundError):
                    b.build(args)
                key.assert_not_called()


if __name__ == '__main__':
    unittest.main()
