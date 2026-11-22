#!/usr/bin/env python3
"""Fail-closed structural policy for this repository's Preview workflow.

Deliberately not a general Actions parser. YAML/schema validation is separate.
"""
from pathlib import Path
import re

SIGN_IF = "${{ success() && needs.preflight.result == 'success' && needs.lint.result == 'success' && needs.tests.result == 'success' && needs.preflight.outputs.validation_only == 'false' && needs.preflight.outputs.publish_release == 'false' && needs.preflight.outputs.diagnostic == 'none' }}"
NORMAL_IF = "inputs.upgrade_smoke == '' && !(github.event_name == 'push' && contains(github.event.head_commit.message, '[d56-avd-smoke]'))"
SMOKE_IF = "${{ (github.event_name == 'workflow_dispatch' && inputs.upgrade_smoke != '') || (github.event_name == 'push' && github.ref == 'refs/heads/codex/convergence-experience-20261102' && contains(github.event.head_commit.message, '[d56-avd-smoke]')) }}"
PUSH_PATHS = ('docs/evidence/private-final/claude-review.json', '.github/workflows/build-preview.yml',
              'tools/check_preview_pipeline.py', 'tools/test_ci_preview_pipeline.py',
              'tools/native-durability/preview_upgrade_smoke.py', 'tools/native-durability/test_preview_upgrade_smoke.py',
              'tools/native-durability/preview_push_smoke.py', 'tools/native-durability/test_preview_push_smoke.py')
MODULE_TASKS = (':domain-model:test', ':engine-core:test', ':content:test',
                ':experience-2027:test', ':exercise-visual-2027:test', ':editorial-2027:test',
                ':connectors:testDebugUnitTest', ':data-local:testDebugUnitTest', ':app-ui:testDebugUnitTest')


def jobs(text):
    body = text.split('\njobs:\n', 1)[1]
    matches = list(re.finditer(r'^  ([\w-]+):\n', body, re.M))
    return {m[1]: body[m.end():matches[i+1].start() if i+1 < len(matches) else len(body)]
            for i, m in enumerate(matches)}


