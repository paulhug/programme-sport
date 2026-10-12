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


def synthetic_arm64_elf():
    """ELF header fixture only; no executable native renderer or GPU proof."""
    data = bytearray(64)
    data[:6] = b"\x7fELF\x02\x01"
    struct.pack_into("<H", data, 18, 183)
    return bytes(data)


class SamsungCiTests(unittest.TestCase):
    def test_current_health_implementations_are_required_and_legacy_or_mentions_cannot_replace_them(self):
        current = {"Lcom/programmesport/adaptive/Health2027Kt;",
                   "Lcom/programmesport/adaptive/HealthReading2027;",
                   "Lcom/programmesport/adaptive/HealthCharts2027Kt;"}
        legacy = {"Lcom/programmesport/adaptive/HealthHomeScreenKt;",
                  "Lcom/programmesport/adaptive/HealthMetricAggregateViewsKt;"}
        self.assertTrue(current <= apk_check.REQUIRED)
        self.assertFalse(legacy & apk_check.REQUIRED)
        descriptors = sorted(apk_check.REQUIRED | legacy)
        for missing in sorted(current):
            with self.subTest(missing=missing), tempfile.TemporaryDirectory() as directory:
                apk = Path(directory) / "SYNTHETIC.apk"
                defined = [i for i, name in enumerate(descriptors) if name != missing]
                with zipfile.ZipFile(apk, "w") as archive:
                    archive.writestr("classes.dex", synthetic_dex(descriptors, defined))
                    archive.writestr(apk_check.MAPLIBRE_ARM64, synthetic_arm64_elf())
                with self.assertRaisesRegex(ValueError, missing.split('/')[-1].rstrip(';')):
                    apk_check.check(apk)

    def test_explicit_existing_object_reuses_the_private_transport_without_a_secret_change(self):
        object_sha = "a" * 40
        url = sdk.source_url("DISABLED_AFTER_PREVIOUS_VERIFIED_RUN", object_sha)
        self.assertEqual(url, "https://api.github.com/repos/paulhug/programme-sport/git/blobs/" + object_sha)
        request, handler = sdk.download_request(url, "SYNTHETIC")
        self.assertEqual(request.get_header("Authorization"), "Bearer SYNTHETIC")
        self.assertIsInstance(handler, sdk.NoRedirect)
        self.assertEqual(sdk.source_url("https://example.invalid/sdk"), "https://example.invalid/sdk")
        for invalid in ("a" * 39, "a" * 41, "A" * 40, "a" * 40 + "\n", "../sdk", "$(echo unsafe)",
                        "https://example.invalid/sdk"):
            with self.subTest(value=invalid), self.assertRaises(ValueError):
                sdk.source_url("https://example.invalid/sdk", invalid)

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

    def test_repo_token_only_sent_to_this_repo_git_blob_api(self):
        url = "https://api.github.com/repos/paulhug/programme-sport/git/blobs/" + "a" * 40
        req, handler = sdk.download_request(url, "SYNTHETIC")
        self.assertEqual(req.get_header("Authorization"), "Bearer SYNTHETIC")
        self.assertEqual(req.get_header("Accept"), "application/vnd.github.raw+json")
        self.assertIsInstance(handler, sdk.NoRedirect)
        for other in ("https://example.invalid/sdk", url.replace("api.github.com", "api.github.com.evil.invalid"),
                      url.replace("paulhug", "another-owner"), url + "?x=1"):
            result, redirect = sdk.download_request(other, "SYNTHETIC")
            self.assertEqual(result, other)
            self.assertIsInstance(redirect, sdk.NoRedirect)
        with self.assertRaises(ValueError):
            sdk.download_request(url, "")

    def test_private_web_attachment_refused_before_wasting_a_run(self):
        with self.assertRaises(ValueError):
            sdk.download_request("https://github.com/user-attachments/files/123/test.zip", "SYNTHETIC")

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
                archive.writestr(apk_check.MAPLIBRE_ARM64, synthetic_arm64_elf())
            result = apk_check.check(apk)
            self.assertTrue(result["packagingVerified"])
            self.assertFalse(result["galaxyReadVerified"])
            self.assertEqual(result["v2ClassDefinitions"], sorted(apk_check.REQUIRED_V2))
            self.assertEqual(result["nativeLibraries"], [apk_check.MAPLIBRE_ARM64])
            self.assertTrue(result["nativeMapPackagingVerified"])
            self.assertFalse(result["nativeMapRenderingVerified"])

    def test_missing_implementation_fails(self):
        with tempfile.TemporaryDirectory() as directory:
            apk = Path(directory) / "SYNTHETIC.apk"
            with zipfile.ZipFile(apk, "w") as archive:
                archive.writestr("classes.dex", synthetic_dex(sorted(apk_check.REQUIRED), (0, 1)))
                archive.writestr(apk_check.MAPLIBRE_ARM64, synthetic_arm64_elf())
            with self.assertRaises(ValueError):
                apk_check.check(apk)

    def test_the_superseded_progress_surface_cannot_replace_progress_2027(self):
        current = "Lcom/programmesport/adaptive/Progress2027Kt;"
        historical = "Lcom/programmesport/adaptive/ProgressHomeScreenKt;"
        self.assertIn(current, apk_check.REQUIRED)
        descriptors = sorted((apk_check.REQUIRED - {current}) | {historical})
        with tempfile.TemporaryDirectory() as directory:
            fixture = Path(directory) / "SYNTHETIC.apk"
            with zipfile.ZipFile(fixture, "w") as archive:
                archive.writestr("classes.dex", synthetic_dex(descriptors, range(len(descriptors))))
                archive.writestr(apk_check.MAPLIBRE_ARM64, synthetic_arm64_elf())
            with self.assertRaisesRegex(ValueError, "Progress2027Kt"):
                apk_check.check(fixture)

    def test_run52_definitions_cannot_attest_v2_even_when_v2_names_are_mentioned(self):
        descriptors = sorted(apk_check.REQUIRED)
        historical = [index for index, descriptor in enumerate(descriptors)
                      if descriptor not in apk_check.REQUIRED_V2]
        with tempfile.TemporaryDirectory() as directory:
            apk = Path(directory) / "SYNTHETIC.apk"
            with zipfile.ZipFile(apk, "w") as archive:
                archive.writestr("classes.dex", synthetic_dex(descriptors, historical))
                archive.writestr(apk_check.MAPLIBRE_ARM64, synthetic_arm64_elf())
            with self.assertRaisesRegex(ValueError, "SignatureV2Kt"):
                apk_check.check(apk)

    def test_complete_dex_with_missing_empty_or_wrong_abi_map_library_is_refused(self):
        descriptors = sorted(apk_check.REQUIRED)
        dex = synthetic_dex(descriptors, range(len(descriptors)))
        wrong_machine = bytearray(synthetic_arm64_elf())
        struct.pack_into("<H", wrong_machine, 18, 62)  # x86-64, even under the arm64 name.
        cases = ((None, None), (apk_check.MAPLIBRE_ARM64, b""),
                 (apk_check.MAPLIBRE_ARM64, bytes(wrong_machine)),
                 ("lib/x86_64/libmaplibre.so", synthetic_arm64_elf()))
        for library, payload in cases:
            with self.subTest(library=library, payload_size=len(payload or b"")), \
                    tempfile.TemporaryDirectory() as directory:
                apk = Path(directory) / "SYNTHETIC.apk"
                with zipfile.ZipFile(apk, "w") as archive:
                    archive.writestr("classes.dex", dex)
                    if library is not None:
                        archive.writestr(library, payload)
                with self.assertRaisesRegex(ValueError, "MapLibre arm64"):
                    apk_check.check(apk)


if __name__ == "__main__":
    unittest.main()
