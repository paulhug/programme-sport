import importlib.util
from pathlib import Path
import unittest

spec=importlib.util.spec_from_file_location('compat',Path(__file__).with_name('claude_compat.py'))
compat=importlib.util.module_from_spec(spec);spec.loader.exec_module(compat)

class BoundaryPlannerTest(unittest.TestCase):
    def test_editorial_change_does_not_schedule_unchanged_renderer(self):
        old={'commit':'old','files':[{'path':'anatomy-v2/a.kt','gitBlob':'a'}]}
        new={'commit':'new','tree':'tree','files':old['files']+[{'path':'editorial-2027/a.kt','gitBlob':'b'}]}
        report=compat.plan(old,new)
        self.assertEqual(['editorial-2027'],report['compileModules'])
        self.assertEqual(['*ClaudeEditorial*Test'],report['androidFilters'])

    def test_removal_and_contract_only_change_remain_visible(self):
        old={'commit':'old','files':[{'path':'docs/contracts/EDITORIAL-2027.md','gitBlob':'a'}]}
        new={'commit':'new','tree':'tree','files':[{'path':'docs/contracts/EDITORIAL-2027.md','gitBlob':'b'}]}
        self.assertEqual([],compat.plan(old,new)['compileModules'])
        self.assertEqual(['docs/contracts/EDITORIAL-2027.md'],compat.plan(old,new)['contractsToRead'])
        old['files'].append({'path':'anatomy-v2/deleted.kt','gitBlob':'c'})
        self.assertEqual(['anatomy-v2','exercise-visual-2027'],compat.plan(old,new)['compileModules'])

    def test_truncated_git_tree_is_refused(self):
        with self.assertRaises(ValueError):compat.manifest('a'*40,{'truncated':True,'tree':[]})

    def test_today_android_boundary_requests_separate_compose_review(self):
        old={'commit':'old','files':[]}
        new={'commit':'new','tree':'tree','files':[{'path':'app-ui/src/main/kotlin/com/programmesport/adaptive/Today2027.kt','gitBlob':'a'}]}
        report=compat.plan(old,new)
        self.assertEqual(['anatomy-v2','editorial-2027','experience-2027'],report['compileModules'])
        self.assertTrue(report['androidComposeOverlayReview'])
        self.assertNotIn('*ClaudeRendererBudgetTest',report['androidFilters'])
        self.assertEqual([':experience-2027:test'],report['moduleTasks'])
        self.assertNotIn('*ClaudeEditorial*Test',report['androidFilters'])
        tree={'sha':'t','truncated':False,'tree':[{'path':'settings.gradle.kts','type':'blob','sha':'s'}]}
        self.assertEqual([],compat.manifest('a'*40,tree)['files'])

if __name__=='__main__':unittest.main()
