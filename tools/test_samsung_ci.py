"""Synthetic transport/DEX fixtures only. No Galaxy reading or CI signing simulated as real."""
import contextlib
import io
import os
from pathlib import Path
import struct
import tempfile
import unittest
from unittest.mock import patch
import zipfile

import check_samsung_recipe_apk as apk_check
import prepare_samsung_ci_sdk as sdk


def synthetic_dex(descriptors, defined=()):
    """Minimal synthetic DEX tables sufficient for this packaging scanner."""
    data = bytearray(112 + 8 * len(descriptors) + 32 * len(defined))
    data[:8] = b"dex\n035\0"
    type_offset = 112 + 4 * len(descriptors)
    class_offset = type_offset + 4 * len(descriptors)
    struct.pack_into("<4I", data, 56, len(descriptors), 112, len(descriptors), type_offset)
    struct.pack_into("<2I", data, 96, len(defined), class_offset)
    for index, descriptor in enumerate(descriptors):
        struct.pack_into("<I", data, 112 + 4 * index, len(data))
        struct.pack_into("<I", data, type_offset + 4 * index, index)
        data.extend(bytes([len(descriptor)]) + descriptor.encode() + b"\0")
    for index, class_index in enumerate(defined):
        struct.pack_into("<I", data, class_offset + 32 * index, class_index)
    return bytes(data)


class SamsungCiTests(unittest.TestCase):
    def test_https_direct_url_only(self):
        url = "https://example.invalid/sdk.aar?SYNTHETIC_TOKEN=test"
        self.assertEqual(sdk.validate_url(url), url)
        for invalid in ("", "http://example.invalid/a", "file:///tmp/a", "https:///a",
                        "https://u:p@example.invalid/a", "https://example.invalid/a#x",
                        "https://example.invalid/a\nsecret"):
            with self.subTest(url=invalid), self.assertRaises(ValueError):
                sdk.validate_url(invalid)

    def test_wrong_size_and_wrong_checksum(self):
        for data in (b"", b"x" * sdk.SIZE, b"x" * (sdk.SIZE + 1)):
            with self.assertRaises(ValueError):
                sdk.validate_aar(data)

    def test_redirect_refused(self):
        with self.assertRaises(ValueError):
            sdk.NoRedirect().redirect_request(None, None, 302, "", {}, "https://example.invalid/a")

    def test_repo_token_only_sent_to_github_attachment_origin(self):
        req, handler = sdk.download_request("https://github.com/user-attachments/files/123/test.zip", "SYNTHETIC")
        self.assertEqual(req.get_header("Authorization"), "Bearer SYNTHETIC")
        self.assertIsInstance(handler, sdk.GitHubAttachmentRedirect)
        for url in ("https://example.invalid/sdk", "https://github.com.evil.invalid/user-attachments/files/123/a",
                    "https://github.com/elsewhere", "https://github.com/user-attachments/files/1/a?x=1"):
            result, redirect = sdk.download_request(url, "SYNTHETIC")
            self.assertEqual(result, url)
            self.assertIsInstance(redirect, sdk.NoRedirect)

    def test_redirect_never_copies_token_and_only_allows_github_storage(self):
        original = sdk.urllib.request.Request("https://github.com/user-attachments/files/1/a",
                                              headers={"Authorization":"SYNTHETIC"})
        handler = sdk.GitHubAttachmentRedirect()
        result = handler.redirect_request(original, None, 302, "", {}, "https://objects.githubusercontent.com/a")
        self.assertIsNone(result.get_header("Authorization"))
        for invalid in ("http://objects.githubusercontent.com/a", "https://evil.invalid/a",
                        "https://objects.githubusercontent.com.evil.invalid/a", "https://github.com/login"):
            with self.assertRaises(ValueError):
                handler.redirect_request(original, None, 302, "", {}, invalid)

    def test_missing_url_fails_before_network_without_env_output(self):
        with tempfile.TemporaryDirectory() as directory:
            env_file = Path(directory) / "env"
            with patch.dict(os.environ, {"RUNNER_TEMP": directory, "GITHUB_ENV": str(env_file),
                                         "SAMSUNG_HEALTH_SDK_AAR_URL": ""}), \
                    patch.object(sdk.urllib.request, "build_opener") as opener, \
                    contextlib.redirect_stderr(io.StringIO()):
                self.assertEqual(sdk.main(), 1)
                opener.assert_not_called()
                self.assertFalse(env_file.exists())

    def test_network_failure_does_not_log_url(self):
        private_url = "https://example.invalid/sdk?SYNTHETIC_TOKEN=DO_NOT_LOG"
        with tempfile.TemporaryDirectory() as directory, \
                patch.dict(os.environ, {"RUNNER_TEMP": directory, "SAMSUNG_HEALTH_SDK_AAR_URL": private_url}), \
                patch.object(sdk.urllib.request, "build_opener") as opener, \
                contextlib.redirect_stderr(io.StringIO()) as output:
            opener.return_value.open.side_effect = ValueError(private_url)
            self.assertEqual(sdk.main(), 1)
            self.assertNotIn(private_url, output.getvalue())
            self.assertNotIn("DO_NOT_LOG", output.getvalue())
            self.assertFalse((Path(directory) / sdk.FILENAME).exists())

    def test_read_bounded_and_invalid_payload_never_published(self):
        with tempfile.TemporaryDirectory() as directory, \
                patch.dict(os.environ, {"RUNNER_TEMP": directory, "GITHUB_ENV": directory + "/env",
                                         "SAMSUNG_HEALTH_SDK_AAR_URL": "https://example.invalid/sdk"}), \
                patch.object(sdk.urllib.request, "build_opener") as opener, \
                contextlib.redirect_stderr(io.StringIO()):
            response = opener.return_value.open.return_value.__enter__.return_value
            response.status = 200
            response.read.return_value = b"synthetic-invalid-payload"
            self.assertEqual(sdk.main(), 1)
            response.read.assert_called_once_with(sdk.SIZE + 1)
            self.assertFalse((Path(directory) / sdk.FILENAME).exists())
            self.assertFalse((Path(directory) / "env").exists())

    def test_class_mentions_do_not_count_as_implementation(self):
        descriptors = sorted(apk_check.REQUIRED)
        self.assertEqual(apk_check.class_definitions(synthetic_dex(descriptors)), set())
        self.assertEqual(apk_check.class_definitions(synthetic_dex(descriptors, (1,))), {descriptors[1]})

    def test_multidex_all_required_implementations(self):
        with tempfile.TemporaryDirectory() as directory:
            apk = Path(directory) / "SYNTHETIC.apk"
            with zipfile.ZipFile(apk, "w") as archive:
                for index, descriptor in enumerate(sorted(apk_check.REQUIRED), 1):
                    archive.writestr(f"classes{index}.dex", synthetic_dex([descriptor], (0,)))
            result = apk_check.check(apk)
            self.assertTrue(result["packagingVerified"])
            self.assertFalse(result["galaxyReadVerified"])

    def test_missing_implementation_fails(self):
        with tempfile.TemporaryDirectory() as directory:
            apk = Path(directory) / "SYNTHETIC.apk"
            with zipfile.ZipFile(apk, "w") as archive:
                archive.writestr("classes.dex", synthetic_dex(sorted(apk_check.REQUIRED), (0, 1)))
            with self.assertRaises(ValueError):
                apk_check.check(apk)


if __name__ == "__main__":
    unittest.main()
