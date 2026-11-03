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


def large_backup_host_request(package, runner, selection, ready, result_file, extra, receipt):
    """Closed parameters for this new D20 use of the existing process helper, before any ADB call."""
    app = 'com.programmesport.adaptive.d20'
    method = 'authenticated416EventsSurviveActualHostProcessDeath'
    expected = 'com.programmesport.adaptive.NativeLargeSportBackupTest#' + method
    found = re.fullmatch(r'no_backup/SYNTHETIC-large-backup-([a-zA-Z0-9_-]{8,64})/ready\.json', ready)
    if (package != app or runner != app+'.test/androidx.test.runner.AndroidJUnitRunner' or selection != expected or
            result_file != 'files/native-platform-results.json' or found is None):
        raise ValueError('Closed D20 large backup selection required')
    run = found.group(1)
    if receipt != f'files/native-large-backup-{run}-receipt.json' or len(extra) != 15:
        raise ValueError('Exact D20 run receipt and flags required')
    flags = {}
    for offset in range(0, len(extra), 3):
        switch, key, value = extra[offset:offset+3]
        if switch != '-e' or key in flags:
            raise ValueError('Duplicated or non-instrumentation large backup flag')
        flags[key] = value
    expected_flags = {'nativePlatformFixture':'true','nativeD20IsolatedFixture':'true',
        'nativeD20LargeBackupFixture':'true','nativeLargeBackupRun':run,'nativeSourceSha':flags.get('nativeSourceSha')}
    if flags != expected_flags or not re.fullmatch(r'[0-9a-f]{40}', flags.get('nativeSourceSha','')) or flags['nativeSourceSha'] == '0'*40:
        raise ValueError('Exact D20 source and independent opt-ins required')
    return run, flags['nativeSourceSha'], ready.rsplit('/',1)[0]


def validate_large_backup_process_receipt(checkpoint, receipt, result):
    """Native rows/authentication and process birth must agree with the observed host checkpoint."""
    required = ('source', 'run', 'method', 'committed_rows', 'heads', 'plain_bytes', 'encrypted_bytes',
                'plain_sha256', 'encrypted_sha256', 'expected_sha256', 'journal_sha256')
    if any(receipt.get(key) != checkpoint.get(key) or key not in checkpoint for key in required):
        raise ValueError('Large backup receipt differs from the committed writer')
    if (receipt.get('complete') is not True or receipt.get('synthetic') is not True or
            receipt.get('process_death_confirmed') is not True or receipt.get('synthetic_files_removed') is not True or
            receipt.get('native_sqlcipher_verified') is not True or receipt.get('two_connections_reopened') is not True or
            receipt.get('auth_staging_restore_retry_verified') is not True or receipt.get('committed_rows') != 416 or
            receipt.get('heads') != 4 or not isinstance(receipt.get('plain_bytes'), int) or receipt['plain_bytes'] <= 50*1024*1024):
        raise ValueError('Incomplete native large backup proof')
    writer, reader = checkpoint.get('pid'), receipt.get('reader_pid')
    old_start, new_start = checkpoint.get('process_start_elapsed_ms'), receipt.get('reader_process_start_elapsed_ms')
    if (not isinstance(writer, int) or writer <= 0 or not isinstance(reader, int) or reader <= 0 or reader == writer or
            result.get('process_pid') != reader or receipt.get('writer_pid') != writer or
            receipt.get('writer_process_start_elapsed_ms') != old_start or
            not isinstance(old_start, int) or not isinstance(new_start, int) or new_start <= old_start or
            not isinstance(checkpoint.get('checkpoint_elapsed_ms'), int) or new_start < checkpoint['checkpoint_elapsed_ms']):
        raise ValueError('Actual distinct reader process birth is missing')


