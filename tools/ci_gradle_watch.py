#!/usr/bin/env python3
"""Bound a CI Gradle process and preserve partial evidence without inventing JUnit.

No retries, no ignored exit status. Test failure gets a short report-writing grace;
a stuck worker is then terminated with its process group. JSON class/method IDs only
in the event journal; ordinary Gradle output is preserved separately.
"""
import argparse
import json
import os
from pathlib import Path
import re
import selectors
import signal
import subprocess
import sys
import time


class Evidence:
    def __init__(self):
        self.active = {}
        self.first_failure = None
        self.failure_at = None
        self.last_task = None
        self.failed_tasks = []
        self.task_timeout = False
        self.task_timeout_at = None
        self.exception_types = set()
        self.last_event = None

    def line(self, line, now):
        task = re.search(r'> Task (:[^\s]+)', line)
        if task:
            self.last_task = task[1]
            if ' FAILED' in line:
                stage = ('compilation' if any(x in task[1].lower() for x in ('compile', 'kapt', 'ksp'))
                         else 'lint' if 'lint' in task[1].lower()
                         else 'test' if 'test' in task[1].lower() else 'gradle/environment')
                self.failed_tasks.append({'task': task[1], 'stage': stage})
        if 'exceeded its configured timeout' in line or 'Timeout has been exceeded' in line:
            self.task_timeout = True
            if self.task_timeout_at is None:
                self.task_timeout_at = now
        for exception in ('ComposeTimeoutException', 'AssertionError', 'ComparisonFailure'):
            if exception in line:
                self.exception_types.add(exception)
        if 'CI_TEST_EVENT ' not in line:
            return None
        try:
            event = json.loads(line.split('CI_TEST_EVENT ', 1)[1])
        except (ValueError, IndexError):
            return None
        self.last_event = event
        self.last_task = event.get('task', self.last_task)
        key = (event.get('task'), event.get('test'))
        if event.get('kind') == 'start':
            self.active[key] = now
        elif event.get('kind') == 'end':
            self.active.pop(key, None)
            if event.get('result') == 'FAILURE' and self.first_failure is None:
                self.first_failure = event
                self.failure_at = now
        return event

    def cause(self, mode, code, stop):
        if self.first_failure:
            types = ' '.join(self.first_failure.get('exceptions', []) + sorted(self.exception_types))
            if 'Timeout' in types:
                return 'test-timeout'
            if 'Assertion' in types or 'ComparisonFailure' in types:
                return 'assertion-failure'
            return 'test-failure'
        if self.task_timeout:
            return 'task-timeout'
        if stop == 'active-test-deadline':
            return 'test-stalled'
        if stop:
            return stop
        if self.active:
            return 'incomplete-test-evidence'
        if code == 0:
            return 'success'
        if mode == 'lint':
            return 'lint-failure' if self.last_task and 'lint' in self.last_task.lower() else 'gradle-failure-before-lint'
        if self.last_task and any(s in self.last_task.lower() for s in ('compile', 'kapt', 'ksp')):
            return 'compilation-failure'
        return 'gradle-failure'


