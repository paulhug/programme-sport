import importlib.util
import json
import os
import subprocess
import sys
import tempfile
from pathlib import Path
import unittest

HERE = Path(__file__).parent
spec = importlib.util.spec_from_file_location('preview_push_smoke', HERE / 'preview_push_smoke.py')
module = importlib.util.module_from_spec(spec)
spec.loader.exec_module(module)


class PushSmokeTest(unittest.TestCase):
    def setUp(self):
        self.wanted = dict(old_artifact_id='12', new_artifact_id='34', old_apk_sha256='a'*64,
                           new_apk_sha256='b'*64, old_source='c'*40, new_source='d'*40)
        self.sha = 'e'*40
        self.event = dict(ref=module.REF, before='f'*40, after=self.sha,
                          repository={'full_name': module.REPOSITORY}, deleted=False,
                          head_commit={'id': self.sha, 'message': module.MARKER+'\n'+json.dumps(self.wanted)})
        self.paths = ['.github/workflows/build-preview.yml', 'tools/native-durability/preview_push_smoke.py']

    def read(self):
        return module.push_request(self.event, self.sha, self.paths)

    def test_exact_request_keeps_artifact_source_not_script_commit(self):
        self.assertEqual(self.wanted, self.read())
        self.assertNotEqual(self.sha, self.read()['new_source'])

    def test_shell_injection_and_duplicate_fields_are_rejected(self):
        for raw in [json.dumps(dict(self.wanted, new_source='$(touch /tmp/not-allowed)')),
                    json.dumps(self.wanted)[:-1]+',"new_source":"'+'d'*40+'"}']:
            with self.subTest(raw=raw), self.assertRaises(ValueError):
                self.event['head_commit']['message'] = module.MARKER+'\n'+raw
                self.read()

    def test_other_markers_extra_lines_and_embedded_marker_are_rejected(self):
        for message in ['[other]\n'+json.dumps(self.wanted),
                        'prefix '+module.MARKER+'\n'+json.dumps(self.wanted),
                        module.MARKER+'\n'+json.dumps(self.wanted)+'\nextra',
                        module.MARKER+'\n'+json.dumps(self.wanted)+'\n'+json.dumps(self.wanted)]:
            with self.subTest(message=message), self.assertRaises(ValueError):
                self.event['head_commit']['message'] = message
                self.read()

    def test_untrusted_branch_repository_sha_or_deleted_push_are_rejected(self):
        for key, bad in [('ref', 'refs/heads/main'), ('after', '1'*40),
                         ('before', '0'*40), ('deleted', True),
                         ('repository', {'full_name': 'other/programme-sport'}),
                         ('head_commit', {'id': '1'*40, 'message': self.event['head_commit']['message']})]:
            old = self.event[key]
            with self.subTest(key=key), self.assertRaises(ValueError):
                self.event[key] = bad
                self.read()
            self.event[key] = old

    def test_producer_app_and_unrelated_paths_are_rejected(self):
        for paths in [[], ['app/build.gradle.kts'], ['app/src/main/AndroidManifest.xml'],
                      ['.github/workflows/release.yml'], self.paths+['docs/evidence/private-final/claude-review.json']]:
            with self.subTest(paths=paths), self.assertRaises(ValueError):
                module.push_request(self.event, self.sha, paths)

    def test_existing_backup_driver_and_tests_remain_artifact_only_scoped_paths(self):
        paths = self.paths + ['tools/native-durability/preview_backup_compat.py',
                              'tools/native-durability/test_preview_backup_compat.py']
        self.assertEqual(self.wanted, module.push_request(self.event, self.sha, paths))
        for other in ['tools/native-durability/unrelated.py', 'app-ui/src/main/App.kt',
                      'app-ui/build.gradle.kts', '.github/workflows/release.yml']:
            with self.subTest(other=other), self.assertRaises(ValueError):
                module.push_request(self.event, self.sha, paths + [other])

    def test_cli_scopes_only_final_commit_and_outputs_validated_source(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            def git(*args):
                return subprocess.run(['git', *args], cwd=root, check=True, capture_output=True, text=True).stdout.strip()
            git('init', '-q')
            git('config', 'user.name', 'Synthetic CI')
            git('config', 'user.email', 'synthetic@example.invalid')
            (root/'app.kt').write_text('earlier authorized parent')
            git('add', 'app.kt')
            git('commit', '-qm', 'parent')
            before = git('rev-parse', 'HEAD')
            (root/'app.kt').write_text('earlier authorized parent updated')
            git('commit', '-qam', 'earlier product commit in same push')
            workflow = root/'.github/workflows/build-preview.yml'
            workflow.parent.mkdir(parents=True)
            workflow.write_text('synthetic final request change')
            git('add', '.')
            message = module.MARKER+'\n'+json.dumps(self.wanted)
            git('commit', '-qm', message)
            sha = git('rev-parse', 'HEAD')
            self.event.update(before=before, after=sha, head_commit={'id': sha, 'message': message})
            event = root/'event.json'
            event.write_text(json.dumps(self.event))
            output = root/'output'
            env = dict(os.environ, GITHUB_ACTIONS='true', GITHUB_EVENT_NAME='push',
                       GITHUB_EVENT_PATH=str(event), GITHUB_SHA=sha, GITHUB_OUTPUT=str(output))
            result = subprocess.run([sys.executable, str(Path(module.__file__).resolve())],
                                    cwd=root, env=env, capture_output=True, text=True)
            self.assertEqual(0, result.returncode, result.stderr)
            lines = output.read_text().splitlines()
            self.assertEqual(self.wanted, json.loads(lines[0].removeprefix('request=')))
            self.assertEqual('source='+self.wanted['new_source'], lines[1])
            (root/'app.kt').write_text('forbidden final request product change')
            git('add', 'app.kt')
            git('commit', '-qm', message)
            sha = git('rev-parse', 'HEAD')
            self.event.update(after=sha, head_commit={'id': sha, 'message': message})
            event.write_text(json.dumps(self.event))
            env['GITHUB_SHA'] = sha
            result = subprocess.run([sys.executable, str(Path(module.__file__).resolve())],
                                    cwd=root, env=env, capture_output=True, text=True)
            self.assertNotEqual(0, result.returncode)
            self.assertEqual(lines, output.read_text().splitlines())

    def test_push_marker_excludes_producer_and_summary_before_parsing(self):
        workflow = (HERE.parents[1] / '.github/workflows/build-preview.yml').read_text()
        normal = "inputs.upgrade_smoke == '' && !(github.event_name == 'push' && contains(github.event.head_commit.message, '[d56-avd-smoke]'))"
        self.assertIn('if: ${{ '+normal+' }}', workflow)
        self.assertIn('if: ${{ always() && '+normal+' }}', workflow)
        self.assertIn('needs.preflight.result == \'success\'', workflow)
        self.assertNotIn('${{ github.event.head_commit.message }}', workflow.split('  upgrade-smoke:', 1)[1])


if __name__ == '__main__':
    unittest.main()
