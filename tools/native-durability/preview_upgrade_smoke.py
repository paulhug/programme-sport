#!/usr/bin/env python3
"""Four isolated signed Preview UI campaigns. Never a blanket UI12 or render qualification."""
import hashlib
import base64
import io
import json
import os
from pathlib import Path
import re
import subprocess
import time
import urllib.request
import urllib.error
import xml.etree.ElementTree as ET
import zipfile

CERT = 'df0def04a5dc26aa71382b314f60616964ee7f9a99f2d58a799b13f6e0b4f74f'
PACKAGE = 'com.programmesport.adaptive.preview'
FIELDS = {'old_artifact_id', 'new_artifact_id', 'old_apk_sha256', 'new_apk_sha256', 'old_source', 'new_source'}



CONSENT_PROMPT = 'Afficher la carte autour de toi ? Elle se charge depuis internet.'
KNOWN_OLD_MAP_RED = '3db6a509198ddea989389c81756fdb3413b28d0f'
D60_SOURCE = 'f8094cdb50cebca2fde9888836db6f995ff0279d'


class UiPhaseFailure(RuntimeError):
    """An observed UI refusal never relaxes artifact or device admission."""


class MapOpeningRefused(UiPhaseFailure):
    pass




def attempt_phase(report, name, action, capture, save, *, ui_errors=(UiPhaseFailure,)):
    """Run only already-admitted UI work; security/provenance exceptions propagate."""
    try:
        result = action()
    except ui_errors as error:
        report['phase_results'][name] = {'complete': False, 'status': 'FAILED', 'exception': type(error).__name__}
        capture(name + '_failure')
        save()
        return False
    report[name] = result
    baseline_red = name == 'old_map' and isinstance(result, dict) and result.get('status') == 'KNOWN_BASELINE_RED'
    complete = not isinstance(result, dict) or (result.get('complete', True) is True and result.get('status') not in ('FAIL', 'FAILED', 'INCOMPLETE'))
    report['phase_results'][name] = {'complete': complete, 'status': 'KNOWN_BASELINE_RED' if baseline_red else 'COMPLETE' if complete else 'FAILED', 'blocking': not baseline_red}
    if not complete and not baseline_red:
        capture(name + '_failure')
    save()
    return complete




OUTDOOR_PERMISSIONS = ('android.permission.ACCESS_COARSE_LOCATION',
                       'android.permission.ACCESS_FINE_LOCATION',
                       'android.permission.POST_NOTIFICATIONS')


def prepare_outdoor_permissions(device, serial):
    """Only the fresh, hash-checked Outdoor CI fixture may receive these grants."""
    expected = {'GITHUB_ACTIONS': 'true', 'GITHUB_REPOSITORY': 'paulhug/programme-sport',
                'PUBLISH_RELEASE': 'false', 'VALIDATION_ONLY': 'true', 'DIAGNOSTIC': 'none'}
    if serial != 'emulator-5584' or any(os.environ.get(key) != value for key, value in expected.items()):
        raise ValueError('Outdoor permissions require the owned validation CI serial')
    if device('shell', 'getprop', 'ro.kernel.qemu').strip() != '1':
        raise ValueError('Outdoor permission grants prohibit phones')
    names = [line.strip() for line in device('emu', 'avd', 'name').splitlines() if line.strip() not in ('', 'OK')]
    if names != ['preview-outdoor']:
        raise ValueError('Outdoor permission grants require the dedicated profile')
    for permission in OUTDOOR_PERMISSIONS:
        device('shell', 'pm', 'grant', PACKAGE, permission)
    return list(OUTDOOR_PERMISSIONS)


def candidate_has_d60(source, call):
    if not re.fullmatch(r'[0-9a-f]{40}', source):
        raise ValueError('exact candidate source required for D60 admission')
    try:
        call(['git', 'merge-base', '--is-ancestor', D60_SOURCE, source])
    except subprocess.CalledProcessError as error:
        if error.returncode == 1:
            return False
        raise  # Missing object or Git failure cannot masquerade as an older candidate.
    return True


def require_all_phases(report):
    if not report['phase_results'] or any(not phase['complete'] and phase.get('blocking', True) for phase in report['phase_results'].values()):
        report['status'] = 'FAILED_PHASES_VISUAL_REVIEW_REQUIRED'
        raise UiPhaseFailure('one or more independent UI phases failed; inspect every phase result')


