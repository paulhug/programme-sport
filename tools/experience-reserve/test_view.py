import copy
import importlib.util
from pathlib import Path
import tempfile
import unittest

spec=importlib.util.spec_from_file_location('view',Path(__file__).with_name('reserve_view.py'))
module=importlib.util.module_from_spec(spec);spec.loader.exec_module(module)
DATA=module.ROOT/'docs/generated/experience-reserve'


class ViewTests(unittest.TestCase):
    def test_current_executed_export_verifies(self):
        scenarios,anatomy=module.verify(DATA)
        self.assertEqual(201,len(anatomy['exercises']));self.assertTrue(scenarios['synthetic'])

    def test_payload_cannot_close_a_script_or_execute_as_markup(self):
        scenarios,anatomy=module.verify(DATA)
        scenarios=copy.deepcopy(scenarios)
        scenarios['conversation']['preface']='</script><img src=x onerror=alert(1)>'
        html=module.render(scenarios,anatomy)
        self.assertNotIn('</script><img',html)
        self.assertIn('\\u003c/script\\u003e',html)
        self.assertIn('detail.textContent=JSON.stringify',html)
        self.assertNotIn('fetch(',html);self.assertNotIn('https://',html)

    def test_changed_artifact_is_not_a_validated_export(self):
        with tempfile.TemporaryDirectory() as directory:
            copydir=Path(directory)
            for path in DATA.glob('*.json'): (copydir/path.name).write_bytes(path.read_bytes())
            (copydir/'scenarios.json').write_text('{}')
            with self.assertRaises(ValueError):module.verify(copydir)

    def test_changed_source_cannot_reuse_old_receipt(self):
        original=module.digest
        module.digest=lambda path: '0'*64 if path.name=='ProductionScenarios.kt' else original(path)
        try:
            with self.assertRaises(ValueError):module.verify(DATA)
        finally:module.digest=original


if __name__=='__main__':unittest.main()
