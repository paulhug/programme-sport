#!/usr/bin/env python3
"""Manual, local Android lab. No daemon, arbitrary shell, signing, grants or uploads."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import re
import subprocess
import sys
import tempfile
import time
import uuid
import xml.etree.ElementTree as ET

APP = 'com.programmesport.adaptive.debug'
TEST_APP = APP + '.test'
RUNNER = TEST_APP + '/androidx.test.runner.AndroidJUnitRunner'
CLASS = 'com.programmesport.adaptive.SharedLabDeviceTest'
NAVIGATION_CLASS = 'com.programmesport.adaptive.SharedLabNavigationDeviceTest'
SCENARIOS = {'identity': CLASS + '#sourceIdentity', 'row-guide': CLASS + '#rowGuide',
             'rdl-guide': CLASS + '#rdlGuide',
             'navigation-back': NAVIGATION_CLASS + '#settingsSystemBack'}
SHA = re.compile(r'[0-9a-f]{40}')
DIGEST = re.compile(r'[0-9a-f]{64}')
ID = re.compile(r'[A-Za-z0-9_.#$-]{1,220}')
ROOT = Path(__file__).resolve().parents[2]
PREVIEW_CERT = 'df0def04a5dc26aa71382b314f60616964ee7f9a99f2d58a799b13f6e0b4f74f'
SAMSUNG_SHA = 'f5d3d83cf00b97d0bb1b1db4da076e861eb1c3e6e704d89a34e68909d2f38654'


class LabError(ValueError):
    pass


def require(ok, message):
    if not ok:
        raise LabError(message)


def digest(path):
    with Path(path).open('rb') as f:
        return hashlib.file_digest(f, 'sha256').hexdigest()


def save(path, value):
    path = Path(path)
    temp = path.with_suffix(path.suffix + '.tmp')
    temp.write_text(json.dumps(value, ensure_ascii=False, indent=2) + '\n', encoding='utf-8')
    temp.replace(path)


def stop_process(process):
    # Kill only the command tree we created, never adb-server or unrelated Gradle workers.
    if os.name == 'nt':
        subprocess.run(['taskkill', '/PID', str(process.pid), '/T', '/F'],
                       stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL, timeout=15, check=False)
    else:
        import signal
        try:
            os.killpg(process.pid, signal.SIGKILL)
        except ProcessLookupError:
            pass
    process.wait(timeout=15)


def command(args, timeout=30, cwd=None, env=None, binary=False):
    """Bounded process/output; unfiltered output stays temporary and is never a receipt."""
    if os.name == 'nt' and Path(str(args[0])).suffix.lower() in ('.bat', '.cmd'):
        require(not any(re.search(r'[&|<>^%!\"\r\n]', str(x)) for x in args), 'Unsafe Windows batch argument refused')
    started = time.monotonic()
    with tempfile.TemporaryFile() as output:
        process = subprocess.Popen([str(x) for x in args], cwd=cwd, env=env, stdin=subprocess.DEVNULL,
                                   stdout=output, stderr=subprocess.STDOUT,
                                   start_new_session=os.name != 'nt')
        reason = None
        try:
            while process.poll() is None:
                if time.monotonic() - started > timeout:
                    reason = 'timeout'
                elif os.fstat(output.fileno()).st_size > 8 * 1024 * 1024:
                    reason = 'output_limit'
                if reason:
                    stop_process(process)
                    break
                time.sleep(.1)
        except BaseException:
            stop_process(process)
            raise
        if os.fstat(output.fileno()).st_size > 8 * 1024 * 1024:
            reason = reason or 'output_limit'
        output.seek(0)
        raw = output.read(8 * 1024 * 1024)
        text = raw.decode('utf-8', errors='replace') if not binary else None
    return dict(code=process.returncode, stop=reason, seconds=round(time.monotonic() - started, 3), **({'data': raw} if binary else {'text': text}))


def checked(args, **kwargs):
    result = command(args, **kwargs)
    require(result['code'] == 0 and not result['stop'], 'Command failed: ' + Path(str(args[0])).name)
    return result['text']


def request(path):
    require(Path(path).stat().st_size <= 16384, 'Request too large')
    data = json.loads(Path(path).read_text(encoding='utf-8'))
    require(set(data) == {'schema', 'source_sha', 'agent', 'scenarios'}, 'Unexpected request fields')
    require(type(data['schema']) is int and data['schema'] == 1 and isinstance(data['source_sha'], str) and SHA.fullmatch(data['source_sha']), 'Exact source SHA required')
    require(isinstance(data['agent'], str) and re.fullmatch(r'[A-Za-z0-9_-]{1,40}', data['agent']), 'Invalid agent alias')
    ids = data['scenarios']
    require(isinstance(ids, list) and 1 <= len(ids) <= 3 and all(isinstance(x, str) for x in ids), 'One to three scenario IDs required')
    require(len(set(ids)) == len(ids) and set(ids) <= SCENARIOS.keys(), 'Unapproved or duplicate scenario')
    return data


def selection(data):
    return ['identity'] + [x for x in data['scenarios'] if x != 'identity']


def parse_instrumentation(text, expected, source, samsung=False):
    """Whitelist protocol facts; discard stream/stack messages and all arbitrary values."""
    bundle, events, sources, finals, sdks = {}, [], [], [], []
    failures = False
    for line in text.splitlines():
        if line.startswith('INSTRUMENTATION_STATUS: '):
            k, sep, v = line[len('INSTRUMENTATION_STATUS: '):].partition('=')
            if k in ('class', 'test') and sep and ID.fullmatch(v):
                bundle[k] = v
            if k == 'lab_source' and SHA.fullmatch(v):
                sources.append(v)
            if k == 'lab_samsung' and v in ('true', 'false'):
                sdks.append(v == 'true')
        elif line.startswith('INSTRUMENTATION_STATUS_CODE: '):
            try:
                code = int(line.split(': ', 1)[1])
            except ValueError:
                failures = True
                continue
            if 'class' in bundle and 'test' in bundle:
                identity = bundle['class'] + '#' + bundle['test']
                events.append(dict(test=identity if identity == expected else 'unexpected_identity', code=code))
            elif code != 2:  # Metadata heartbeat; never a test completion.
                failures = True
            bundle = {}
        elif line.startswith('INSTRUMENTATION_CODE: '):
            finals.append(line.split(': ', 1)[1])
        elif line.startswith(('INSTRUMENTATION_FAILED:', 'INSTRUMENTATION_ABORTED:')):
            failures = True
    starts = [e['test'] for e in events if e['code'] == 1]
    ends = [e for e in events if e['code'] != 1]
    valid = (not failures and finals == ['-1'] and starts == [expected]
             and ends == [{'test': expected, 'code': 0}] and sources and set(sources) == {source}
             and sdks and set(sdks) == {samsung})
    return dict(status='passed' if valid else 'failed_or_incomplete', events=events,
                source_verified=bool(sources) and set(sources) == {source}, final_codes=finals,
                samsung_verified=bool(sdks) and set(sdks) == {samsung},
                exception_types=sorted(set(re.findall(r'\b(?:AssertionError|ComposeTimeoutException|IllegalStateException|SecurityException|OutOfMemoryError|Process crashed)\b', text))),
                source_frames=re.findall(r'\bat (com\.programmesport\.[A-Za-z0-9_.$]+)\(([A-Za-z0-9_]+\.(?:kt|java)):(\d{1,6})\)', text)[:20])


def verified_signer_certificate(report):
    """Accept numbered and Windows v2/v3 apksigner labels while rejecting ambiguity."""
    certificate_lines = [line.strip() for line in report.splitlines()
                         if 'certificate SHA-256 digest:' in line]
    pattern = re.compile(
        r'(?:Signer #(?P<index>\d+)|V(?P<scheme>\d+(?:\.\d+)?) Signer):? certificate SHA-256 digest: '
        r'(?P<digest>[A-Fa-f0-9]{64})')
    parsed = [pattern.fullmatch(line) for line in certificate_lines]
    require(certificate_lines and all(parsed), 'One verified signer required')
    indexes = [m.group('index') for m in parsed if m.group('index')]
    schemes = [m.group('scheme') for m in parsed if m.group('scheme')]
    digests = {m.group('digest').lower() for m in parsed}
    require(indexes in ([], ['1']) and len(schemes) == len(set(schemes)) and len(digests) == 1,
            'One verified signer required')
    return digests.pop()


def apk_metadata(path, analyzer, signer):
    raw = checked([analyzer, 'manifest', 'print', path])
    root = ET.fromstring(raw[raw.index('<manifest'):])
    ns = '{http://schemas.android.com/apk/res/android}'
    application = root.find('application')
    certificate = verified_signer_certificate(checked([signer, 'verify', '--print-certs', path]))
    return dict(package=root.attrib['package'], version_code=root.get(ns + 'versionCode'),
                version_name=root.get(ns + 'versionName'), certificate=certificate,
                debuggable=application is not None and application.get(ns + 'debuggable') == 'true',
                instrumentation=[{'name': e.get(ns + 'name'), 'target': e.get(ns + 'targetPackage')}
                                 for e in root.findall('instrumentation')])


def seal(args):
    require(not Path(args.out).exists(), 'Seal destination already exists')
    require(SHA.fullmatch(args.source), 'Exact source SHA required')
    require(DIGEST.fullmatch(args.certificate) and args.certificate != PREVIEW_CERT,
            'Approved debug certificate required; historical Preview certificate forbidden')
    repo = Path(args.repo).resolve()
    require(checked(['git', 'rev-parse', 'HEAD'], cwd=repo).strip() == args.source, 'Checkout SHA differs')
    require(not checked(['git', 'status', '--porcelain', '--untracked-files=normal'], cwd=repo).strip(), 'Clean checkout required')
    app = apk_metadata(args.app, args.apkanalyzer, args.apksigner)
    tests = apk_metadata(args.tests, args.apkanalyzer, args.apksigner)
    require(app['package'] == APP and app['debuggable'], 'Only debug laboratory APK accepted')
    require(tests['package'] == TEST_APP and tests['instrumentation'] ==
            [{'name': 'androidx.test.runner.AndroidJUnitRunner', 'target': APP}], 'Wrong instrumentation target')
    require(app['certificate'] == tests['certificate'] == args.certificate, 'Certificate mismatch')
    if args.samsung_sdk:
        sdk = Path(args.samsung_sdk)
        require(sdk.stat().st_size == 501608 and digest(sdk) == SAMSUNG_SHA, 'Official Samsung AAR required')
    save(args.out, dict(schema=1, source_sha=args.source, samsung_enabled=bool(args.samsung_sdk),
                        official_samsung_sdk_sha256=SAMSUNG_SHA if args.samsung_sdk else None, evidence='local-seal; runtime source check still required',
                        app=dict(sha256=digest(args.app), **app), tests=dict(sha256=digest(args.tests), **tests)))


def run_device(args):
    data = request(args.request)
    require(args.certificate != PREVIEW_CERT, 'Historical Preview certificate forbidden in laboratory')
    require(args.approve_request == digest(args.request), 'Owner must approve the exact request digest')
    require(args.approve_bundle == digest(args.bundle), 'Owner must approve the exact bundle digest')
    require(re.fullmatch(r'[A-Za-z0-9_-]{1,100}', args.serial), 'USB serial only; no TCP endpoint')
    require((Path.home() / '.android/adbkey').is_file() and (Path.home() / '.android/adbkey.pub').is_file(),
            'Existing owner-approved ADB host key required; this tool must not create one')
    require(not any(os.environ.get(k) for k in ('ADB_SERVER_SOCKET', 'ANDROID_ADB_SERVER_ADDRESS', 'ANDROID_ADB_SERVER_PORT', 'ADB_VENDOR_KEYS', 'ANDROID_USER_HOME', 'ANDROID_SDK_HOME')),
            'Remote/custom ADB server environment refused')
    bundle = json.loads(Path(args.bundle).read_text(encoding='utf-8'))
    require(bundle['source_sha'] == data['source_sha'], 'Bundle/request source mismatch')
    require(type(bundle.get('samsung_enabled')) is bool and
            bundle.get('official_samsung_sdk_sha256') == (SAMSUNG_SHA if bundle['samsung_enabled'] else None), 'SDK variant receipt required')
    # Inspect binaries again, so editing a JSON receipt cannot authorize a different APK/package.
    for key, path in [('app', args.app), ('tests', args.tests)]:
        require(bundle[key]['sha256'] == digest(path), 'APK hash mismatch')
        actual = apk_metadata(path, args.apkanalyzer, args.apksigner)
        require(all(bundle[key][k] == v for k, v in actual.items()), 'APK metadata mismatch')
    require(bundle['app']['package'] == APP and bundle['app']['debuggable'], 'Debug target only')
    require(bundle['tests']['package'] == TEST_APP and bundle['tests']['instrumentation'] ==
            [{'name': 'androidx.test.runner.AndroidJUnitRunner', 'target': APP}], 'Wrong runner')
    require(bundle['app']['certificate'] == bundle['tests']['certificate'] == args.certificate,
            'Approved debug certificate mismatch')
    out = Path(args.out).resolve()
    out.mkdir(parents=True, exist_ok=False)
    state = Path(args.state).resolve()
    state.mkdir(parents=True, exist_ok=True)
    # One local operator / one phone. Never auto-break a stale lock.
    lock = state / 'device.lock'
    with lock.open('x', encoding='utf-8') as handle:
        handle.write(json.dumps({'pid': os.getpid(), 'run': out.name}))
    receipt = dict(schema=1, run_id=str(uuid.uuid4()), source_sha=data['source_sha'],
                   request_sha256=digest(args.request), bundle_sha256=digest(args.bundle),
                   tool_sha256=digest(__file__), application=bundle['app'], test_apk=bundle['tests'], samsung_enabled=bundle['samsung_enabled'],
                   official_samsung_sdk_sha256=bundle['official_samsung_sdk_sha256'],
                   device_alias='owner-galaxy-s21plus', serial_sha256=hashlib.sha256(args.serial.encode()).hexdigest(),
                   started_utc=time.strftime('%Y-%m-%dT%H:%M:%SZ', time.gmtime()),
                   status='running', cases=[], captures=[], privacy='no logcat, bugreport, global screen capture or app database')
    adb = [args.adb, '-H', 'localhost', '-P', '5037', '-s', args.serial]
    installed = False
    start = time.monotonic()
    def call(*parts, timeout=30):
        return checked(adb + list(parts), timeout=timeout)
    def status():
        values = {}
        for label, prop in [('manufacturer', 'ro.product.manufacturer'), ('model', 'ro.product.model'),
                            ('api', 'ro.build.version.sdk'), ('android', 'ro.build.version.release'),
                            ('one_ui', 'ro.build.version.oneui'), ('patch', 'ro.build.version.security_patch')]:
            value = call('shell', 'getprop', prop).strip()
            require(re.fullmatch(r'[A-Za-z0-9_. -]{0,80}', value), 'Unexpected device metadata')
            values[label] = value
        battery = call('shell', 'dumpsys', 'battery')
        values['battery'] = {k: int(v) for k, v in re.findall(r'^\s*(level|temperature|status): (\d+)\s*$', battery, re.M)}
        return values
    try:
        save(out / 'receipt.json', receipt)
        devices = checked([args.adb, '-H', 'localhost', '-P', '5037', 'devices', '-l'])
        line = next((x for x in devices.splitlines() if x.split()[:1] == [args.serial]), '')
        require(re.search(r'\sdevice\s', line), 'Selected authorized device required')
        # On Windows get-devpath can be 'unknown' even for a USB cable.
        # ADB -d selects only USB hardware; bind that transport to the approved serial.
        usb = command([args.adb, '-H', 'localhost', '-P', '5037', '-d', 'get-serialno'])
        require(usb['code'] == 0 and not usb['stop'] and usb['text'].strip() == args.serial,
                'USB transport required')
        receipt['device_before'] = status()
        d = receipt['device_before']
        require(d['manufacturer'].lower() == 'samsung' and d['model'].startswith('SM-G996') and d['api'] == '35'
                and d['one_ui'].startswith('7'), 'Expected S21+ Android 15 / One UI 7')
        require(d['battery'].get('level', 0) >= 30 and d['battery'].get('temperature', 999) < 420,
                'Battery below 30% or temperature at/above 42C')
        for package in (APP, TEST_APP):
            found = command(adb + ['shell', 'pm', 'path', package])
            require(not found['stop'] and found['code'] in (0, 1) and not found['text'].strip(),
                    'Existing lab package or inaccessible package state; owner must inspect it')
        # No -r, -d or -g. Never replace an existing installation or grant permissions.
        result = call('install', '-t', str(Path(args.app).resolve()), timeout=120)
        require('Success' in result.splitlines(), 'App installation failed')
        installed = True
        result = call('install', '-t', str(Path(args.tests).resolve()), timeout=120)
        require('Success' in result.splitlines(), 'Test installation failed')
        receipt['installation'] = 'fresh_debug_packages; retained for owner inspection'
        for scenario in selection(data):
            receipt['active_scenario'] = scenario
            save(out / 'receipt.json', receipt)
            result = command(adb + ['shell', 'am', 'instrument', '-w', '-r', '-e', 'class', SCENARIOS[scenario],
                                    '-e', 'labExpectedSource', data['source_sha'], RUNNER], timeout=180)
            parsed = parse_instrumentation(result['text'], SCENARIOS[scenario], data['source_sha'], bundle['samsung_enabled'])
            parsed.update(scenario=scenario, seconds=result['seconds'], exit_code=result['code'], stop=result['stop'])
            if result['stop'] or result['code'] != 0:
                parsed['status'] = 'infrastructure_failure'
            receipt['cases'].append(parsed)
            receipt['active_scenario'] = None
            save(out / (scenario + '-filtered.json'), parsed)
            save(out / 'receipt.json', receipt)
            require(parsed['status'] == 'passed', 'Scenario failed or incomplete: ' + scenario)
            if scenario in ('row-guide', 'rdl-guide'):
                png = command(adb + ['exec-out', 'run-as', APP, 'cat', 'cache/shared-lab-' + scenario + '.png'], binary=True)
                require(png['code'] == 0 and not png['stop'] and len(png['data']) <= 5 * 1024 * 1024
                        and png['data'].startswith(b'\x89PNG\r\n\x1a\n'), 'Synthetic canvas capture unavailable')
                name = scenario + '.png'
                (out / name).write_bytes(png['data'])
                receipt['captures'].append({'file': name, 'sha256': digest(out / name),
                                            'origin': 'test-owned Compose canvas; fresh synthetic debug fixture'})
        receipt['status'] = 'passed'
    except (Exception, KeyboardInterrupt) as error:
        receipt['status'] = 'failed'
        receipt['failure_category'] = type(error).__name__
        receipt['reason'] = str(error) if isinstance(error, LabError) else 'Unexpected local exception; raw payload withheld'
        # Fixed operation categories, not arbitrary device output or exception payloads.
        receipt['failed_after_cases'] = len(receipt['cases'])
        raise
    finally:
        if installed:
            receipt['stop_target'] = []
            for package in (TEST_APP, APP):
                result = command(adb + ['shell', 'am', 'force-stop', package])
                receipt['stop_target'].append({'package': package, 'code': result['code'], 'stop': result['stop']})
            result = command(adb + ['shell', 'pidof', APP])
            receipt['target_stopped'] = not result['stop'] and result['code'] in (0, 1) and not result['text'].strip()
            if not receipt['target_stopped'] or any(x['code'] or x['stop'] for x in receipt['stop_target']):
                receipt['status'] = 'failed_cleanup'
        try:
            receipt['device_after'] = status()
        except Exception:
            receipt['device_after'] = {'status': 'unavailable'}
            if receipt['status'] == 'passed':
                receipt['status'] = 'failed_device_check'
        receipt['seconds'] = round(time.monotonic() - start, 3)
        save(out / 'receipt.json', receipt)
        lock.unlink()
    require(receipt['status'] == 'passed', 'Device run did not complete cleanly')


def attach(args):
    out = Path(args.receipt).resolve()
    value = json.loads(out.read_text(encoding='utf-8'))
    require(args.reviewed_synthetic, 'Owner must review the image locally before attachment')
    source = Path(args.png)
    require(source.stat().st_size <= 5 * 1024 * 1024 and source.read_bytes().startswith(b'\x89PNG\r\n\x1a\n'), 'Bounded PNG required')
    h = digest(source)
    target = out.parent / ('capture-' + h[:16] + '.png')
    target.write_bytes(source.read_bytes())
    value['captures'].append({'file': target.name, 'sha256': h, 'origin': 'owner-reviewed manual capture',
                              'source_binding': 'owner assertion; not automatic scene attestation'})
    save(out, value)


def main():
    p = argparse.ArgumentParser(description=__doc__)
    sub = p.add_subparsers(dest='action', required=True)
    r = sub.add_parser('request'); r.add_argument('--source', required=True); r.add_argument('--agent', required=True)
    r.add_argument('--scenario', action='append', choices=SCENARIOS, required=True); r.add_argument('--out', required=True)
    v = sub.add_parser('plan'); v.add_argument('--request', required=True)
    s = sub.add_parser('seal')
    for name in ('source', 'repo', 'app', 'tests', 'certificate', 'apkanalyzer', 'apksigner', 'out'):
        s.add_argument('--' + name, required=True)
    s.add_argument('--samsung-sdk')
    run = sub.add_parser('run')
    for name in ('request', 'approve-request', 'approve-bundle', 'bundle', 'app', 'tests', 'certificate', 'serial', 'out', 'state', 'apkanalyzer', 'apksigner'):
        run.add_argument('--' + name, required=True)
    run.add_argument('--adb', default='adb')
    a = sub.add_parser('attach'); a.add_argument('--receipt', required=True); a.add_argument('--png', required=True)
    a.add_argument('--reviewed-synthetic', action='store_true')
    args = p.parse_args()
    try:
        if args.action == 'request':
            require(not Path(args.out).exists(), 'Request destination already exists')
            save(args.out, dict(schema=1, source_sha=args.source, agent=args.agent, scenarios=args.scenario))
            request(args.out)
        elif args.action == 'plan':
            data = request(args.request)
            print(json.dumps(dict(request_sha256=digest(args.request), source_sha=data['source_sha'],
                                  cases=[SCENARIOS[x] for x in selection(data)], max_seconds_per_case=180,
                                  install='fresh debug only; no permission grants', execute=False), indent=2))
        elif args.action == 'seal':
            seal(args)
        elif args.action == 'run':
            run_device(args)
        elif args.action == 'attach':
            attach(args)
        return 0
    except (Exception, KeyboardInterrupt) as error:
        print('LAB_FAILED ' + (str(error) if isinstance(error, LabError) else type(error).__name__) + ' (no raw logs exported)', file=sys.stderr)
        return 1


if __name__ == '__main__':
    sys.exit(main())
