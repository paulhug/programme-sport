"""A compiler failure must survive as a receipt, without claiming a test execution."""
import importlib.util
import json
from pathlib import Path
import subprocess
import tempfile
import unittest
from unittest.mock import patch

spec = importlib.util.spec_from_file_location("review_failure_fixture", Path(__file__).with_name("review.py"))
review = importlib.util.module_from_spec(spec)
spec.loader.exec_module(review)


class FailedCompilationReceiptTest(unittest.TestCase):
    def test_incompatible_candidate_preserves_failure_and_does_not_run_tests(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            source = root / "candidate/Adapter.kt"
            source.parent.mkdir()
            source.write_text("package fixture\nclass Adapter\n")
            metadata = root / "gradle/verification-metadata.xml"
            metadata.parent.mkdir()
            metadata.write_text("<verification-metadata><components/></verification-metadata>")
            manifest = root / "manifest.json"
            manifest.write_text(json.dumps({"candidates": [{"owner": "sport", "storedPath": "candidate/Adapter.kt",
                "path": "engine-core/src/main/kotlin/Adapter.kt", "gitBlob": review.git_blob(source.read_bytes())}]}))
            output = root / "receipt.json"
            args = ["review.py", "--java", "test-java", "--compiler-classpath", "", "--runtime-classpath", "",
                "--junit-classpath", "", "--work-remote-sha", "fixture-sha", "--owner", "sport",
                "--manifest", str(manifest), "--output", str(output)]
            failure = subprocess.CompletedProcess([], 42, stdout="", stderr="error: incompatible public interface")
            with patch.object(review, "ROOT", root), patch("sys.argv", args), patch.object(review.subprocess, "run", return_value=failure) as command:
                with self.assertRaisesRegex(RuntimeError, "sport compile failed"):
                    review.main()
                self.assertEqual(1, command.call_count)
            receipt = json.loads(output.read_text())
            self.assertTrue(receipt["candidateOnly"])
            self.assertTrue(receipt["notIntegrated"])
            self.assertFalse(receipt["groups"]["sport"]["compiled"])
            self.assertFalse(receipt["groups"]["sport"]["executed"])
            self.assertEqual(42, receipt["groups"]["sport"]["compilerExit"])
            self.assertNotIn("candidateTests", receipt["groups"]["sport"])
            self.assertEqual("COMPILE FAILED; NO CANDIDATE ADOPTED", receipt["status"])


if __name__ == "__main__":
    unittest.main()
