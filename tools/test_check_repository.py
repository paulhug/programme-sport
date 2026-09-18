import hashlib
import io
import subprocess
import tempfile
import unittest
from pathlib import Path
from zipfile import ZipFile

from check_repository import audit, private_path, scan_content


class RepositorySafetyTest(unittest.TestCase):
    def test_credentials_are_reported_without_the_value(self):
        value = b'synthetic-' + b'credential-for-security-test'
        data = b'client_secret = "' + value + b'"'
        result = scan_content(data, 'config.txt', set())
        self.assertEqual('credential-literal', result[0]['rule'])
        self.assertNotIn(value.decode(), str(result))

    def test_allowlist_only_accepts_exact_reviewed_fixture(self):
        data = b'password = "' + b'synthetic-fixture' + b'"'
        allow = {('test.kt', 'credential-literal', hashlib.sha256(data).hexdigest())}
        self.assertFalse(scan_content(data, 'test.kt', allow))
        self.assertTrue(scan_content(data + b'\n' + data.replace(b'fixture', b'changed'), 'test.kt', allow))
        self.assertTrue(scan_content(data, 'production.kt', allow))

    def test_archive_payload_is_scanned(self):
        buffer = io.BytesIO()
        with ZipFile(buffer, 'w') as archive:
            archive.writestr('word/document.xml', b'ghp_' + b'A' * 36)
        result = scan_content(buffer.getvalue(), 'spec.docx', set())
        self.assertTrue(any('::word/document.xml' in f['path'] for f in result))

    def test_private_files_are_blocked_but_empty_examples_are_allowed(self):
        for path in ['signing.properties', 'private/key.txt', 'prod.jks', 'app.apk', '.env.production', 'credentials.json']:
            self.assertTrue(private_path(path), path)
        self.assertFalse(private_path('.env.example'))
        self.assertFalse(private_path('local.properties.example'))

    def test_environment_references_are_allowed(self):
        data = b'storePassword = providers.environmentVariable("SPORT_PREVIEW_STORE_PASSWORD").orNull'
        self.assertFalse(scan_content(data, 'build.gradle.kts', set()))

    def test_removed_secret_remains_detectable_in_history(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            def git(*args):
                subprocess.run(['git', *args], cwd=root, check=True, capture_output=True)
            git('init', '-b', 'main')
            git('config', 'user.name', 'Synthetic Test')
            git('config', 'user.email', 'test@example.invalid')
            p = root / 'config.txt'
            p.write_bytes(b'ghp_' + b'B' * 36)
            git('add', '.')
            git('commit', '-m', 'synthetic fixture')
            p.write_text('clean\n')
            git('add', '.')
            git('commit', '-m', 'remove synthetic fixture')
            self.assertFalse(audit(cwd=root, allow=set())['findings'])
            self.assertTrue(audit(history=True, cwd=root, allow=set())['findings'])


if __name__ == '__main__':
    unittest.main()
