#!/usr/bin/env python3
"""Disposable CI emulator callback diagnostic. No phone or production data admitted."""
import hashlib
import json
import os
from pathlib import Path
import re
import subprocess
import time
import prepare_native_ready_recovery as recovery_disk

BASELINE = '02a9f791cd0153d42258afa4032842a6c8d0e43a'
FINAL = 'f220864f5f3cea81e64e2f42c48843a61ff28fa2'
CANDIDATES = ['01827c640a6593768b3af4e1ee97a810010754ac', 'f244ab4060951d3f9c21db652d2d4cecbc8a0d8a', '421fc44c4321c71b3dc09d6c37b5bf65230967ab', 'e6012a63f80c32cc7f1879b4495c20468bd61179', 'c8a47b97d4cbf77b28731489ee6d9fa3214e69df', '7a0ae6767d083db0eb3bd19fe81cd813fcc3bdc0', 'bd9f6832ab3d2e6fd734df17abfef8e87e238bac', FINAL]
PATCH_HASH = '4ea1e95fb2d91c2af97f359690fb39bb1e0f86a4a1ea23262d4fde60bc93835c'
APP = 'com.programmesport.adaptive.debug'
TEST = APP + '.test/androidx.test.runner.AndroidJUnitRunner'
CLASS = 'com.programmesport.adaptive.NativeMapReadySmokeTest'


def classify(text, logcat="", *, oracle="SDK"):
    """Missing/malformed instrumentation evidence is INFRA, never a product red."""
    if oracle not in ('SDK', 'COMPOSE'):
        raise ValueError('UNKNOWN_ORACLE')
    marker = 'MAP_READY_SMOKE' if oracle == 'SDK' else 'COMPOSE_MAP_READY_SMOKE'
    key = 'nativeMapReadySmokeReceipt' if oracle == 'SDK' else 'nativeComposeMapReadySmokeReceipt'
    other_key = 'nativeComposeMapReadySmokeReceipt' if oracle == 'SDK' else 'nativeMapReadySmokeReceipt'
    prefix = 'INSTRUMENTATION_STATUS: ' + key + '='
    other_prefix = 'INSTRUMENTATION_STATUS: ' + other_key + '='
    if any(line.startswith(other_prefix) for line in text.splitlines()):
        return 'INFRA', None
    custom = [line[len(prefix):] for line in text.splitlines() if line.startswith(prefix)]
    legacy = re.findall(r'(?<![A-Z_])' + marker + r' (\{[^\r\n]*\})', text)
    logged = re.findall(r'^\S+\s+\S+\s+(\d+)\s+\d+\s+[VDIWEF]\s+System\.out\s*:\s*' + marker + r' (\{[^\r\n]*\})$', logcat, re.MULTILINE)
    receipt_pid = None
    if custom:
        # A frozen JSON emitted on two channels is one measurement. Never combine payloads.
        if len(custom) != 1 or len(custom[0]) > 65536 or len(legacy) > 1 or len(logged) > 1:
            return 'INFRA', None
        if any(value != custom[0] for value in legacy) or any(value != custom[0] for _, value in logged):
            return 'INFRA', None
        lines = custom
        if logged:
            receipt_pid = int(logged[0][0])
    else:
        lines = legacy
        if not lines:
            if len(logged) != 1:
                return 'INFRA', None
            receipt_pid = int(logged[0][0])
            lines = [logged[0][1]]
    if len(lines) != 1:
        return 'INFRA', None
    def unique_object(pairs):
        value = {}
        for name, item in pairs:
            if name in value:
                raise ValueError('AMBIGUOUS_RECEIPT_FIELD')
            value[name] = item
        return value
    try:
        data = json.loads(lines[0], object_pairs_hook=unique_object)
        if not isinstance(data, dict):
            return 'INFRA', None
        required = {'testPid', 'mainPid', 'completedWithinWait', 'callbackElapsedNs', 'stageAtDeadline'}
        required |= {'targetHostPackageMatches'} if oracle == 'SDK' else {'failureClass', 'productionCallbackSeparatelyObserved'}
        if not required.issubset(data) or type(data['completedWithinWait']) is not bool:
            return 'INFRA', None
        elapsed = data['callbackElapsedNs']
        if (elapsed is not None and (type(elapsed) is not int or elapsed < 0)) or not isinstance(data['stageAtDeadline'], str) or not data['stageAtDeadline']:
            return 'INFRA', None
        if oracle == 'COMPOSE' and (data['productionCallbackSeparatelyObserved'] is not False or
                (data['failureClass'] is not None and not isinstance(data['failureClass'], str))):
            return 'INFRA', None
        valid = ((oracle != 'SDK' or data['targetHostPackageMatches'] is True) and
                 type(data['testPid']) is int and data['testPid'] > 0 and
                 type(data['mainPid']) is int and data['mainPid'] == data['testPid'] and
                 (receipt_pid is None or receipt_pid == data['testPid']))
        if not valid:
            return 'INFRA', data
        passed = (data['completedWithinWait'] is True and type(elapsed) is int and
                  0 <= elapsed < 5_000_000_000 and data['stageAtDeadline'] == ('CALLBACK' if oracle == 'SDK' else 'MAP_READY_CALLBACK') and
                  (oracle != 'COMPOSE' or (data['failureClass'] is None and
                   data['productionCallbackSeparatelyObserved'] is False)))
        ok_count = len(re.findall(r'^OK \(1 test\)\s*$', text, re.MULTILINE))
        failed = bool(re.search(r'^FAILURES!!!\s*$', text, re.MULTILINE) or
                      re.search(r'^INSTRUMENTATION_STATUS_CODE: -2\s*$', text, re.MULTILINE))
        crashed = bool(re.search(r'^(?:INSTRUMENTATION_FAILED:|INSTRUMENTATION_ABORTED:|INSTRUMENTATION_RESULT: shortMsg=|INSTRUMENTATION_STATUS_CODE: -1\s*$)', text, re.MULTILINE))
        if crashed or ok_count > 1 or (ok_count and failed):
            return 'INFRA', None
        if passed and ok_count == 1:
            return 'PASS', data
        if not passed and failed:
            return 'RED', data
    except (ValueError, TypeError, KeyError):
        pass
    return 'INFRA', None


