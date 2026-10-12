#!/usr/bin/env python3
"""Record a complete local Git object graph before the separate historical scan.

Completeness covers fetched refs. checkout fetch-depth: 0 supplies all remote
branches/tags; this report records their snapshot, not later remote pushes.
"""
import argparse
import json
import os
from pathlib import Path
import re
import subprocess
from check_repository import ROOT, git, require_complete_history


def verify(cwd=ROOT, expected_sha=None):
    head = git('rev-parse', 'HEAD', cwd=cwd).decode().strip()
    if expected_sha is not None and (not re.fullmatch(r'[0-9a-f]{40}', expected_sha) or head != expected_sha):
        raise ValueError('Unexpected source revision')
    if git('status', '--porcelain', '--untracked-files=normal', cwd=cwd).strip():
        raise ValueError('Checkout differs from source revision')
    require_complete_history(cwd)
    # Validate contents/hashes too, not just object presence. No loose dangling
    # object is treated as a scanned historical revision.
    git('fsck', '--full', '--strict', '--no-dangling', cwd=cwd)
    refs = [dict(zip(('ref', 'sha'), line.split(' ', 1))) for line in
            git('for-each-ref', '--format=%(refname) %(objectname)', cwd=cwd).decode().splitlines()]
    return {'object_graph_complete': True, 'history_scan_passed': False,
            'scope': 'all locally fetched refs; repository scan is a separate mandatory step',
            'source_sha': head, 'source_tree': git('rev-parse', 'HEAD^{tree}', cwd=cwd).decode().strip(),
            'workflow_sha': os.environ.get('GITHUB_WORKFLOW_SHA'),
            'event_sha': os.environ.get('GITHUB_SHA'),
            'run_id': os.environ.get('GITHUB_RUN_ID'), 'run_attempt': os.environ.get('GITHUB_RUN_ATTEMPT'),
            'commits': int(git('rev-list', '--all', '--count', cwd=cwd)), 'refs': refs}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--expected-sha')
    parser.add_argument('--output', type=Path, required=True)
    args = parser.parse_args()
    try:
        report = verify(expected_sha=args.expected_sha)
    except (ValueError, OSError, subprocess.CalledProcessError):
        report = {'object_graph_complete': False, 'history_scan_passed': False,
                  'error': 'Source mismatch, dirty checkout, shallow/partial/replaced/grafted or missing/corrupt Git objects'}
    args.output.parent.mkdir(parents=True, exist_ok=True)
    args.output.write_text(json.dumps(report, indent=2) + '\n')
    print(json.dumps(report, indent=2))
    return 0 if report['object_graph_complete'] else 1


if __name__ == '__main__':
    raise SystemExit(main())
