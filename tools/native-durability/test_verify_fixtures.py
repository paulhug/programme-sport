import importlib.util
from pathlib import Path
import tempfile
import unittest
import zipfile

spec=importlib.util.spec_from_file_location('verify_fixtures',Path(__file__).with_name('verify_fixtures.py'))
module=importlib.util.module_from_spec(spec);spec.loader.exec_module(module)

class NativeFixtureRecipeTest(unittest.TestCase):
    def archive(self,root,role):
        p=Path(root)/module.FIXTURES[role];p.parent.mkdir(parents=True,exist_ok=True)
        with zipfile.ZipFile(p,'w') as z:
            z.writestr('AndroidManifest.xml',b'SYNTHETIC MANIFEST');z.writestr('classes.dex',b'SYNTHETIC DEX')
        return p
    def test_application_apks_cannot_hide_a_missing_library_fixture(self):
        with tempfile.TemporaryDirectory() as root:
            self.archive(root,'application');self.archive(root,'application_tests')
            with self.assertRaisesRegex(ValueError,'library'):module.verify(root)
    def test_three_structural_archives_are_inputs_and_not_instrumentation_proof(self):
        with tempfile.TemporaryDirectory() as root:
            for role in module.FIXTURES:self.archive(root,role)
            r=module.verify(root)
            self.assertEqual('APK_INPUTS_ONLY_NOT_INSTRUMENTATION',r['classification'])
            self.assertEqual(set(module.FIXTURES),{x['role'] for x in r['fixtures']})
            for x in r['fixtures']:self.assertEqual(64,len(x['sha256']));self.assertGreater(x['octets'],0)
    def test_empty_or_linked_placeholder_is_refused(self):
        with tempfile.TemporaryDirectory() as root:
            p=self.archive(root,'library');p.write_bytes(b'')
            with self.assertRaisesRegex(ValueError,'invalide'):module.verify(root)
            p.unlink();target=Path(root)/'owned-placeholder';target.write_bytes(b'')
            p.symlink_to(target)
            with self.assertRaisesRegex(ValueError,'absent'):module.verify(root)
    def test_beta_workflow_builds_and_checks_all_fixtures_before_execution(self):
        workflow=(module.ROOT/'.github/workflows/codex-beta-native-qualification.yml').read_text()
        for task in (':data-local:assembleDebugAndroidTest',':app-ui:assembleDebug',':app-ui:assembleDebugAndroidTest'):
            self.assertIn(task,workflow)
        self.assertLess(workflow.index(':data-local:assembleDebugAndroidTest'),workflow.index('verify_fixtures.py'))
        for campaign in ('beta','functional','journal-order'):
            self.assertLess(workflow.index('verify_fixtures.py'),workflow.index('--campaign '+campaign))
        self.assertIn("if: env.CODEX_NATIVE_CAMPAIGN == 'beta'",workflow)
        self.assertIn("if: env.CODEX_NATIVE_CAMPAIGN == 'journal-order'",workflow)

if __name__=='__main__':unittest.main()