def inspect(text):
    errors = []
    def require(ok, label):
        if not ok:
            errors.append(label)
    j = jobs(text)
    require(set(j) == {'preflight', 'lint', 'tests', 'build-preview', 'summary', 'diagnostic', 'upgrade-smoke'}, 'unexpected-jobs')
    if errors:
        return errors
    smoke = j['upgrade-smoke']
    require("    if: ${{ " + NORMAL_IF + " }}\n" in j['preflight'], 'smoke-excludes-normal-preflight')
    require("    if: ${{ always() && " + NORMAL_IF + " }}\n" in j['summary'], 'smoke-excludes-normal-summary')
    require("    if: " + SMOKE_IF + "\n" in smoke, 'smoke-explicit-dispatch')
    require('actions: read' in smoke and 'contents: read' in smoke and ': write' not in smoke, 'smoke-read-only')
    require('gradlew' not in smoke and 'secrets.' not in smoke and 'needs:' not in smoke, 'smoke-no-build-sign-or-full')
    for proof in ('ref: ${{ github.sha }}', 'fetch-depth: 0', 'fetch-tags: true', 'persist-credentials: false',
                  'tools/verify_ci_checkout.py --expected-sha "$GITHUB_SHA"', 'tools/check_repository.py --history',
                  'tools/check_ci_supply_chain.py', 'UPGRADE_SMOKE: ${{ steps.push-request.outputs.request || inputs.upgrade_smoke }}',
                  'python3 tools/native-durability/preview_upgrade_smoke.py'):
        require(proof in smoke, 'smoke-missing:' + proof)
    for proof in ("        id: push-request\n        if: github.event_name == 'push'\n        run: python3 tools/native-durability/preview_push_smoke.py",
                  'SOURCE_REF: ${{ steps.push-request.outputs.source || inputs.source_ref }}',
                  "PUBLISH_RELEASE: ${{ github.event_name == 'push' && 'false' || inputs.publish_release }}",
                  "VALIDATION_ONLY: ${{ github.event_name == 'push' && 'true' || inputs.validation_only }}",
                  "DIAGNOSTIC: ${{ github.event_name == 'push' && 'none' || inputs.diagnostic }}"):
        require(proof in smoke, 'smoke-push-guard:' + proof)
    require(smoke.find('run: python3 tools/native-durability/preview_push_smoke.py') < smoke.find('sdkmanager'), 'smoke-push-before-sdk')
    require('${{ github.event.head_commit.message }}' not in smoke, 'smoke-no-message-shell-interpolation')
    head = text.split('\njobs:\n')[0]
    require('secrets.' not in head and 'SPORT_PREVIEW_' not in head, 'global-signing-secret')
    push = re.search(r'(?ms)^  push:\n(.*?)(?=^  \w|\Z)', head)
    require(push is not None and push[1] ==
            "    branches: ['codex/convergence-experience-20261102']\n"
            '    paths:\n' + ''.join("      - '" + path + "'\n" for path in PUSH_PATHS), 'bounded-d56-receipt-or-avd-push')
    require('  workflow_dispatch:\n' in head, 'explicit-dispatch-preserved')
    request = re.search(r'(?ms)^      - name: Normaliser la demande explicite de Preview de recette\n(.*?)(?=^      - |\Z)', j['preflight'])
    request_body = request[1] if request else ''
    for proof in ('        id: request\n', 'case "$GITHUB_EVENT_NAME" in',
                  'test "$GITHUB_REF" = refs/heads/codex/convergence-experience-20261102 || exit 1',
                  "*'[d56-preview-acceptance]'*) ;;",
                  "*) echo 'Push sans demande explicite de Preview D-56.' >&2; exit 1 ;;",
                  '[[ "$GITHUB_SHA" =~ ^[0-9a-f]{40}$ ]] || exit 1', 'source_ref="$GITHUB_SHA"',
                  'diagnostic=none', 'validation_only=false', 'publish_release=false',
                  'sdk_blob=cc5663cca21cae8b2acf1f0558b98d3bb574bbb8', 'workflow_dispatch)',
                  'source_ref="$REQUEST_SOURCE_REF"', 'test -n "$source_ref"',
                  'case "$validation_only" in true|false)', 'case "$publish_release" in true|false)',
                  '>> "$GITHUB_OUTPUT"'):
        require(proof in request_body, 'normalized-request:' + proof)
    require('inputs.' not in text.replace(smoke, '').replace(request[0], '').replace('inputs.upgrade_smoke', 'mode') if request else False,
            'raw-inputs-only-in-normalization')
    for key in ('source_ref', 'diagnostic', 'validation_only', 'publish_release', 'sdk_blob'):
        require('      ' + key + ': ${{ steps.request.outputs.' + key + ' }}\n' in j['preflight'],
                'normalized-preflight-output:' + key)
    require('    if: ' + SIGN_IF + '\n' in j['build-preview'], 'signature-gate')
    require('    needs: [preflight, lint, tests]\n' in j['build-preview'], 'signature-needs')
    for name in ('lint', 'tests'):
        require('    needs: preflight\n' in j[name] and "    if: ${{ needs.preflight.outputs.diagnostic == 'none' }}\n" in j[name], 'parallel-' + name)
    for name, body in j.items():
        if name != 'build-preview':
            require('SPORT_PREVIEW_' not in body and 'preview.keystore' not in body, 'secret-in-' + name)
            require(':assemblePreview' not in body and 'apksigner' not in body, 'signing-in-' + name)
        if name not in ('summary', 'upgrade-smoke'):
            for proof in ('ref: ${{ github.sha }}', 'fetch-depth: 0', 'fetch-tags: true',
                          'persist-credentials: false', 'test "$WORKFLOW_SHA" = "$GITHUB_SHA"',
                          'test "$resolved" = "$GITHUB_SHA"',
                          'test "$WORKFLOW_REF" = "$GITHUB_REPOSITORY/.github/workflows/build-preview.yml@$GITHUB_REF"',
                          'tools/verify_ci_checkout.py --expected-sha "$GITHUB_SHA"',
                          'tools/check_repository.py --history --output', 'tools/check_ci_supply_chain.py',
                          'tools/prepare_samsung_ci_sdk.py'):
                require(proof in body, name + ':missing-' + proof)
            require(body.find('tools/check_repository.py --history') < body.find('tools/prepare_samsung_ci_sdk.py'), name + ':sdk-before-audit')
            require('if: always()' in body and 'rm -f "$RUNNER_TEMP/' in body, name + ':cleanup')
        if name in ('lint', 'tests', 'build-preview', 'diagnostic'):
            require('java-version: \'21\'' in body and 'cache-disabled: true' in body, name + ':toolchain')
            dependency_flags = ("'--dependency-verification=strict'", "'--no-daemon'", "'--no-build-cache'") if name == 'tests' else ('--dependency-verification=strict --no-daemon --no-build-cache',)
            require(all(flag in body for flag in dependency_flags), name + ':dependency-verification')
    require('./gradlew :app-ui:lintPreview ' in j['lint'] and ':app-ui:lintPreview' not in j['build-preview'], 'preview-lint-isolated')
    delta = j['tests']
    recovery = re.search(r'(?ms)^      - name: Valider les six régressions SDK causales avant la cohorte complète\n(.*?)(?=^      - |\Z)', delta)
    require(recovery is not None, 'sdk-recovery-required')
    if recovery:
        require('        id: sdk-recovery\n' in recovery[1] and 'set -euo pipefail' in recovery[1]
                and 'python3 tools/ci_sdk_recovery.py --output build/reports/ci/sdk-recovery\n' in recovery[1],
                'sdk-recovery-command')
        require(not re.search(r'^        (?:if|continue-on-error):', recovery[1], re.M)
                and not re.search(r'\|\||;|\btrue\b', recovery[1]), 'sdk-recovery-fail-closed')
        require(delta.find(recovery[0]) < delta.find('        id: receipt\n')
                < delta.find('python3 tools/ci_v11_regressions.py'), 'sdk-recovery-before-cohort-and-v11')
    cohort = re.search(r'(?ms)^      - name: Attester les tests Samsung ajoutés après le Full local D-56\n(.*?)(?=^      - |\Z)', delta)
    require(cohort is not None and not re.search(r'^        (?:if|continue-on-error):', cohort[1], re.M),
            'sdk-cohort-stops-after-recovery-failure')
    require('- run: ./gradlew' not in delta, 'no-unobserved-secondary-test-command')
    require(':app-ui:testDebugUnitTest' in delta and "'-PrequireSamsungSdk=true'" in delta, 'samsung-delta-task')
    require(all(task not in delta for task in MODULE_TASKS if task != ':app-ui:testDebugUnitTest'), 'no-second-full-campaign')
    for proof in ('app-ui/src/samsungTest/kotlin', 'connectors/src/samsungHealthTest/kotlin',
                  'com.programmesport.adaptive.HealthSyncReadablePageTest', 'D57_CAPTURES_DIR',
                  'Incomplete synthetic D57 captures', 'preview-synthetic-review/d57/*.png',
                  "command.extend(['--tests', selector])", 'seen != set(selectors)',
                  "scope='samsung-delta'", "sdkMode='officialSamsung'",
                  "'build/reports/ci/samsung-delta/result.json'", "modules={'app-ui': counts}",
                  "subprocess.run(command, check=True)"):
        require(proof in delta, 'samsung-delta:' + proof)
    require('tools/health_gate_report.py' not in delta and 'preview_test_receipt.py export' not in delta,
            'delta-cannot-relabel-local-full')
    for proof in ('python3 tools/ci_v11_regressions.py',
                  '--base 3ed8b75733221fbdbcbf584eb6e6795042c47602',
                  '--output build/reports/ci/v11-targeted',
                  '--sdk-xml app-ui/build/test-results/testDebugUnitTest',
                  '--sdk-observation build/reports/ci/samsung-delta/result.json --run'):
        require(proof in delta, 'v11-targeted:' + proof)
    require(delta.find('PY_DELTA\n') < delta.find('python3 tools/ci_v11_regressions.py'),
            'v11-targeted-after-sdk-evidence')
    diagnostic = j['diagnostic']
    require("github.event_name == 'workflow_dispatch' && needs.preflight.outputs.diagnostic != 'none' && needs.preflight.outputs.validation_only == 'true' && needs.preflight.outputs.publish_release == 'false'" in diagnostic, 'diagnostic-safe-condition')
    require('tools/preview_test_receipt.py' not in diagnostic and 'tools/health_gate_report.py' not in diagnostic and 'outputs:' not in diagnostic, 'diagnostic-cannot-attest')
    require('fail-fast: false' in diagnostic and 'timeout-minutes: 20' in diagnostic, 'diagnostic-budget')
    require('CoachJourneyTest' in diagnostic and 'EditorialExportRelayTest' in diagnostic, 'diagnostic-classes')
    require('--tests' in j['tests'], 'samsung-delta-must-select-only-added-tests')
    require("'--continue'" in j['tests'], 'samsung-delta-must-collect-independent-failures')
    for name in ('tests', 'diagnostic'):
        require('tools/ci-test-observer.gradle' in j[name] and 'tools/ci_gradle_watch.py' in j[name], name + ':bounded-observation')
        require('build/reports/ci/**' in j[name] and 'if: always()' in j[name], name + ':partial-evidence')
    require("'tools/ci_gradle_watch.py', '--mode', 'samsung-delta'" in j['tests'], 'samsung-delta-observation')
    require('tools/ci_gradle_watch.py --mode diagnostic' in diagnostic, 'diagnostic-scope')
    sign = j['build-preview']
    require('tools/preview_test_receipt.py import-d56' in sign and sign.find('tools/preview_test_receipt.py import-d56') < sign.find('secrets.SPORT_PREVIEW_KEYSTORE_BASE64'), 'receipt-before-key')
    require('continue-on-error:' not in sign, 'delivery-must-fail')
    for name in ('preflight', 'build-preview'):
        require('test "$PUBLISH_RELEASE" = false' in j[name] and 'test "$GITHUB_REF" = refs/heads/codex/convergence-experience-20261102' in j[name], name + ':dispatch-guard')
    preflight = j['preflight']
    visa = 'python3 tools/verify_private_final_review.py --expected-sha "$GITHUB_SHA" --expected-ref "$GITHUB_REF" --purpose d56-preview-acceptance'
    require(visa in preflight, 'final-claude-visa')
    require("        if: steps.request.outputs.validation_only == 'false'\n        shell: bash\n        run: |\n          set -euo pipefail\n          " + visa in preflight, 'final-visa-cannot-be-skipped')
    require('continue-on-error:' not in preflight, 'preflight-must-fail')
    for proof in ('tools/audit_apk_security.py', 'tools/check_samsung_recipe_apk.py',
                  'tools/ci_artifact_provenance.py record', 'tools/ci_artifact_provenance.py select',
                  'df0def04a5dc26aa71382b314f60616964ee7f9a99f2d58a799b13f6e0b4f74f'):
        require(proof in sign, 'missing-apk-proof:' + proof)
    require('gh release' not in text and 'contents: write' not in text, 'release-or-write')
    return errors


if __name__ == '__main__':
    failures = inspect((Path(__file__).resolve().parents[1] / '.github/workflows/build-preview.yml').read_text())
    for failure in failures:
        print('::error::' + failure)
    print('Preview pipeline: ' + ('FAIL' if failures else 'OK'))
    raise SystemExit(bool(failures))
