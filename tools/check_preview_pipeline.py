#!/usr/bin/env python3
"""Fail-closed structural policy for this repository's Preview workflow.

Deliberately not a general Actions parser. YAML/schema validation is separate.
"""
from pathlib import Path
import re

SIGN_IF = "${{ success() && needs.preflight.result == 'success' && needs.lint.result == 'success' && needs.tests.result == 'success' && inputs.validation_only == false && inputs.publish_release == false && inputs.diagnostic == 'none' }}"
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
    require(set(j) == {'preflight', 'lint', 'tests', 'build-preview', 'summary', 'diagnostic'}, 'unexpected-jobs')
    if errors:
        return errors
    head = text.split('\njobs:\n')[0]
    require('secrets.' not in head and 'SPORT_PREVIEW_' not in head, 'global-signing-secret')
    require('    if: ' + SIGN_IF + '\n' in j['build-preview'], 'signature-gate')
    require('    needs: [preflight, lint, tests]\n' in j['build-preview'], 'signature-needs')
    for name in ('lint', 'tests'):
        require('    needs: preflight\n' in j[name] and "    if: ${{ inputs.diagnostic == 'none' }}\n" in j[name], 'parallel-' + name)
    for name, body in j.items():
        if name != 'build-preview':
            require('SPORT_PREVIEW_' not in body and 'preview.keystore' not in body, 'secret-in-' + name)
            require(':assemblePreview' not in body and 'apksigner' not in body, 'signing-in-' + name)
        if name != 'summary':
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
            require('--dependency-verification=strict --no-daemon --no-build-cache' in body, name + ':dependency-verification')
    require('./gradlew :app-ui:lintPreview ' in j['lint'] and ':app-ui:lintPreview' not in j['build-preview'], 'preview-lint-isolated')
    for task in MODULE_TASKS:
        require(task in j['tests'], 'missing-task:' + task)
    require('tools/health_gate_report.py' in j['tests'] and 'tools/preview_test_receipt.py export' in j['tests'], 'test-receipt')
    # Existing opt-in exports must run in the same unfiltered full campaign.
    # Their output is review material only, never production admission or a visa.
    full = re.search(r'(?ms)^      - name: Gate complet V2, Run52 et non-régressions\n(.*?)(?=^      - |\Z)', j['tests'])
    full_body = full[1] if full else ''
    for key, value in (('CANDIDATE3D_DIR', '${{ runner.temp }}/preview-synthetic-review/candidate3d'),
                       ('EMPTY_TOUR', "'1'"), ('GRID_TOUR', "'1'")):
        require(('        env:\n' in full_body and '          ' + key + ': ' + value + '\n' in full_body
                 and len(re.findall(r'^ *' + key + r':', text, re.M)) == 1), 'full-export-opt-in:' + key)
    exports = re.search(r'(?ms)^      - name: Rapports tests \(diagnostic uniquement\)\n(.*?)(?=^      - |\Z)', j['tests'])
    for path in ('app-ui/build/screenshots/empty-*', 'app-ui/build/screenshots/grid/**',
                 '${{ runner.temp }}/preview-synthetic-review/candidate3d/**'):
        require(exports is not None and '            ' + path + '\n' in exports[1], 'full-export-artifact:' + path)
    diagnostic = j['diagnostic']
    require("inputs.diagnostic != 'none' && inputs.validation_only == true && inputs.publish_release == false" in diagnostic, 'diagnostic-safe-condition')
    require('tools/preview_test_receipt.py' not in diagnostic and 'tools/health_gate_report.py' not in diagnostic and 'outputs:' not in diagnostic, 'diagnostic-cannot-attest')
    require('fail-fast: false' in diagnostic and 'timeout-minutes: 20' in diagnostic, 'diagnostic-budget')
    require('CoachJourneyTest' in diagnostic and 'EditorialExportRelayTest' in diagnostic, 'diagnostic-classes')
    require('--tests' not in j['tests'], 'full-campaign-must-not-filter')
    require('--continue ' in j['tests'], 'full-campaign-must-collect-independent-failures')
    for name in ('tests', 'diagnostic'):
        require('-I tools/ci-test-observer.gradle' in j[name] and 'tools/ci_gradle_watch.py' in j[name], name + ':bounded-observation')
        require('build/reports/ci/**' in j[name] and 'if: always()' in j[name], name + ':partial-evidence')
    require('tools/ci_gradle_watch.py --mode full' in j['tests'], 'full-scope')
    require('tools/ci_gradle_watch.py --mode diagnostic' in diagnostic, 'diagnostic-scope')
    sign = j['build-preview']
    require('tools/preview_test_receipt.py import' in sign and sign.find('tools/preview_test_receipt.py import') < sign.find('secrets.SPORT_PREVIEW_KEYSTORE_BASE64'), 'receipt-before-key')
    require('continue-on-error:' not in sign, 'delivery-must-fail')
    for name in ('preflight', 'build-preview'):
        require('test "$PUBLISH_RELEASE" = false' in j[name] and 'test "$GITHUB_REF" = refs/heads/codex/convergence-experience-20261102' in j[name], name + ':dispatch-guard')
    preflight = j['preflight']
    visa = 'python3 tools/verify_private_final_review.py --expected-sha "$GITHUB_SHA" --expected-ref "$GITHUB_REF"'
    require(visa in preflight, 'final-claude-visa')
    require("        if: inputs.validation_only == false\n        shell: bash\n        run: |\n          set -euo pipefail\n          " + visa in preflight, 'final-visa-cannot-be-skipped')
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
