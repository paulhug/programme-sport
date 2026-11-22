"""Read-only D20 KeyInfo v2 and C14/C18/CW076 packaging supplement. Never calls ADB or reads keys.

Run after the existing complete artifact / upgrade admission. A PASS means the
four selectors are packaged in the exact APK pair, never that any test has run
on a device. This mandatory supplement does not replace complete D20 admission.
"""
import argparse
from collections import Counter
import hashlib
import importlib.util
import json
from pathlib import Path
import re
import sys
from zipfile import ZipFile

PREFIX = 'com.programmesport.adaptive.'
SUITE = PREFIX + 'NativeKeystoreSecurityDeviceTest'
POLICY = PREFIX + 'NativeKeystoreSecurityPolicy'
METHOD = 'reportsExistingFactoryKeySecurityWithoutCreatingOrExportingKeys'
CONTRACT = 'existing-production-keyinfo-v2'
REQUIRED = (SUITE, POLICY, POLICY + '$Detail', POLICY + '$Level')
# Exact source contracts: 0d563e4055e755179016c2ff5bf0a2ca6112f095.
# A setup guard belongs to an actual @Before method, never just another named method.
COLLECTORS = (
    (PREFIX + 'NativeDigitalBodyC14DeviceTest', 'syntheticBodySceneLayerAndRegionMonotonicReceipt',
     None, 'nativeD20BodyC14Fixture', 'synthetic-memory-body-c14-v1', 'nativeBodyC14RunId', 'nativeBodyC14Receipt'),
    (PREFIX + 'NativeChaptersPerformanceDeviceTest',
     'collectFiveYearBookAndThreeHundredSignatureGalleryWithoutClaimingQualification',
     'admitOnlyTheExplicitD20Collection', 'nativeChaptersPerformanceFixture', 'c18-v1',
     'nativeChaptersPerformanceRun', 'native_chapters_c18'),
    (PREFIX + 'NativeCw076StyleCaptureDeviceTest',
     'collectThirtyTwoPublicSiteZoomAndThemeFramesForClaudeReview',
     'requireExplicitReadOnlyCollection', 'nativeCw076Capture', 'cw076-v1',
     'nativeCw076Run', 'native_cw076_collection'),
)
ALL_REQUIRED = REQUIRED + tuple(row[0] for row in COLLECTORS)


def require(value, reason):
    if not value:
        raise ValueError(reason)


def digest(path):
    with path.open('rb') as stream:
        return hashlib.file_digest(stream, 'sha256').hexdigest()


def descriptor(name):
    return 'L' + name.replace('.', '/') + ';'


def defined_once(code, name):
    declarations = re.findall(r'^\.class\s+[^\n]*\s+(L[^\s]+;)\s*$', code, re.M)
    require(declarations == [descriptor(name)], 'KEYINFO_CLASS_DEFINITION_MISSING_OR_AMBIGUOUS')


def method_body(code, name, signature):
    matches = re.findall(r'^\.method[^\n]*\s+' + re.escape(name + signature) +
                         r'\s*\n(.*?)^\.end method\s*$', code, re.M | re.S)
    require(len(matches) == 1, 'KEYINFO_METHOD_MISSING_OR_AMBIGUOUS')
    return matches[0]


