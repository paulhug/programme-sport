import unittest
import contextlib
import io
import os
import tempfile
from pathlib import Path
from unittest.mock import patch
from outdoor_ci_scope import main
from outdoor_ci_scope import needs_native,WORKFLOW

class OutdoorCiScopeTest(unittest.TestCase):
    def test_combined_sources_require_native_but_documentary_receipts_do_not(self):
        from cross_integration_ci_scope import COMBINED_PREFIXES, COMBINED_WORKFLOW
        for path in [COMBINED_WORKFLOW, 'engine-core/src/main/Route.kt', 'experience-2027/src/main/Chapters.kt', 'domain-model/src/main/Fact.kt']:
            self.assertTrue(needs_native('synchronize',True,[path],COMBINED_PREFIXES,COMBINED_WORKFLOW))
        self.assertFalse(needs_native('synchronize',True,['docs/evidence/cross/RECEPTION.md'],COMBINED_PREFIXES,COMBINED_WORKFLOW))
        self.assertTrue(needs_native('synchronize',False,[],COMBINED_PREFIXES,COMBINED_WORKFLOW))
    def test_git_paths_use_nul_boundaries_without_unicode_or_newline_quoting(self):
        source='a'*40
        with tempfile.TemporaryDirectory() as directory:
            output=Path(directory)/'selection'
            with patch.dict(os.environ,dict(SOURCE_SHA=source,PREVIOUS_SHA='b'*40,PR_ACTION='synchronize',GITHUB_OUTPUT=str(output))), \
                 patch('outdoor_ci_scope.subprocess.check_output',side_effect=[source+'\n','docs/a\nb.md\0app-ui/src/main/État.kt\0']) as git, \
                 contextlib.redirect_stdout(io.StringIO()):main()
            self.assertIn('-z',git.call_args_list[1].args[0])
            self.assertEqual('native=true\n',output.read_text())
    def test_documentary_synchronize_does_not_rebuild_apks(self):
        self.assertFalse(needs_native('synchronize',True,['HANDOFF.md','KNOWN_ISSUES.md','docs/evidence/outdoor/RECEPTION.md']))
    def test_every_original_native_input_still_requires_qualification(self):
        for path in [WORKFLOW,'app-ui/src/main/example.kt','app-ui/src/androidTest/example.kt','connectors/src/main/example.kt','tools/native-durability/ui_platform.py']:
            self.assertTrue(needs_native('synchronize',True,[path]))
    def test_missing_history_and_initial_or_reopened_pr_never_skip_native(self):
        self.assertTrue(needs_native('synchronize',False,[]))
        self.assertTrue(needs_native('opened',True,[]))
        self.assertTrue(needs_native('reopened',True,[]))
