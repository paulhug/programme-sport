#!/usr/bin/env python3
"""Fail-closed six-class causal SDK gate before the unchanged SDK cohort.

Uses the existing bounded targeted observer. This receipt never qualifies Full.
"""
import argparse
import json
import os
from pathlib import Path
import re
import subprocess
import sys

from ci_v11_regressions import ISOLATED_RETRY_LIMIT, init_script, isolate_failures, verify

TASK = ':app-ui:testDebugUnitTest'
CLASSES = tuple('com.programmesport.adaptive.' + name for name in (
    'HealthConnectDailyAggregationJourneyTest', 'HealthConnectDensePaginationTest',
    'HealthConnectHistoryRevocationTest', 'HealthSessionJourneyTest',
    'SamsungNavigationJourneyTest', 'SamsungUpgradeJourneyTest'))


def run(output):
    output = Path(output)
    # Never accept XML from another attempt or an earlier invocation.
    output.mkdir(parents=True, exist_ok=False)
    identity = {key: os.environ.get(env, '') for key, env in (
        ('sourceCommit', 'GITHUB_SHA'), ('runId', 'GITHUB_RUN_ID'), ('runAttempt', 'GITHUB_RUN_ATTEMPT'))}
    report = dict(scope='sdk-recovery', gateComplete=False, **identity, classes=list(CLASSES))
    try:
        if not re.fullmatch(r'[0-9a-f]{40}', identity['sourceCommit']) or any(
                not identity[k].isdigit() for k in ('runId', 'runAttempt')):
            raise ValueError('Missing exact CI source/run/attempt identity')
        script = output / 'selection.gradle'
        selection = init_script({TASK: list(CLASSES)}, output)
        if selection.count('filter.setIncludePatterns') != 1:
            raise ValueError('Exact selection init hook changed')
        script.write_text(selection.replace('filter.setIncludePatterns',
            'failFast = true\n        filter.setIncludePatterns'))
        command = [sys.executable, 'tools/ci_gradle_watch.py', '--mode', 'targeted',
                   '--output', str(output / 'observation'), '--', './gradlew', TASK,
                   '-I', 'tools/ci-test-observer.gradle', '-I', str(script),
                   '-PrequireSamsungSdk=true', '--dependency-verification=strict',
                   '--no-daemon', '--no-build-cache', '--console=plain']
        for name in CLASSES:
            command.extend(['--tests', name])
        report['command'] = command
        result = subprocess.run(command, check=False, env={**os.environ,
            'SPORT_CI_TEST_EVENT_DIR': str(output / 'events')})
        report['exitCode'] = result.returncode
        observation = json.loads((output / 'observation/result.json').read_text())
        report['observation'] = observation
        retried = None
        if result.returncode:
            # Same assertions replayed once, alone, one JVM per class: a real defect fails twice.
            retry = isolate_failures({TASK: list(CLASSES)}, output)
            count = sum(len(v) for v in retry.values())
            if not count or count > ISOLATED_RETRY_LIMIT:
                raise ValueError('Causal SDK phase failed without isolatable suites')
            report['firstAttemptFailures'] = retry
            again = output / 'isolated-retry'
            again.mkdir()
            (again / 'selection.gradle').write_text(init_script(retry, again, isolated=True).replace(
                'filter.setIncludePatterns', 'failFast = true\n        filter.setIncludePatterns'))
            replay = [str(again / 'observation') if part == str(output / 'observation') else
                      str(again / 'selection.gradle') if part == str(script) else part
                      for part in command[:command.index('--console=plain') + 1]]
            for name in retry[TASK]:
                replay.extend(['--tests', name])
            result = subprocess.run(replay, check=False, env={**os.environ,
                'SPORT_CI_TEST_EVENT_DIR': str(again / 'events')})
            report['retryExitCode'] = result.returncode
            retried = dict(retry, output=again)
            observation = json.loads((again / 'observation/result.json').read_text())
            report['retryObservation'] = observation
        if any(str(observation.get(k)) != v for k, v in identity.items()):
            raise ValueError('Observation belongs to another source/run/attempt')
        if result.returncode or observation.get('scope') != 'targeted' or observation.get('exitCode') != 0 or (
                observation.get('cause') != 'success' or observation.get('interruption') or observation.get('unfinishedTests')):
            raise ValueError('Causal SDK phase did not finish successfully')
        report['suites'] = verify({TASK: list(CLASSES)}, output, {}, retried)[TASK]
        report['gateComplete'] = True
        return 0
    except (ValueError, OSError, subprocess.SubprocessError) as failure:
        # Codes/types only. Do not copy arbitrary provider/test exception text.
        report['failureType'] = type(failure).__name__
        return 1
    finally:
        (output / 'receipt.json').write_text(json.dumps(report, indent=2) + '\n')


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--output', type=Path, required=True)
    args = parser.parse_args(argv)
    return run(args.output)


if __name__ == '__main__':
    sys.exit(main())