def force_stop(adb, call, output, timeout, *, package=PACKAGE, runner=RUNNER,
               checkpoint_class='com.programmesport.NativeProcessCheckpointTest',
               ready='files/native-durability-checkpoint-ready.json',
               result_file='files/native-durability-results.json', extra=(), process_receipt=None,
               reader_class=None, five_process_receipt=None):
    if five_process_receipt is not None:
        if process_receipt is not None:
            raise ValueError('Five continuity cannot borrow the large backup admission')
        return _force_stop_five(adb,call,output,timeout,package,runner,checkpoint_class,reader_class,
                                ready,result_file,extra,five_process_receipt)
    if (reader_class is not None or 'nativeD20FiveContinuityFixture' in extra or 'nativeFiveContinuityRun' in extra or
            checkpoint_class.split('#',1)[0] == 'com.programmesport.adaptive.NativeFiveProcessContinuityDeviceTest'):
        raise ValueError('A distinct reader is admitted only for the closed D20 Five scenario')
    # Large-backup writers require a fresh run directory themselves; retain any previous
    # checkpoint on a refused run instead of deleting its diagnostic evidence first.
    large_request = None
    if process_receipt is not None:
        large_request = large_backup_host_request(package,runner,checkpoint_class,ready,result_file,extra,process_receipt)
        # The package and the private relative path above contain only closed, allowlisted characters.
        # One shell command preserves quoting through adb; no APK/data/key is read or modified here.
        probe = f"run-as {package} sh -c 'if test -e {large_request[2]}; then printf EXISTS; else printf ABSENT; fi'"
        if call('shell',probe).strip() != 'ABSENT':
            raise ValueError('Existing synthetic large backup run refused before writer launch')
    else:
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
            if large_request is not None and (checkpoint.get('run') != large_request[0] or
                    checkpoint.get('source') != large_request[1] or checkpoint.get('method') != checkpoint_class.split('#')[1]):
                raise ValueError('Checkpoint is not the selected new D20 large backup run')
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
            validate_selection(result, [checkpoint_class])
            if result['run_count'] != 1:
                raise RuntimeError('Reader proof belongs to another instrumentation')
            # Native runner metadata, never inferred from recreating an object.
            if not isinstance(result.get('process_pid'), int) or result['process_pid'] == pid:
                raise RuntimeError('Missing new reader PID')
            if process_receipt is not None:
                receipt = json.loads(call('shell', 'run-as', package, 'cat', process_receipt))
                validate_large_backup_process_receipt(checkpoint, receipt, result)
                (output/'force-stop-native-large-backup.json').write_text(json.dumps(receipt, indent=2)+'\n')
            proof = {'level': 'process réellement tué', 'mechanism': 'adb am force-stop',
                     'writer_pid': pid,
                     'writer_alive_before_kill': True, 'writer_absent_after_kill': True,
                     'new_reader_pid': True, 'checkpoint_rows': checkpoint['committed_rows'], 'reader': result}
            (output/'force-stop.json').write_text(json.dumps(proof, indent=2)+'\n')
        finally:
            if writer.poll() is None:
                call('shell', 'am', 'force-stop', package, check=False)
                writer.terminate(); writer.wait(timeout=30)


def five_continuity_host_request(package, runner, writer_class, reader_class, ready, result_file, extra, receipt):
    """Only these exact parameters may enter the Five branch, before the first ADB call."""
    app = 'com.programmesport.adaptive.d20'
    suite = 'com.programmesport.adaptive.NativeFiveProcessContinuityDeviceTest'
    writer = 'writeNativeFiveStateBeforeActualProcessDeath'
    reader = 'readNativeFiveStateAfterActualProcessDeath'
    if not isinstance(ready,str) or not isinstance(extra,(tuple,list)) or any(not isinstance(x,str) for x in extra):
        raise ValueError('String Five paths and instrumentation flags required')
    found = re.fullmatch(r'no_backup/SYNTHETIC-five-continuity-([a-zA-Z0-9_-]{8,64})/ready\.json', ready)
    if (package != app or runner != app+'.test/androidx.test.runner.AndroidJUnitRunner' or
            writer_class != suite+'#'+writer or reader_class != suite+'#'+reader or found is None or
            result_file != 'files/native-platform-results.json'):
        raise ValueError('Closed D20 Five writer and reader selections required')
    run = found.group(1)
    if receipt != f'files/native-five-continuity-{run}-receipt.json' or len(extra) != 15:
        raise ValueError('Exact Five receipt, bounded run and five independent flags required')
    flags = {}
    for offset in range(0, len(extra), 3):
        switch, key, value = extra[offset:offset+3]
        if switch != '-e' or key in flags:
            raise ValueError('Duplicate or non-instrumentation Five flag')
        flags[key] = value
    source = flags.get('nativeSourceSha', '')
    expected = {'nativePlatformFixture':'true','nativeD20IsolatedFixture':'true',
                'nativeD20FiveContinuityFixture':'true','nativeFiveContinuityRun':run,'nativeSourceSha':source}
    if flags != expected or not re.fullmatch(r'[0-9a-f]{40}', source) or source == '0'*40:
        raise ValueError('Exact Five source and independent opt-ins required')
    return {'run':run, 'source':source, 'suite':suite, 'writer_method':writer, 'reader_method':reader,
            'root':ready.rsplit('/',1)[0]}


def _five_json(raw):
    if not isinstance(raw, str) or not 0 < len(raw.encode('utf-8')) <= 8192:
        raise ValueError('Bounded Five metadata required')
    def unique(pairs):
        value = {}
        for key, item in pairs:
            if key in value: raise ValueError('Duplicate Five metadata key')
            value[key] = item
        return value
    value = json.loads(raw, object_pairs_hook=unique)
    if not isinstance(value, dict): raise ValueError('Five metadata object required')
    return value