def resumed_identity(pid_output, activity_output):
    """Include ActivityRecord identity: a recreated Activity in the same PID differs."""
    pid = pid_output.strip()
    if not re.fullmatch(r'[1-9][0-9]*', pid):
        raise ValueError('one live Preview PID required')
    matches = re.findall(r'(?:mResumedActivity|topResumedActivity|ResumedActivity):\s*ActivityRecord\{([0-9a-f]+)\s+u[0-9]+\s+([^\s}]+)', activity_output)
    if not matches or len(set(matches)) != 1 or any(not component.startswith(PACKAGE + '/') for _, component in matches):
        raise ValueError('one resumed Preview activity required')
    return (pid, *matches[0])


def consent_point(xml):
    """Scope the explicit opt-in to its actual card, never another Authorize button."""
    root = ET.fromstring(xml)
    if not any(node.get('text') == CONSENT_PROMPT for node in root.iter('node')):
        return None
    for container in reversed(list(root.iter())):
        if not any(node.get('text') == CONSENT_PROMPT for node in container.iter('node')):
            continue
        buttons = [node for node in container.iter('node') if node.get('text') == 'Autoriser']
        if not buttons:
            continue
        if len(buttons) != 1 or buttons[0].get('enabled') != 'true':
            raise ValueError('unique enabled map consent required')
        bounds = re.fullmatch(r'\[(\d+),(\d+)\]\[(\d+),(\d+)\]', buttons[0].get('bounds', ''))
        if not bounds:
            raise ValueError('map consent bounds unavailable')
        x1, y1, x2, y2 = map(int, bounds.groups())
        if x2 <= x1 or y2 <= y1:
            raise ValueError('empty map consent bounds')
        return (x1+x2)//2, (y1+y2)//2
    raise ValueError('map consent action absent')


def request(raw):
    def unique(pairs):
        result = {}
        for key, value in pairs:
            if key in result:
                raise ValueError('duplicate input')
            result[key] = value
        return result
    value = json.loads(raw, object_pairs_hook=unique)
    if not isinstance(value, dict) or set(value) != FIELDS:
        raise ValueError('exact six input fields required')
    for name, item in value.items():
        pattern = r'[1-9][0-9]{0,19}' if name.endswith('_id') else r'[0-9a-f]{64}' if name.endswith('sha256') else r'[0-9a-f]{40}'
        if not isinstance(item, str) or not re.fullmatch(pattern, item):
            raise ValueError('invalid input ' + name)
    if value['old_artifact_id'] == value['new_artifact_id'] or value['old_source'] == value['new_source']:
        raise ValueError('different old/new artifacts and sources required')
    return value


def digest(path):
    with path.open('rb') as stream:
        return hashlib.file_digest(stream, 'sha256').hexdigest()


def api(path, token, binary=False):
    req = urllib.request.Request('https://api.github.com/repos/paulhug/programme-sport/' + path,
        headers={'Authorization': 'Bearer ' + token, 'Accept': 'application/vnd.github+json', 'X-GitHub-Api-Version': '2022-11-28'})
    # Never forward the GitHub credential to the signed object-storage redirect.
    class NoRedirect(urllib.request.HTTPRedirectHandler):
        def redirect_request(self, *args, **kwargs):
            return None
    try:
        response = urllib.request.build_opener(NoRedirect).open(req, timeout=90)
    except urllib.error.HTTPError as error:
        if not binary or error.code != 302:
            raise
        target = error.headers['Location']
        if not target.startswith('https://'):
            raise ValueError('non TLS artifact redirect')
        response = urllib.request.urlopen(target, timeout=90)
    return response if binary else json.load(response)


