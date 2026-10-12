import importlib.util
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch

spec=importlib.util.spec_from_file_location("prepare_disk",Path(__file__).with_name("prepare_disk.py"))
module=importlib.util.module_from_spec(spec);spec.loader.exec_module(module)

class DisposableDiskTest(unittest.TestCase):
    def test_cleanup_keeps_apks_reports_sources_and_gradle_configuration(self):
        with tempfile.TemporaryDirectory() as directory:
            root=Path(directory)/"repo";gradle=Path(directory)/"gradle"
            keep=[root/"app-ui/src/main/real.kt",root/"app-ui/build/outputs/apk/debug/internal.apk",
                  root/"app-ui/build/reports/receipt.json",gradle/"gradle.properties"]
            discard=[root/"app-ui/build/intermediates/classes.bin",root/"data-local/build/tmp/scratch",
                     gradle/"caches/modules-2/cached.jar"]
            for path in keep+discard:path.parent.mkdir(parents=True,exist_ok=True);path.write_text("synthetic")
            result=module.reclaim(root,gradle,minimum=0)
            self.assertTrue(result["ready"])
            self.assertTrue(all(p.is_file() for p in keep))
            self.assertTrue(all(not p.exists() for p in discard))
            self.assertNotIn(str(gradle),str(result))

    def test_symlink_target_is_refused_without_following_it(self):
        with tempfile.TemporaryDirectory() as directory:
            root=Path(directory)/"repo";root.mkdir();gradle=Path(directory)/"gradle";gradle.mkdir()
            outside=Path(directory)/"preserved";outside.mkdir();data=outside/"data";data.write_text("synthetic")
            (gradle/"caches").symlink_to(outside,target_is_directory=True)
            with self.assertRaises(ValueError):module.reclaim(root,gradle,minimum=0)
            self.assertEqual("synthetic",data.read_text())

    def test_no_false_ready_when_owned_files_cannot_restore_space(self):
        with tempfile.TemporaryDirectory() as directory:
            root=Path(directory)
            usage=type("Usage",(),{"free":123})()
            with patch.object(module.shutil,"disk_usage",return_value=usage):
                result=module.reclaim(root,root/"gradle",minimum=456)
            self.assertFalse(result["ready"])
            self.assertEqual(123,result["freeAfterBytes"])

    def test_symlink_parent_is_refused_before_any_cleanup(self):
        with tempfile.TemporaryDirectory() as directory:
            root=Path(directory)/"repo";(root/"app-ui").mkdir(parents=True)
            gradle=Path(directory)/"gradle";(gradle/"caches").mkdir(parents=True)
            cache=gradle/"caches/keep";cache.write_text("synthetic")
            outside=Path(directory)/"outside";(outside/"intermediates").mkdir(parents=True)
            file=outside/"intermediates/data";file.write_text("synthetic")
            (root/"app-ui/build").symlink_to(outside,target_is_directory=True)
            with self.assertRaises(ValueError):module.reclaim(root,gradle,minimum=0)
            self.assertTrue(cache.is_file());self.assertTrue(file.is_file())

if __name__=="__main__":unittest.main()
