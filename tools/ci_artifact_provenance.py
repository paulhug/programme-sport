#!/usr/bin/env python3
"""Bind recipe output to a clean source, a fresh build and an exact run attempt.

Metadata is an audit trail, not a signed SLSA attestation or an APK build proof.
Only the workflow may build/sign an APK; local tests use synthetic file bytes.
"""
import argparse
import hashlib
import json
import os
from pathlib import Path
import re
import time
import struct
import subprocess
import zipfile
from check_repository import ROOT, git
from ci_dex_provenance import verify_apk

MODULES = ('domain-model', 'engine-core', 'content', 'connectors', 'data-local', 'app-ui')


def identity(cwd=ROOT):
    source = git('rev-parse', 'HEAD', cwd=cwd).decode().strip()
    expected = os.environ.get('GITHUB_SHA', '')
    if not re.fullmatch(r'[0-9a-f]{40}', expected) or source != expected:
        raise ValueError('Source revision differs from workflow event')
    if os.environ.get('GITHUB_WORKFLOW_SHA') != source:
        raise ValueError('Workflow revision differs from source')
    if git('status', '--porcelain', '--untracked-files=normal', cwd=cwd).strip():
        raise ValueError('Sources changed during build')
    result = {'source_sha': source, 'source_tree': git('rev-parse', 'HEAD^{tree}', cwd=cwd).decode().strip()}
    for field in ('GITHUB_RUN_ID', 'GITHUB_RUN_NUMBER', 'GITHUB_RUN_ATTEMPT'):
        value = os.environ.get(field, '')
        if not re.fullmatch(r'[0-9]{1,20}', value):
            raise ValueError('Run identity unavailable')
        result[field.lower()] = value
    result['workflow_ref'] = os.environ.get('GITHUB_WORKFLOW_REF', '')
    return result


def prepare(cwd=ROOT):
    result = identity(cwd)
    if list((Path(cwd) / 'build/beta').glob('*.apk')):
        raise ValueError('Old delivery APK present; use a fresh checkout')
    for module in MODULES:
        if (Path(cwd) / module / 'build').exists():
            raise ValueError('Old module build outputs present; use a fresh checkout')
    result['started_at_ns'] = time.time_ns()
    return result


def select(directory):
    candidates = list(Path(directory).rglob('*.apk'))
    if len(candidates) != 1 or not candidates[0].is_file() or candidates[0].is_symlink():
        raise ValueError('Exactly one regular APK required')
    return candidates[0]


def record(apk, start, cwd=ROOT):
    current = identity(cwd)
    if any(start.get(k) != value for k, value in current.items()):
        raise ValueError('Source or run attempt changed after build began')
    apk = Path(apk)
    if not apk.is_file() or apk.is_symlink() or apk.stat().st_mtime_ns < start['started_at_ns']:
        raise ValueError('Missing, symlinked or stale artifact')
    if any(path != apk for path in apk.parent.glob('*.apk')):
        raise ValueError('Additional installer would enter the upload wildcard')
    history = json.loads((Path(cwd) / 'build/beta/repository-history.json').read_text())
    checkout = json.loads((Path(cwd) / 'build/beta/checkout.json').read_text())
    if (history.get('scope') != 'reachable-history' or history.get('complete') is not True or
            history.get('findings') or checkout.get('object_graph_complete') is not True or
            checkout.get('source_sha') != current['source_sha']):
        raise ValueError('Complete historical gate evidence required')
    source = (Path(cwd) / 'app-ui/build.gradle.kts').read_text()
    version = re.findall(r'versionName\s*=\s*"([^"]+)"', source)
    code = re.findall(r'versionCode\s*=\s*(\d+)', source)
    if len(version) != 1 or len(code) != 1:
        raise ValueError('Ambiguous source version')
    embedded = verify_apk(apk, {'SOURCE_REVISION': current['source_sha'],
                              'RECIPE_RUN': current['github_run_number'],
                              'VERSION_NAME': version[0], 'VERSION_CODE': int(code[0]),
                              'APPLICATION_ID': 'com.programmesport.adaptive.preview'})
    # Hash every evidence file uploaded with this installer, including the real
    # certificate report, test summary, audits and history result. No key copied.
    evidence = {}
    for name in ('SHA256SUMS.txt', 'apk-security.json', 'source-sha.txt', 'samsung-sdk.json',
                 'signature.txt', 'test-summary.json', 'checkout.json', 'repository-history.json'):
        path = apk.parent / name
        if not path.is_file() or path.is_symlink():
            raise ValueError('Required delivery evidence unavailable')
        evidence[name] = hashlib.sha256(path.read_bytes()).hexdigest()
    if (apk.parent / 'source-sha.txt').read_text().strip() != current['source_sha']:
        raise ValueError('Delivery source evidence differs')
    return {**current, 'started_at_ns': start['started_at_ns'], 'recorded_at_ns': time.time_ns(),
            'version_name': version[0], 'version_code': int(code[0]),
            'artifact': apk.name, 'artifact_bytes': apk.stat().st_size,
            'artifact_sha256': hashlib.sha256(apk.read_bytes()).hexdigest(), 'evidence_sha256': evidence,
            'apk_build_config': embedded,
            'signed_attestation': False}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('command', choices=('prepare', 'select', 'record'))
    parser.add_argument('--root', type=Path)
    parser.add_argument('--apk', type=Path)
    parser.add_argument('--start', type=Path)
    parser.add_argument('--output', type=Path)
    args = parser.parse_args()
    try:
        if args.command == 'select':
            print(select(args.root))
            return 0
        result = prepare() if args.command == 'prepare' else record(args.apk, json.loads(args.start.read_text()))
        args.output.parent.mkdir(parents=True, exist_ok=True)
        args.output.write_text(json.dumps(result, indent=2) + '\n')
    except (ValueError, OSError, KeyError, IndexError, struct.error, zipfile.BadZipFile, subprocess.CalledProcessError) as error:
        parser.exit(1, type(error).__name__ + ': artifact provenance rejected\n')
    return 0


if __name__ == '__main__':
    raise SystemExit(main())
