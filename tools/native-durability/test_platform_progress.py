import copy
import importlib.util
import json
from pathlib import Path
import tempfile
import unittest

spec = importlib.util.spec_from_file_location("platform_progress_fixture", Path(__file__).with_name("platform_progress.py"))
module = importlib.util.module_from_spec(spec)
spec.loader.exec_module(module)
runner_spec = importlib.util.spec_from_file_location("durability_progress_fixture", Path(__file__).with_name("run.py"))
runner = importlib.util.module_from_spec(runner_spec)
runner_spec.loader.exec_module(runner)
CASE = "com.programmesport.adaptive.NativePlatformDurabilityTest#realForegroundServiceRejectsOldNotificationAndStopsAfterDurableFinish"


def receipt():
    return dict(level="Android instrumentation", api=34, abi="x86_64", process_pid=123, device_model="sdk_gphone_x86_64", hardware="ranchu",
        complete=False, run_count=0, failure_count=0, ignored_count=0, tests=[],
        active_case={"class": CASE.split("#")[0], "test": CASE.split("#")[1], "status": "running", "duration_ms": 1234.0,
                     "last_phase": "SERVICE_REPEAT_START_REQUESTED"})


class PlatformProgressTest(unittest.TestCase):
    def test_map_phase_is_metadata_without_a_coordinate_or_an_invented_pass(self):
        data = receipt()
        data["active_case"]["last_phase"] = "MAP_FIRST_FIX"
        self.assertEqual(data, module.validate(data, [CASE]))
        with self.assertRaises(ValueError): runner.classify(data)

    def test_timeout_phase_is_retained_but_cannot_qualify_native_execution(self):
        data = receipt()
        self.assertEqual(data, module.validate(data, [CASE]))
        with tempfile.TemporaryDirectory() as directory:
            out = Path(directory)
            module.collect(lambda *args, **kwargs: json.dumps(data), out, [CASE])
            saved = json.loads((out / "progress.json").read_text())
            self.assertEqual("SERVICE_REPEAT_START_REQUESTED", saved["active_case"]["last_phase"])
            with self.assertRaises(ValueError):
                runner.classify(saved)

    def test_completed_cases_in_partial_report_still_do_not_become_a_pass(self):
        data = receipt()
        row = data.pop("active_case")
        row["status"] = "passed"
        data.update(run_count=1, tests=[row])
        self.assertEqual(data, module.validate(data, [CASE]))
        with self.assertRaisesRegex(ValueError, "Incomplete"):
            runner.classify(data)

    def test_private_fields_messages_and_another_selection_are_rejected(self):
        changes = [lambda x: x.update(transcript="SYNTHETIC PRIVATE"),
            lambda x: x["active_case"].update(failure_category="private message /path"),
            lambda x: x["active_case"].update(last_phase="private text"),
            lambda x: x["active_case"].update(status="passed"),
            lambda x: x.update(complete=True),
            lambda x: x["active_case"].update(test="anotherNativeCase")]
        for change in changes:
            data = copy.deepcopy(receipt()); change(data)
            with self.subTest(data=data):
                with self.assertRaises(ValueError):
                    module.validate(data, [CASE])
                with tempfile.TemporaryDirectory() as directory:
                    out = Path(directory)
                    module.collect(lambda *args, **kwargs: json.dumps(data), out, [CASE])
                    self.assertFalse((out / "progress.json").exists())
                    marker = json.loads((out / "progress-unavailable.json").read_text())
                    self.assertEqual({"complete": False, "platform_metadata_available": False}, marker)


if __name__ == "__main__":
    unittest.main()