def decision(baseline, final):
    if len(baseline) != 2 or len(final) != 2 or any(x == 'INFRA' for x in baseline + final):
        return 'INFRASTRUCTURE_STOP'
    if len(set(baseline)) != 1 or len(set(final)) != 1:
        return 'UNSTABLE_ORACLE_STOP'
    if baseline[0] != 'PASS':
        return 'BASELINE_NOT_REPRODUCED_STOP'
    if final[0] == 'PASS':
        return 'NON_REPRODUCTION_NO_CULPRIT'
    return 'BISECT'


def run(command, cwd, log, timeout=120):
    executable = Path(command[0]).name
    print(f'CI_COMMAND_BEGIN trial={log.parent.name} executable={executable}', flush=True)
    result = None
    try:
        with log.open('ab') as handle:
            handle.write(('\nCOMMAND ' + json.dumps(command) + '\n').encode())
            handle.flush()
            result = subprocess.run(command, cwd=cwd, stdout=handle, stderr=subprocess.STDOUT, timeout=timeout)
    finally:
        status = result.returncode if result is not None else 'NOT_RETURNED'
        print(f'CI_COMMAND_END trial={log.parent.name} executable={executable} exit={status}', flush=True)
    if result.returncode:
        raise RuntimeError('COMMAND_FAILED_' + str(result.returncode))


def require_api_profile(api, oracle, required_ref):
    if type(api) is not int or api not in (34, 35):
        raise SystemExit('EXACT_SUPPORTED_EMULATOR_API_REQUIRED')
    if api == 35 and (oracle != 'COMPOSE' or required_ref != recovery_disk.COMPOSE35_REF):
        raise SystemExit('API35_COMPOSE_REF_ONLY')
    if api == 34 and required_ref == recovery_disk.COMPOSE35_REF:
        raise SystemExit('API35_REF_REQUIRES_API35')
    return api


