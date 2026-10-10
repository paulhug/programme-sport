#!/usr/bin/env python3
"""Rebuild the case index from retained runner JSON; never executes Android tests."""
import argparse
import hashlib
import json
from pathlib import Path

CAMPAIGNS = [
    'cipher-native', 'journal-native', 'health-native', 'migration-native',
    'killed-writer-native', 'platform-verified', 'missing-jni-native',
    'access-close-native', 'clipboard-process-native', 'metadata-platform-native',
    'backup-native', 'application-process-final', 'final-recovery-native',
    'health-portable-merge-native', 'health-recovery-final',
]


def read(path):
    return json.loads(path.read_text())


def complete(result):
    return (result.get('level') == 'Android instrumentation'
            and result.get('complete') is True
            and result.get('run_count', 0) > 0
            and result['run_count'] == len(result.get('tests', []))
            and result.get('ignored_count', 0) == 0)


def summarize(directory):
    latest = {}
    campaigns = []
    missing = []
    inputs = []
    for name in CAMPAIGNS:
        path = directory / (name + '-results.json')
        if not path.exists():
            missing.append(path.name)
            continue
        result = read(path)
        inputs.append({'file': path.name, 'sha256': hashlib.sha256(path.read_bytes()).hexdigest()})
        campaigns.append({'file': path.name, 'complete': complete(result),
                          'run_count': result.get('run_count'),
                          'failure_count': result.get('failure_count'),
                          'apk_sha256': result.get('apk_sha256', result.get('test_apk_sha256'))})
        if not complete(result):
            continue
        for test in result['tests']:
            latest[test['class'], test['test']] = dict(test, evidence=path.name,
                                                      apk_sha256=result.get('apk_sha256', result.get('test_apk_sha256')))
    for name in ['application-process-final', 'health-recovery-final']:
        path = directory / (name + '-force-stop.json')
        if not path.exists():
            missing.append(path.name)
            continue
        result = read(path)
        reader = result.get('reader', {})
        inputs.append({'file': path.name, 'sha256': hashlib.sha256(path.read_bytes()).hexdigest()})
        if (complete(reader) and reader.get('failure_count') == 0
                and result.get('writer_alive_before_kill') is True
                and result.get('writer_absent_after_kill') is True
                and result.get('new_reader_pid') is True):
            for test in reader['tests']:
                latest[test['class'], test['test']] = dict(test, evidence=path.name,
                    mechanism=result['mechanism'], level=result['level'])
    cases = sorted(latest.values(), key=lambda t: (t['class'], t['test']))
    return {
        'interpretation': 'Latest retained complete result per class/method, in the explicit campaign order. Historic red campaigns remain red. No inference from compilation, conversation or missing files.',
        'level': 'Android instrumentation on API34 x86_64 emulator; report distinguishes JNI, Keystore and kill scopes',
        'distinct_latest_passed_cases': sum(t['status'] == 'passed' for t in cases),
        'distinct_latest_failed_cases': sum(t['status'] == 'failed' for t in cases),
        'campaigns': campaigns, 'cases': cases, 'missing_evidence': missing,
        'input_hashes': inputs,
    }


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--evidence', type=Path, required=True)
    args = parser.parse_args()
    result = summarize(args.evidence)
    (args.evidence / 'validated-cases.json').write_text(json.dumps(result, indent=2, ensure_ascii=False) + '\n')
    print(json.dumps({k: result[k] for k in ['distinct_latest_passed_cases', 'distinct_latest_failed_cases', 'missing_evidence']}))


if __name__ == '__main__':
    main()
