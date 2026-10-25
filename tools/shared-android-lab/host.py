#!/usr/bin/env python3
"""Plan or execute bounded, serial test classes. No APK build or signing tasks."""
import argparse
import json
import os
from pathlib import Path
import re
import time
import xml.etree.ElementTree as ET
import lab

PREFIX = 'com.programmesport.adaptive.'
FRAGILE = [( ':app-ui:testDebugUnitTest', PREFIX + name) for name in
           ('SessionSwitchHostFindingsTest', 'Wave2PerformanceTest', 'WorkoutStudioJourneyTest')]
AREAS = {
    'graphics': [(':exercise-visual-2027:test', 'com.programmesport.visual.GuideThumbnailsTest'),
                 (':app-ui:testDebugUnitTest', PREFIX + 'GuideThumbnailAndroidTest')],
    'map': [(':engine-core:test', 'com.programmesport.RouteLoopFailureTest'),
            (':app-ui:testDebugUnitTest', PREFIX + 'RouteFailureJourneyTest')],
    'health': [(':app-ui:testDebugUnitTest', PREFIX + 'HealthBackfillHostTest')],
    'assistant': [(':app-ui:testDebugUnitTest', PREFIX + 'AssistantConvergenceTest')],
    'deletion': [(':app-ui:testDebugUnitTest', PREFIX + 'DeletionAccessTest')],
}


def plan(area, shards=1, timings=None):
    lab.require(1 <= shards <= 4, 'One to four proposed shards')
    groups = [[] for _ in range(shards)]
    loads = [0.0] * shards
    # Fragile gate is always serial, before any shard; whole classes, never individual Compose methods.
    timings = timings or {}
    items = AREAS[area]
    for task, case in sorted(items, key=lambda x: -float(timings.get(x[1], 60))):
        slot = loads.index(min(loads))
        groups[slot].append({'task': task, 'class': case})
        loads[slot] += float(timings.get(case, 60))
    return dict(schema=1, fragile=[{'task': t, 'class': c} for t, c in FRAGILE], shards=groups,
                estimated_seconds=loads, policy='serial fragile gate; proposed shards require separate checkouts/output directories')


def junit(directory, expected):
    cases = []
    identities = set()
    for file in sorted(Path(directory).glob('TEST-*.xml')):
        root = ET.parse(file).getroot()
        for case in root.iter('testcase'):
            name = case.get('name', '')
            lab.require((case.get('classname'), name) not in identities, 'Duplicate JUnit case')
            identities.add((case.get('classname'), name))
            # Parameterized method IDs are allowed in XML; never used as executable arguments.
            lab.require(case.get('classname') == expected, 'Unexpected JUnit class')
            status = 'passed'
            if case.find('failure') is not None or case.find('error') is not None:
                status = 'failed'
            elif case.find('skipped') is not None:
                status = 'skipped'
            cases.append({'class': expected, 'test': name if lab.ID.fullmatch(name) else 'parameterized-name-withheld',
                          'status': status, 'seconds': float(case.get('time', 0))})
    lab.require(cases, 'No JUnit cases: empty report is not success')
    return cases


def safe_events(text):
    events = []
    for line in text.splitlines():
        if 'CI_TEST_EVENT ' not in line:
            continue
        try:
            event = json.loads(line.split('CI_TEST_EVENT ', 1)[1])
        except ValueError:
            continue
        if event.get('kind') not in ('start', 'end', 'task-start'):
            continue
        # No messages, arbitrary Gradle stdout, stack payloads or dynamic test names.
        safe = {'kind': event['kind']}
        for key in ('test', 'result'):
            v = event.get(key)
            if isinstance(v, str) and lab.ID.fullmatch(v):
                safe[key] = v
        events.append(safe)
    return events


def execute(args):
    repo = Path(args.repo).resolve()
    lab.require(lab.SHA.fullmatch(args.source), 'Exact source SHA required')
    lab.require(lab.checked(['git', 'rev-parse', 'HEAD'], cwd=repo).strip() == args.source, 'Checkout SHA differs')
    lab.require(not lab.checked(['git', 'status', '--porcelain'], cwd=repo).strip(), 'Clean checkout required')
    lab.require(args.approve_source == args.source, 'Owner approves code before local execution')
    out = Path(args.out).resolve(); out.mkdir(parents=True, exist_ok=False)
    receipt = dict(source_sha=args.source, tool_sha256=lab.digest(__file__), controller_sha256=lab.digest(lab.__file__), area=args.area,
                   status='running', classes=[], qualification='targeted host only; not full campaign or Galaxy')
    start = time.monotonic()
    lock = repo / 'build/shared-lab-host.lock'
    lock.parent.mkdir(parents=True, exist_ok=True)
    with lock.open('x') as handle:
        handle.write(str(os.getpid()))
    lab.save(out / 'receipt.json', receipt)
    try:
        for index, (task, case) in enumerate(FRAGILE + AREAS[args.area]):
            directory = out / str(index); directory.mkdir()
            # Observer 'full' mode only avoids its 3-minute override; explicit class selection stays targeted.
            env = dict(os.environ, SPORT_LAB_RESULTS=str(directory), SPORT_CI_TEST_MODE='full')
            wrapper = repo / ('gradlew.bat' if os.name == 'nt' else 'gradlew')
            entry = dict(task=task, test_class=case, status='running')
            receipt['classes'].append(entry)
            lab.save(out / 'receipt.json', receipt)
            result = lab.command([wrapper, '--no-daemon', '--max-workers=2', '--dependency-verification', 'strict',
                                  '-I', repo / 'tools/ci-test-observer.gradle',
                                  '-I', repo / 'tools/shared-android-lab/host-tests.gradle', task, '--tests', case],
                                 cwd=repo, env=env, timeout=300)
            entry.update(seconds=result['seconds'], exit_code=result['code'], stop=result['stop'],
                         events=safe_events(result['text']), status='failed')
            try:
                entry['cases'] = junit(directory, case)
                if result['code'] == 0 and not result['stop'] and all(c['status'] == 'passed' for c in entry['cases']):
                    entry['status'] = 'passed'
            except Exception as error:
                entry['report_error'] = type(error).__name__
            # Raw XML may contain assertion payloads: retain only this filtered receipt for sharing.
            entry['raw_reports_local_only'] = str(index)
            lab.save(out / 'receipt.json', receipt)
            lab.require(entry['status'] == 'passed', 'Host gate stopped at ' + case)
        receipt['status'] = 'passed'
    except (Exception, KeyboardInterrupt):
        receipt['status'] = 'failed'
        raise
    finally:
        receipt['seconds'] = round(time.monotonic() - start, 3)
        lab.save(out / 'receipt.json', receipt)
        lock.unlink()


def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument('action', choices=['plan', 'run']);p.add_argument('--area', choices=AREAS, required=True)
    p.add_argument('--shards', type=int, default=1);p.add_argument('--timings', type=Path)
    p.add_argument('--repo', default=str(lab.ROOT));p.add_argument('--source');p.add_argument('--approve-source');p.add_argument('--out')
    a = p.parse_args()
    try:
        if a.action == 'plan':
            timings = json.loads(a.timings.read_text()) if a.timings else None
            print(json.dumps(plan(a.area, a.shards, timings), indent=2))
        else:
            lab.require(a.source and a.out, '--source and --out required')
            execute(a)
        return 0
    except (Exception, KeyboardInterrupt) as error:
        print('HOST_LAB_FAILED ' + (str(error) if isinstance(error, lab.LabError) else type(error).__name__))
        return 1


if __name__ == '__main__':
    raise SystemExit(main())
