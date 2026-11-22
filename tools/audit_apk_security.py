#!/usr/bin/env python3
"""Fail closed on the distributed APK's manifest, network policy and packaged keys.

This is a regression gate for a reviewed attack surface, not a penetration test.
Run: python tools/audit_apk_security.py APK --output report.json
"""
import argparse
import hashlib
import json
import os
from pathlib import Path
import re
import subprocess
import struct
from zipfile import ZipFile


def zip_layout(apk):
    """Check standard headers and unambiguous paths without extracting any file."""
    try:
        with ZipFile(apk) as archive, apk.open('rb') as raw:
            entries = archive.infolist()
            names = [n.filename for n in entries]
            if not entries or raw.read(4) != b'PK\x03\x04' or min(n.header_offset for n in entries) != 0:
                return False, 'Missing standard first local ZIP header'
            if len(names) != len(set(names)):
                return False, 'Duplicate entry names'
            if sum(n.file_size for n in entries) > 512 * 1024 * 1024:
                return False, 'Uncompressed content exceeds 512 MiB audit bound'
            for entry in entries:
                name = entry.filename
                if (name != entry.orig_filename or name.startswith('/') or '\\' in name or
                    '..' in name.split('/') or any(ord(c) < 32 for c in name)):
                    return False, 'Unsafe entry path'
                raw.seek(entry.header_offset)
                header = raw.read(30)
                if len(header) != 30:
                    return False, 'Truncated local header'
                signature, version, flags, method, time, date, crc, compressed, size, nlen, xlen = struct.unpack('<4s5H3I2H', header)
                local_name = raw.read(nlen).decode('utf-8' if flags & 0x800 else 'cp437')
                if (signature != b'PK\x03\x04' or local_name != name or flags != entry.flag_bits or
                    method != entry.compress_type or flags & 1):
                    return False, 'Inconsistent or encrypted local entry'
                if not flags & 8 and (crc, compressed, size) != (entry.CRC, entry.compress_size, entry.file_size):
                    return False, 'Local sizes/CRC differ from central directory'
            # The APK signing block is allowed before the central directory, never after EOCD.
            if archive.start_dir + sum(46 + len(n.filename.encode('utf-8' if n.flag_bits & 0x800 else 'cp437')) + len(n.extra) + len(n.comment) for n in entries) + 22 + len(archive.comment) != apk.stat().st_size:
                return False, 'Unexpected trailing data or central directory layout'
            if archive.testzip() is not None:
                return False, 'Entry CRC failed'
            return True, {'entries': len(entries), 'standard_local_headers': True, 'crc_verified': True}
    except Exception as error:
        return False, type(error).__name__


def xml_tree(aapt, apk, filename):
    text = subprocess.check_output(
        [str(aapt), 'dump', 'xmltree', str(apk), '--file', filename], text=True)
    roots, stack = [], []
    for line in text.splitlines():
        match = re.match(r'^(\s*)E: ([\w-]+)', line)
        if match:
            depth = len(match[1])
            while stack and stack[-1][0] >= depth:
                stack.pop()
            node = {'tag': match[2], 'attrs': {}, 'children': []}
            (stack[-1][1]['children'] if stack else roots).append(node)
            stack.append((depth, node))
        elif stack and 'A: ' in line:
            match = re.match(r'^\s*A: (?:http://schemas.android.com/apk/res/android:)?([\w-]+)(?:\([^)]*\))?=(.*)$', line)
            if match:
                value = match[2].strip()
                quoted = re.match(r'^"([^"]*)"', value)
                stack[-1][1]['attrs'][match[1]] = quoted[1] if quoted else value
    if len(roots) != 1:
        raise ValueError('Cannot inspect compiled XML: ' + filename)
    return roots[0]