def fetch(role, wanted, out, token):
    artifact = api('actions/artifacts/' + wanted[role + '_artifact_id'], token)
    if artifact.get('expired') is not False or artifact.get('workflow_run', {}).get('head_sha') != wanted[role + '_source']:
        raise ValueError('expired artifact or source mismatch')
    run = api('actions/runs/' + str(artifact['workflow_run']['id']), token)
    if run.get('path') != '.github/workflows/build-preview.yml' or run.get('head_sha') != wanted[role + '_source'] or run.get('conclusion') != 'success':
        raise ValueError('successful Preview producer required')
    if not 0 < artifact.get('size_in_bytes', 0) <= 1_500_000_000:
        raise ValueError('bounded artifact required')
    archive = out / (role + '.zip')
    with api('actions/artifacts/' + wanted[role + '_artifact_id'] + '/zip', token, True) as src, archive.open('wb') as dst:
        while block := src.read(65536):
            dst.write(block)
    destination = out / (role + '.apk')
    with zipfile.ZipFile(archive) as source:
        members = [entry for entry in source.infolist() if entry.filename.endswith('.apk')]
        if len(members) != 1 or members[0].file_size > 1_500_000_000:
            raise ValueError('one bounded APK required')
        with source.open(members[0]) as src, destination.open('wb') as dst:
            while block := src.read(65536):
                dst.write(block)
    if digest(destination) != wanted[role + '_apk_sha256']:
        raise ValueError('APK digest mismatch')
    return destination


def safe_boot_text(value, limit=8192):
    text = value.decode(errors='replace') if isinstance(value, bytes) else str(value or '')
    text = re.sub(r'-----BEGIN [^-]*PRIVATE KEY-----.*?-----END [^-]*PRIVATE KEY-----', '[ADB KEY REDACTED]', text, flags=re.S)
    text = re.sub(r'(?is)(Sending adb public key\s*)\[[^\]]*\]', r'\1[REDACTED]', text)
    text = re.sub(r'(?im)^\s*[A-Za-z0-9+/]{64,}={0,2}\s*$', '[KEY MATERIAL REDACTED]', text)
    text = re.sub(r'(?i)((?:adbkey|rsa[_ -]*key|pub(?:lic)?key)\s*[:=])[^\n]*', r'\1[REDACTED]', text)
    text = re.sub(r'(?:github_pat_|gh[pousr]_)[A-Za-z0-9_]+', '[REDACTED]', text)
    return text[-limit:]


def prepare_adb(sdk, private, run=None):
    """Only ephemeral CI ADB authentication; no APK-signing material or HOME changes."""
    if os.environ.get('GITHUB_ACTIONS') != 'true' or os.environ.get('GITHUB_REPOSITORY') != 'paulhug/programme-sport':
        raise ValueError('private repository CI ADB bootstrap only')
    root = private.resolve(strict=True)
    if not root.is_relative_to(Path(os.environ['RUNNER_TEMP']).resolve(strict=True)):
        raise ValueError('owned runner temporary directory required')
    user = root / 'android-user'
    user.mkdir(mode=0o700)
    avd = root / 'avd'
    avd.mkdir(mode=0o700)
    env = os.environ.copy()
    # ADB autostart recognizes literal localhost as local; numeric loopback is remote.
    env.update(ANDROID_USER_HOME=str(user), ANDROID_EMULATOR_HOME=str(user), ANDROID_AVD_HOME=str(avd),
               ADB_VENDOR_KEYS=str(user / 'adbkey'), ADB_SERVER_SOCKET='tcp:localhost:5037', ANDROID_ADB_SERVER_PORT='5037')
    invoke = run or subprocess.run
    adb = str(sdk / 'platform-tools/adb')
    try:
        invoke([adb, 'keygen', str(user / 'adbkey')], check=True, capture_output=True, text=True, env=env, timeout=20)
        for name in ('adbkey', 'adbkey.pub'):
            key = user / name
            if key.is_symlink() or not key.is_file() or not key.stat().st_size:
                raise ValueError('ephemeral ADB authentication is not ready')
        (user / 'adbkey').chmod(0o600)
        # Restart only this disposable hosted CI server, before any AVD exists.
        invoke([adb, 'kill-server'], check=False, capture_output=True, text=True, env=env, timeout=10)
        invoke([adb, 'start-server'], check=True, capture_output=True, text=True, env=env, timeout=20)
        state = invoke([adb, 'devices', '-l'], check=True, capture_output=True, text=True, env=env, timeout=10)
        if state.stdout.strip() != 'List of devices attached':
            raise ValueError('fresh local ADB server without attached devices required')
    except (subprocess.CalledProcessError, subprocess.TimeoutExpired) as error:
        print('ADB bootstrap failed: ' + safe_boot_text(getattr(error, 'stderr', ''), 4096), flush=True)
        raise
    print('Private ephemeral CI ADB authentication and local server ready.', flush=True)
    return env


