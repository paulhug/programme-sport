#!/usr/bin/env python3
"""Bind the successful nine-module JUnit summary to this exact workflow run.

Only aggregate synthetic test counts cross jobs. Full suites stay in the tests
job's reports. No SDK, build output, credentials or task cache is transferred.
"""
import json
import os
from pathlib import Path
import sys

MODULES = ('domain-model', 'engine-core', 'content', 'experience-2027',
           'exercise-visual-2027', 'editorial-2027', 'connectors', 'data-local', 'app-ui')
COUNTS = ('tests', 'failures', 'errors', 'skipped')
REPORT = Path('build/beta/test-summary.json')


def validate(data, env):
    if data.get('scope') != 'full':
        raise ValueError('Diagnostic evidence cannot authorize signing')
    for key, variable in (('sourceCommit', 'GITHUB_SHA'), ('runId', 'GITHUB_RUN_ID'),
                          ('runAttempt', 'GITHUB_RUN_ATTEMPT')):
        if not env.get(variable) or data.get(key) != env[variable]:
            raise ValueError('Test evidence provenance mismatch: ' + key)
    if data.get('sourceDirty') is not False or set(data.get('modules', {})) != set(MODULES):
        raise ValueError('Dirty sources or incomplete test modules')
    total = 0
    for name in MODULES:
        module = data['modules'][name]
        if any(type(module.get(k)) is not int or module[k] < 0 for k in COUNTS):
            raise ValueError('Invalid test counts: ' + name)
        if module['tests'] == 0 or any(module[k] for k in COUNTS[1:]):
            raise ValueError('Missing, failed or skipped tests: ' + name)
        total += module['tests']
    if type(data.get('tests')) is not int or data['tests'] != total:
        raise ValueError('Test total mismatch')
    return data


def export_report(data, env):
    receipt = {k: data.get(k) for k in ('sourceCommit', 'sourceDirty', 'tests', 'evidence')}
    receipt.update(scope='full', runId=env['GITHUB_RUN_ID'], runAttempt=env['GITHUB_RUN_ATTEMPT'])
    receipt['modules'] = {name: {key: data['modules'][name][key] for key in COUNTS} for name in MODULES}
    validate(receipt, env)
    return json.dumps(receipt, ensure_ascii=True, separators=(',', ':'))


def main():
    try:
        if sys.argv[1:] == ['export']:
            observation = json.loads(Path('build/reports/ci/full/result.json').read_text())
            if (observation.get('scope') != 'full' or observation.get('cause') != 'success' or
                    observation.get('exitCode') != 0 or observation.get('interruption') is not None or
                    observation.get('unfinishedTests') != [] or observation.get('firstFailure') is not None or
                    any(observation.get(k) != os.environ.get(v) for k, v in
                        (('sourceCommit', 'GITHUB_SHA'), ('runId', 'GITHUB_RUN_ID'), ('runAttempt', 'GITHUB_RUN_ATTEMPT')))):
                raise ValueError('Successful full-run observation required')
            payload = export_report(json.loads(REPORT.read_text()), os.environ)
            with open(os.environ['GITHUB_OUTPUT'], 'a') as output:
                output.write('report=' + payload + '\n')
            print('Verified aggregate evidence exported; detailed suites remain in the test job.')
        elif sys.argv[1:] == ['import']:
            data = validate(json.loads(os.environ['TEST_REPORT']), os.environ)
            REPORT.parent.mkdir(parents=True, exist_ok=True)
            REPORT.write_text(json.dumps(data, indent=2) + '\n')
            print('Nine-module test evidence verified for this source, run and attempt.')
        else:
            raise ValueError('Expected export or import')
    except (KeyError, ValueError, OSError) as error:
        print('::error::Invalid or absent test evidence (' + type(error).__name__ + ')', file=sys.stderr)
        return 1
    return 0


if __name__ == '__main__':
    raise SystemExit(main())
