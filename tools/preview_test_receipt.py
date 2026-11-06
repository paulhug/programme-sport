#!/usr/bin/env python3
"""Bind the successful nine-module JUnit summary to this exact workflow run.

Only aggregate synthetic test counts cross jobs. Full suites stay in the tests
job's reports. No SDK, build output, credentials or task cache is transferred.
"""
import argparse
import copy
import json
import os
from pathlib import Path
import re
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


def _reuse_counts(data, modules):
    if not isinstance(data.get('modules'), dict) or set(data['modules']) != set(modules):
        raise ValueError('Incomplete or unexpected test modules')
    total = 0
    for name in modules:
        counts = data['modules'][name]
        if not isinstance(counts, dict) or any(type(counts.get(k)) is not int or counts[k] < 0 for k in COUNTS):
            raise ValueError('Invalid test counts: ' + name)
        if not counts['tests'] or any(counts[k] for k in COUNTS[1:]):
            raise ValueError('Failed, skipped or absent test evidence: ' + name)
        total += counts['tests']
    if type(data.get('tests')) is not int or data['tests'] != total:
        raise ValueError('Test total mismatch')


def _reuse_observation(observation, source, run, attempt, scopes, local=False):
    if not isinstance(observation, dict) or not {'scope','cause','exitCode','interruption','unfinishedTests','firstFailure'} <= observation.keys():
        raise ValueError('Complete terminal observation required')
    if (observation['scope'] not in scopes or observation['cause'] != 'success' or
            type(observation['exitCode']) is not int or observation['exitCode'] != 0 or
            observation['interruption'] is not None or observation['unfinishedTests'] != [] or
            observation['firstFailure'] is not None):
        raise ValueError('Successful terminal observation required')
    for key, expected in (('sourceCommit',source),('runId',run),('runAttempt',attempt)):
        # A local watcher can truthfully have no GitHub/source environment. Preserve
        # those original null/absent fields; operator attestation binds the source.
        if local and key == 'sourceCommit' and observation.get(key) is None:
            continue
        if observation.get(key) != expected:
            raise ValueError('Observation provenance mismatch: ' + key)


def reuse_report(review, delta, env):
    """Consume Root's committed D56 attestation without manufacturing a CI Full.

    The caller's D56 visa/source guard owns authority and code equivalence. This
    helper validates the separate original Full, Samsung-only CI delta and consumer.
    No local report is exported through export_report or assigned CI run IDs.
    """
    if not isinstance(review, dict) or review.get('status') != 'APPROVED_WITH_CONDITIONS' or review.get('scope') != 'FINAL_PRIVATE_DELIVERY':
        raise ValueError('D56 conditional review required')
    conditions = review.get('delivery_conditions')
    if (not isinstance(conditions, list) or not conditions or not isinstance(conditions[0], dict) or
            conditions[0].get('condition') != 'full_once_on_reviewed_source' or conditions[0].get('status') != 'PASSED'):
        raise ValueError('Completed attested D56 Full required')
    full = conditions[0].get('evidence')
    if not isinstance(full, dict):
        raise ValueError('Original local Full evidence required')
    source = review.get('reviewed_source_sha')
    if not isinstance(source, str) or not re.fullmatch('[0-9a-f]{40}', source):
        raise ValueError('Exact reviewed source required')
    if (full.get('origin') != 'local' or full.get('scope') != 'full' or full.get('sourceCommit') != source or
            full.get('sourceDirty') is not False or full.get('sdkMode') != 'withoutSamsung' or
            'runId' not in full or 'runAttempt' not in full or full['runId'] is not None or full['runAttempt'] is not None):
        raise ValueError('Original local Full provenance differs')
    hashes = full.get('rawSha256')
    if not isinstance(hashes, dict) or any(not isinstance(hashes.get(k), str) or not re.fullmatch('[0-9a-f]{64}', hashes[k]) for k in ('observation','summary')):
        raise ValueError('Original raw observation and summary hashes required')
    _reuse_counts(full, MODULES)
    _reuse_observation(full.get('observation'), source, None, None, ('full',), local=True)
    consumer = {key: env.get(variable) for key, variable in
                (('sourceCommit','GITHUB_SHA'),('runId','GITHUB_RUN_ID'),('runAttempt','GITHUB_RUN_ATTEMPT'))}
    if (not isinstance(consumer['sourceCommit'], str) or not re.fullmatch('[0-9a-f]{40}',consumer['sourceCommit']) or
            any(not isinstance(consumer[k], str) or not re.fullmatch('[0-9]+',consumer[k]) for k in ('runId','runAttempt'))):
        raise ValueError('CI consumer identity required')
    if (not isinstance(delta, dict) or delta.get('scope') != 'samsung-delta' or delta.get('origin') != 'github-actions' or
            delta.get('sdkMode') != 'officialSamsung' or delta.get('sourceDirty') is not False or
            any(delta.get(k) != v for k,v in consumer.items())):
        raise ValueError('Official Samsung delta provenance differs')
    _reuse_counts(delta, ('app-ui',))
    _reuse_observation(delta.get('observation'), consumer['sourceCommit'], consumer['runId'],consumer['runAttempt'], ('diagnostic','full'))
    return {'scope':'d56-preview-acceptance', 'fullLocal':copy.deepcopy(full),
            'samsungDelta':copy.deepcopy(delta), 'consumer':consumer}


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
        elif sys.argv[1:2] == ['import-d56']:
            parser = argparse.ArgumentParser()
            parser.add_argument('--review', type=Path, default=Path('docs/evidence/private-final/claude-review.json'))
            args = parser.parse_args(sys.argv[2:])
            data = reuse_report(json.loads(args.review.read_text()), json.loads(os.environ['TEST_REPORT']), os.environ)
            REPORT.parent.mkdir(parents=True, exist_ok=True)
            REPORT.write_text(json.dumps(data, indent=2) + '\n')
            print('Original local Full and separate official Samsung delta verified; consumer recorded independently.')
        else:
            raise ValueError('Expected export, import or import-d56')
    except (KeyError, ValueError, OSError) as error:
        print('::error::Invalid or absent test evidence (' + type(error).__name__ + ')', file=sys.stderr)
        return 1
    return 0


if __name__ == '__main__':
    raise SystemExit(main())