def verify_keyinfo_code(counts, codes, constants):
    require(all(counts.get(descriptor(name), 0) == 1 for name in REQUIRED),
            'KEYINFO_V2_CLASS_DEFINITIONS_ABSENT_OR_DUPLICATED')
    for name in REQUIRED:
        defined_once(codes[name], name)
    fields = constants(codes[POLICY], POLICY)
    expected = {'SUITE': SUITE, 'METHOD': METHOD, 'OPT_IN': 'nativeD20KeystoreSecurityFixture',
                'CONTRACT': CONTRACT, 'RUN_ARGUMENT': 'nativeKeystoreSecurityRun'}
    require(all(fields.get(k) == v for k, v in expected.items()), 'KEYINFO_V2_POLICY_CONSTANTS_DIFFER')
    body = method_body(codes[SUITE], METHOD, '()V')
    require(re.search(r'^\s*\.annotation runtime Lorg/junit/Test;\s*$', body, re.M),
            'KEYINFO_METHOD_NOT_JUNIT_TEST')
    require(re.search(r'^\s*invoke-static(?:/range)?\s+\{[^}\n]*\},\s+'
                      r'Lcom/programmesport/adaptive/NativeD20FixtureKt;->'
                      r'(?:requireNativeD20Fixture\(Z\)V|'
                      r'requireNativeD20Fixture\$default\(ZILjava/lang/Object;\)V)\s*$', body, re.M),
            'KEYINFO_NATIVE_D20_GUARD_MISSING')
    for literal in ('native_keystore_security', CONTRACT, 'observation_completed', 'levels', 'details'):
        require(re.search(r'const-string(?:/jumbo)?[^\n]*' + re.escape(json.dumps(literal)), body),
                'KEYINFO_V2_RECEIPT_FIELD_MISSING')
    for name in ('SECURITY_LEVEL_TRUSTED_ENVIRONMENT', 'SECURITY_LEVEL_STRONGBOX',
                 'SECURITY_LEVEL_UNKNOWN_SECURE', 'SECURITY_LEVEL_SOFTWARE',
                 'SECURITY_LEVEL_UNKNOWN', 'LEGACY_INSIDE_SECURE_HARDWARE_TRUE',
                 'LEGACY_INSIDE_SECURE_HARDWARE_FALSE', 'ALIAS_ABSENT', 'KEYINFO_ALIAS_MISMATCH'):
        require(re.search(r'^\.field[^\n]*\s+' + name + r':' + re.escape(descriptor(POLICY + '$Detail')),
                          codes[POLICY + '$Detail'], re.M), 'KEYINFO_V2_DETAIL_ENUM_INCOMPLETE')


def verify_native_collectors(counts, codes):
    """Inspect definitions and callable annotated methods, not DEX string references."""
    require(all(counts.get(descriptor(row[0]), 0) == 1 for row in COLLECTORS),
            'NATIVE_COLLECTOR_CLASS_DEFINITIONS_ABSENT_OR_DUPLICATED')
    selectors = []
    for name, method, setup, opt_in, contract, run, receipt in COLLECTORS:
        code = codes[name]
        declarations = re.findall(r'^\.class\s+[^\n]*\s+(L[^\s]+;)\s*$', code, re.M)
        require(declarations == [descriptor(name)], 'NATIVE_COLLECTOR_WRONG_CLASS_DEFINITION')
        def annotated_body(method_name, annotation):
            matches = re.findall(r'^\.method[^\n]*\s+' + re.escape(method_name + '()V') +
                                 r'\s*\n(.*?)^\.end method\s*$', code, re.M | re.S)
            require(len(matches) == 1, 'NATIVE_COLLECTOR_METHOD_MISSING_OR_AMBIGUOUS')
            header = re.findall(r'^\.method([^\n]*)\s+' + re.escape(method_name + '()V') + r'\s*$', code, re.M)
            require(len(header) == 1 and 'public' in header[0].split()
                    and not set(header[0].split()) & {'static', 'abstract', 'native'},
                    'NATIVE_COLLECTOR_METHOD_NOT_CALLABLE_BY_JUNIT')
            body = matches[0]
            require(re.search(r'^\s*\.annotation runtime Lorg/junit/' + annotation + r';\s*$', body, re.M),
                    'NATIVE_COLLECTOR_JUNIT_ANNOTATION_MISSING')
            return body
        body = annotated_body(method, 'Test')
        guarded = annotated_body(setup, 'Before') if setup else body
        require(re.search(r'^\s*invoke-static(?:/range)?\s+\{[^}\n]*\},\s+'
                          r'Lcom/programmesport/adaptive/NativeD20FixtureKt;->'
                          r'(?:requireNativeD20Fixture\(Z\)V|'
                          r'requireNativeD20Fixture\$default\(ZILjava/lang/Object;\)V)\s*$', guarded, re.M),
                'NATIVE_COLLECTOR_D20_GUARD_MISSING')
        for literal in (opt_in, contract, run):
            require(re.search(r'const-string(?:/jumbo)?[^\n]*' + re.escape(json.dumps(literal)), guarded),
                    'NATIVE_COLLECTOR_OPT_IN_OR_RUN_CONTRACT_MISSING')
        require(re.search(r'const-string(?:/jumbo)?[^\n]*' + re.escape(json.dumps(receipt)), body),
                'NATIVE_COLLECTOR_RECEIPT_MISSING')
        selectors.append(name + '#' + method)
    return selectors


