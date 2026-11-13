#!/usr/bin/env python3
"""Staged capture on an existing, explicitly selected Preview AVD; no build/install/reset/grant.

init admits APK/source/certificate + emulator. step performs exactly one ordered step;
inspect protocol prints the executable sequence. Failed actions never replay implicitly.
Every pixel receipt needs real inspection; selected 3D is NOT an extrusion/GPU verdict.
"""
import argparse
import datetime as dt
import hashlib
import json
import re
import subprocess
import sys
import time
import uuid
from pathlib import Path
import xml.etree.ElementTree as ET

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from ci_dex_provenance import verify_apk
from cw076_capture_receipt import png_dimensions, unique_object

PACKAGE = 'com.programmesport.adaptive.preview'
CERT = 'df0def04a5dc26aa71382b314f60616964ee7f9a99f2d58a799b13f6e0b4f74f'
CONTRACT = 'native-map-existing-avd-recipe-v1'
STEPS = ('baseline', 'flat', 'inclined', 'interrupted', 'returned', 'flat-return')
CONTROLS = {'flat': 'Vue 2D à plat', 'inclined': 'Vue 3D en perspective', 'flat-return': 'Vue 2D à plat'}


def require(ok, message):
    if not ok:
        raise ValueError(message)


def sha(data):
    return hashlib.sha256(data).hexdigest()


def utc():
    return dt.datetime.now(dt.timezone.utc).isoformat()


def read_json(path):
    require(path.is_file() and not path.is_symlink() and path.stat().st_size <= 4_000_000, 'Regular bounded receipt required')
    return json.loads(path.read_text(), object_pairs_hook=unique_object)


def write_json(path, value):
    raw = (json.dumps(value, ensure_ascii=False, sort_keys=True, indent=2) + '\n').encode()
    require(not path.is_symlink(), 'Receipt symlink prohibited')
    temporary = path.with_name(path.name + '.' + uuid.uuid4().hex + '.tmp')
    with temporary.open('xb') as out:
        out.write(raw)
    temporary.replace(path)
    return sha(raw)


def parse_tree(raw):
    require(len(raw) <= 4_000_000 and '<!DOCTYPE' not in raw and '<!ENTITY' not in raw, 'Bounded UI XML required')
    start, end = raw.find('<hierarchy'), raw.rfind('</hierarchy>')
    require(start >= 0 and end > start, 'UI hierarchy missing')
    return ET.fromstring(raw[start:end + len('</hierarchy>')])


def box(node):
    match = re.fullmatch(r'\[(\d+),(\d+)\]\[(\d+),(\d+)\]', node.get('bounds', ''))
    require(match is not None, 'Visible bounds required')
    values = tuple(map(int, match.groups()))
    require(values[2] > values[0] and values[3] > values[1], 'Empty bounds')
    return values


def select_control(tree, description):
    hits = [n for n in tree.iter('node') if n.get('package') == PACKAGE and n.get('content-desc') == description
            and n.get('enabled') == 'true' and n.get('clickable') == 'true']
    require(len(hits) == 1, 'One enabled exact control required: ' + description)
    return box(hits[0])


def map_box(tree):
    boxes = {box(n) for n in tree.iter('node') if n.get('package') == PACKAGE
             and n.get('content-desc', '').startswith('Carte Outdoor.')}
    require(len(boxes) == 1, 'One actual exposed map viewport required; native/fallback is not inferred')
    return next(iter(boxes))


