import importlib.util
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch

HERE = Path(__file__).resolve().parent

def load(name, filename):
    spec = importlib.util.spec_from_file_location(name, HERE / filename)
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module

RUNNERS = [load("sport_review", "review.py"), load("place_review", "review_place.py")]

class ProjectClasspathGuardTest(unittest.TestCase):
    def test_source_built_jar_has_separate_provenance(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            file = root / "domain-model/build/libs/domain-model.jar"
            file.parent.mkdir(parents=True)
            file.write_bytes(b"synthetic source-built fixture")
            for runner in RUNNERS:
                with self.subTest(runner=runner.__name__), patch.object(runner, "ROOT", root):
                    self.assertEqual("domain-model/build/libs/domain-model.jar", runner.project_jar(file))

    def test_external_jar_cannot_spoof_project_trust_by_its_name(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            file = root / "external/domain-model.jar"
            file.parent.mkdir()
            file.write_bytes(b"synthetic unverified external fixture")
            for runner in RUNNERS:
                with self.subTest(runner=runner.__name__), patch.object(runner, "ROOT", root):
                    self.assertIsNone(runner.project_jar(file))

    def test_symlink_outside_build_cannot_bypass_external_verification(self):
        with tempfile.TemporaryDirectory() as directory:
            parent = Path(directory)
            root = parent / "checkout"
            file = root / "domain-model/build/libs/domain-model.jar"
            file.parent.mkdir(parents=True)
            outside = parent / "external.jar"
            outside.write_bytes(b"synthetic unverified external fixture")
            file.symlink_to(outside)
            for runner in RUNNERS:
                with self.subTest(runner=runner.__name__), patch.object(runner, "ROOT", root):
                    self.assertIsNone(runner.project_jar(file))

if __name__ == "__main__":
    unittest.main()