def manifest_checks(manifest):
    checks = []
    def check(name, passed, observed):
        checks.append({'check': name, 'passed': bool(passed), 'observed': observed})

    sdk = next(n for n in manifest['children'] if n['tag'] == 'uses-sdk')['attrs']
    def sdk_number(value):
        return int(value, 16 if value.startswith('0x') else 10)
    check('android14_minimum_recent_target_no_maximum', sdk_number(sdk.get('minSdkVersion', '0')) == 34 and sdk_number(sdk.get('targetSdkVersion', '0')) == 37 and 'maxSdkVersion' not in sdk, sdk)
    application = next(n for n in manifest['children'] if n['tag'] == 'application')
    attrs = application['attrs']
    check('distributed_variant', manifest['attrs'].get('package') == 'com.programmesport.adaptive.preview', manifest['attrs'].get('package'))
    for name in ['debuggable', 'testOnly']:
        check(name + '_disabled', attrs.get(name, 'false') == 'false', attrs.get(name, 'false (Android default)'))
    for name in ['allowBackup', 'usesCleartextTraffic', 'fullBackupContent']:
        check(name + '_disabled', attrs.get(name) == 'false', attrs.get(name))
    profileable = [n['attrs'] for n in application['children'] if n['tag'] == 'profileable']
    check('shell_profiling_disabled', all(n.get('shell', 'false') == 'false' for n in profileable), profileable)
    own_permission = 'com.programmesport.adaptive.preview.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION'
    allowed_permissions = {'android.permission.INTERNET', 'android.permission.USE_BIOMETRIC', own_permission,
        # Outdoor haptics: normal permission already present in the reviewed manifest.
        'android.permission.VIBRATE',
        # Existing Gemini Nano client: genai-prompt:1.0.0-beta5 binds the on-device AICore service.
        'com.google.android.apps.aicore.service.BIND_SERVICE',
        'android.permission.WAKE_LOCK', 'android.permission.ACCESS_NETWORK_STATE',
        'android.permission.RECEIVE_BOOT_COMPLETED',
        'android.permission.FOREGROUND_SERVICE', 'android.permission.FOREGROUND_SERVICE_SPECIAL_USE',
        'android.permission.FOREGROUND_SERVICE_LOCATION',
        'android.permission.POST_NOTIFICATIONS',
        'android.permission.ACCESS_FINE_LOCATION', 'android.permission.ACCESS_COARSE_LOCATION',
        'android.permission.health.READ_HEALTH_DATA_IN_BACKGROUND'} | {
        'android.permission.health.READ_' + name for name in [
            'EXERCISE', 'WEIGHT', 'STEPS', 'SLEEP',
            'RESTING_HEART_RATE', 'HEART_RATE_VARIABILITY', 'ACTIVE_CALORIES_BURNED',
            'BASAL_METABOLIC_RATE', 'BLOOD_PRESSURE', 'BODY_FAT',
            'BODY_TEMPERATURE', 'BODY_WATER_MASS', 'BONE_MASS',
            'DISTANCE', 'ELEVATION_GAINED', 'FLOORS_CLIMBED', 'HEART_RATE',
            'HEIGHT', 'HYDRATION', 'LEAN_BODY_MASS', 'MINDFULNESS', 'NUTRITION',
            'OXYGEN_SATURATION', 'POWER', 'RESPIRATORY_RATE',
            'SKIN_TEMPERATURE', 'SPEED', 'TOTAL_CALORIES_BURNED', 'VO2_MAX', 'HEALTH_DATA_HISTORY']}
    permissions = [n['attrs'].get('name') for n in manifest['children'] if n['tag'].startswith('uses-permission')]
    check('permissions_allowlist', set(permissions) == allowed_permissions, permissions)
    check('outdoor_no_background_permission_or_wifi', not set(permissions) & {
        'android.permission.ACCESS_BACKGROUND_LOCATION', 'android.permission.ACCESS_WIFI_STATE'}, permissions)
    custom = [n['attrs'] for n in manifest['children'] if n['tag'] == 'permission']
    check('internal_receiver_signature_permission', len(custom) == 1 and custom[0].get('name') == own_permission and int(custom[0].get('protectionLevel', '0'), 16) == 2, custom)
    # API 34+ uses framework Health Connect. The legacy SDK callback is removed.
    expected = {
        'com.programmesport.adaptive.MainActivity': ('activity', None),
        'com.programmesport.adaptive.ViewHealthPermissionsActivity': ('activity-alias', 'android.permission.START_VIEW_PERMISSION_USAGE'),
        'androidx.profileinstaller.ProfileInstallReceiver': ('receiver', 'android.permission.DUMP'),
        'androidx.work.impl.background.systemjob.SystemJobService': ('service', 'android.permission.BIND_JOB_SERVICE'),
        # C-15, received in 60955d21: these two launcher widgets only.
        'com.programmesport.adaptive.GlanceSmallWidget': ('receiver', None),
        'com.programmesport.adaptive.GlanceWideWidget': ('receiver', None),
    }
    components = [n for n in application['children'] if n['tag'] in {'activity', 'activity-alias', 'service', 'receiver', 'provider'}]
    exported, ambiguous = {}, []
    for node in components:
        a = node['attrs']
        name = a.get('name')
        if a.get('exported') == 'true':
            exported[name] = (node['tag'], a.get('permission'))
        elif a.get('exported') != 'false':
            ambiguous.append(name)
    check('reviewed_exported_components_only', exported == expected and not ambiguous, {'exported': exported, 'implicit_export': ambiguous})
    # Do not turn the reviewed widget names into admission for other entry points.
    widget_names = {'com.programmesport.adaptive.GlanceSmallWidget',
                    'com.programmesport.adaptive.GlanceWideWidget'}
    widgets = [n for n in components if n['attrs'].get('name') in widget_names]
    widget_filter = {'tag': 'intent-filter', 'attrs': {}, 'children': [
        {'tag': 'action', 'attrs': {'name': 'android.appwidget.action.APPWIDGET_UPDATE'}, 'children': []}]}
    check('glance_widgets_exact_update_intent_only', len(widgets) == 2 and
          {n['attrs'].get('name') for n in widgets} == widget_names and all(
              n['tag'] == 'receiver' and n['attrs'].get('exported') == 'true' and
              n['attrs'].get('permission') is None and
              [f for f in n['children'] if f['tag'] == 'intent-filter'] == [widget_filter]
              for n in widgets), widgets)
    # This is a single reviewed timer/controller, never a blanket FGS exemption.
    active = [n for n in components if n['attrs'].get('name') == 'com.programmesport.adaptive.ActiveSessionService']
    check('active_session_service_private_special_use_only', len(active) == 1 and
          active[0]['tag'] == 'service' and active[0]['attrs'].get('exported') == 'false' and
          active[0]['attrs'].get('stopWithTask') == 'false' and
          active[0]['attrs'].get('foregroundServiceType') in {'specialUse', '0x40000000'},
          [n['attrs'] for n in active])
    subtype = [p['attrs'] for n in active for p in n['children'] if p['tag'] == 'property']
    check('active_session_special_use_explanation_exact', subtype == [{
        'name': 'android.app.PROPERTY_SPECIAL_USE_FGS_SUBTYPE',
        'value': 'User-started active training session timer with immediate pause/resume controls; no sensor collection, location or automatic result recording.'}], subtype)
    foreground = [n['attrs'].get('name') for n in components if n['attrs'].get('foregroundServiceType')]
    check('no_unreviewed_foreground_service_type', sorted(foreground) == sorted([
        'com.programmesport.adaptive.ActiveSessionService', 'com.programmesport.adaptive.OutdoorRecordingService',
        'com.programmesport.adaptive.AssistantTurnService']), foreground)
    # Validé par le propriétaire le 19/11 : un tour de l'Assistant en cours finit en arrière-plan, au plus le délai d'un shortService.
    turn = [n for n in components if n['attrs'].get('name') == 'com.programmesport.adaptive.AssistantTurnService']
    check('assistant_turn_private_short_service_only', len(turn) == 1 and turn[0]['tag'] == 'service' and
          turn[0]['attrs'].get('exported') == 'false' and turn[0]['attrs'].get('stopWithTask') is None and
          turn[0]['attrs'].get('foregroundServiceType') in {'shortService', '0x800', '0x00000800'} and not turn[0]['children'],
          [n['attrs'] for n in turn])
    recording = [n for n in components if n['attrs'].get('name') == 'com.programmesport.adaptive.OutdoorRecordingService']
    check('outdoor_recording_private_location_only', len(recording) == 1 and recording[0]['tag'] == 'service' and
          recording[0]['attrs'].get('exported') == 'false' and recording[0]['attrs'].get('stopWithTask') == 'false' and
          recording[0]['attrs'].get('foregroundServiceType') in {'location', '0x8', '0x00000008'},
          [n['attrs'] for n in recording])
    legacy = [n['attrs'] for n in components if n['attrs'].get('name') == 'androidx.health.platform.client.impl.sdkservice.HealthDataSdkService']
    check('legacy_health_callback_absent', not legacy, legacy)
    unused_work = [n['attrs'].get('name') for n in components if n['attrs'].get('name') in {
        'androidx.work.impl.foreground.SystemForegroundService', 'androidx.work.impl.diagnostics.DiagnosticsReceiver'}]
    check('unused_work_foreground_and_diagnostics_absent', not unused_work, unused_work)
    work_receivers = [n['attrs'] for n in components if n['tag'] == 'receiver' and n['attrs'].get('name', '').startswith('androidx.work.')]
    check('work_receivers_private_after_unlock_only', len(work_receivers) == 2 and all(
        n.get('exported') == 'false' and n.get('directBootAware') == 'false' for n in work_receivers), work_receivers)
    privacy = [n['attrs'] for n in components if n['attrs'].get('name') == 'com.programmesport.adaptive.HealthPrivacyActivity']
    alias = [n['attrs'] for n in components if n['attrs'].get('name') == 'com.programmesport.adaptive.ViewHealthPermissionsActivity']
    check('privacy_only_via_protected_alias', len(privacy) == 1 and privacy[0].get('exported') == 'false' and len(alias) == 1 and alias[0].get('targetActivity') == privacy[0].get('name'), {'target': privacy, 'alias': alias})
    # Owner decision 20/11/2026: GPX import through Android "Share" only. One exact filter on MainActivity is
    # admitted: action SEND, category DEFAULT, data restricted to GPX/XML mime types. No VIEW, scheme, host or path.
    def gpx_share(node, f):
        if node['attrs'].get('name') != 'com.programmesport.adaptive.MainActivity': return False
        kids = f['children']
        actions = [k['attrs'] for k in kids if k['tag'] == 'action']
        cats = [k['attrs'] for k in kids if k['tag'] == 'category']
        data = [k['attrs'] for k in kids if k['tag'] == 'data']
        return (actions == [{'name': 'android.intent.action.SEND'}] and cats == [{'name': 'android.intent.category.DEFAULT'}] and
                data and all(set(d) == {'mimeType'} and d['mimeType'] in GPX_SHARE_MIME_TYPES for d in data) and
                len(kids) == len(actions) + len(cats) + len(data))
    shares = [(node, f) for node in components for f in node['children'] if f['tag'] == 'intent-filter' and gpx_share(node, f)]
    check('gpx_share_filter_exact', len(shares) <= 1, [n['attrs'].get('name') for n, _ in shares])
    intents = [child['attrs'] for node in components for f in node['children'] if f['tag'] == 'intent-filter' and not gpx_share(node, f)
               for child in f['children'] if child['tag'] == 'data']
    check('no_deep_link_or_file_intent_entry', not intents, intents)
    return checks


