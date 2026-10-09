import subprocess
import tempfile
import unittest
from pathlib import Path
from verify_ci_checkout import verify


class CiCheckoutTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.git('init', '-b', 'main')
        self.git('config', 'user.name', 'Synthetic')
        self.git('config', 'user.email', 'test@example.invalid')
        (self.root / 'data.txt').write_text('clean')
        self.git('add', '.')
        self.git('commit', '-m', 'synthetic')
        self.sha = self.git('rev-parse', 'HEAD')

    def git(self, *args):
        return subprocess.check_output(['git', *args], cwd=self.root, stderr=subprocess.PIPE).decode().strip()

    def test_clean_complete_object_graph_is_recorded_without_claiming_scan_success(self):
        report = verify(self.root, self.sha)
        self.assertTrue(report['object_graph_complete'])
        self.assertFalse(report['history_scan_passed'])
        self.assertEqual(1, report['commits'])
        self.assertEqual(self.sha, report['refs'][0]['sha'])

    def test_wrong_expected_commit_is_rejected(self):
        for sha in ('f' * 40, 'main', ''):
            with self.subTest(sha=sha), self.assertRaises(ValueError):
                verify(self.root, sha)

    def test_dirty_or_untracked_source_is_rejected(self):
        (self.root / 'untracked.kt').write_text('uncommitted source')
        with self.assertRaises(ValueError):
            verify(self.root)
        (self.root / 'untracked.kt').unlink()
        (self.root / 'data.txt').write_text('modified')
        with self.assertRaises(ValueError):
            verify(self.root)

    def test_missing_historical_blob_is_rejected(self):
        old = self.git('rev-parse', 'HEAD:data.txt')
        (self.root / 'data.txt').write_text('new clean')
        self.git('add', '.')
        self.git('commit', '-m', 'synthetic changed blob')
        (self.root / '.git/objects' / old[:2] / old[2:]).unlink()
        with self.assertRaises(subprocess.CalledProcessError):
            verify(self.root)
