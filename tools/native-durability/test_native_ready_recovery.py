"""Real disposable files for cleanup; synthetic disk counters, no SDK/emulator execution."""
import contextlib
import io
import json
import os
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest
from unittest.mock import patch
sys.path.insert(0, str(Path(__file__).parent))
import prepare_native_ready_recovery as disk
import native_ready_recovery_ci as recovery

class NativeReadyRecoveryTest(unittest.TestCase):
    def fixture(self):
        temporary=tempfile.TemporaryDirectory();self.addCleanup(temporary.cleanup)
        root=Path(temporary.name)
        work=root/'workspace';work.mkdir();(work/'result').write_text('SYNTHETIC_RESULT')
        temp=root/'runner-temp';temp.mkdir()
        targets=(root/'dotnet',root/'swift')
        for target in targets:target.mkdir();(target/'unused').write_text('SYNTHETIC_UNUSED_TOOL')
        sdk=root/'android-sdk';sdk.mkdir();(sdk/'preserved').write_text('SYNTHETIC_PRESERVE_NOT_A_SDK')
        java=root/'jdk';java.mkdir();(java/'preserved').write_text('SYNTHETIC_PRESERVE_NOT_A_JDK')
        env={'GITHUB_ACTIONS':'true','RUNNER_ENVIRONMENT':'github-hosted','GITHUB_REF':disk.REF,'RUNNER_TEMP':str(temp),'GITHUB_WORKSPACE':str(work),'ANDROID_HOME':str(sdk),'JAVA_HOME':str(java)}
        return root,work,temp,targets,sdk,java,env
    def usage(self, free):return type('Usage',(),{'free':free})()
    def test_unused_tools_removed_before_build_even_if_prebuild_space_looks_sufficient(self):
        root,work,temp,targets,sdk,java,env=self.fixture()
        with patch.dict(os.environ,env,clear=True),patch.object(disk,'TARGETS',targets),patch.object(disk.shutil,'disk_usage',return_value=self.usage(12_000_000_000)):
            receipt=disk.prepare(work,temp)
        self.assertEqual([str(x) for x in targets],receipt['removed'])
        self.assertTrue(receipt['ready']);self.assertTrue(all(not x.exists() for x in targets))
        self.assertTrue((sdk/'preserved').is_file());self.assertTrue((java/'preserved').is_file());self.assertTrue((work/'result').is_file())
    def test_entire_plan_is_validated_before_deletion_and_symlink_never_followed(self):
        root,work,temp,targets,sdk,java,env=self.fixture()
        import shutil
        shutil.rmtree(targets[1]);targets[1].symlink_to(sdk,target_is_directory=True)
        with patch.dict(os.environ,env,clear=True),patch.object(disk,'TARGETS',targets):
            with self.assertRaisesRegex(ValueError,'SYMLINK'):disk.prepare(work,temp)
        self.assertTrue((targets[0]/'unused').is_file());self.assertTrue((sdk/'preserved').is_file());self.assertTrue(targets[1].is_symlink())
    def test_overlap_with_any_protected_sdk_or_jdk_refuses_before_cleanup(self):
        root,work,temp,targets,sdk,java,env=self.fixture()
        for name in ('ANDROID_HOME','JAVA_HOME','GRADLE_USER_HOME'):
            changed=dict(env);changed[name]=str(targets[1]/'protected')
            with patch.dict(os.environ,changed,clear=True),patch.object(disk,'TARGETS',targets):
                with self.assertRaisesRegex(ValueError,'OVERLAP'):disk.prepare(work,temp)
        self.assertTrue(all((x/'unused').is_file() for x in targets))
    def test_workstation_self_hosted_or_other_branch_never_deletes(self):
        root,work,temp,targets,sdk,java,env=self.fixture()
        for key,value in [('GITHUB_ACTIONS','false'),('RUNNER_ENVIRONMENT','self-hosted'),('GITHUB_REF','refs/heads/lot/native-ready-v1-20261104')]:
            changed=dict(env);changed[key]=value
            with patch.dict(os.environ,changed,clear=True),patch.object(disk,'TARGETS',targets):
                with self.assertRaises(RuntimeError):disk.prepare(work,temp)
        self.assertTrue(all((x/'unused').is_file() for x in targets))
    def test_postbuild_exact_floor_on_both_filesystems_never_deletes(self):
        root,work,temp,targets,sdk,java,env=self.fixture()
        with patch.dict(os.environ,env,clear=True):
            for free,ready in [([disk.MINIMUM_FREE_BYTES]*2,True),([disk.MINIMUM_FREE_BYTES-1,disk.MINIMUM_FREE_BYTES],False),([disk.MINIMUM_FREE_BYTES,disk.MINIMUM_FREE_BYTES-1],False)]:
                with patch.object(disk.shutil,'disk_usage',side_effect=[self.usage(x) for x in free]):
                    receipt=disk.check_space(work,temp)
                self.assertEqual(ready,receipt['ready']);self.assertFalse(receipt['deletionPerformed']);self.assertFalse(receipt['emulatorPartitionChanged'])
        self.assertTrue(all((x/'unused').is_file() for x in targets))
    def test_command_header_is_flushed_before_child_and_stdout_omits_arguments(self):
        with tempfile.TemporaryDirectory() as folder:
            log=Path(folder)/'commands.log';capture=io.StringIO()
            with contextlib.redirect_stdout(capture):
                recovery.run([sys.executable,'-c','print("CHILD_EXECUTED")'],Path(folder),log)
            text=log.read_text();self.assertLess(text.index('COMMAND'),text.index('CHILD_EXECUTED'))
            progress=capture.getvalue();self.assertIn('CI_COMMAND_BEGIN',progress);self.assertIn('CI_COMMAND_END',progress);self.assertNotIn('CHILD_EXECUTED',progress);self.assertNotIn('-c',progress)
