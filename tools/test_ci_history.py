"""Real synthetic Git repositories; no remote history or APK build is simulated."""
import subprocess
import tempfile
import unittest
from pathlib import Path

from check_repository import audit, ROOT, HISTORICAL_TRUNCATED_ZIP


class CiHistoryTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.git('init', '-b', 'main')
        self.git('config', 'user.name', 'Synthetic')
        self.git('config', 'user.email', 'test@example.invalid')
        self.commit('clean')

    def git(self, *args, data=None):
        return subprocess.check_output(['git', *args], cwd=self.root, input=data, stderr=subprocess.PIPE).decode().strip()

    def commit(self, data):
        (self.root / 'data.txt').write_text(data)
        self.git('add', '.')
        self.git('commit', '-m', 'synthetic')
        return self.git('rev-parse', 'HEAD')

    def test_replace_cannot_hide_deleted_secret(self):
        self.commit('ghp_' + 'R' * 36)
        head = self.commit('clean')
        tree = self.git('rev-parse', 'HEAD^{tree}')
        substitute = self.git('commit-tree', tree, data=b'synthetic clean root\n')
        self.git('replace', head, substitute)
        report = audit(True, self.root, set())
        self.assertFalse(report['complete'])
        self.assertTrue(report['findings'])

    def test_graft_cannot_hide_deleted_secret(self):
        self.commit('ghp_' + 'G' * 36)
        head = self.commit('clean')
        (self.root / '.git/info/grafts').write_text(head + '\n')
        report = audit(True, self.root, set())
        self.assertFalse(report['complete'])
        self.assertTrue(report['findings'])

    def test_partial_clone_is_not_complete_even_with_present_current_objects(self):
        self.git('config', 'remote.origin.promisor', 'true')
        self.git('config', 'remote.origin.partialclonefilter', 'blob:none')
        report = audit(True, self.root, set())
        self.assertFalse(report['complete'])
        self.assertTrue(report['findings'])

    def test_blob_tag_is_really_scanned(self):
        sha = self.git('hash-object', '-w', '--stdin', data=b'ghp_' + b'T' * 36)
        self.git('tag', 'direct-blob', sha)
        report = audit(True, self.root, set())
        self.assertTrue(any(f['rule'] == 'service-token' for f in report['findings']))

    def test_tree_tag_is_really_scanned(self):
        sha = self.git('hash-object', '-w', '--stdin', data=b'not a zip')
        tree = self.git('mktree', data=f'100644 blob {sha}\thostile.zip\n'.encode())
        self.git('tag', '-a', 'tree-tag', tree, '-m', 'synthetic')
        self.assertTrue(any(f['rule'] == 'unreadable-archive' for f in audit(True, self.root, set())['findings']))

    def test_zip_exception_cannot_follow_blob_tag_under_another_path(self):
        path, sha, _ = HISTORICAL_TRUNCATED_ZIP
        raw = subprocess.check_output(['git', 'cat-file', 'blob', sha], cwd=ROOT)
        self.assertEqual(sha, self.git('hash-object', '-w', '--stdin', data=raw))
        self.git('tag', 'corrupt.zip', sha)
        report = audit(True, self.root, set())
        self.assertTrue(any(f['rule'] == 'unreadable-archive' for f in report['findings']))
        self.assertFalse(report['historical_exceptions'])

    def test_merged_and_tag_only_histories_are_included(self):
        self.git('checkout', '--orphan', 'imported')
        secret = self.commit('ghp_' + 'M' * 36)
        self.commit('clean')
        self.git('checkout', 'main')
        self.git('merge', '--allow-unrelated-histories', 'imported', '-m', 'synthetic merge')
        self.git('branch', '-D', 'imported')
        self.assertTrue(audit(True, self.root, set())['findings'])
        self.git('tag', 'historical', secret)
        self.git('checkout', '--orphan', 'clean-only')
        self.commit('clean')
        self.git('branch', '-D', 'main')
        self.assertTrue(audit(True, self.root, set())['findings'])

    def test_missing_tag_blob_fails_closed(self):
        sha = self.git('hash-object', '-w', '--stdin', data=b'clean tag')
        self.git('tag', 'missing-blob', sha)
        (self.root / '.git/objects' / sha[:2] / sha[2:]).unlink()
        report = audit(True, self.root, set())
        self.assertFalse(report['complete'])
        self.assertTrue(report['findings'])
