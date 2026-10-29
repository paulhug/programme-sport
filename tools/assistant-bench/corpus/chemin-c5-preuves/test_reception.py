"""C5 cannot alter the received runtime or previously reviewed C0/C1 tooling."""
import sys
from pathlib import Path
import unittest
from unittest.mock import patch

ROOT = Path(__file__).resolve().parents[4]
sys.path.insert(0, str(ROOT/'tools/le_chemin_c0'))
import report


class ReceptionBoundaryTests(unittest.TestCase):
    def reject_change(self, path):
        original = report.git

        def changed(root, *args):
            result = original(root, *args)
            if args == ('diff', '--name-only', report.C5_BASELINE):
                return result + '\n' + path
            return result

        with patch.object(report, 'git', side_effect=changed):
            with self.assertRaisesRegex(report.InvalidProposal, 'Protected Android/runtime or existing C0/C1'):
                report.runtime_protection(ROOT, report.ANDROID_BASELINE)

    def test_c5_cannot_change_previously_received_c1(self):
        self.reject_change('tools/assistant-bench/corpus/chemin-c1/seal_calc.py')

    def test_c5_cannot_change_runtime_or_build(self):
        for path in ('app-ui/src/main/AndroidManifest.xml', 'engine-core/src/main/Engine.kt',
                     'data-local/src/main/HealthPortableStore.kt', 'engine-core/build.gradle.kts',
                     'proposals/le-chemin/c0-v1/scopes.proposal.json'):
            with self.subTest(path=path):
                self.reject_change(path)


if __name__ == '__main__':
    unittest.main(verbosity=2)
