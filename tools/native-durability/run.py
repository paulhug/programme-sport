#!/usr/bin/env python3
"""Targeted native proof on an explicitly selected device; no release/user artifact."""
import argparse, hashlib, json, os, pathlib, re, subprocess, time

ROOT = pathlib.Path(__file__).resolve().parents[2]
PACKAGE = 'com.programmesport.datalocal.test'
RUNNER = PACKAGE + '/androidx.test.runner.AndroidJUnitRunner'
CLASSES = [
    'com.programmesport.NativeDatabaseDurabilityTest',
    'com.programmesport.NativeJournalRecoveryTest',
    'com.programmesport.NativeHealthDurabilityTest',
    'com.programmesport.NativeMigrationDurabilityTest',
    'com.programmesport.NativeProcessDeathTest',
]


def classify(result):
    """Only actual runner results qualify, never successful compilation or adb's exit code."""
    if result.get('level') != 'Android instrumentation' or result.get('run_count', 0) < 1:
        raise ValueError('Missing instrumentation proof')
    if result.get('complete') is not True:
        raise ValueError('Incomplete instrumentation cannot qualify')
    if result.get('failure_count') != 0 or not result.get('tests') or result['run_count'] != len(result['tests']):
        raise ValueError('Native tests failed or produced no cases')
    if result.get('ignored_count',0) != 0:
        raise ValueError('Ignored tests cannot qualify a native campaign')
    if any(t.get('status') != 'passed' for t in result['tests']):
        raise ValueError('Native proof contains a failed/skipped test')
    return 'VALIDÉ INSTRUMENTATION'


def validate_selection(result, classes):
    """Reject another run's results even when its cases happened to pass."""
    requested = [tuple(c.split('#', 1)) for c in classes]
    identities = [(t.get('class'), t.get('test')) for t in result.get('tests', [])]
    if not identities or any(not all(isinstance(x, str) and x for x in pair) for pair in identities):
        raise ValueError('Missing native case identity')
    if len(set(identities)) != len(identities):
        raise ValueError('Duplicate native case identity')
    def matches(identity, choice):
        return identity[0] == choice[0] and (len(choice) == 1 or identity[1] == choice[1])
    if any(not any(matches(identity, choice) for choice in requested) for identity in identities):
        raise ValueError('Proof belongs to another instrumentation selection')
    if any(not any(matches(identity, choice) for identity in identities) for choice in requested):
        raise ValueError('Requested native case missing')


def instrument(call, output, package, command, timeout):
    """A timed-out adb client is not proof that Android stopped the instrumentation."""
    try:
        return call(*command, timeout=timeout)
    except subprocess.TimeoutExpired as failure:
        partial = failure.stdout or ''
        if isinstance(partial, bytes): partial = partial.decode('utf-8', errors='replace')
        (output/'instrumentation.txt').write_text(partial)
        proof = {'complete': False, 'status': 'instrumentation timeout', 'timeout_seconds': timeout,
                 'fixture_force_stop_requested': True, 'fixture_main_pid_absent': False}
        try:
            # Both callers have already restricted the UID to their disposable fixture.
            call('shell', 'am', 'force-stop', package, timeout=60)
            if call('shell', 'getprop', 'sys.boot_completed', timeout=30).strip() != '1':
                raise RuntimeError('Native fixture device unavailable after stop')
            proof['fixture_main_pid_absent'] = not call('shell', 'pidof', package, check=False, timeout=30).strip()
        except Exception:
            proof['fixture_stop_failed'] = True
        (output/'timeout.json').write_text(json.dumps(proof, indent=2)+'\n')
        raise