def main(*, oracle='SDK', required_ref=recovery_disk.REF,
         test_class=CLASS, overlay_specs=None, prerequisite=None, output_name='native-ready-recovery-ci', reuse_build=True, api=34):
    root = Path(__file__).resolve().parents[2]
    if os.environ.get('GITHUB_ACTIONS') != 'true' or os.environ.get('GITHUB_REF') != required_ref:
        raise SystemExit('EXACT_DISPOSABLE_CI_REF_REQUIRED')
    require_api_profile(api, oracle, required_ref)
    if api == 35 and not callable(prerequisite):
        raise SystemExit('API35_API34_PREREQUISITES_REQUIRED')
    sdk = Path(os.environ['SAMSUNG_SDK_AAR'])
    if sdk.stat().st_size != 501608 or hashlib.sha256(sdk.read_bytes()).hexdigest() != 'f5d3d83cf00b97d0bb1b1db4da076e861eb1c3e6e704d89a34e68909d2f38654':
        raise SystemExit('OFFICIAL_SAMSUNG_REQUIRED')
    prerequisite_receipt = prerequisite(root) if prerequisite is not None else None
    overlay_specs = overlay_specs or [('tools/native-durability/fixtures/native-ready-smoke-status-0b592.patch', PATCH_HASH)]
    for relative, expected in overlay_specs:
        if hashlib.sha256((root / relative).read_bytes()).hexdigest() != expected:
            raise SystemExit('SMOKE_PIN_MISMATCH')
    out = root / 'build/reports' / output_name
    out.mkdir(parents=True, exist_ok=False)
    android = Path(os.environ['ANDROID_HOME'])
    adb = str(android / 'platform-tools/adb')
    emulator = str(android / 'emulator/emulator')
    serial = 'emulator-5580'
    avd_home = Path(os.environ['RUNNER_TEMP']) / (output_name + '-avds')
    avd_home.mkdir(exist_ok=False)
    os.environ['ANDROID_AVD_HOME'] = str(avd_home)
    rows = []
    cache = {}
    summary = {'status': 'INCOMPLETE', 'source': os.environ['GITHUB_SHA'], 'smokePatchSha256': overlay_specs[-1][1], 'rows': rows, 'physicalDeviceClaim': False, 'oracle': oracle, 'overlays': overlay_specs, 'prerequisite': prerequisite_receipt}
    def save():
        (out / 'summary.json').write_text(json.dumps(summary, indent=2) + '\n')
    save()
    def probe(sha):
        verdicts = []
        source_work = Path(os.environ['RUNNER_TEMP']) / (output_name + '-source-' + sha[:12])
        prepared = False
        built_apks = None
        build_directory = None
        for repeat in range(2):
            name = f'{len(rows):02d}-{sha[:8]}-{repeat}'
            directory = out / name
            directory.mkdir()
            work = source_work if reuse_build else Path(os.environ['RUNNER_TEMP']) / (output_name + '-source-' + name)
            log = directory / 'commands.log'
            row = {'source': sha, 'repeat': repeat, 'verdict': 'INFRA', 'exceptionClass': None, 'api': api, 'abi': 'x86_64', 'gpu': 'swiftshader_indirect', 'freshAvd': True, 'smokePatchSha256': overlay_specs[-1][1], 'oracle': oracle, 'overlays': overlay_specs}
            row['buildReused'] = reuse_build and prepared
            row['sourceTree'] = subprocess.check_output(['git', 'rev-parse', sha + '^{tree}'], cwd=root, text=True).strip()
            rows.append(row)
            process = None
            avd = 'native-ready-' + name
            try:
                if not (reuse_build and prepared):
                    run(['git', 'worktree', 'add', '--detach', str(work), sha], root, log)
                    run(['python3', 'tools/check_ci_supply_chain.py'], work, log)
                    run(['python3', 'tools/verify_ci_checkout.py', '--expected-sha', sha, '--output', str(directory / 'checkout.json')], work, log)
                    run(['python3', 'tools/check_repository.py', '--history', '--output', str(directory / 'history.json')], work, log, 600)
                    for relative, expected in overlay_specs:
                        patch = root / relative
                        run(['git', 'apply', '--check', str(patch)], work, log)
                        run(['git', 'apply', str(patch)], work, log)
                    run(['./gradlew', ':app-ui:assembleDebug', ':app-ui:assembleDebugAndroidTest', '-PrequireSamsungSdk=true', '--dependency-verification=strict', '--no-daemon', '--no-build-cache', '--max-workers=2', '--console=plain'], work, log, 2400)
                    prepared = True
                    build_directory = name
                row['buildReceiptDirectory'] = build_directory
                apks = [work / 'app-ui/build/outputs/apk/debug/app-ui-debug.apk', work / 'app-ui/build/outputs/apk/androidTest/debug/app-ui-debug-androidTest.apk']
                row['apks'] = [{'name': p.name, 'sha256': hashlib.sha256(p.read_bytes()).hexdigest(), 'bytes': p.stat().st_size} for p in apks]
                if built_apks is None:
                    built_apks = row['apks']
                elif reuse_build and row['apks'] != built_apks:
                    raise RuntimeError('REUSED_APK_IDENTITY_CHANGED')
                # Fresh userdata and process on a fixed, CI-local emulator serial only.
                with log.open('ab') as handle:
                    created = subprocess.run([str(android / 'cmdline-tools/latest/bin/avdmanager'), 'create', 'avd', '--name', avd, '--package', f'system-images;android-{api};google_apis;x86_64', '--force'], input=b'no\n', stdout=handle, stderr=subprocess.STDOUT, timeout=60)
                if created.returncode:
                    raise RuntimeError('AVD_CREATION_FAILED')
                disk = recovery_disk.check_space(root, avd_home)
                (directory / 'post-build-disk.json').write_text(json.dumps(disk, indent=2) + '\n')
                row['postBuildFreeSpaceReady'] = disk['ready']
                print(f"CI_DISK_PREFLIGHT trial={name} ready={disk['ready']} workspace_free={disk['observed']['workspace']['freeBytes']} avd_free={disk['observed']['avdFilesystem']['freeBytes']}", flush=True)
                if not disk['ready']:
                    raise RuntimeError('RECOVERY_POSTBUILD_DISK_INSUFFICIENT_NO_BOOT')
                kvm = recovery_disk.ensure_kvm()
                (directory / 'pre-boot-kvm.json').write_text(json.dumps(kvm, indent=2) + '\n')
                row['preBootKvmReady'] = kvm['ready']
                print(f"CI_KVM_PREFLIGHT trial={name} ready={kvm['ready']} acl_repair={kvm['repairAttempted']}", flush=True)
                if not kvm['ready']:
                    raise RuntimeError('RECOVERY_KVM_UNAVAILABLE_NO_BOOT')
                emulator_log = (directory / 'emulator.log').open('wb')
                process = subprocess.Popen([emulator, '-avd', avd, '-port', '5580', '-no-window', '-no-audio', '-no-snapshot', '-wipe-data', '-gpu', 'swiftshader_indirect', '-feature', 'Vulkan', '-accel', 'on'], stdout=emulator_log, stderr=subprocess.STDOUT)
                try:
                    deadline = time.monotonic() + 180
                    while time.monotonic() < deadline:
                        if process.poll() is not None:
                            raise RuntimeError('EMULATOR_EXITED')
                        boot = subprocess.run([adb, '-s', serial, 'shell', 'getprop', 'sys.boot_completed'], capture_output=True, timeout=10)
                        if boot.stdout.strip() == b'1':
                            break
                        time.sleep(1)
                    else:
                        raise RuntimeError('EMULATOR_BOOT_TIMEOUT')
                    for key, expected in [('ro.kernel.qemu', '1'), ('ro.build.version.sdk', str(api)), ('ro.product.cpu.abi', 'x86_64')]:
                        actual = subprocess.check_output([adb, '-s', serial, 'shell', 'getprop', key], timeout=10).decode().strip()
                        if actual != expected:
                            raise RuntimeError('DISPOSABLE_EMULATOR_PROPERTY_MISMATCH')
                    features = subprocess.check_output([adb, '-s', serial, 'shell', 'pm', 'list', 'features'], timeout=10).decode(errors='replace')
                    (directory / 'emulator-features.txt').write_text(features)
                    if 'android.hardware.vulkan.version=' not in features:
                        raise RuntimeError('EMULATOR_VULKAN_NOT_ADVERTISED')
                    for apk in apks:
                        run([adb, '-s', serial, 'install', '-t', str(apk)], work, log)
                    run([adb, '-s', serial, 'shell', 'run-as', APP, 'mkdir', '-p', 'no_backup'], work, log)
                    marker = subprocess.run([adb, '-s', serial, 'shell', 'run-as', APP, 'sh', '-c', '"printf fixture-only > no_backup/native-durability-disposable"'], capture_output=True, timeout=10)
                    if marker.returncode:
                        raise RuntimeError('DISPOSABLE_MARKER_FAILED')
                    run([adb, '-s', serial, 'logcat', '-c'], work, log)
                    capture = subprocess.run([adb, '-s', serial, 'shell', 'am', 'instrument', '-w', '-r', '-e', 'class', test_class, '-e', 'nativeMapReadySmoke', 'true', TEST], capture_output=True, timeout=45)
                    text = capture.stdout.decode(errors='replace') + capture.stderr.decode(errors='replace')
                    (directory / 'instrumentation.txt').write_text(text)
                    row['instrumentationExit'] = capture.returncode
                    with (directory / 'logcat.txt').open('wb') as handle:
                        subprocess.run([adb, '-s', serial, 'logcat', '-d', '-t', '1000', '-v', 'threadtime'], stdout=handle, stderr=subprocess.STDOUT, timeout=15)
                    logcat = (directory / 'logcat.txt').read_text(errors='replace')
                    row['verdict'], row['receipt'] = classify(text, logcat, oracle=oracle) if capture.returncode == 0 else ('INFRA', None)
                finally:
                    if process.poll() is None:
                        process.terminate()
                        try:
                            process.wait(timeout=15)
                        except subprocess.TimeoutExpired:
                            process.kill(); process.wait(timeout=10)
                    emulator_log.close()
            except Exception as error:
                row['exceptionClass'] = type(error).__name__
                if isinstance(error, subprocess.TimeoutExpired):
                    (directory / 'timeout-partial-output.txt').write_bytes((error.stdout or b'') + (error.stderr or b''))
            finally:
                save()
                if work.exists() and (not reuse_build or row['verdict'] == 'INFRA'):
                    subprocess.run(['git', 'worktree', 'remove', '--force', str(work)], cwd=root, capture_output=True, timeout=60)
                subprocess.run([str(android / 'cmdline-tools/latest/bin/avdmanager'), 'delete', 'avd', '--name', avd], capture_output=True, timeout=30)
            verdicts.append(row['verdict'])
            if row['verdict'] == 'INFRA':
                break
        if reuse_build and source_work.exists():
            subprocess.run(['git', 'worktree', 'remove', '--force', str(source_work)], cwd=root, capture_output=True, timeout=60)
        cache[sha] = verdicts
        return verdicts
    try:
        baseline = probe(BASELINE)
        if baseline != ['PASS', 'PASS']:
            summary['status'] = ('INFRASTRUCTURE_STOP' if 'INFRA' in baseline else 'BASELINE_NOT_REPRODUCED_STOP' if baseline == ['RED', 'RED'] else 'UNSTABLE_ORACLE_STOP')
            return 1
        final = probe(FINAL)
        summary['status'] = decision(baseline, final)
        save()
        if summary['status'] != 'BISECT':
            return 0 if summary['status'] == 'NON_REPRODUCTION_NO_CULPRIT' else 1
        lo, hi = -1, len(CANDIDATES)-1
        # At most three midpoints among eight named revisions, always twice each.
        while hi-lo > 1:
            mid = (lo+hi)//2
            verdicts = cache.get(CANDIDATES[mid]) or probe(CANDIDATES[mid])
            if len(verdicts) != 2 or len(set(verdicts)) != 1 or verdicts[0] == 'INFRA':
                summary['status'] = 'UNSTABLE_OR_INFRA_BISECTION_STOP'
                return 1
            if verdicts[0] == 'PASS': lo = mid
            else: hi = mid
        summary['status'] = 'CANDIDATE_INTERVAL_ONLY_NOT_PROVEN_CULPRIT'
        summary['lastPassingSource'] = BASELINE if lo < 0 else CANDIDATES[lo]
        summary['firstFailingNamedSource'] = CANDIDATES[hi]
        summary['limitation'] = 'Binary search assumes monotone behavior among named revisions; no causal culprit or S21 result is established.'
        return 1
    finally:
        save()

if __name__ == '__main__':
    raise SystemExit(main())