def configure_fresh_avd(sdk, private, env, name):
    """Bound only a newly created private CI profile, before any userdata exists."""
    if name not in {'preview-upgrade', 'preview-first-consent', 'preview-outdoor', 'preview-assistant'}:
        raise ValueError('known isolated CI AVD required')
    home = private / 'avd'
    if home.is_symlink() or home.resolve(strict=True) != Path(env['ANDROID_AVD_HOME']).resolve(strict=True):
        raise ValueError('private AVD home required')
    profile = home / (name + '.avd')
    config = profile / 'config.ini'
    if profile.is_symlink() or config.is_symlink() or not config.is_file():
        raise ValueError('fresh private AVD configuration required')
    if profile.resolve(strict=True).parent != home.resolve(strict=True) or any(profile.glob('userdata*')):
        raise ValueError('existing userdata must never be resized')
    image_root = sdk / 'system-images/android-35/google_apis/x86_64'
    marker = image_root / 'data/empty_data_disk'
    empty_data = marker.exists() or marker.is_symlink()
    image = marker if empty_data else image_root / 'userdata.img'
    if (not image.is_file() or image.is_symlink() or
            not image.resolve().is_relative_to(image_root.resolve()) or
            not image_root.resolve().is_relative_to(sdk.resolve()) or image.stat().st_size == 0):
        raise ValueError('SDK userdata initialization source missing or outside the image directory')
    # API35's marker requests a new empty ext4 at the configured size; it is not an image.
    size, header = 2 * 1024 ** 3, b''
    if not empty_data:
        size = image.stat().st_size
        with image.open('rb') as source:
            header = source.read(28)
    if header[:4] == bytes.fromhex('3aff26ed'):
        if len(header) != 28 or int.from_bytes(header[4:6], 'little') != 1:
            raise ValueError('unsupported sparse userdata image')
        size = int.from_bytes(header[12:16], 'little') * int.from_bytes(header[16:20], 'little')
    if not 0 < size <= 2 * 1024 ** 3:
        raise ValueError('SDK userdata image exceeds the fresh 2 GiB partition')
    text = config.read_text()
    pattern = r'(?m)^disk\.dataPartition\.size\s*=[^\r\n]*$'
    if len(re.findall(pattern, text)) != 1:
        raise ValueError('one data partition size setting required')
    # Android's own CI AVD templates use disk.dataPartition.size=2G.
    config.write_text(re.sub(pattern, 'disk.dataPartition.size=2G', text))


def wait_for_authenticated_boot(process, device, seconds=300, clock=None, pause=None):
    clock, pause = clock or time.monotonic, pause or time.sleep
    deadline = clock() + seconds
    while True:
        remaining = deadline - clock()
        if remaining <= 0:
            break
        if process.poll() is not None:
            raise ValueError('emulator process exited before authenticated boot')
        try:
            if device('shell', 'getprop', 'sys.boot_completed', timeout=min(10, remaining)).strip() == '1':
                return
        except (subprocess.CalledProcessError, subprocess.TimeoutExpired):
            pass
        pause(min(2, max(0, deadline - clock())))
    raise ValueError('bounded authenticated emulator boot not reached')


