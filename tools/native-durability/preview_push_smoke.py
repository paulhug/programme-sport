#!/usr/bin/env python3
"""Validate the bounded push entry for the existing artifact-only AVD runner."""
import importlib.util
import json
import os
from pathlib import Path
import re
import subprocess

MARKER = '[d56-avd-smoke]'
REF = 'refs/heads/codex/convergence-experience-20261102'
REPOSITORY = 'paulhug/programme-sport'
ALLOWED_PATHS = frozenset({
    '.github/workflows/build-preview.yml',
    'tools/check_preview_pipeline.py',
    'tools/test_ci_preview_pipeline.py',
    'tools/native-durability/preview_upgrade_smoke.py',
    'tools/native-durability/test_preview_upgrade_smoke.py',
    'tools/native-durability/preview_backup_compat.py',
    'tools/native-durability/test_preview_backup_compat.py',
    'tools/native-durability/preview_push_smoke.py',
    'tools/native-durability/test_preview_push_smoke.py',
})


def push_request(event, sha, paths):
    if event.get('ref') != REF or event.get('repository', {}).get('full_name') != REPOSITORY:
        raise ValueError('authorized repository branch required')
    if not re.fullmatch(r'[0-9a-f]{40}', sha) or event.get('after') != sha:
        raise ValueError('exact event checkout required')
    before = event.get('before', '')
    if not re.fullmatch(r'[0-9a-f]{40}', before) or before == '0'*40 or event.get('deleted') or event.get('forced'):
        raise ValueError('existing branch non-destructive push required')
    head = event.get('head_commit') or {}
    if head.get('id') != sha:
        raise ValueError('exact head commit required')
    lines = head.get('message', '').splitlines()
    if len(lines) != 2 or lines[0] != MARKER:
        raise ValueError('marker then one JSON line required')
    if not paths or not set(paths).issubset(ALLOWED_PATHS):
        raise ValueError('only existing AVD runner, push parser and workflow paths admitted')
    spec = importlib.util.spec_from_file_location('preview_upgrade_smoke', Path(__file__).with_name('preview_upgrade_smoke.py'))
    runner = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(runner)
    return runner.request(lines[1])


def main():
    if os.environ.get('GITHUB_ACTIONS') != 'true' or os.environ.get('GITHUB_EVENT_NAME') != 'push':
        raise ValueError('repository push CI only')
    event = json.loads(Path(os.environ['GITHUB_EVENT_PATH']).read_text())
    sha = os.environ['GITHUB_SHA']
    # Only the final request commit is scoped here; previously authorized parent
    # commits may arrive in the same push. No message or SHA is shell-evaluated.
    before = event.get('before', '')
    if not re.fullmatch(r'[0-9a-f]{40}', before) or not re.fullmatch(r'[0-9a-f]{40}', sha):
        raise ValueError('exact commit identities required')
    parents = subprocess.run(['git', 'rev-list', '--parents', '-n', '1', sha],
                             check=True, capture_output=True, text=True).stdout.split()
    if len(parents) != 2 or parents[0] != sha:
        raise ValueError('single-parent request commit required')
    message = subprocess.run(['git', 'show', '-s', '--format=%B', sha],
                             check=True, capture_output=True, text=True).stdout.rstrip('\n')
    if message != (event.get('head_commit') or {}).get('message', '').rstrip('\n'):
        raise ValueError('event message differs from checked-out commit')
    changed = subprocess.run(['git', 'diff', '--no-renames', '--name-only', '-z', parents[1], sha, '--'],
                             check=True, capture_output=True).stdout.decode().split('\0')
    wanted = push_request(event, sha, [path for path in changed if path])
    with Path(os.environ['GITHUB_OUTPUT']).open('a') as output:
        output.write('request='+json.dumps(wanted, separators=(',', ':'))+'\n')
        output.write('source='+wanted['new_source']+'\n')


if __name__ == '__main__':
    main()