class Device:
    def __init__(self, adb, serial, port):
        require(re.fullmatch(r'emulator-\d+', serial), 'Explicit emulator serial required; phones prohibited')
        require(1 <= port <= 65535, 'ADB port invalid')
        self.base = [adb, '-P', str(port), '-s', serial]

    def __call__(self, *args, binary=False):
        out = subprocess.run([*self.base, *args], capture_output=True, check=True, timeout=30)
        return out.stdout if binary else out.stdout.decode('utf-8', errors='strict')

    def interrupt(self, viewport):
        left, top, right, bottom = viewport
        x, y = (left + right) // 2, (top + bottom) // 2
        end = min(right - 8, x + max(8, (right - left) // 4))
        # Real Android input swipe is in flight when HOME pauses the existing app.
        # This is an attempted interruption, never proof that SDK/GPU delivered CANCEL.
        started=time.monotonic_ns()
        task = subprocess.Popen([*self.base, 'shell', 'input', 'swipe', str(x), str(y), str(end), str(y), '1800'],
                                stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
        try:
            time.sleep(.25)
            require(task.poll() is None, 'Input ended before interruption; no interrupted-gesture evidence')
            home_requested=time.monotonic_ns()
            self('shell', 'input', 'keyevent', 'KEYCODE_HOME')
        finally:
            task.wait(timeout=10)
        require(task.returncode == 0, 'Gesture injection failed')
        return dict(request='SWIPE_THEN_HOME', input_process_in_flight_at_home=True,
                    home_requested_after_ns=home_requested-started, elapsed_ns=time.monotonic_ns()-started,
                    input_process_exit=task.returncode, sdk_cancel_delivery='UNKNOWN')


def signer(apk, apksigner):
    text = subprocess.run([apksigner, 'verify', '--print-certs', str(apk)], capture_output=True,
                          check=True, text=True, timeout=30).stdout
    return re.findall(r'Signer #\d+ certificate SHA-256 digest: ([0-9a-fA-F]{64})', text)


def admit(args, device, *, read_signer=signer, read_dex=verify_apk):
    # All local inputs are checked before even querying the selected emulator.
    require(re.fullmatch(r'emulator-\d+', args.serial), 'Phones and implicit devices prohibited')
    require(re.fullmatch(r'[A-Za-z0-9_.-]{1,100}', args.avd), 'Exact existing AVD name required')
    require(re.fullmatch(r'[0-9a-f]{40}', args.source), 'Expected artifact source SHA40 required')
    require(re.fullmatch(r'[0-9a-f]{64}', args.apk_sha256), 'Expected artifact APK SHA256 required')
    require(args.certificate == CERT, 'Existing Preview certificate pin required')
    apk = args.apk
    require(apk.is_file() and not apk.is_symlink() and apk.stat().st_size <= 1_500_000_000, 'Bounded regular APK required')
    require(sha(apk.read_bytes()) == args.apk_sha256, 'Local APK SHA differs')
    read_dex(apk, {'SOURCE_REVISION': args.source, 'APPLICATION_ID': PACKAGE})
    require([x.lower() for x in read_signer(apk, args.apksigner)] == [CERT], 'APK certificate differs/multiple signers')
    require(device('get-state').strip() == 'device', 'Selected emulator not ready')
    require(device('shell', 'getprop', 'ro.kernel.qemu').strip() == '1', 'Physical devices prohibited')
    hardware = device('shell', 'getprop', 'ro.hardware').strip()
    require(hardware in ('ranchu', 'goldfish'), 'Known emulator hardware required')
    names = [x.strip() for x in device('emu', 'avd', 'name').splitlines() if x.strip() not in ('', 'OK')]
    require(names == [args.avd], 'Wrong existing AVD; no profile substitution')
    paths = device('shell', 'pm', 'path', PACKAGE).strip().splitlines()
    require(len(paths) == 1 and re.fullmatch(r'package:/data/app/[A-Za-z0-9_./+=@~-]+\.apk', paths[0]), 'One installed Preview APK required; splits unsupported')
    installed = device('shell', 'sha256sum', paths[0][len('package:'):]).split()
    require(len(installed) == 2 and installed[0] == args.apk_sha256, 'Installed APK differs; no automatic install/replace')
    return dict(contract=CONTRACT, serial=args.serial, avd=args.avd, package=PACKAGE, hardware=hardware,
                source=args.source, apk_sha256=args.apk_sha256, certificate_sha256=CERT,
                driver_sha256=sha(Path(__file__).read_bytes()), source_proof='APK_BuildConfig_static_constants')


def foreground(device):
    text = device('shell', 'dumpsys', 'activity', 'activities')
    top = [line for line in text.splitlines() if re.search(r'\btopResumedActivity[=:]',line)]
    resumed = top or [line for line in text.splitlines() if re.search(r'\bmResumedActivity[=:]',line)]
    if len(resumed)!=1 or not re.search(r'\b'+re.escape(PACKAGE)+r'/',resumed[0]):
        return False
    # A permission/error/system dialog can cover a still-resumed app; its pixels are not an app/map witness.
    windows=device('shell','dumpsys','window','windows')
    focus=[line for line in windows.splitlines() if 'mCurrentFocus=' in line]
    return len(focus)==1 and bool(re.search(r'\b'+re.escape(PACKAGE)+r'/',focus[0]))


def tree(device):
    return parse_tree(device('exec-out', 'uiautomator', 'dump', '/dev/tty'))


def capture(device, directory, *, map_required):
    before = tree(device)
    active = foreground(device)
    require(active or not map_required, 'Preview is not foreground; no app/map capture claim')
    viewport = map_box(before) if map_required else None
    image = device('exec-out', 'screencap', '-p', binary=True)
    require(len(image) <= 64_000_000, 'Screenshot budget')
    width, height = png_dimensions(image)
    after = tree(device)
    require(foreground(device) == active, 'Foreground changed during capture')
    if viewport:
        require(viewport == map_box(after) and viewport[2] <= width and viewport[3] <= height, 'Map bounds moved/outside screenshot')
    image_path = directory / 'display.png'
    image_path.write_bytes(image)
    (directory / 'hierarchy.xml').write_text(ET.tostring(after, encoding='unicode'))
    artifact = dict(file='display.png', sha256=sha(image), width_px=width, height_px=height,
                    pixel_source='adb_screencap_display', native_frame_completion='UNKNOWN')
    write_json(directory / 'app-receipt.json', dict(image=artifact, preview_foreground=active, capture_utc=utc(),
               classification='CAPTURED_REQUIRES_INSPECTION', synthetic_avd=True))
    write_json(directory / 'map-receipt.json', dict(image=artifact, viewport_bounds_px=viewport,
               viewport_is_crop=False, native_backend='UNVERIFIED', geography='REQUIRES_INSPECTION',
               perspective='REQUIRES_INSPECTION', extrusion_pixels='REQUIRES_INSPECTION',
               source_heights='UNKNOWN', gpu_verdict='NOT_EVALUATED', automatic_visual_pass=False))
    return {p.name: sha(p.read_bytes()) for p in directory.iterdir() if p.is_file()}


def validate_session(root, provenance):
    state = read_json(root / 'session.json')
    require(state['provenance'] == provenance, 'Session provenance/driver changed; cannot resume')
    require([row['step'] for row in state['completed']] == list(STEPS[:len(state['completed'])]), 'Step order/duplicates invalid')
    previous = None
    for row in state['completed']:
        path = root / row['receipt']
        require(re.fullmatch(r'[a-z-]+/[a-f0-9]{32}/step-receipt\.json', row['receipt']), 'Receipt path invalid')
        require(not any(p.is_symlink() for p in path.parents), 'Evidence parent symlink prohibited')
        receipt = read_json(path)
        require(sha(path.read_bytes()) == row['sha256'] and receipt['previous_sha256'] == previous, 'Receipt chain changed')
        for name, expected in receipt['artifacts'].items():
            require(name in ('display.png', 'hierarchy.xml', 'app-receipt.json', 'map-receipt.json', 'action-receipt.json'), 'Unexpected artifact')
            artifact = path.parent / name
            require(artifact.is_file() and not artifact.is_symlink() and sha(artifact.read_bytes()) == expected, 'Evidence modified/missing')
        previous = row['sha256']
    return state


def execute(args, device, *, read_signer=signer, read_dex=verify_apk):
    provenance = admit(args, device, read_signer=read_signer, read_dex=read_dex)
    root = args.output.absolute()
    require(not any(p.is_symlink() for p in (root, *root.parents)), 'Output symlinks prohibited')
    if args.command == 'init':
        require(not root.exists() or not any(root.iterdir()), 'Fresh empty evidence output required; never overwrite')
        root.mkdir(parents=True, exist_ok=True)
        state = dict(provenance=provenance, created_utc=utc(), completed=[], pending=None, gpu_verdict='NOT_EVALUATED')
        write_json(root / 'session.json', state)
        return state
    state = validate_session(root, provenance)
    index = len(state['completed'])
    require(index < len(STEPS) and args.step == STEPS[index], 'Exact next step required; no skip/replay')
    if state['pending']:
        require(args.recover in ('capture-current', 'retry-action'), 'Pending action: explicit recovery required')
        require(args.recover != 'capture-current' or state['pending']['action_status'] == 'RETURNED', 'Action outcome unknown; capture cannot complete it')
    else:
        require(args.recover is None, 'No pending action to recover')
    require(not (root / args.step).is_symlink(), 'Stage directory symlink prohibited')
    directory = root / args.step / uuid.uuid4().hex
    directory.mkdir(parents=True)
    state['pending'] = dict(step=args.step, attempt=directory.relative_to(root).as_posix(), action_status='UNKNOWN_OR_NOT_RETURNED') if args.recover != 'capture-current' else state['pending']
    write_json(root / 'session.json', state)
    try:
        if args.recover != 'capture-current':
            observation=dict(request='NONE', ui_selection_is_gpu_proof=False)
            require(foreground(device), 'Existing app must be open before step; tool never installs or grants') if args.step != 'returned' else None
            if args.step in CONTROLS:
                left, top, right, bottom = select_control(tree(device), CONTROLS[args.step])
                device('shell', 'input', 'tap', str((left + right)//2), str((top + bottom)//2))
                observation=dict(request='EXACT_UI_TAP', content_description=CONTROLS[args.step], bounds_px=[left,top,right,bottom], ui_selection_is_gpu_proof=False)
            elif args.step == 'interrupted':
                observation=device.interrupt(map_box(tree(device)))
                require(not foreground(device), 'HOME interruption not observed; lifecycle remains unknown')
            elif args.step == 'returned':
                device('shell', 'am', 'start', '-W', '--activity-reorder-to-front', '-n', PACKAGE + '/com.programmesport.adaptive.MainActivity')
                observation=dict(request='RETURN_EXISTING_ACTIVITY', native_resume_callback='UNKNOWN')
            state['pending']['action_observation'] = observation
            state['pending']['action_status'] = 'RETURNED'
            write_json(root / 'session.json', state)
        time.sleep(args.settle_seconds)
        artifacts = capture(device, directory, map_required=args.step != 'interrupted')
        action_path=directory/'action-receipt.json'
        artifacts[action_path.name]=write_json(action_path,dict(provenance=provenance,
            action_attempt=state['pending']['attempt'], observation=state['pending']['action_observation'],
            action_status=state['pending']['action_status'], recovered_capture=args.recover=='capture-current'))
        require(admit(args,device,read_signer=read_signer,read_dex=read_dex)==provenance,
                'Provenance changed during capture')
        receipt = dict(step=args.step, provenance=provenance, previous_sha256=state['completed'][-1]['sha256'] if state['completed'] else None,
                       artifacts=artifacts, captured_utc=utc(), ui_request=CONTROLS.get(args.step),
                       classification='CAPTURED_REQUIRES_INSPECTION', gpu_verdict='NOT_EVALUATED',
                       native_cancel_delivery='UNKNOWN', automatic_visual_pass=False)
        path = directory / 'step-receipt.json'
        digest = write_json(path, receipt)
        state['completed'].append(dict(step=args.step, receipt=path.relative_to(root).as_posix(), sha256=digest))
        state['pending'] = None
        write_json(root / 'session.json', state)
        return receipt
    except Exception as error:
        write_json(directory / 'incomplete.json', dict(step=args.step, category=type(error).__name__,
                   action_status=state['pending']['action_status'], captured_utc=utc(), gpu_verdict='NOT_EVALUATED'))
        raise


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('command', choices=('protocol', 'init', 'step'))
    parser.add_argument('--serial');parser.add_argument('--avd');parser.add_argument('--source')
    parser.add_argument('--apk', type=Path);parser.add_argument('--apk-sha256');parser.add_argument('--certificate', default=CERT)
    parser.add_argument('--apksigner', default='apksigner');parser.add_argument('--adb', default='adb')
    parser.add_argument('--server-port', type=int, default=5037);parser.add_argument('--output', type=Path)
    parser.add_argument('--step', choices=STEPS);parser.add_argument('--recover', choices=('capture-current', 'retry-action'))
    parser.add_argument('--settle-seconds', type=float, default=1.0)
    args = parser.parse_args()
    if args.command == 'protocol':
        print(json.dumps(dict(contract=CONTRACT, steps=STEPS, package=PACKAGE, certificate_sha256=CERT,
            invocation='native_map_recipe.py init|step --serial emulator-N --avd EXISTING --source SHA40 --apk APK --apk-sha256 SHA256 --output DIR [--step STEP]',
            precondition='Already-open synthetic Preview map; expose exact 2D/3D controls for each toggle. No network/GPS consent is granted.',
            recovery='Pending actions require --recover capture-current (action returned) or explicit retry-action. Each invocation rechecks installed APK/source/certificate/emulator and evidence hashes.',
            inspection='Inspect full display PNG and exact map bounds separately. Assess actual geography, tilt, source-height buildings, labels/credits and continuity. Every GPU/extrusion verdict remains NOT_EVALUATED; UI selected 3D proves no pixels.',
            scope='No build/install/new AVD/reset/permission/phone/private-data reader. Existing app is returned via reorder-to-front only at returned step.'), indent=2))
        return 0
    if not all((args.serial,args.avd,args.source,args.apk,args.apk_sha256,args.output)):
        parser.error('Explicit serial/AVD/source/APK/SHA/output required')
    if args.command == 'step' and args.step is None:
        parser.error('--step required')
    require(0 <= args.settle_seconds <= 10, 'Bounded settle time required')
    result = execute(args, Device(args.adb,args.serial,args.server_port))
    print(json.dumps(dict(status='CAPTURED_REQUIRES_INSPECTION' if args.command=='step' else 'PROVENANCE_ADMITTED', gpu_verdict='NOT_EVALUATED')))
    return 0


if __name__ == '__main__':
    try:
        raise SystemExit(main())
    except (ValueError, OSError, subprocess.SubprocessError, ET.ParseError) as error:
        print(type(error).__name__ + ': ' + str(error), file=sys.stderr)
        raise SystemExit(2)