def emit_boot_diagnostics(process, device, log_path, clock=None, budget=25):
    import uuid
    clock = clock or time.monotonic
    deadline = clock() + budget
    properties = ('sys.boot_completed', 'dev.bootcomplete', 'ro.boot.bootreason',
                  'init.svc.surfaceflinger', 'init.svc.zygote', 'init.svc.zygote_secondary',
                  'init.svc.bootanim', 'init.svc.system_server')
    # Fixed property names only: no environment dump, APK or Health data.
    boot_state = ('for p in ' + ' '.join(properties) +
                  "; do printf '%s=' \"$p\"; getprop \"$p\"; done; "
                  "printf 'system_server.pid='; pidof system_server; "
                  "printf 'surfaceflinger.pid='; pidof surfaceflinger")
    commands = (
        ('get-state', ('get-state',), 256),
        ('devices -l', ('devices', '-l'), 512),
        ('boot properties and system PIDs', ('shell', boot_state), 2048),
        ('crash logcat (last 80 lines)', ('logcat', '-b', 'crash', '-d', '-t', '80'), 3072),
        ('system logcat (last 120 lines)', ('logcat', '-b', 'system', '-d', '-t', '120'), 3072),
        ('kernel tail if accessible', ('shell', 'dmesg 2>&1 | tail -n 80'), 1024),
    )
    stop = 'boot-diagnostic-' + uuid.uuid4().hex
    print('::stop-commands::' + stop, flush=True)
    try:
        print('BOOT FAILED: no application or map qualification; emulator exit=' + str(process.poll()), flush=True)
        for label, args, limit in commands:
            remaining = deadline - clock()
            if remaining <= 0:
                print('Guest diagnostic time budget exhausted; remaining reads skipped.', flush=True)
                break
            try:
                result = device(*args, timeout=min(5, remaining))
            except (subprocess.CalledProcessError, subprocess.TimeoutExpired) as error:
                result = (type(error).__name__ + ': ' + safe_boot_text(getattr(error, 'stdout', ''), limit) +
                          '\n' + safe_boot_text(getattr(error, 'stderr', ''), limit))
            except Exception as error:
                result = type(error).__name__
            print('ADB ' + label + ': ' + safe_boot_text(result, limit), flush=True)
        try:
            with Path(log_path).open('rb') as log:
                log.seek(0, 2)
                log.seek(max(0, log.tell() - 8192))
                print('Emulator stderr tail:\n' + safe_boot_text(log.read()), flush=True)
        except OSError:
            print('Emulator stderr unavailable.', flush=True)
    finally:
        print('::' + stop + '::', flush=True)


