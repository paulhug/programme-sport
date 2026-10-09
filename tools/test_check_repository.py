import hashlib
import io
import subprocess
import tempfile
import unittest
import warnings
from unittest.mock import patch
from pathlib import Path
from zipfile import ZIP_DEFLATED, ZipFile

from check_repository import ROOT, audit, private_path, scan_content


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
        with ZipFile(buffer, 'w', compression=ZIP_DEFLATED) as archive:
            archive.writestr('word/document.xml', b'ghp_' + b'A' * 36)
        result = scan_content(buffer.getvalue(), 'spec.docx', set())
        self.assertTrue(any('::word/document.xml' in f['path'] for f in result))

    def test_archive_extension_with_missing_magic_is_rejected(self):
        self.assertTrue(scan_content(b'not a zip', 'broken.zip', set()))

    def test_prefixed_and_suffixed_archives_fail_closed(self):
        buffer = io.BytesIO()
        with ZipFile(buffer, 'w') as archive:
            archive.writestr('clean.txt', 'clean')
        for data in [b'prefix' + buffer.getvalue(), buffer.getvalue() + b'suffix']:
            self.assertTrue(scan_content(data, 'archive.zip', set()))

    def test_duplicate_and_unsafe_archive_paths_are_rejected(self):
        for names in [('same.txt', 'same.txt'), ('../config.txt',), ('C:/config.txt',), ('dir\\config.txt',)]:
            buffer = io.BytesIO()
            with warnings.catch_warnings():
                warnings.simplefilter('ignore', UserWarning)
                with ZipFile(buffer, 'w') as archive:
                    for name in names:
                        archive.writestr(name, 'clean')
            self.assertTrue(scan_content(buffer.getvalue(), 'archive.zip', set()), names)

    def test_empty_valid_zip_is_inspected(self):
        buffer = io.BytesIO()
        with ZipFile(buffer, 'w'):
            pass
        self.assertFalse(scan_content(buffer.getvalue(), 'empty.zip', set()))

    def test_exact_historical_zip_exception_never_applies_to_current_tree(self):
        path = 'docs/design-v2/samsung-health-reference-originals.zip'
        sha = '2e9bd540312c2b9fcf2af884f186275debcec298'
        data = subprocess.check_output(['git', 'cat-file', 'blob', sha], cwd=ROOT)
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            def git(*args):
                subprocess.run(['git', *args], cwd=root, check=True, capture_output=True)
            def commit(data, name=path):
                target = root / name
                target.parent.mkdir(parents=True, exist_ok=True)
                target.write_bytes(data)
                git('add', '.')
                git('commit', '-m', 'synthetic archive audit')
            git('init', '-b', 'main')
            git('config', 'user.name', 'Synthetic Test')
            git('config', 'user.email', 'test@example.invalid')
            commit(data)
            self.assertTrue(audit(history=True, cwd=root, allow=set())['findings'])
            git('rm', path)
            # A staged deletion cannot conceal a corrupt archive still in HEAD.
            self.assertTrue(audit(history=True, cwd=root, allow=set())['findings'])
            git('commit', '-m', 'preserve history only')
            report = audit(history=True, cwd=root, allow=set())
            self.assertFalse(report['findings'])
            self.assertEqual(sha, report['historical_exceptions'][0]['blob'])
            commit(data + b'changed')
            git('rm', path)
            git('commit', '-m', 'remove changed corrupt archive')
            self.assertTrue(audit(history=True, cwd=root, allow=set())['findings'])
            commit(data, 'other.zip')
            git('rm', 'other.zip')
            git('commit', '-m', 'remove other corrupt archive')
            self.assertTrue(any(f['path'] == 'other.zip' for f in audit(history=True, cwd=root, allow=set())['findings']))

    def test_archive_bounds_and_raw_secret_scan_cannot_be_bypassed(self):
        buffer = io.BytesIO()
        with ZipFile(buffer, 'w') as archive:
            archive.writestr('entry.txt', b'x' * 200)
        with patch('check_repository.ARCHIVE_BYTES', 100):
            self.assertTrue(any(f['rule'] == 'archive-too-large' for f in scan_content(buffer.getvalue(), 'a.zip', set())))
        with patch('check_repository.ARCHIVE_ENTRIES', 0):
            self.assertTrue(any(f['rule'] == 'archive-too-many-entries' for f in scan_content(buffer.getvalue(), 'a.zip', set())))
        data = b'PK\x03\x04' + b'ghp_' + b'Z' * 36
        findings = scan_content(data, 'docs/design-v2/samsung-health-reference-originals.zip', set())
        self.assertTrue(any(f['rule'] == 'service-token' for f in findings))
        self.assertTrue(any(f['rule'] == 'unreadable-archive' for f in findings))

    def test_shallow_history_is_never_reported_as_complete(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            subprocess.run(['git', 'init', '-b', 'main'], cwd=root, check=True, capture_output=True)
            subprocess.run(['git', '-c', 'user.name=Synthetic', '-c', 'user.email=test@example.invalid', 'commit', '--allow-empty', '-m', 'synthetic'], cwd=root, check=True, capture_output=True)
            sha = subprocess.check_output(['git', 'rev-parse', 'HEAD'], cwd=root).decode().strip()
            (root / '.git/shallow').write_text(sha + '\n')
            report = audit(history=True, cwd=root, allow=set())
            self.assertFalse(report['complete'])
            self.assertTrue(any(f['rule'] == 'history-incomplete' for f in report['findings']))

    def test_missing_history_fails_closed_without_dumping_git_errors(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            def git(*args):
                return subprocess.check_output(['git', *args], cwd=root, stderr=subprocess.DEVNULL)
            git('init', '-b', 'main')
            tree = git('mktree').strip().decode()
            raw = ('tree ' + tree + '\nparent ' + 'f' * 40 + '\nauthor Synthetic <test@example.invalid> 0 +0000\ncommitter Synthetic <test@example.invalid> 0 +0000\n\nmissing parent\n').encode()
            sha = subprocess.check_output(['git', 'hash-object', '-t', 'commit', '-w', '--stdin'], input=raw, cwd=root).strip().decode()
            git('update-ref', 'refs/heads/main', sha)
            report = audit(history=True, cwd=root, allow=set())
            self.assertFalse(report['complete'])
            self.assertTrue(any(f['rule'] == 'history-incomplete' for f in report['findings']))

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

    def test_nested_archive_uses_one_cumulative_expansion_budget(self):
        inner = io.BytesIO()
        with ZipFile(inner, 'w') as archive:
            archive.writestr('payload.txt', b'x' * 200)
        outer = io.BytesIO()
        with ZipFile(outer, 'w') as archive:
            archive.writestr('inner.zip', inner.getvalue())
        result = scan_content(outer.getvalue(), 'outer.zip', set(), budget={
            'bytes': len(inner.getvalue()) + 199, 'entries': 100})
        self.assertTrue(any(f['rule'] == 'archive-too-large' for f in result))
        result = scan_content(inner.getvalue(), 'inner.zip', set(), budget={'bytes': 1000, 'entries': 0})
        self.assertTrue(any(f['rule'] == 'archive-too-many-entries' for f in result))

if __name__ == '__main__':
    unittest.main()
