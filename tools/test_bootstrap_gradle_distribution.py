import hashlib
import io
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch
import urllib.error

import bootstrap_gradle_distribution as subject

ROOT = Path(__file__).resolve().parents[1]


class GradleBootstrapTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.home = Path(self.temp.name)
        self.properties = ROOT / 'gradle/wrapper/gradle-wrapper.properties'
        self.payload = b'synthetic verified distribution'
        self.digest = hashlib.sha256(self.payload).hexdigest()
        self.pin = patch.object(subject, 'wrapper_pin', return_value=(subject.SOURCES[0], self.digest))
        self.pin.start()
        self.addCleanup(self.pin.stop)

    def test_504_falls_back_to_verified_official_source(self):
        calls = []
        def fetch(url, target):
            calls.append(url)
            if len(calls) == 1:
                raise urllib.error.HTTPError(url, 504, 'gateway timeout', {}, None)
            target.write_bytes(self.payload)
        pauses = []
        target = subject.bootstrap(self.properties, self.home, fetch=fetch, pause=pauses.append)
        self.assertEqual(list(subject.SOURCES[:2]), calls)
        self.assertEqual([15], pauses)
        self.assertEqual(self.payload, target.read_bytes())
        self.assertFalse(target.with_suffix('.zip.ok').exists())

    def test_wrong_hash_fails_closed_without_trying_another_source(self):
        calls = []
        def fetch(url, target):
            calls.append(url)
            target.write_bytes(b'corrupt')
        with self.assertRaisesRegex(ValueError, 'SHA-256'):
            subject.bootstrap(self.properties, self.home, fetch=fetch)
        self.assertEqual(1, len(calls))
        self.assertFalse(subject.cache_path(self.home, subject.SOURCES[0]).exists())

    def test_all_sources_fail_with_bounded_attempts(self):
        calls = []
        def fetch(url, target):
            calls.append(url)
            raise urllib.error.URLError('synthetic unavailable')
        pauses = []
        with self.assertRaisesRegex(RuntimeError, 'All official'):
            subject.bootstrap(self.properties, self.home, fetch=fetch, pause=pauses.append)
        self.assertEqual(list(subject.SOURCES), calls)
        self.assertEqual([15, 15], pauses)

    def test_valid_cache_is_rehashed_without_any_download(self):
        target = subject.cache_path(self.home, subject.SOURCES[0])
        target.parent.mkdir(parents=True)
        target.write_bytes(self.payload)
        def forbidden(*args):
            self.fail('A valid cache needs no download')
        self.assertEqual(target, subject.bootstrap(self.properties, self.home, fetch=forbidden))
        target.write_bytes(b'bad cache')
        with self.assertRaises(ValueError):
            subject.bootstrap(self.properties, self.home, fetch=forbidden)

    def test_official_wrapper_url_key_and_pin_are_preserved(self):
        self.pin.stop()
        url, checksum = subject.wrapper_pin(self.properties)
        self.assertEqual(subject.SHA256, checksum)
        # Java BigInteger(1, MD5(url)).toString(36), not a distribution integrity check.
        self.assertEqual('gradle-9.6.0-bin', subject.cache_path(self.home, url).parents[1].name)
        for value in ('http://downloads.gradle.org/x', 'https://evil.invalid/x',
                      urllib.parse.urlunsplit(('https', '@'.join(('synthetic-user:synthetic-password', 'github.com')), '/x', '', '')),
                      'https://github.com:444/x'):
            with self.subTest(value=value), self.assertRaises(ValueError):
                subject.checked_url(value)

    def test_download_is_bounded_and_has_no_authorization(self):
        class Response(io.BytesIO):
            headers = {'Content-Length': str(subject.MAX_BYTES + 1)}
            def geturl(self): return subject.SOURCES[0]
        class Opener:
            def open(inner, request, timeout):
                self.assertNotIn('Authorization', dict(request.header_items()))
                self.assertEqual(30, timeout)
                return Response(b'bad')
        with patch.object(subject.urllib.request, 'build_opener', return_value=Opener()):
            with self.assertRaisesRegex(ValueError, 'size bound'):
                subject.download(subject.SOURCES[0], self.home / 'partial')
        class Streaming(Response):
            headers = {}
        class StreamOpener:
            def open(inner, request, timeout): return Streaming(b'12345')
        with patch.object(subject.urllib.request, 'build_opener', return_value=StreamOpener()), patch.object(subject, 'MAX_BYTES', 4):
            with self.assertRaisesRegex(ValueError, 'download bound'):
                subject.download(subject.SOURCES[0], self.home / 'partial')


    def test_timeout_and_https_redirect_fail_closed(self):
        class Response(io.BytesIO):
            headers = {}
            def geturl(self): return subject.SOURCES[0]
        class Opener:
            def open(inner, request, timeout): return Response(b'123')
        with patch.object(subject.urllib.request, 'build_opener', return_value=Opener()), \
                patch.object(subject.time, 'monotonic', side_effect=[0, subject.MAX_SECONDS + 1]):
            with self.assertRaisesRegex(ValueError, 'download bound'):
                subject.download(subject.SOURCES[0], self.home / 'partial')
        request = subject.urllib.request.Request(subject.SOURCES[0])
        for url in ('http://downloads.gradle.org/distributions/' + subject.NAME, 'https://evil.invalid/' + subject.NAME):
            with self.subTest(url=url), self.assertRaises(ValueError):
                subject.PublicRedirects().redirect_request(request, None, 302, 'redirect', {}, url)

    def test_modified_or_missing_wrapper_checksum_cannot_bootstrap(self):
        self.pin.stop()
        original = self.properties.read_text()
        for value in (original.replace(subject.SHA256, '0' * 64),
                      original.replace('distributionSha256Sum=' + subject.SHA256, ''),
                      original.replace('9.6.0-bin', '9.5.0-bin')):
            properties = self.home / 'wrapper.properties'
            properties.write_text(value)
            with self.subTest(value=value), self.assertRaises(ValueError):
                subject.bootstrap(properties, self.home, fetch=lambda *args: self.fail('Pin must fail before network'))


    def test_bootstrap_precedes_every_preview_gradle_job_without_sdk_cache(self):
        from check_preview_pipeline import jobs
        workflow = (ROOT / '.github/workflows/build-preview.yml').read_text()
        for name in ('lint', 'tests', 'diagnostic', 'build-preview'):
            block = jobs(workflow)[name]
            with self.subTest(job=name):
                self.assertEqual(1, block.count('python3 tools/bootstrap_gradle_distribution.py'))
                self.assertLess(block.index('python3 tools/bootstrap_gradle_distribution.py'), block.index('./gradlew'))
                self.assertIn('cache-disabled: true', block)


if __name__ == '__main__':
    unittest.main()
