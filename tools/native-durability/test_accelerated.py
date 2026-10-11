import importlib.util
import json
from pathlib import Path
import subprocess
import sys
import unittest

spec = importlib.util.spec_from_file_location("accelerated", Path(__file__).with_name("accelerated.py"))
module = importlib.util.module_from_spec(spec)
spec.loader.exec_module(module)


class LaunchDiagnosticsTest(unittest.TestCase):
    def test_failure_categories_do_not_export_private_host_content(self):
        log = """PANIC: Unknown AVD name /private/person/device
        Failed to initialize GL emulation https://private.invalid/map?token=secret
        gRPC bearer-token=secret transcript=SYNTHETIC-PERSONAL-TEXT
        """
        result = module.launch_diagnostics(log, 1)
        self.assertEqual({"exitCode": 1, "signals": ["AVD_NOT_FOUND", "GRAPHICS_INITIALIZATION_FAILED", "PANIC_OR_FATAL"]}, result)
        serialized = json.dumps(result)
        for private in ("secret", "private", "transcript", "SYNTHETIC", "http"):
            self.assertNotIn(private, serialized)

    def test_absent_signal_does_not_invent_a_graphics_cause(self):
        self.assertEqual({"exitCode": -9, "signals": []}, module.launch_diagnostics("Unclassified failure", -9))

    def test_host_library_and_gpu_failures_remain_distinct(self):
        self.assertEqual(["HOST_LIBRARY_MISSING"], module.launch_diagnostics("error while loading shared libraries: private.so", 127)["signals"])
        self.assertEqual(["GPU_MODE_UNSUPPORTED"], module.launch_diagnostics("Invalid GPU mode selected", 1)["signals"])

    def test_runner_directory_does_not_shadow_python_platform(self):
        # This is the same import context as a script/Ubuntu exception hook, not this
        # test process, which may already have cached the standard module.
        result = subprocess.run([sys.executable, "-c",
            "import platform; assert callable(platform.system); assert callable(platform.freedesktop_os_release)"],
            cwd=Path(__file__).parent, capture_output=True, text=True)
        self.assertEqual(0, result.returncode, "Runner directory masked the standard platform module")


if __name__ == "__main__":
    unittest.main()