def inspect_identity(module, inspector, path, role, source):
    passed, _ = inspector.audit.zip_layout(path)
    require(passed, 'APK_ZIP_LAYOUT_REFUSED')
    cert = module.signer(inspector._run([str(inspector.java), '-jar', str(inspector.signer),
                                         'verify', '--verbose', '--print-certs', str(path)]))
    require(cert == module.CERT_SHA256, 'EXISTING_SIGNER_DIFFERS')
    xml = inspector._analyze(path, 'manifest', 'print')
    name = PREFIX + ('BuildConfig' if role == 'app' else 'test.BuildConfig')
    fields = module.constants(inspector._analyze(path, 'dex', 'code', '--class', name), name)
    a = module.artifact(role, digest(path), cert, xml, fields)
    expected_package = module.APP if role == 'app' else module.TEST
    require(a.package == expected_package and a.application_id == expected_package,
            'EXACT_D20_PACKAGE_REQUIRED')
    require(a.build_type == 'd20' and a.isolated and a.private_recipe is True,
            'EXACT_D20_PROFILE_REQUIRED')
    require(a.source == source and fields.get('SOURCE_REVISION') == source,
            'EXACT_COMPILED_SOURCE_REQUIRED')
    require(fields.get('SAMSUNG_HEALTH_SDK') is True, 'OFFICIAL_SAMSUNG_PROFILE_REQUIRED')
    require(a.shared_uid is None, 'SHARED_UID_FORBIDDEN')
    if role == 'app':
        require(a.installed_kind == 'isolated-v1' and a.installed_source == source,
                'EXACT_D20_MANIFEST_STAMP_REQUIRED')
        require(a.allow_backup is False and a.debuggable is True and not a.instrumentation,
                'APP_ISOLATION_FLAGS_DIFFER')
    else:
        require(fields.get('D20_SOURCE_REVISION') == source, 'EXACT_RUNNER_SOURCE_REQUIRED')
        require(a.instrumentation == (('androidx.test.runner.AndroidJUnitRunner', module.APP),),
                'EXACT_D20_RUNNER_REQUIRED')
    return {'role': role, 'sha256': a.sha256, 'package': a.package, 'source': a.source,
            'build_type': a.build_type, 'certificate_sha256': cert}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--require-d50', action='store_true', help='Require the four D50 opening selectors in the actual runner DEX')
    parser.add_argument('--manifest', type=Path, required=True)
    parser.add_argument('--source', required=True)
    parser.add_argument('--output', type=Path, required=True, help='New evidence directory, outside the preserved pair')
    parser.add_argument('--repository', type=Path, required=True)
    parser.add_argument('--sdk', type=Path, default=Path(r'C:\Users\emman\AppData\Local\Android\Sdk'))
    parser.add_argument('--java', type=Path, default=Path(r'C:\Program Files\Eclipse Adoptium\jdk-21.0.12.101-hotspot\bin\java.exe'))
    parser.add_argument('--build-tools', default='37.0.0')
    args = parser.parse_args()
    require(re.fullmatch('[0-9a-f]{40}', args.source) and args.source != '0' * 40,
            'EXACT_SOURCE_REQUIRED')
    output = args.output.resolve()
    manifest_path = args.manifest.resolve(strict=True)
    require(not output.is_relative_to(manifest_path.parent), 'OUTPUT_MUST_NOT_MUTATE_PRESERVED_PAIR')
    output.mkdir(parents=True, exist_ok=False)
    result = {'classification': 'OFFLINE_KEYINFO_V2_AND_NATIVE_COLLECTORS_PACKAGING_ONLY', 'source': args.source,
              'keyinfo_v2_packaged': False, 'native_collectors_packaged': False,
              'physical_observation_acquired': False, 'performance_qualified': False, 'claude_style_visa': False,
              'installation_performed': False, 'device_tests_executed': 0,
              'replaces_full_artifact_or_upgrade_admission': False}
    before = {}
    error = None
    try:
        manifest = json.loads(manifest_path.read_text(encoding='utf-8-sig'))
        require(manifest['Source'] == args.source, 'MANIFEST_SOURCE_DIFFERS')
        entries = manifest['Artifacts']
        require(len(entries) == 2 and {x['Kind'] for x in entries} == {'D20 app', 'D20 AndroidTest'},
                'EXACT_APP_TEST_PAIR_REQUIRED')
        paths = {}
        for entry in entries:
            role = 'app' if entry['Kind'] == 'D20 app' else 'test'
            path = Path(entry['Path']).resolve(strict=True)
            require(not output.is_relative_to(path.parent), 'OUTPUT_MUST_NOT_MUTATE_PRESERVED_PAIR')
            paths[role] = path
            before[path] = digest(path)
            require(before[path] == entry['Sha256'].lower() and path.stat().st_size == entry['Bytes'],
                    'PRESERVED_APK_HASH_OR_LENGTH_DIFFERS')
        require(paths['app'] != paths['test'], 'DISTINCT_PAIR_REQUIRED')
        tool = args.repository.resolve(strict=True) / 'tools/native-durability/d20_upgrade.py'
        spec = importlib.util.spec_from_file_location('keyinfo_d20_inspector', tool)
        module = importlib.util.module_from_spec(spec)
        sys.modules[spec.name] = module
        spec.loader.exec_module(module)
        inspector = module.Inspector(args.sdk, args.java, args.build_tools)
        result['artifacts'] = [inspect_identity(module, inspector, paths[role], role, args.source)
                               for role in ('app', 'test')]
        counts = Counter()
        with ZipFile(paths['test']) as apk:
            for name in apk.namelist():
                if re.fullmatch(r'classes(?:\d+)?\.dex', name):
                    counts.update(inspector.dex.class_definitions(apk.read(name)))
        result['required_class_definition_counts'] = {name: counts.get(descriptor(name), 0) for name in ALL_REQUIRED}
        require(all(counts.get(descriptor(name), 0) == 1 for name in REQUIRED),
                'KEYINFO_V2_CLASS_DEFINITIONS_ABSENT_OR_DUPLICATED')
        require(all(counts.get(descriptor(row[0]), 0) == 1 for row in COLLECTORS),
                'NATIVE_COLLECTOR_CLASS_DEFINITIONS_ABSENT_OR_DUPLICATED')
        codes = {name: inspector._analyze(paths['test'], 'dex', 'code', '--class', name) for name in ALL_REQUIRED}
        verify_keyinfo_code(counts, codes, module.constants)
        selectors = verify_native_collectors(counts, codes)
        if args.require_d50:
            name = PREFIX + 'NativeMapDynamicPerformanceDeviceTest'
            methods = ('coldProcessReopenBaselineWithPixels', 'reopenAfterActualProcessDeathWithPixels',
                       'reopenAfterActualProcessDeathOfflineWithPixels', 'returnToSeenZoneInLiveAppWithPixelsBeforeThreeHundredMs')
            require(counts.get(descriptor(name), 0) == 1, 'D50_CLASS_DEFINITION_ABSENT_OR_DUPLICATED')
            code = inspector._analyze(paths['test'], 'dex', 'code', '--class', name)
            defined_once(code, name)
            for method in methods:
                body = method_body(code, method, '()V')
                require(re.search(r'^\.method public(?![^\n]*\b(?:static|native|abstract)\b)[^\n]*\s' + re.escape(method + '()V') + r'\s*$', code, re.M), 'D50_METHOD_NOT_CALLABLE')
                require(re.search(r'^\s*\.annotation runtime Lorg/junit/Test;\s*$', body, re.M), 'D50_JUNIT_ANNOTATION_MISSING')
            codes[name] = code
            result.update(d50_packaged=True, d50_selectors=[name + '#' + method for method in methods])
        for name, code in codes.items():
            (output / (name.rsplit('.', 1)[-1] + '.smali')).write_text(code, encoding='utf-8')
        result.update(keyinfo_v2_packaged=True, native_collectors_packaged=True,
                      native_collector_selectors=selectors, contract=CONTRACT, selector=SUITE + '#' + METHOD,
                      next='All four device selectors remain unexecuted; full D20 admission is still required.')
        if args.require_d50: result['next'] = 'All eight selectors remain unexecuted; full D20 admission is still required.'
    except Exception as failure:
        error = str(failure) if isinstance(failure, ValueError) else type(failure).__name__
    finally:
        unchanged = all(path.is_file() and digest(path) == value for path, value in before.items())
        result['inspected_apk_bytes_unchanged'] = unchanged
        if not unchanged:
            error = 'APK_CHANGED_DURING_INSPECTION'
        if error:
            result.update(keyinfo_v2_packaged=False, native_collectors_packaged=False, refusal=error)
        (output / 'keyinfo-v2-artifact-receipt.json').write_text(json.dumps(result, indent=2), encoding='utf-8')
        print(json.dumps(result, indent=2))
    return 2 if error else 0


if __name__ == '__main__':
    sys.exit(main())