def validate_five_continuity_checkpoint(checkpoint, request, observed_uid):
    """The host cannot decrypt an envelope; it checks the admitted native authentication result."""
    for key in ('run','source','suite','writer_method','reader_method'):
        if checkpoint.get(key) != request[key]:
            raise ValueError('Checkpoint belongs to another Five run or actor')
    if (checkpoint.get('phase') != 'write' or checkpoint.get('synthetic') is not True or
            checkpoint.get('committed') is not True or checkpoint.get('fixture_admitted') is not True or
            checkpoint.get('auth_status') != 'original_and_state_authenticated' or
            checkpoint.get('atelier_draft_owned') is not True or
            checkpoint.get('atelier_draft_empty_at_checkpoint') is not True):
        raise ValueError('Native admission, commit and both authenticated envelopes required')
    uid, pid = checkpoint.get('uid'), checkpoint.get('pid')
    birth, committed = checkpoint.get('process_start_elapsed_ms'), checkpoint.get('checkpoint_elapsed_ms')
    if (type(observed_uid) is not int or observed_uid < 10000 or type(uid) is not int or uid != observed_uid or
            type(pid) is not int or pid <= 0 or type(birth) is not int or birth <= 0 or
            type(committed) is not int or committed < birth):
        raise ValueError('Exact native UID, PID and monotonic committed writer birth required')
    for key in ('original_enc_sha256','state_enc_sha256'):
        if not isinstance(checkpoint.get(key), str) or not re.fullmatch(r'[0-9a-f]{64}', checkpoint[key]):
            raise ValueError('Authenticated ciphertext fingerprints required')


def validate_five_continuity_process_receipt(checkpoint, receipt, result):
    request = {key:checkpoint.get(key) for key in ('run','source','suite','writer_method','reader_method')}
    # Revalidate fixed identities independently; receipt fields never authorize a broader selection.
    request = five_continuity_host_request('com.programmesport.adaptive.d20',
        'com.programmesport.adaptive.d20.test/androidx.test.runner.AndroidJUnitRunner',
        str(request['suite'])+'#'+str(request['writer_method']), str(request['suite'])+'#'+str(request['reader_method']),
        'no_backup/SYNTHETIC-five-continuity-'+str(request['run'])+'/ready.json',
        'files/native-platform-results.json', ('-e','nativePlatformFixture','true','-e','nativeD20IsolatedFixture','true',
        '-e','nativeD20FiveContinuityFixture','true','-e','nativeFiveContinuityRun',request['run'],
        '-e','nativeSourceSha',request['source']), 'files/native-five-continuity-'+str(request['run'])+'-receipt.json')
    validate_five_continuity_checkpoint(checkpoint,request,checkpoint.get('uid'))
    fixed = ('run','source','suite','writer_method','reader_method','uid','original_enc_sha256','state_enc_sha256')
    if any(key not in checkpoint or receipt.get(key) != checkpoint[key] for key in fixed):
        raise ValueError('Five receipt differs from the authenticated writer')
    for key in ('synthetic','fixture_admitted','complete','fixture_restored','synthetic_files_removed','zero_reset_during_reader','process_death_confirmed',
                'journal_exact','benchmark_conditions_exact','held_paths_exact','explicit_resume_verified',
                'atelier_draft_owned','atelier_draft_namespace_restored'):
        if receipt.get(key) is not True:
            raise ValueError('Incomplete native Five assertions or initial fixture restoration')
    if receipt.get('d42_seals_qualified') is not False or receipt.get('automatic_resume_observed') is not False:
        raise ValueError('Unrequested seal qualification or implicit resumption cannot qualify')
    writer, reader = checkpoint['pid'], receipt.get('reader_pid')
    birth, new_birth = checkpoint['process_start_elapsed_ms'], receipt.get('reader_process_start_elapsed_ms')
    if (receipt.get('writer_pid') != writer or receipt.get('writer_process_start_elapsed_ms') != birth or
            type(reader) is not int or reader <= 0 or reader == writer or type(result.get('process_pid')) is not int or result.get('process_pid') != reader or
            type(new_birth) is not int or new_birth <= birth or new_birth < checkpoint['checkpoint_elapsed_ms']):
        raise ValueError('Distinct reader PID and newer post-commit process birth required')


