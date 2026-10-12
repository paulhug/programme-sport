"""Synthetic DEX tables/file bytes only; no APK is built, signed or executed."""
import json
import os
from pathlib import Path
import struct
import subprocess
import tempfile
from types import SimpleNamespace
import unittest
from unittest.mock import patch

import ci_artifact_provenance as artifact
from ci_dex_provenance import constants, verify_apk, DESCRIPTOR


def dex(values, unused=()):
    names = sorted(values)
    strings = sorted(set([DESCRIPTOR, *names, *unused, *[v for v in values.values() if isinstance(v, str)]]))
    ids = {v: n for n, v in enumerate(strings)}
    def uleb(n):
        raw = bytearray()
        while n >= 128:
            raw.append((n & 127) | 128); n >>= 7
        return bytes(raw + bytes([n]))
    types_at = 112 + len(strings) * 4
    fields_at = types_at + 4
    class_at = fields_at + len(names) * 8
    data = bytearray(class_at + 32)
    data[:8] = b'dex\n039\0'
    struct.pack_into('<I', data, 40, 0x12345678)
    struct.pack_into('<4I', data, 56, len(strings), 112, 1, types_at)
    struct.pack_into('<2I', data, 80, len(names), fields_at)
    struct.pack_into('<2I', data, 96, 1, class_at)
    struct.pack_into('<I', data, types_at, ids[DESCRIPTOR])
    for n, text in enumerate(strings):
        struct.pack_into('<I', data, 112 + n * 4, len(data))
        data.extend(uleb(len(text)) + text.encode() + b'\0')
    for n, name in enumerate(names):
        struct.pack_into('<HHI', data, fields_at + n * 8, 0, 0, ids[name])
    struct.pack_into('<I', data, class_at + 24, len(data))
    data.extend(uleb(len(names)) + b'\0\0\0')
    for n in range(len(names)):
        data.extend(uleb(0 if n == 0 else 1) + uleb(0x19))
    struct.pack_into('<I', data, class_at + 28, len(data))
    data.extend(uleb(len(names)))
    for name in names:
        value = values[name]
        if isinstance(value, bool):
            data.append(0x1f | (int(value) << 5))
        elif isinstance(value, str):
            number, kind = ids[value], 0x17
            raw = number.to_bytes(4, 'little').rstrip(b'\0') or b'\0'
            data.extend(bytes([kind | ((len(raw) - 1) << 5)]) + raw)
        else:
            data.extend(b'\x64' + int(value).to_bytes(4, 'little', signed=True))
    return bytes(data)


class DexProvenanceTests(unittest.TestCase):
    def test_real_field_values_are_read(self):
        expected = {'SOURCE_REVISION': 'a' * 40, 'RECIPE_RUN': '57', 'VERSION_NAME': '0.46.0',
                    'VERSION_CODE': 56, 'APPLICATION_ID': 'com.programmesport.adaptive.preview', 'DEBUG': False}
        self.assertEqual(expected, constants(dex(expected)))

    def test_other_matching_string_cannot_fake_source_field(self):
        expected = {'SOURCE_REVISION': 'a' * 40, 'RECIPE_RUN': '57'}
        actual = {'SOURCE_REVISION': 'b' * 40, 'RECIPE_RUN': '57'}
        self.assertNotEqual(expected['SOURCE_REVISION'], constants(dex(actual, unused=['a' * 40]))['SOURCE_REVISION'])
        # Mock only the ZIP transport; the actual DEX field decoder executes.
        with patch('ci_dex_provenance.zipfile.ZipFile') as constructor:
            archive = constructor.return_value.__enter__.return_value
            archive.infolist.return_value = [SimpleNamespace(filename='classes.dex', file_size=2000)]
            archive.read.return_value = dex(actual, unused=['a' * 40])
            with self.assertRaises(ValueError):
                verify_apk('synthetic-input', expected)
            archive.read.return_value = dex(expected)
            self.assertEqual(expected, verify_apk('synthetic-input', expected))
            archive.infolist.return_value *= 2
            with self.assertRaises(ValueError):
                verify_apk('synthetic-input', expected)

    def test_truncated_invalid_and_oversized_tables_fail(self):
        valid = dex({'SOURCE_REVISION': 'a' * 40})
        for raw in (b'', b'not dex', valid[:100], valid[:-1]):
            with self.subTest(size=len(raw)), self.assertRaises((ValueError, IndexError, struct.error)):
                constants(raw)
        hostile = bytearray(valid)
        struct.pack_into('<I', hostile, 56, 0xffffffff)
        with self.assertRaises(ValueError):
            constants(hostile)


class ArtifactProvenanceTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.git('init', '-b', 'main')
        self.git('config', 'user.name', 'Synthetic')
        self.git('config', 'user.email', 'test@example.invalid')
        (self.root / '.gitignore').write_text('build/\n')
        (self.root / 'app-ui').mkdir()
        (self.root / 'app-ui/build.gradle.kts').write_text('versionName = "0.46.0"\nversionCode = 56\n')
        self.git('add', '.')
        self.git('commit', '-m', 'synthetic')
        self.sha = self.git('rev-parse', 'HEAD')
        env = {'GITHUB_SHA': self.sha, 'GITHUB_WORKFLOW_SHA': self.sha, 'GITHUB_RUN_ID': '123',
               'GITHUB_RUN_NUMBER': '57', 'GITHUB_RUN_ATTEMPT': '1', 'GITHUB_WORKFLOW_REF': 'synthetic-workflow'}
        context = patch.dict(os.environ, env)
        context.start(); self.addCleanup(context.stop)

    def git(self, *args):
        return subprocess.check_output(['git', *args], cwd=self.root, stderr=subprocess.PIPE).decode().strip()

    def evidence(self):
        directory = self.root / 'build/beta'
        directory.mkdir(parents=True, exist_ok=True)
        for name in ('SHA256SUMS.txt', 'apk-security.json', 'source-sha.txt', 'samsung-sdk.json',
                     'signature.txt', 'test-summary.json', 'checkout.json', 'repository-history.json'):
            (directory / name).write_text('{}')
        (directory / 'source-sha.txt').write_text(self.sha)
        (directory / 'checkout.json').write_text(json.dumps({'object_graph_complete': True, 'source_sha': self.sha}))
        (directory / 'repository-history.json').write_text(json.dumps({'scope': 'reachable-history', 'complete': True, 'findings': []}))
        binary = directory / 'synthetic-output.bin'
        binary.write_bytes(b'synthetic non-APK bytes')
        return binary

    def test_source_workflow_or_dirty_checkout_rejected(self):
        for field in ('GITHUB_SHA', 'GITHUB_WORKFLOW_SHA'):
            with patch.dict(os.environ, {field: 'f' * 40}), self.assertRaises(ValueError):
                artifact.prepare(self.root)
        (self.root / 'app-ui/build.gradle.kts').write_text('modified')
        with self.assertRaises(ValueError):
            artifact.prepare(self.root)

    def test_old_module_outputs_rejected_before_build(self):
        old = self.root / 'build/beta/old.apk'
        old.parent.mkdir(parents=True)
        old.write_bytes(b'synthetic non-APK')
        with self.assertRaises(ValueError):
            artifact.prepare(self.root)
        old.unlink()
        (self.root / 'app-ui/build').mkdir()
        with self.assertRaises(ValueError):
            artifact.prepare(self.root)

    def test_ambiguous_missing_and_symlink_output_rejected(self):
        with self.assertRaises(ValueError):
            artifact.select(self.root)
        first = self.root / 'build/one.apk'
        first.parent.mkdir(); first.write_bytes(b'synthetic non-APK')
        self.assertEqual(first, artifact.select(first.parent))
        second = first.with_name('two.apk'); second.write_bytes(b'synthetic non-APK')
        with self.assertRaises(ValueError):
            artifact.select(first.parent)
        second.unlink(); first.unlink(); first.symlink_to(self.root / '.gitignore')
        with self.assertRaises(ValueError):
            artifact.select(first.parent)

    def test_incomplete_history_stale_artifact_or_retry_cannot_be_packaged(self):
        start = artifact.prepare(self.root)
        binary = self.evidence()
        (binary.parent / 'repository-history.json').write_text(json.dumps({'scope': 'reachable-history', 'complete': False, 'findings': []}))
        with self.assertRaises(ValueError):
            artifact.record(binary, start, self.root)
        self.evidence()
        os.utime(binary, ns=(1, 1))
        with self.assertRaises(ValueError):
            artifact.record(binary, start, self.root)
        self.evidence()
        with patch.dict(os.environ, {'GITHUB_RUN_ATTEMPT': '2'}), self.assertRaises(ValueError):
            artifact.record(binary, start, self.root)
        extra = binary.parent / 'extra.apk'
        extra.write_bytes(b'synthetic non-APK')
        with self.assertRaises(ValueError):
            artifact.record(binary, start, self.root)

    def test_manifest_hashes_source_run_and_evidence_with_binary_verifier_mocked(self):
        start = artifact.prepare(self.root)
        binary = self.evidence()
        with patch.object(artifact, 'verify_apk', side_effect=lambda apk, expected: expected):
            report = artifact.record(binary, start, self.root)
        self.assertEqual(self.sha, report['source_sha'])
        self.assertEqual('1', report['github_run_attempt'])
        self.assertEqual(8, len(report['evidence_sha256']))
        self.assertFalse(report['signed_attestation'])
        (binary.parent / 'source-sha.txt').write_text('f' * 40)
        with patch.object(artifact, 'verify_apk', return_value={}), self.assertRaises(ValueError):
            artifact.record(binary, start, self.root)
