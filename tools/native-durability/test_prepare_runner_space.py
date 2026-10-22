import importlib.util
import os
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch

spec=importlib.util.spec_from_file_location('prepare_runner_space',Path(__file__).with_name('prepare_runner_space.py'))
module=importlib.util.module_from_spec(spec);spec.loader.exec_module(module)

class RunnerSpaceTest(unittest.TestCase):
    def run_in_fixture(self,free):
        tmp=tempfile.TemporaryDirectory();self.addCleanup(tmp.cleanup);root=Path(tmp.name)
        target=root/'usr/share/dotnet';target.mkdir(parents=True);(target/'unused-tool').write_text('SYNTHETIC')
        sdk=root/'android-sdk';sdk.mkdir();(sdk/'preserved').write_text('SYNTHETIC')
        workspace=root/'workspace';workspace.mkdir();(workspace/'source.kt').write_text('SYNTHETIC')
        env={'GITHUB_ACTIONS':'true','RUNNER_ENVIRONMENT':'github-hosted'}
        usage=lambda value:type('Usage',(),{'free':value})()
        with patch.dict(os.environ,env),patch.object(module,'TARGET',target),patch.object(module.shutil,'disk_usage',side_effect=[usage(x) for x in free]):
            receipt=module.reclaim(workspace)
        self.assertTrue((sdk/'preserved').is_file());self.assertTrue((workspace/'source.kt').is_file())
        return receipt,target
    def test_only_unused_dotnet_is_removed_on_a_low_disposable_runner(self):
        r,target=self.run_in_fixture([7*1024**3]*2+[10*1024**3]*2)
        self.assertTrue(r['ready']);self.assertTrue(r['dotnetRemoved']);self.assertFalse(target.exists())
        self.assertFalse(r['androidSdkTouched']);self.assertFalse(r['userDataTouched'])
    def test_sufficient_space_needs_no_deletion(self):
        r,target=self.run_in_fixture([10*1024**3]*4)
        self.assertTrue(r['ready']);self.assertFalse(r['dotnetRemoved']);self.assertTrue(target.exists())
    def test_a_small_temporary_partition_cannot_be_hidden_by_free_workspace_space(self):
        r,_=self.run_in_fixture([10*1024**3,7*1024**3]*2)
        self.assertFalse(r['ready'])
    def test_a_workstation_or_self_hosted_runner_is_refused(self):
        for env in ({'GITHUB_ACTIONS':'false','RUNNER_ENVIRONMENT':'github-hosted'}, {'GITHUB_ACTIONS':'true','RUNNER_ENVIRONMENT':'self-hosted'}):
            with patch.dict(os.environ,env):
                with self.assertRaises(RuntimeError):module.reclaim(Path('.'))
    def test_a_symlink_is_never_followed_or_deleted(self):
        with tempfile.TemporaryDirectory() as directory:
            root=Path(directory);outside=root/'preserved';outside.mkdir();data=outside/'data';data.write_text('SYNTHETIC')
            target=root/'dotnet';target.symlink_to(outside,target_is_directory=True)
            usage=type('Usage',(),{'free':1})()
            with patch.dict(os.environ,{'GITHUB_ACTIONS':'true','RUNNER_ENVIRONMENT':'github-hosted'}),patch.object(module,'TARGET',target),patch.object(module.shutil,'disk_usage',return_value=usage):
                with self.assertRaises(ValueError):module.reclaim(root)
            self.assertTrue(data.is_file());self.assertTrue(target.is_symlink())

if __name__=='__main__':unittest.main()
