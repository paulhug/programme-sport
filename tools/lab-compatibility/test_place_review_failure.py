"""A refused GEO compiler must preserve an exact non-execution receipt."""
import importlib.util
import json
from pathlib import Path
import subprocess
import tempfile
import unittest
from unittest.mock import patch

spec=importlib.util.spec_from_file_location("place_failure_fixture",Path(__file__).with_name("review_place.py"))
review=importlib.util.module_from_spec(spec)
spec.loader.exec_module(review)

class FailedPlaceCompilationReceiptTest(unittest.TestCase):
    def test_compiler_refusal_is_saved_and_no_junit_or_invariant_is_executed(self):
        with tempfile.TemporaryDirectory() as directory:
            root=Path(directory)
            source=root/"candidate/Store.kt"
            source.parent.mkdir()
            source.write_text("package fixture\nclass Store\n")
            metadata=root/"gradle/verification-metadata.xml"
            metadata.parent.mkdir()
            metadata.write_text("<verification-metadata><components/></verification-metadata>")
            manifest=root/"manifest.json"
            manifest.write_text(json.dumps({"sha":"candidate-sha","candidates":[{"storedPath":"candidate/Store.kt",
                "path":"osm-topology-lab/src/main/kotlin/Store.kt","gitBlob":review.blob(source.read_bytes())}]}))
            output=root/"receipt.json"
            args=["review_place.py","--java","fixture-java","--compiler-classpath","","--runtime-classpath","",
                "--junit-classpath","","--work-compiled-sha","fixture-work","--manifest",str(manifest),"--output",str(output)]
            failed=subprocess.CompletedProcess([],42,stdout="",stderr="error: incompatible interface")
            with patch.object(review,"ROOT",root),patch("sys.argv",args),patch.object(review.subprocess,"run",return_value=failed) as invocation:
                with self.assertRaisesRegex(RuntimeError,"Candidate compile"):
                    review.main()
                self.assertEqual(1,invocation.call_count)
            receipt=json.loads(output.read_text())
            self.assertFalse(receipt["compiled"])
            self.assertFalse(receipt["executed"])
            self.assertTrue(receipt["candidateOnly"])
            self.assertTrue(receipt["notIntegrated"])
            self.assertEqual("candidate-sha",receipt["candidateSha"])
            self.assertEqual("fixture-work",receipt["workCompiledSha"])
            self.assertEqual(42,receipt["compilerExit"])
            self.assertNotIn("results",receipt)

if __name__=="__main__":unittest.main()