def main():
    wanted = request(os.environ['UPGRADE_SMOKE'])
    if os.environ.get('GITHUB_ACTIONS') != 'true' or os.environ.get('GITHUB_REPOSITORY') != 'paulhug/programme-sport':
        raise ValueError('disposable repository CI only')
    if os.environ.get('PUBLISH_RELEASE') != 'false' or os.environ.get('VALIDATION_ONLY') != 'true' or os.environ.get('DIAGNOSTIC') != 'none':
        raise ValueError('smoke requires validation_only=true, publish_release=false, diagnostic=none')
    if os.environ.get('SOURCE_REF') != wanted['new_source']:
        raise ValueError('source_ref must be exact new source')
    out = Path('build/reports/preview-upgrade-smoke')
    out.mkdir(parents=True, exist_ok=False)
    private = Path(os.environ['RUNNER_TEMP']) / 'preview-upgrade-private'
    private.mkdir(exist_ok=False)
    report = {'phase_results': {}, 'status': 'INCOMPLETE', 'scope': 'four synthetic AVD UI campaigns: upgrade/backup, first map consent/D60, Outdoor, Assistant; visual review required, not blanket UI12 or renderer qualification', 'inputs': wanted}
    def save():
        (out / 'result.json').write_text(json.dumps(report, indent=2) + '\n')
    save()
    sdk = Path(os.environ['ANDROID_HOME'])
    tools = sdk / 'build-tools/36.0.0'
    env = os.environ.copy()
    def call(args, timeout=120):
        result = subprocess.run([str(arg) for arg in args], capture_output=True, timeout=timeout, check=True, env=env)
        return result.stdout.decode(errors='replace')
    apks = [fetch(role, wanted, private, os.environ['GH_TOKEN']) for role in ('old', 'new')]
    versions = []
    import sys
    sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
    from ci_dex_provenance import verify_apk
    for role, apk in zip(('old', 'new'), apks):
        certs = call([tools / 'apksigner', 'verify', '--print-certs', apk])
        found = re.findall(r'Signer #\d+ certificate SHA-256 digest: ([0-9a-fA-F]+)', certs)
        if found != [CERT]:
            raise ValueError('Preview certificate mismatch')
        badging = call([tools / 'aapt', 'dump', 'badging', apk])
        match = re.search(r"package: name='([^']+)' versionCode='([0-9]+)'", badging)
        if not match or match[1] != PACKAGE:
            raise ValueError('Preview package mismatch')
        versions.append(int(match[2]))
        verify_apk(apk, {'SOURCE_REVISION': wanted[role + '_source'], 'APPLICATION_ID': PACKAGE})
    if versions[1] < versions[0]:
        raise ValueError('downgrade prohibited')
    d60_applicable = candidate_has_d60(wanted['new_source'], call)
    report['d60_applicable'] = d60_applicable
    env = prepare_adb(sdk, private)
    def boot(name, port):
        profile = Path(env['ANDROID_AVD_HOME']) / (name + '.avd')
        if profile.exists() or profile.is_symlink() or profile.with_suffix('.ini').exists() or profile.with_suffix('.ini').is_symlink():
            raise ValueError('refusing to recreate an existing AVD')
        subprocess.run([str(sdk / 'cmdline-tools/latest/bin/avdmanager'), 'create', 'avd', '-n', name, '-k', 'system-images;android-35;google_apis;x86_64', '-d', 'pixel_6'], input='no\n', text=True, check=True, env=env, capture_output=True)
        configure_fresh_avd(sdk, private, env, name)
        handle = (out / (name + '-emulator.log')).open('wb')
        try:
            process = subprocess.Popen([str(sdk / 'emulator/emulator'), '-avd', name, '-port', str(port), '-no-window', '-no-audio', '-no-snapshot', '-no-boot-anim', '-cores', '2', '-gpu', 'swiftshader_indirect', '-feature', 'Vulkan', '-accel', 'on'], env=env, stdout=handle, stderr=subprocess.STDOUT)
        except BaseException:
            handle.close()
            raise
        return process, handle
    def stop(process, handle):
        if process is not None:
            process.terminate()
            try:
                process.wait(timeout=15)
            except subprocess.TimeoutExpired:
                process.kill()
                process.wait(timeout=15)
            handle.close()
    emulator, log = boot('preview-upgrade', 5580)
    adb = [sdk / 'platform-tools/adb', '-s', 'emulator-5580']
    def device(*args, timeout=120):
        return call([*adb, *args], timeout=timeout)
    def installed_matches(expected):
        paths = device('shell', 'pm', 'path', PACKAGE).strip().splitlines()
        if len(paths) != 1 or not paths[0].startswith('package:/data/app/'):
            raise ValueError('single installed Preview APK required')
        if device('shell', 'sha256sum', paths[0][8:]).split()[0] != expected:
            raise ValueError('installed APK digest mismatch')
    def dump():
        device('shell', 'uiautomator', 'dump', '/sdcard/preview-smoke.xml')
        return device('shell', 'cat', '/sdcard/preview-smoke.xml')
    def wait(predicate, seconds=90):
        deadline = time.monotonic() + seconds
        while time.monotonic() < deadline:
            try:
                value = predicate()
                if value:
                    return value
            except (subprocess.CalledProcessError, ET.ParseError):
                pass
            time.sleep(2)
        raise ValueError('bounded smoke condition not reached')
    def ready(role):
        try:
            wait_for_authenticated_boot(emulator, device)
        except Exception:
            log.flush()
            emit_boot_diagnostics(emulator, device, log.name)
            raise
        features = device('shell', 'pm', 'list', 'features')
        (out / (role + '-emulator-features.txt')).write_text(features)
        if 'android.hardware.vulkan.version=' not in features:
            raise ValueError('API35 profile lacks declared Vulkan support')
        device('shell', 'input', 'keyevent', '82')
    def activity_identity():
        return resumed_identity(device('shell', 'pidof', PACKAGE), device('shell', 'dumpsys', 'activity', 'activities'))
    def emit_synthetic_png(png, role):
        try:
            from PIL import Image
            image = Image.open(io.BytesIO(png))
            image.thumbnail((640, 1600))
            mini = io.BytesIO()
            image.save(mini, format='PNG')
            png = mini.getvalue()
        except ImportError:
            pass
        print('BEGIN_SYNTHETIC_AVD_MAP_PNG_BASE64_' + role.upper(), flush=True)
        print(base64.b64encode(png).decode('ascii'), flush=True)
        print('END_SYNTHETIC_AVD_MAP_PNG_BASE64_' + role.upper(), flush=True)
    def capture_failed_phase(role):
        report['failure_stage'] = role
        try:
            (out / (role + '.xml')).write_text(dump())
            png = subprocess.check_output([str(arg) for arg in [*adb, 'exec-out', 'screencap', '-p']])
            (out / (role + '.png')).write_bytes(png)
            emit_synthetic_png(png, role)
        except (subprocess.SubprocessError, OSError, ValueError):
            report['failure_capture'] = 'UNAVAILABLE'
        save()
    def map_capture(role, first_consent=False):
        xml = dump()
        if 'Carte Outdoor.' not in xml:
            root = ET.fromstring(xml)
            parents = {child: parent for parent in root.iter() for child in parent}
            targets = set()
            for node in root.iter('node'):
                if (node.get('package') != PACKAGE or node.get('enabled') != 'true' or
                        not (node.get('text') == 'Explorer' or node.get('content-desc') == 'Explorer')):
                    continue
                # Compose exposes the description and label separately beneath
                # the same clickable dock item. Resolve both to that real control.
                target = node
                while target is not None and target.get('clickable') != 'true':
                    target = parents.get(target)
                if target is not None and target.get('package') == PACKAGE and target.get('enabled') == 'true':
                    targets.add(target)
            if len(targets) != 1:
                raise UiPhaseFailure('unique enabled Explorer click target required')
            target = next(iter(targets))
            bounds = re.fullmatch(r'\[(\d+),(\d+)\]\[(\d+),(\d+)\]', target.get('bounds', ''))
            if not bounds:
                raise UiPhaseFailure('Explorer click target bounds unavailable')
            x1, y1, x2, y2 = map(int, bounds.groups())
            if x2 <= x1 or y2 <= y1:
                raise UiPhaseFailure('empty Explorer click target bounds')
            device('shell', 'input', 'tap', str((x1+x2)//2), str((y1+y2)//2))
        entered = time.monotonic()
        consented = False
        original_identity = None
        def unchanged():
            if first_consent and original_identity is not None and activity_identity() != original_identity:
                raise ValueError('Preview process or ActivityRecord changed after consent')
        report[role + '_consent_applied'] = False
        # The map exposes semantics before its five-second failure overlay; never
        # accept that early node alone. Human inspection of both captures is required.
        def visible():
            nonlocal entered, consented, original_identity
            unchanged()
            value = dump()
            unchanged()
            try:
                point = consent_point(value)
            except ValueError as error:
                raise UiPhaseFailure(str(error)) from error
            if point is not None:
                if consented:
                    raise UiPhaseFailure('map consent did not close after explicit opt-in')
                # This AVD is freshly created by this CI job, contains synthetic data,
                # and has no phone connection or system permission manipulation.
                if first_consent:
                    original_identity = activity_identity()
                    report[role + '_identity_before_consent'] = original_identity
                device('shell', 'input', 'tap', str(point[0]), str(point[1]))
                unchanged()
                consented = True
                report[role + '_consent_applied'] = True
                entered = time.monotonic()
                return None
            if "La carte ne s'affiche pas." in value:
                raise MapOpeningRefused('map opening refused')
            consent_known = consented or (not first_consent and report.get('old_consent_applied') is True)
            return value if consent_known and time.monotonic()-entered >= 8 and 'Carte Outdoor.' in value else None
        failure = None
        try:
            xml = wait(visible)
        except (ValueError, RuntimeError, subprocess.CalledProcessError) as error:
            failure = UiPhaseFailure(str(error)) if type(error) is ValueError and str(error) == 'bounded smoke condition not reached' else error
            xml = dump()
        (out / (role + '-map.xml')).write_text(xml)
        if failure is None:
            unchanged()
        png = subprocess.check_output([str(arg) for arg in [*adb, 'exec-out', 'screencap', '-p']])
        (out / (role + '-map.png')).write_bytes(png)
        if failure is None:
            unchanged()
            if first_consent:
                report[role + '_identity_after_capture'] = activity_identity()
        emit_synthetic_png(png, role)
        if failure is not None:
            if (role == 'old' and wanted['old_source'] == KNOWN_OLD_MAP_RED and
                    consented and isinstance(failure, MapOpeningRefused)):
                report['old_result'] = 'OLD_KNOWN_RED_AFTER_EXPLICIT_MAP_CONSENT'
                save()
                return {'complete': False, 'status': 'KNOWN_BASELINE_RED'}
            report[role + '_result'] = 'INCOMPLETE_OR_REFUSED'
            raise failure
        report[role + '_result'] = 'MAP_OPEN_VISUAL_REVIEW_REQUIRED'
        save()
    def launch():
        device('shell', 'monkey', '-p', PACKAGE, '-c', 'android.intent.category.LAUNCHER', '1')
        try:
            wait(lambda: 'Explorer' in dump())
        except ValueError as error:
            if str(error) != 'bounded smoke condition not reached':
                raise
            raise UiPhaseFailure(str(error)) from error
    def fresh_candidate(name, port):
        nonlocal emulator, log, adb
        stop(emulator, log)
        emulator = None
        emulator, log = boot(name, port)
        adb = [sdk / 'platform-tools/adb', '-s', 'emulator-' + str(port)]
        ready(name)
        if 'package:' + PACKAGE + '\n' in device('shell', 'pm', 'list', 'packages', PACKAGE):
            raise ValueError('new synthetic AVD must start without the application')
        device('install', str(apks[1]))
        installed_matches(wanted['new_apk_sha256'])
    ui_errors = (UiPhaseFailure, subprocess.SubprocessError, OSError, ET.ParseError)
    def phase(name, action, extra=()):
        return attempt_phase(report, name, action, capture_failed_phase, save, ui_errors=ui_errors + extra)
    try:
        ready('upgrade')
        device('install', str(apks[0]))
        installed_matches(wanted['old_apk_sha256'])
        phase('old_open', launch)
        phase('old_map', lambda: map_capture('old'))
        from preview_backup_compat import PreviewBackupCompat, UiIncomplete as BackupUiIncomplete
        # Constructor and guards remain outside the functional UI catch.
        compatibility = PreviewBackupCompat(device, call, 'preview-upgrade',
            package=PACKAGE, certificate=CERT, output=out)
        old_backup = phase('backup_old', lambda: compatibility.prepare_old(wanted['old_source']), (BackupUiIncomplete,))
        before = device('shell', 'cmd', 'package', 'list', 'packages', '-U', PACKAGE).strip()
        device('install', '-r', str(apks[1]))
        installed_matches(wanted['new_apk_sha256'])
        if device('shell', 'cmd', 'package', 'list', 'packages', '-U', PACKAGE).strip() != before:
            raise ValueError('UID changed during upgrade')
        phase('new_open', launch)
        phase('new_map', lambda: map_capture('new'))
        if old_backup:
            phase('backup_upgrade', compatibility.restore_upgraded, (BackupUiIncomplete,))
        else:
            report['phase_results']['backup_upgrade'] = {'complete': False, 'status': 'BLOCKED_BY_OLD_EXPORT'}
            save()
        # Each following phase has its own untouched profile. No wipe, revoke,
        # or cleanup of prior profiles/traces is allowed after a functional red.
        fresh_candidate('preview-first-consent', 5582)
        phase('first_consent_open', launch)
        phase('new_first_consent', lambda: map_capture('new_first_consent', first_consent=True))
        if d60_applicable:
            from d60_itinerary_ui import drive
            phase('d60', lambda: drive(device, out / 'd60', PACKAGE))
            photo = out / 'd60' / 'photo.png'
            if photo.is_file():
                emit_synthetic_png(photo.read_bytes(), 'd60_photo')
        else:
            report['d60'] = {'complete': False, 'status': 'NOT_APPLICABLE_DATA_BEFORE_D60', 'required_product_commit': D60_SOURCE}
            report['phase_results']['d60'] = {**report['d60'], 'blocking': False}
            save()
        fresh_candidate('preview-outdoor', 5584)
        report['outdoor_fixture'] = {'permissions_granted': prepare_outdoor_permissions(device, adb[-1]), 'gps_fixes': []}
        save()
        phase('outdoor_open', launch)
        from preview_outdoor_ui import PreviewOutdoorUi
        outdoor = PreviewOutdoorUi(device, call, 'preview-outdoor', package=PACKAGE,
            certificate=CERT, output=out / 'outdoor')
        # This fresh profile has never clicked map consent.
        phase('outdoor', outdoor.run)
        fresh_candidate('preview-assistant', 5586)
        phase('assistant_open', launch)
        from preview_assistant_ui import drive as assistant_drive
        phase('assistant', lambda: assistant_drive(device, call, 'preview-assistant', avd_owned=True,
            package=PACKAGE, certificate=CERT, source=wanted['new_source'],
            apk_sha256=wanted['new_apk_sha256'], output=out / 'assistant'))
        require_all_phases(report)
        report.update(status='UI_SMOKE_COMPLETED_VISUAL_REVIEW_REQUIRED', uid_preserved=True,
            versions=versions, certificate=CERT, app_open=True)
    finally:
        save()
        stop(emulator, log)


if __name__ == '__main__':
    main()
