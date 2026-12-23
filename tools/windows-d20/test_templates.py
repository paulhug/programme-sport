"""Static syntax/security assertions; NOT PowerShell runtime qualification."""
from pathlib import Path
import re
import unittest
import yaml
ROOT=Path(__file__).resolve().parents[2]
class TemplateTests(unittest.TestCase):
    def test_hosted_templates_parse_are_inactive_and_actions_are_pinned(self):
        for name in ('request','receipt'):
            path=ROOT/f'docs/operations/d20-github-bridge/windows-d20-{name}.yml.disabled'
            # BaseLoader preserves YAML's `on` key rather than YAML1.1 boolean.
            data=yaml.load(path.read_text(),Loader=yaml.BaseLoader)
            self.assertEqual({'issue_comment'},set(data['on']))
            self.assertEqual(['created'],data['on']['issue_comment']['types'])
            self.assertEqual('false',data['concurrency']['cancel-in-progress'])
            if name=='receipt':
                self.assertEqual('false',data['jobs']['publish']['concurrency']['cancel-in-progress'])
                self.assertIn('needs.receive.outputs.key',data['jobs']['publish']['concurrency']['group'])
            first=next(iter(data['jobs'].values()))
            self.assertIn('false &&',first['if']);self.assertIn('330796707',first['if'])
            for job in data['jobs'].values():
                self.assertEqual('ubuntu-latest',job['runs-on'])
                for step in job['steps']:
                    if 'uses' in step:self.assertRegex(step['uses'],r'^[A-Za-z0-9/_-]+@[0-9a-f]{40}$')
            self.assertNotIn('self-hosted',path.read_text().splitlines()[1:])
    def test_powershell_wrapper_is_single_closed_invocation_with_hashes(self):
        text=(ROOT/'tools/windows-d20/Receive-D20Request.ps1').read_text()
        self.assertIn('Get-FileHash -LiteralPath',text);self.assertIn('ELEVATED_ACCOUNT_REFUSED',text)
        self.assertIn('& $config.pythonExe -I $worker --config $ConfigPath --run-id $RunId',text)
        for forbidden in ('Invoke-Expression','Start-Process','Register-ScheduledTask','adb install','pm clear','git reset'):
            self.assertNotIn(forbidden,text)