def monitor(command, directory, mode, *, budget, stall, failure_grace=30, term_grace=10):
    directory = Path(directory)
    directory.mkdir(parents=True, exist_ok=True)
    evidence = Evidence()
    started = time.monotonic()
    stop = None
    terminate_at = None
    interrupted = False
    env = {**os.environ, 'SPORT_CI_TEST_MODE': mode if mode in ('full', 'sweep') else 'diagnostic'}
    process = subprocess.Popen(command, stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
                               start_new_session=True, env=env)
    selector = selectors.DefaultSelector()
    selector.register(process.stdout, selectors.EVENT_READ)
    pending = b''
    old_handlers = {}
    def on_signal(_number, _frame):
        nonlocal interrupted
        interrupted = True
    for number in (signal.SIGTERM, signal.SIGINT):
        old_handlers[number] = signal.signal(number, on_signal)
    def kill_group(sig):
        try:
            os.killpg(process.pid, sig)
        except ProcessLookupError:
            pass
    try:
        with (directory/'gradle.log').open('wb', buffering=0) as log, (directory/'events.jsonl').open('w', buffering=1) as journal:
            while selector.get_map() or process.poll() is None:
                now = time.monotonic()
                if stop is None:
                    if interrupted:
                        stop = 'external-cancellation'
                    elif mode != 'sweep' and evidence.failure_at is not None and now - evidence.failure_at >= failure_grace:
                        stop = 'failed-test-stop-deadline'
                    elif evidence.task_timeout_at is not None and now - evidence.task_timeout_at >= failure_grace:
                        stop = 'task-timeout-stop-deadline'
                    elif any(now - at >= stall for at in evidence.active.values()):
                        stop = 'active-test-deadline'
                    elif now - started >= budget:
                        stop = 'command-timeout'
                    if stop:
                        terminate_at = now
                        kill_group(signal.SIGTERM)
                elif now - terminate_at >= term_grace:
                    kill_group(signal.SIGKILL)
                    # Descendant pipe handles cannot keep this observer alive indefinitely.
                    if now - terminate_at >= term_grace + 2:
                        break
                for key, _ in selector.select(timeout=0.1):
                    chunk = os.read(key.fileobj.fileno(), 65536)
                    if not chunk:
                        selector.unregister(key.fileobj)
                        continue
                    log.write(chunk)
                    sys.stdout.buffer.write(chunk)
                    sys.stdout.buffer.flush()
                    pending += chunk
                    while b'\n' in pending:
                        raw, pending = pending.split(b'\n', 1)
                        event = evidence.line(raw.decode('utf-8', 'replace'), time.monotonic())
                        if event is not None:
                            journal.write(json.dumps(event, ensure_ascii=True) + '\n')
            if pending:
                event = evidence.line(pending.decode('utf-8', 'replace'), time.monotonic())
                if event is not None:
                    journal.write(json.dumps(event) + '\n')
        if process.poll() is None:
            kill_group(signal.SIGKILL)
        code = process.wait(timeout=5)
    finally:
        selector.close()
        process.stdout.close()
        for number, handler in old_handlers.items():
            signal.signal(number, handler)
    cause = evidence.cause(mode, code, stop)
    failed = code != 0 or stop is not None or evidence.first_failure is not None or evidence.task_timeout or bool(evidence.active)
    result = {'scope': mode, 'gateComplete': False, 'sourceCommit': os.environ.get('GITHUB_SHA'),
              'runId': os.environ.get('GITHUB_RUN_ID'), 'runAttempt': os.environ.get('GITHUB_RUN_ATTEMPT'),
              'elapsedSeconds': round(time.monotonic()-started, 3), 'exitCode': code,
              'cause': cause, 'interruption': stop, 'lastTask': evidence.last_task,
              'firstFailure': evidence.first_failure, 'lastEvent': evidence.last_event,
              'failedTasks': evidence.failed_tasks,
              'unfinishedTests': [{'task':k[0], 'test':k[1]} for k in evidence.active],
              'note':'Partial observation only; existing JUnit files are not rewritten.'}
    (directory/'result.json').write_text(json.dumps(result, indent=2) + '\n')
    summary = f"CI {mode}: {cause}; interruption={stop}; task={evidence.last_task}; unfinished={len(evidence.active)}"
    print(('::error::' if failed else '') + summary, flush=True)
    if os.environ.get('GITHUB_STEP_SUMMARY'):
        with open(os.environ['GITHUB_STEP_SUMMARY'], 'a') as output:
            output.write('\n' + summary + '\n')
    return 1 if failed else 0


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--mode', choices=('full', 'diagnostic', 'lint', 'sweep'), required=True)
    parser.add_argument('--output', required=True)
    parser.add_argument('command', nargs=argparse.REMAINDER)
    args = parser.parse_args()
    command = args.command[1:] if args.command[:1] == ['--'] else args.command
    if not command:
        parser.error('Missing Gradle command')
    return monitor(command, args.output, args.mode,
                   budget=720 if args.mode == 'diagnostic' else 2880,
                   stall=120 if args.mode == 'diagnostic' else 300)


if __name__ == '__main__':
    raise SystemExit(main())