GPX_SHARE_MIME_TYPES = {'application/gpx+xml', 'application/gpx', 'application/xml', 'text/xml', 'application/octet-stream'}


def audit(apk, aapt):
    manifest = xml_tree(aapt, apk, 'AndroidManifest.xml')
    checks = manifest_checks(manifest)
    def check(name, passed, observed):
        checks.append({'check': name, 'passed': bool(passed), 'observed': observed})
    attrs = next(n for n in manifest['children'] if n['tag'] == 'application')['attrs']
    resources = subprocess.check_output([str(aapt), 'dump', 'resources', str(apk)], text=True)
    xml_resources, current = {}, None
    for line in resources.splitlines():
        found = re.match(r'\s*resource (0x[0-9a-f]+) xml/([\w_]+)\s*$', line)
        if found:
            current = found[2]
            xml_resources[current] = {'id': found[1], 'files': []}
        elif line.strip().startswith(('resource ', 'type ')):
            current = None
        elif current:
            file = re.search(r'\(file\) (\S+) type=XML', line)
            if file:
                xml_resources[current]['files'].append(file[1])
    def bound_xml(attribute, name):
        found = xml_resources.get(name)
        return bool(found) and len(found['files']) == 1 and attrs.get(attribute) == '@' + found['id']
    def resource_tree(name):
        found = xml_resources.get(name)
        if not found or len(found['files']) != 1:
            raise ValueError('Missing or ambiguous compiled security resource: ' + name)
        # Non-debuggable APKs shorten resource paths. Follow the compiled table.
        return xml_tree(aapt, apk, found['files'][0])
    check('explicit_network_config', bound_xml('networkSecurityConfig', 'network_security_config'), attrs.get('networkSecurityConfig'))
    check('extraction_rules_bound', bound_xml('dataExtractionRules', 'data_extraction_rules'), attrs.get('dataExtractionRules'))
    network = resource_tree('network_security_config')
    bases = network['children']
    correct_base = len(bases) == 1 and bases[0]['tag'] == 'base-config' and bases[0]['attrs'].get('cleartextTrafficPermitted') == 'false'
    anchors = bases[0]['children'] if correct_base else []
    certs = anchors[0]['children'] if len(anchors) == 1 and anchors[0]['tag'] == 'trust-anchors' else []
    system_only = len(certs) == 1 and certs[0]['tag'] == 'certificates' and certs[0]['attrs'].get('src') == 'system'
    check('tls_system_roots_only_no_debug_override', correct_base and system_only, network)
    extraction = resource_tree('data_extraction_rules')
    required_domains = {'root', 'database', 'sharedpref', 'file'}
    excluded = {}
    for group in extraction['children']:
        excluded[group['tag']] = sorted(n['attrs'].get('domain') for n in group['children'] if n['tag'] == 'exclude' and n['attrs'].get('path') == '.')
    check('cloud_and_device_copy_excluded', all(set(excluded.get(k, [])) >= required_domains for k in ['cloud-backup', 'device-transfer']), excluded)
    with ZipFile(apk) as archive:
        key_files = [n for n in archive.namelist() if Path(n).suffix.lower() in {'.jks', '.keystore', '.p12', '.pfx', '.pem', '.key'} or Path(n).name in {'id_rsa', 'id_ed25519'}]
    check('no_packaged_private_key_file', not key_files, key_files)
    valid_zip, zip_details = zip_layout(apk)
    check('standard_apk_zip_headers_and_integrity', valid_zip, zip_details)
    return {'apk_sha256': hashlib.sha256(apk.read_bytes()).hexdigest(), 'passed': all(c['passed'] for c in checks), 'checks': checks,
            'limits': ['Static regression checks, not an independent penetration test or Play Protect verdict', 'Android platform and network services remain external trust boundaries', 'Framework Health Connect behavior still requires physical device testing']}


if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('apk', type=Path)
    parser.add_argument('--output', required=True, type=Path)
    parser.add_argument('--aapt2', type=Path)
    args = parser.parse_args()
    aapt = args.aapt2 or Path(os.environ['ANDROID_HOME']) / 'build-tools/36.0.0/aapt2'
    report = audit(args.apk, aapt)
    args.output.parent.mkdir(parents=True, exist_ok=True)
    args.output.write_text(json.dumps(report, ensure_ascii=False, indent=2) + '\n')
    print(json.dumps({'passed': report['passed'], 'checks': len(report['checks']),
                      'failed': [c['check'] for c in report['checks'] if not c['passed']],
                      'failed_details': [c for c in report['checks'] if not c['passed']]}))
    raise SystemExit(0 if report['passed'] else 1)
