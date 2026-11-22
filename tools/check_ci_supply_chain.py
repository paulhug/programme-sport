#!/usr/bin/env python3
"""Conservative policy for this repository's block-style workflows, using stdlib.

Not a general YAML parser or an action implementation audit. New unsupported
action/permission/step forms require review instead of silently bypassing policy.
"""
import json
from pathlib import Path
import re
from check_repository import ROOT

WRITERS = {'diagnostic-droits.yml', 'import-checkpoint.yml', 'restore-lot-bundle.yml'}
GATES = {'build-preview.yml', 'validate-cycle.yml'}


def run_scripts(text):
    lines = text.splitlines()
    scripts = []
    for index, line in enumerate(lines):
        match = re.match(r'^(\s*)(?:-\s+)?run:\s*(.*)$', line)
        if not match:
            continue
        indent, value = len(match[1]), match[2]
        if value in {'|', '|-', '|+', '>', '>-', '>+'}:
            body = []
            for following in lines[index + 1:]:
                if following.strip() and len(following) - len(following.lstrip()) <= indent:
                    break
                body.append(following)
            scripts.append('\n'.join(body))
        else:
            scripts.append(value)
    return scripts


def inspect(name, text, pins):
    findings = []
    def fail(rule):
        findings.append({'workflow': name, 'rule': rule})
    if re.search(r'(?m)^\s*(?:pull_request_target|workflow_run|workflow_call):|^on:.*pull_request_target', text):
        fail('privileged-trigger-requires-review')
    # Current writers have explicit scoped operations. No other workflow may write.
    expected = 'write' if name in WRITERS else 'read'
    if not re.search(r'^permissions:\s*\n  contents: ' + expected + r'\s*$', text, re.M):
        fail('explicit-minimal-token-permissions')
    permission_blocks = re.finditer(r'(?m)^( *)permissions:\s*\n((?: +[^\n]*\n|\n)+)', text)
    for match in permission_blocks:
        indent, block = match.groups()
        owners = re.findall(r'(?m)^  ([a-zA-Z0-9_-]+):$', text[:match.start()])
        # One reviewed download-only job. Exact block and owner prevent granting
        # artifact access to builds, arbitrary jobs, or any write operation.
        upgrade_reader = (name == 'build-preview.yml' and owners[-1:] == ['upgrade-smoke'] and
            text[match.start():].startswith('    permissions:\n      contents: read\n      actions: read\n    steps:\n'))
        if not upgrade_reader and (indent or block.strip() != 'contents: ' + expected):
            fail('unreviewed-permission-override')
    if any('${{' in script for script in run_scripts(text)):
        fail('expression-interpolated-in-shell')
    uses = re.findall(r'(?m)^\s*(?:-\s+)?uses:\s*([^\s#]+)', text)
    for value in uses:
        value = value.strip("'\"")
        action, _, sha = value.partition('@')
        if action not in pins or not re.fullmatch(r'[0-9a-f]{40}', sha) or pins[action]['sha'] != sha:
            fail('unreviewed-or-mutable-action')
    steps = re.split(r'(?m)^      - ', text)[1:]
    for step in steps:
        if 'uses: actions/checkout@' in step:
            if 'persist-credentials: false' not in step:
                fail('persisted-checkout-token')
            if name in GATES and ('fetch-depth: 0' not in step or 'fetch-tags: true' not in step or
                                  re.search(r'(?m)^\s*(?:filter|sparse-checkout):', step)):
                fail('gate-needs-unfiltered-full-checkout')
        if 'uses: gradle/actions/setup-gradle@' in step and not any(x in step for x in
                ('cache-disabled: true', 'cache-read-only: true')):
            fail('writable-gradle-cache')
        if 'uses: gradle/actions/setup-gradle@' in step and name in GATES and 'cache-disabled: true' not in step:
            fail('gate-requires-fresh-gradle-home')
        if 'uses: actions/upload-artifact@' in step:
            days = re.findall(r'retention-days:\s*(\d+)\s*$', step, re.M)
            if len(days) != 1 or not 1 <= int(days[0]) <= 14:
                fail('artifact-retention-unbounded')
    if name in GATES:
        history = text.find('tools/check_repository.py --history --output')
        compile_at = text.find('\n          ./gradlew ')
        if history < 0 or compile_at < 0 or history > compile_at or 'tools/verify_ci_checkout.py' not in text:
            fail('mandatory-history-before-gradle')
        if any(re.search(r'(?m)^\s*gradle\s', script) for script in run_scripts(text)):
            fail('gate-requires-checked-wrapper')
    if name == 'build-preview.yml':
        from check_preview_pipeline import inspect as inspect_preview
        for rule in inspect_preview(text):
            fail(rule)
        if not re.search(r'concurrency:\n  group:.*\n  cancel-in-progress: false', text):
            fail('publication-must-not-be-cancelled')
        for proof in ('tools/ci_artifact_provenance.py prepare', 'tools/ci_artifact_provenance.py select',
                      'tools/ci_artifact_provenance.py record', 'build/beta/provenance.json'):
            if proof not in text:
                fail('delivery-provenance-required')
    return findings


def main():
    pins = json.loads((ROOT / 'tools/ci-action-pins.json').read_text())['actions']
    files = sorted((ROOT / '.github/workflows').glob('*.y*ml'))
    findings = [f for path in files for f in inspect(path.name, path.read_text(), pins)]
    print(json.dumps({'workflows': len(files), 'findings': findings}, indent=2))
    return bool(findings) or not files


if __name__ == '__main__':
    raise SystemExit(main())
