#!/usr/bin/env python3
"""Apply the APK's reviewed manifest policy before packaging; never build an APK.

The manifest MUST be processPreviewMainManifest's merged output. This proof does
not establish packaged resource binding, signing, Samsung SDK inclusion or Galaxy behavior.
"""
import argparse
import hashlib
import json
from pathlib import Path
import xml.etree.ElementTree as ET

from audit_apk_security import manifest_checks

ANDROID = '{http://schemas.android.com/apk/res/android}'

def tree(element):
    attrs = {key.removeprefix(ANDROID): value for key, value in element.attrib.items()}
    if attrs.get('protectionLevel') == 'signature':
        attrs['protectionLevel'] = '0x2'
    return {'tag': element.tag, 'attrs': attrs, 'children': [tree(child) for child in element]}

def audit(manifest, resources):
    node = tree(ET.parse(manifest).getroot())
    checks = manifest_checks(node)
    attrs = next(n for n in node['children'] if n['tag'] == 'application')['attrs']
    def check(name, passed, observed):
        checks.append({'check': name, 'passed': bool(passed), 'observed': observed})
    for attribute, filename in [('networkSecurityConfig', 'network_security_config'), ('dataExtractionRules', 'data_extraction_rules')]:
        check(attribute + '_source_bound', attrs.get(attribute) == '@xml/' + filename, attrs.get(attribute))
    network = tree(ET.parse(resources / 'network_security_config.xml').getroot())
    expected = {'tag': 'network-security-config', 'attrs': {}, 'children': [
        {'tag': 'base-config', 'attrs': {'cleartextTrafficPermitted': 'false'}, 'children': [
            {'tag': 'trust-anchors', 'attrs': {}, 'children': [
                {'tag': 'certificates', 'attrs': {'src': 'system'}, 'children': []}]}]}]}
    check('tls_system_roots_only_no_debug_override', network == expected, network)
    extraction = tree(ET.parse(resources / 'data_extraction_rules.xml').getroot())
    groups = {g['tag']: g for g in extraction['children']}
    required = {'root', 'database', 'sharedpref', 'file'}
    excluded = {name: {c['attrs'].get('domain') for c in g['children'] if c['tag'] == 'exclude' and c['attrs'].get('path') == '.'} for name, g in groups.items()}
    check('cloud_and_device_copy_excluded', set(groups) == {'cloud-backup', 'device-transfer'} and all(
        excluded.get(name, set()) >= required and not any(c['tag'] == 'include' for c in groups[name]['children'])
        for name in ['cloud-backup', 'device-transfer']), {k: sorted(v) for k, v in excluded.items()})
    return {'scope': 'merged-preview-manifest-and-source-security-resources',
            'manifest_sha256': hashlib.sha256(manifest.read_bytes()).hexdigest(),
            'passed': all(c['passed'] for c in checks), 'checks': checks,
            'limits': ['No APK compiled XML/resource binding or signature proof',
                       'Optional private Samsung AAR absent unless separately supplied and checked',
                       'No SQLCipher JNI, Keystore, permission revocation or Galaxy proof']}

if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('manifest', type=Path)
    parser.add_argument('--resources', type=Path, default=Path(__file__).resolve().parents[1] / 'app-ui/src/main/res/xml')
    parser.add_argument('--output', type=Path, required=True)
    args = parser.parse_args()
    report = audit(args.manifest, args.resources)
    args.output.parent.mkdir(parents=True, exist_ok=True)
    args.output.write_text(json.dumps(report, ensure_ascii=False, indent=2) + '\n')
    print(json.dumps({'passed': report['passed'], 'checks': len(report['checks']), 'failed': [c['check'] for c in report['checks'] if not c['passed']]}))
    raise SystemExit(not report['passed'])
