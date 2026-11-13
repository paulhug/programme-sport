import json
import os
from pathlib import Path
import subprocess
import tempfile
import unittest
from check_repository import ROOT
from check_ci_supply_chain import inspect, run_scripts


class CiSupplyChainTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.pins = json.loads((ROOT / 'tools/ci-action-pins.json').read_text())['actions']

    def text(self, name='validate-cycle.yml'):
        return (ROOT / '.github/workflows' / name).read_text()

    def rejects(self, text, rule, name='validate-cycle.yml'):
        self.assertIn(rule, [x['rule'] for x in inspect(name, text, self.pins)])

    def test_all_current_workflows_meet_policy(self):
        for path in (ROOT / '.github/workflows').glob('*.yml'):
            self.assertFalse(inspect(path.name, path.read_text(), self.pins), path.name)

    def test_upgrade_artifact_reader_is_exactly_scoped(self):
        text = self.text('build-preview.yml')
        for changed in (text.replace('      actions: read', '      actions: write'),
                        text.replace('  upgrade-smoke:', '  arbitrary-job:'),
                        text.replace('      actions: read', '      actions: read\n      id-token: write')):
            self.rejects(changed, 'unreviewed-permission-override', 'build-preview.yml')
        self.rejects(text, 'unreviewed-permission-override', 'different-workflow.yml')

    def test_mutable_or_unreviewed_action_rejected(self):
        sha = self.pins['actions/checkout']['sha']
        for changed in ('v4', 'main', 'f' * 40):
            self.rejects(self.text().replace(sha, changed), 'unreviewed-or-mutable-action')

    def test_permission_escalation_rejected(self):
        self.rejects(self.text().replace('contents: read', 'contents: write'), 'explicit-minimal-token-permissions')
        self.rejects(self.text().replace('contents: read', 'contents: read\n  id-token: write'), 'unreviewed-permission-override')

    def test_direct_shell_expression_rejected_in_both_run_forms(self):
        for extra in ('\n      - run: echo "${{ inputs.source_ref }}"\n',
                      '\n      - run: |\n          echo "${{ github.event.issue.title }}"\n'):
            self.rejects(self.text() + extra, 'expression-interpolated-in-shell')

    def test_privileged_trigger_rejected(self):
        self.rejects(self.text().replace('  workflow_dispatch:', '  pull_request_target:'), 'privileged-trigger-requires-review')

    def test_shallow_filtered_or_tagless_gate_rejected(self):
        for a, b in (('fetch-depth: 0', 'fetch-depth: 1'), ('fetch-tags: true', 'fetch-tags: false'),
                     ('fetch-depth: 0', 'fetch-depth: 0\n          filter: blob:none')):
            self.rejects(self.text().replace(a, b), 'gate-needs-unfiltered-full-checkout')

    def test_cached_token_writes_and_long_retention_rejected(self):
        self.rejects(self.text().replace('persist-credentials: false', 'persist-credentials: true'), 'persisted-checkout-token')
        self.rejects(self.text().replace('cache-disabled: true', 'cache-disabled: false'), 'writable-gradle-cache')
        self.rejects(self.text().replace('retention-days: 14', 'retention-days: 90'), 'artifact-retention-unbounded')

    def test_global_gradle_and_restored_gate_cache_rejected(self):
        self.rejects(self.text().replace('./gradlew ', 'gradle '), 'gate-requires-checked-wrapper')
        self.rejects(self.text().replace('cache-disabled: true', 'cache-read-only: true'), 'gate-requires-fresh-gradle-home')

    def test_signed_delivery_cannot_skip_history_or_cancel_publication(self):
        text = self.text('build-preview.yml')
        self.rejects(text.replace('tools/check_repository.py --history --output', 'echo scan-skipped'),
                     'mandatory-history-before-gradle', 'build-preview.yml')
        self.rejects(text.replace('cancel-in-progress: false', 'cancel-in-progress: true'),
                     'publication-must-not-be-cancelled', 'build-preview.yml')

    def test_source_ref_shell_payload_remains_literal(self):
        script = next(s for s in run_scripts(self.text()) if 'Sources réellement validées' in s)
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            (root / 'app-ui').mkdir()
            (root / 'app-ui/build.gradle.kts').write_text('versionName = "0.46.0"\nversionCode = 56\n')
            subprocess.run(['git', 'init', '-b', 'main'], cwd=root, check=True, capture_output=True)
            subprocess.run(['git', '-c', 'user.name=Synthetic', '-c', 'user.email=test@example.invalid',
                            'commit', '--allow-empty', '-m', 'synthetic'], cwd=root, check=True, capture_output=True)
            marker = root / 'unexpected-execution'
            # This is a valid Git branch, so checkout does not stop the payload.
            # Shell redirection creates only our temporary marker, with no spaces.
            payload = '$(>unexpected-execution)'
            subprocess.run(['git', 'check-ref-format', '--branch', payload], cwd=root, check=True, capture_output=True)
            subprocess.run(['git', 'checkout', '-b', payload], cwd=root, check=True, capture_output=True)
            # Reproduce GitHub's pre-shell expression substitution if it returns.
            script = script.replace('${{ github.event.inputs.source_ref || github.sha }}', payload)
            env = {**os.environ, 'SOURCE_REF': payload, 'GITHUB_STEP_SUMMARY': str(root / 'summary')}
            subprocess.run(['bash', '-e', '-o', 'pipefail', '-c', script], cwd=root, env=env,
                           check=True, capture_output=True)
            self.assertFalse(marker.exists(), 'source_ref executed as shell code')
            self.assertIn(payload, (root / 'summary').read_text())

    def test_preview_source_ref_aliases_bind_to_immutable_checkout(self):
        script = next(s for s in run_scripts(self.text('build-preview.yml')) if 'Sources réellement construites' in s)
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            (root / 'app-ui').mkdir()
            (root / 'app-ui/build.gradle.kts').write_text('versionName = "0.46.0"\nversionCode = 56\n')
            def git(*args):
                return subprocess.check_output(['git', *args], cwd=root, stderr=subprocess.PIPE).decode().strip()
            git('init', '-b', 'main')
            git('-c', 'user.name=Synthetic', '-c', 'user.email=test@example.invalid', 'commit', '--allow-empty', '-m', 'synthetic')
            sha = git('rev-parse', 'HEAD')
            branch = 'chatgpt/samsung-health-android-043'
            git('update-ref', 'refs/remotes/origin/' + branch, sha)
            git('tag', 'synthetic-tag', sha)
            git('checkout', '--detach', sha)
            for ref in (sha, branch, 'refs/heads/' + branch, 'synthetic-tag'):
                with self.subTest(ref=ref):
                    env = {**os.environ, 'SOURCE_REF': ref, 'GITHUB_SHA': sha, 'GITHUB_STEP_SUMMARY': str(root / 'summary')}
                    subprocess.run(['bash', '-e', '-o', 'pipefail', '-c', script], cwd=root, env=env,
                                   check=True, capture_output=True)
                    self.assertEqual(sha, git('rev-parse', 'HEAD'))
