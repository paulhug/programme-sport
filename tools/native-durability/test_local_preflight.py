"""Offline security controls for the D20 read-only adapter; never calls real ADB."""
import contextlib
import importlib.util
import io
import json
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch

spec = importlib.util.spec_from_file_location(
    "local_preflight", Path(__file__).with_name("local_preflight.py"))
preflight = importlib.util.module_from_spec(spec)
spec.loader.exec_module(preflight)
SHA = "93610454699eff1129615082a1c3d1e8f33c4819"
REQUEST = dict(repository="paulhug/programme-sport", issue=347,
               scenario="adb-readonly-preflight-v1", source_sha=SHA)
POLICY = dict(approved_reference_shas=[SHA])


class LocalPreflightTest(unittest.TestCase):
    def test_out_of_scope_requests_never_reach_subprocess(self):
        variants = [dict(REQUEST, command="whoami"),
                    dict(REQUEST, scenario="adb-readonly-preflight-v1; whoami"),
                    dict(REQUEST, source_sha=SHA[:8]),
                    dict(REQUEST, source_sha="0" * 40),
                    dict(REQUEST, repository="other/repository"),
                    dict(REQUEST, issue=348), dict(REQUEST, issue="347")]
        with patch.object(preflight.subprocess, "run") as process:
            for request in variants:
                with self.subTest(request=request), self.assertRaises(preflight.Refused):
                    preflight.admit(request, POLICY)
            process.assert_not_called()

    def test_key_canonical_and_new_scenario_not_implicitly_admitted(self):
        self.assertEqual(preflight.admit(REQUEST, POLICY),
                         preflight.admit(dict(reversed(list(REQUEST.items()))), POLICY))
        with self.assertRaises(preflight.Refused):
            preflight.admit(dict(REQUEST, scenario="D10"), POLICY)

    def test_json_duplicate_and_size_rejected(self):
        with tempfile.TemporaryDirectory() as root:
            path = Path(root) / "request.json"
            path.write_text('{"issue":347,"issue":348}')
            with self.assertRaises(preflight.Refused):
                preflight.read_json(path)
            path.write_text(" " * 8193)
            with self.assertRaises(preflight.Refused):
                preflight.read_json(path)

    def test_durable_claim_and_disabled_gate_before_observation(self):
        with tempfile.TemporaryDirectory() as root:
            state = Path(root)
            request = state / "request.json"
            policy = state / "policy.json"
            request.write_text(json.dumps(REQUEST))
            policy.write_text(json.dumps(POLICY))
            args = ["local_preflight.py", str(request), str(policy), str(state)]
            with patch.object(preflight.sys, "argv", args), \
                    patch.object(preflight, "observe", return_value={"verdict": "PASS"}) as observe, \
                    contextlib.redirect_stdout(io.StringIO()):
                with self.assertRaisesRegex(preflight.Refused, "disabled"):
                    preflight.main()
                observe.assert_not_called()
                (state / "ENABLED").touch()
                self.assertEqual(0, preflight.main())
                with self.assertRaisesRegex(preflight.Refused, "already_claimed"):
                    preflight.main()
                self.assertEqual(1, observe.call_count)

    def test_failed_observation_cannot_be_replayed(self):
        with tempfile.TemporaryDirectory() as root:
            state = Path(root)
            (state / "request.json").write_text(json.dumps(REQUEST))
            (state / "policy.json").write_text(json.dumps(POLICY))
            (state / "ENABLED").touch()
            args = ["local_preflight.py", str(state / "request.json"),
                    str(state / "policy.json"), str(state)]
            with patch.object(preflight.sys, "argv", args), \
                    patch.object(preflight, "observe", side_effect=preflight.Refused("tool_failed")) as observe, \
                    contextlib.redirect_stdout(io.StringIO()):
                self.assertEqual(2, preflight.main())
                with self.assertRaisesRegex(preflight.Refused, "already_claimed"):
                    preflight.main()
                self.assertEqual(1, observe.call_count)

    def test_receipt_never_contains_serial_or_raw_devices_output(self):
        serial = "SYNTHETIC_SERIAL_DO_NOT_PUBLISH"
        policy = dict(POLICY, sdk="sdk", git="git", bench="bench",
                      studio="studio", java="java", gradle="gradle")
        answers = {
            ("devices",): f"List of devices attached\n{serial}\tdevice",
            ("-s", serial, "get-state"): "device",
            ("-C", "bench", "rev-parse", "HEAD"): SHA,
        }
        props = {"ro.product.model": "SM-G996B", "ro.build.version.release": "15",
                 "ro.build.version.sdk": "35",
                 "ro.product.cpu.abilist": "arm64-v8a,armeabi-v7a,armeabi"}
        for key, value in props.items():
            answers[("-s", serial, "shell", "getprop", key)] = value
        def fake_run(exe, *args):
            return answers[args] # Any extra command fails this test.
        with patch.object(preflight, "run", side_effect=fake_run), \
                patch.object(Path, "is_file", return_value=True):
            result = preflight.observe(policy)
        self.assertEqual("PASS", result["verdict"])
        self.assertNotIn(serial, json.dumps(result))
        self.assertFalse(result["source_code_executed"])
        self.assertFalse(result["apk_installed"])

    def test_unauthorized_or_multiple_physical_devices_refused(self):
        for response in ("List of devices attached\nSYNTHETIC unauthorized",
                         "List of devices attached\nSYNTHETIC1 device\nSYNTHETIC2 device"):
            with self.subTest(response=response), \
                    patch.object(preflight, "run", return_value=response) as run, \
                    self.assertRaises(preflight.Refused):
                preflight.observe(dict(sdk="sdk"))
            self.assertEqual(1, run.call_count)


if __name__ == "__main__":
    unittest.main()
