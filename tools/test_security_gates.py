"""Adversarial regressions for the APK archive and release advisory evidence gates."""
from datetime import datetime, timedelta, timezone
import hashlib
import json
from pathlib import Path
import tempfile
import unittest
import warnings
from zipfile import ZipFile, ZIP_STORED

from audit_apk_security import zip_layout
from audit_dependencies import runtime_queries, validate_report


class SecurityGateTest(unittest.TestCase):
    def setUp(self):
        self.directory = tempfile.TemporaryDirectory()
        self.addCleanup(self.directory.cleanup)
        self.root = Path(self.directory.name)
        self.apk = self.root / 'candidate.apk'
        self.now = datetime(2026, 9, 16, 12, tzinfo=timezone.utc)
        (self.root / 'app-ui').mkdir()
        self.lock = self.root / 'app-ui/gradle.lockfile'
        self.lock.write_text('example:runtime:1.2.3=previewRuntimeClasspath\nexample:test:2=testDebugUnitTestRuntimeClasspath\n')
        self.report = self.root / 'advisories.json'

    def archive(self, names=('classes.dex', 'res/xml/config.xml')):
        with warnings.catch_warnings():
            warnings.simplefilter('ignore', UserWarning)
            with ZipFile(self.apk, 'w', ZIP_STORED) as archive:
                for name in names:
                    archive.writestr(name, b'sample payload')

    def evidence(self):
        queries = runtime_queries(self.root)
        return {'checked_at': self.now.isoformat(), 'status': 'completed', 'coordinates': 1,
                'lock_sha256': hashlib.sha256(self.lock.read_bytes()).hexdigest(),
                'query_sha256': hashlib.sha256(json.dumps({'queries': queries}).encode()).hexdigest(),
                'response': {'results': [{}]}, 'findings': []}

    def check_evidence(self, evidence):
        self.report.write_text(json.dumps(evidence))
        return validate_report(self.root, self.report, self.now)

    def test_standard_archive_and_fresh_complete_evidence_pass(self):
        self.archive()
        self.assertTrue(zip_layout(self.apk)[0])
        self.assertEqual('completed', self.check_evidence(self.evidence())['status'])

    def test_prepend_and_trailing_bytes_cannot_hide_in_valid_zip(self):
        for prefix, suffix in [(b'prefix', b''), (b'', b'trailing')]:
            with self.subTest(prefix=prefix, suffix=suffix):
                self.archive()
                self.apk.write_bytes(prefix + self.apk.read_bytes() + suffix)
                self.assertFalse(zip_layout(self.apk)[0])

    def test_duplicate_and_unsafe_paths_fail_without_extraction(self):
        for names in [('classes.dex', 'classes.dex'), ('../outside',), ('/absolute',), ('res\\outside',), ('line\nbreak',)]:
            with self.subTest(names=names):
                self.archive(names)
                self.assertFalse(zip_layout(self.apk)[0])
        self.assertFalse((self.root.parent / 'outside').exists())

    def test_local_name_and_payload_tampering_fail(self):
        for before, after in [(b'classes.dex', b'classes.bad'), (b'sample payload', b'tamper payload')]:
            with self.subTest(before=before):
                self.archive()
                self.apk.write_bytes(self.apk.read_bytes().replace(before, after, 1))
                self.assertFalse(zip_layout(self.apk)[0])

    def test_truncated_and_nonzip_inputs_fail(self):
        for data in [b'', b'not a zip', b'PK\x03\x04']:
            self.apk.write_bytes(data)
            self.assertFalse(zip_layout(self.apk)[0])

    def test_old_future_and_unzoned_evidence_fail(self):
        for timestamp in [self.now - timedelta(days=7, seconds=1), self.now + timedelta(minutes=6), self.now.replace(tzinfo=None)]:
            with self.subTest(timestamp=timestamp):
                evidence = self.evidence()
                evidence['checked_at'] = timestamp.isoformat()
                with self.assertRaises(ValueError):
                    self.check_evidence(evidence)

    def test_malformed_incomplete_and_paginated_responses_fail(self):
        for response in [None, [], {}, {'results': []}, {'results': [None]}, {'results': [{'error': 'unavailable'}]}, {'results': [{'next_page_token': 'more'}]}, {'results': [{'vulns': 'invalid'}]}]:
            with self.subTest(response=response):
                evidence = self.evidence()
                evidence['response'] = response
                with self.assertRaises(ValueError):
                    self.check_evidence(evidence)

    def test_advisory_cannot_be_hidden_by_an_empty_summary(self):
        evidence = self.evidence()
        evidence['response'] = {'results': [{'vulns': [{'id': 'OSV-SYNTHETIC-TEST'}]}]}
        with self.assertRaises(ValueError):
            self.check_evidence(evidence)

    def test_changed_runtime_lock_or_query_cannot_reuse_old_evidence(self):
        evidence = self.evidence()
        self.lock.write_text(self.lock.read_text().replace('1.2.3', '1.2.4'))
        with self.assertRaises(ValueError):
            self.check_evidence(evidence)
        for key, value in [('query_sha256', 'wrong'), ('coordinates', 2), ('status', 'incomplete')]:
            current = self.evidence()
            current[key] = value
            with self.assertRaises(ValueError):
                self.check_evidence(current)


if __name__ == '__main__':
    unittest.main()