def installed_apk_hash(call, package):
    paths=call('shell','pm','path',package).strip().splitlines()
    if len(paths)!=1 or not paths[0].startswith('package:'):
        raise ValueError('A single installed test APK is required')
    path=paths[0][8:]
    if not re.fullmatch(r'/data/app/[A-Za-z0-9._/+=~-]+',path):
        raise ValueError('Unexpected installed APK path')
    digest=call('shell','sha256sum',path).split()[0]
    if not re.fullmatch(r'[0-9a-f]{64}',digest):raise ValueError('Missing installed APK fingerprint')
    return digest


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--serial', required=True, help='Explicit adb device; never auto-selects Galaxy')
    parser.add_argument('--adb', default='adb')
    parser.add_argument('--server-port', type=int, default=5037)
    parser.add_argument('--apk', type=pathlib.Path, default=ROOT/'data-local/build/outputs/apk/androidTest/debug/data-local-debug-androidTest.apk')
    parser.add_argument('--output', required=True, type=pathlib.Path)
    parser.add_argument('--classes', default=','.join(CLASSES))
    parser.add_argument('--skip-install', action='store_true')
    parser.add_argument('--force-stop', action='store_true', help='Runs an intentionally interrupted writer and a separate reader')
    parser.add_argument('--timeout', type=int, default=3600)
    args = parser.parse_args()
    args.output.mkdir(parents=True, exist_ok=True)
    adb = [args.adb, '-P', str(args.server_port), '-s', args.serial]

    def call(*command, check=True, timeout=60):
        done = subprocess.run([*adb, *command], capture_output=True, text=True, timeout=timeout)
        if check and done.returncode:
            raise RuntimeError(f'adb failed: {command[0]} (no payload logged)')
        return done.stdout

    boot = call('shell', 'getprop', 'sys.boot_completed').strip()
    if boot != '1':
        raise RuntimeError('Device has not finished booting')
    device = {k: call('shell', 'getprop', v).strip() for k, v in (
        ('api', 'ro.build.version.sdk'), ('abi', 'ro.product.cpu.abi'),
        ('model', 'ro.product.model'), ('hardware', 'ro.hardware'), ('emulator', 'ro.kernel.qemu'))}
    device['Galaxy_physique'] = 'NON TESTÉ' if device['emulator'] == '1' else 'device selected explicitly; see hardware'
    (args.output/'environment.json').write_text(json.dumps(device, indent=2)+'\n')
    if not args.skip_install:
        call('install', '-r', str(args.apk), timeout=300)
    apk_hash = hashlib.sha256(args.apk.read_bytes()).hexdigest()
    if installed_apk_hash(call,PACKAGE)!=apk_hash:
        raise RuntimeError('Installed APK differs from the supplied bench APK')
    classes = args.classes.split(',')
    if any(not re.fullmatch(r'com\.programmesport\.(Native\w+Test|EncryptedDatabaseDeviceTest)(#\w+)?', c) for c in classes):
        raise ValueError('Only disposable native library suites may run')
    command = ['shell', 'am', 'instrument', '-w', '-r', '-e', 'listener', 'com.programmesport.NativeDurabilityEvidence', '-e', 'class', args.classes, RUNNER]
    call('shell', 'run-as', PACKAGE, 'rm', '-f', 'files/native-durability-results.json', 'files/native-durability-progress.json')
    log = instrument(call, args.output, PACKAGE, command, args.timeout)
    (args.output/'instrumentation.txt').write_text(log)
    raw = call('shell', 'run-as', PACKAGE, 'cat', 'files/native-durability-results.json')
    result = json.loads(raw)
    result['apk_sha256'] = apk_hash
    (args.output/'results.json').write_text(json.dumps(result, indent=2)+'\n')
    classify(result)
    validate_selection(result, classes)
    if args.force_stop:
        force_stop(adb, call, args.output, args.timeout)
    print(json.dumps({'status': 'VALIDÉ INSTRUMENTATION', 'tests': len(result['tests']), 'output': str(args.output)}))


def force_stop(adb, call, output, timeout, *, package=PACKAGE, runner=RUNNER,
               checkpoint_class='com.programmesport.NativeProcessCheckpointTest',
               ready='files/native-durability-checkpoint-ready.json',
               result_file='files/native-durability-results.json', extra=()):
    call('shell', 'run-as', package, 'rm', '-f', ready)
    writer_args = ['shell', 'am', 'instrument', '-w', '-r', '-e', 'class', checkpoint_class, *extra, '-e', 'durabilityPhase', 'write', runner]
    with (output/'force-stop-writer.txt').open('w') as log:
        writer = subprocess.Popen([*adb, *writer_args], stdout=log, stderr=subprocess.STDOUT)
        try:
            start = time.monotonic()
            checkpoint = None
            while time.monotonic()-start < min(timeout, 600):
                if writer.poll() is not None:
                    raise RuntimeError('Writer exited before host force-stop')
                raw = call('shell', 'run-as', package, 'cat', ready, check=False)
                try:
                    checkpoint = json.loads(raw)
                    break
                except ValueError:
                    time.sleep(1)
            if checkpoint is None:
                raise RuntimeError('No committed checkpoint; refusing process-death claim')
            (output/'force-stop-writer-checkpoint.json').write_text(json.dumps(checkpoint, indent=2)+'\n')
            pid = checkpoint['pid']
            running = call('shell', 'pidof', package).split()
            if str(pid) not in running:
                raise RuntimeError('Checkpoint writer process is no longer alive')
            call('shell', 'am', 'force-stop', package)
            for _ in range(30):
                if not call('shell', 'pidof', package, check=False).strip():
                    break
                time.sleep(.2)
            else:
                raise RuntimeError('Process survived force-stop')
            writer.wait(timeout=30)
            call('shell', 'run-as', package, 'rm', '-f', result_file)
            read = call('shell', 'am', 'instrument', '-w', '-r', '-e', 'listener', ('com.programmesport.NativeDurabilityEvidence' if package == PACKAGE else 'com.programmesport.adaptive.NativePlatformEvidence'), '-e', 'class', checkpoint_class, *extra, '-e', 'durabilityPhase', 'read', runner, timeout=600)
            (output/'force-stop-reader.txt').write_text(read)
            result = json.loads(call('shell', 'run-as', package, 'cat', result_file))
            (output/'force-stop-reader-results.json').write_text(json.dumps(result, indent=2)+'\n')
            classify(result)
            if result['run_count'] != 1 or result['tests'][0].get('class') != checkpoint_class:
                raise RuntimeError('Reader proof belongs to another instrumentation')
            # Native runner metadata, never inferred from recreating an object.
            if not isinstance(result.get('process_pid'), int) or result['process_pid'] == pid:
                raise RuntimeError('Missing new reader PID')
            proof = {'level': 'process réellement tué', 'mechanism': 'adb am force-stop',
                     'writer_pid': pid,
                     'writer_alive_before_kill': True, 'writer_absent_after_kill': True,
                     'new_reader_pid': True, 'checkpoint_rows': checkpoint['committed_rows'], 'reader': result}
            (output/'force-stop.json').write_text(json.dumps(proof, indent=2)+'\n')
        finally:
            if writer.poll() is None:
                call('shell', 'am', 'force-stop', package, check=False)
                writer.terminate(); writer.wait(timeout=30)


if __name__ == '__main__':
    main()