def _force_stop_five(adb, call, output, timeout, package, runner, writer_class, reader_class,
                     ready, result_file, extra, receipt_file):
    request = five_continuity_host_request(package,runner,writer_class,reader_class,ready,result_file,extra,receipt_file)
    # Read-only preflight. The writer independently verifies compiled actors, signatures and source via requireNativeD20Fixture.
    marker = 'no_backup/native-d20-isolated-fixture-v1'
    if call('shell','run-as',package,'cat',marker) != 'd20-fixture-v1:'+request['source']:
        raise ValueError('Existing exact D20 source marker required')
    uid_raw = call('shell','run-as',package,'id','-u')
    if not re.fullmatch(r'[0-9]+\n?',uid_raw): raise ValueError('Unambiguous D20 UID required')
    uid = int(uid_raw)
    if uid < 10000: raise ValueError('Application D20 UID required')
    # Same bounded, closed-path probe as the existing large-backup branch. Never remove stale evidence.
    probe = f"run-as {package} sh -c 'if test -e {request['root']} || test -e {receipt_file}; then printf EXISTS; else printf ABSENT; fi'"
    if call('shell',probe).strip() != 'ABSENT':
        raise ValueError('Existing Five run or receipt refused before writer launch')
    writer_args = ['shell','am','instrument','-w','-r','-e','class',writer_class,*extra,'-e','durabilityPhase','write',runner]
    with (output/'force-stop-writer.txt').open('w') as log:
        writer = subprocess.Popen([*adb,*writer_args],stdout=log,stderr=subprocess.STDOUT)
        stop_admitted = False
        try:
            start = time.monotonic()
            while True:
                if writer.poll() is not None: raise RuntimeError('Five writer exited before committed host checkpoint')
                if time.monotonic()-start >= min(timeout,600): raise RuntimeError('No committed authenticated Five checkpoint')
                raw = call('shell','run-as',package,'cat',ready,check=False)
                if raw:
                    checkpoint = _five_json(raw)
                    break
                time.sleep(1)
            validate_five_continuity_checkpoint(checkpoint,request,uid)
            if (call('shell','run-as',package,'cat',marker) != 'd20-fixture-v1:'+request['source'] or
                    call('shell','run-as',package,'id','-u') != uid_raw):
                raise ValueError('D20 marker or UID changed during writer admission')
            for filename, key in (('original.enc','original_enc_sha256'),('state.enc','state_enc_sha256')):
                digest = call('shell','run-as',package,'sha256sum',request['root']+'/'+filename).split()
                if not digest or digest[0] != checkpoint[key]: raise ValueError('Five authenticated ciphertext changed before process death')
            (output/'force-stop-writer-checkpoint.json').write_text(json.dumps(checkpoint,indent=2)+'\n')
            pid = checkpoint['pid']
            if call('shell','pidof',package).split() != [str(pid)]:
                raise RuntimeError('Exactly the admitted primary Five writer PID must be alive')
            # This flag is set only after the complete native checkpoint, UID, marker and hashes passed.
            stop_admitted = True
            call('shell','am','force-stop',package)
            for _ in range(30):
                if not call('shell','pidof',package,check=False).strip(): break
                time.sleep(.2)
            else: raise RuntimeError('Five process survived force-stop')
            writer.wait(timeout=30)
            call('shell','run-as',package,'rm','-f',result_file)
            read = call('shell','am','instrument','-w','-r','-e','listener','com.programmesport.adaptive.NativePlatformEvidence',
                        '-e','class',reader_class,*extra,'-e','durabilityPhase','read',runner,timeout=600)
            (output/'force-stop-reader.txt').write_text(read)
            result = _five_json(call('shell','run-as',package,'cat',result_file))
            (output/'force-stop-reader-results.json').write_text(json.dumps(result,indent=2)+'\n')
            classify(result)
            validate_selection(result,[reader_class])
            if result['run_count'] != 1: raise ValueError('Five reader must be the single exact selected method')
            receipt = _five_json(call('shell','run-as',package,'cat',receipt_file))
            (output/'force-stop-native-five-continuity.json').write_text(json.dumps(receipt,indent=2)+'\n')
            validate_five_continuity_process_receipt(checkpoint,receipt,result)
            proof = {'level':'process réellement tué','mechanism':'adb am force-stop','source':request['source'],'run':request['run'],
                     'writer_pid':pid,'writer_alive_before_kill':True,'writer_absent_after_kill':True,
                     'new_reader_pid':True,'new_reader_process_birth':True,'initial_fixture_restored':True,'reader':result}
            (output/'force-stop.json').write_text(json.dumps(proof,indent=2)+'\n')
        finally:
            if writer.poll() is None:
                # Before complete native admission, stop only our host client and retain diagnostic fixture state.
                if stop_admitted: call('shell','am','force-stop',package,check=False)
                writer.terminate();writer.wait(timeout=30)


if __name__ == '__main__':
    main()
