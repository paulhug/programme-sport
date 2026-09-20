"""Package reproducible sources, evidence and the actual APK after successful checks."""
from pathlib import Path
from zipfile import ZipFile, ZIP_DEFLATED
from datetime import datetime, timezone
import hashlib
import json
import shutil
import os
import subprocess
import io
import unittest
from audit_apk_security import audit
from audit_dependencies import validate_report, validate_tooling_report
from check_repository import private_path, scan_content, allowed_fixtures
import re
import xml.etree.ElementTree as E

ROOT = Path(__file__).resolve().parents[1]


def _gradle_version() -> tuple[str, str]:
    """Version lue dans la source de verite plutot que recopiee ici.

    Le nom et le code de version etaient des constantes de ce fichier, a
    rectifier a chaque cycle en plus de app-ui/build.gradle.kts. Une copie
    oubliee fait echouer la livraison sur un APK pourtant correct, ou pire la
    laisse passer.
    """
    text = (ROOT / 'app-ui' / 'build.gradle.kts').read_text(encoding='utf-8')
    name = re.search(r'versionName\s*=\s*"([^"]+)"', text)
    code = re.search(r'versionCode\s*=\s*(\d+)', text)
    if not name or not code:
        raise SystemExit('Version introuvable dans app-ui/build.gradle.kts')
    return name.group(1), code.group(1)


VERSION, VERSION_CODE = _gradle_version()
INTERNAL = os.environ.get('SPORT_INTERNAL_CHECKPOINT') == '1'
OUT = Path(os.environ.get('SPORT_DELIVERY_DIR', str(ROOT.parent / 'deliverables')))
OUT.mkdir(exist_ok=True)
evidence = ROOT / 'docs' / 'evidence'
evidence.mkdir(exist_ok=True)

build_result = json.loads((evidence / 'current-build/build-result.json').read_text())
required_tasks = {':engine-core:test', ':connectors:testDebugUnitTest', ':app-ui:testDebugUnitTest', ':app-ui:assemblePreview', ':app-ui:lintPreview', ':toolingInventory'}
if build_result['exit_code'] != 0 or not required_tasks.issubset(build_result['tasks']):
    raise SystemExit('The complete current build gate did not succeed')
if build_result.get('dependency_verification') != 'strict' or any(
    flag in build_result['tasks'] for flag in ['--tests', '--write-locks', '--write-verification-metadata', '-x']):
    raise SystemExit('A complete strict build without rewriting or filtering is required')
metadata = E.parse(ROOT / 'gradle/verification-metadata.xml').getroot()
if metadata.findtext('.//{*}verify-metadata') != 'true' or metadata.findall('.//{*}trust'):
    raise SystemExit('Dependency metadata must be verified without broad trusted-artifact exceptions')
dependencies = validate_report(ROOT, evidence / 'dependency-advisories/osv-results.json')
inventory = evidence / 'current-build/tooling-coordinates.tsv'
if build_result.get('tooling_inventory_sha256') != hashlib.sha256(inventory.read_bytes()).hexdigest():
    raise SystemExit('Tooling inventory differs from the completed build')
tooling_dependencies = validate_tooling_report(inventory, evidence / 'tooling-advisories/osv-results.json')
gate_log = io.StringIO()
gate_result = unittest.TextTestRunner(stream=gate_log, verbosity=2).run(
    unittest.defaultTestLoader.discover(str(ROOT / 'tools'), pattern='test_*.py'))
(evidence / 'security-gate-tests.txt').write_text(gate_log.getvalue())
if not gate_result.wasSuccessful() or gate_result.skipped:
    raise SystemExit('Security gate regression tests failed')
digest = hashlib.sha256()
for path in sorted(ROOT.rglob('*')):
    relative = path.relative_to(ROOT)
    if not path.is_file() or any(p in {'build', '.gradle', '.kotlin', '.git', 'docs'} for p in relative.parts):
        continue
    if path.name == 'local.properties': continue
    if path.suffix not in {'.kt', '.kts', '.xml', '.json', '.pro', '.lockfile', '.py', '.properties'}: continue
    digest.update(str(relative).encode() + b'\0' + path.read_bytes() + b'\0')
if build_result.get('source_sha256') != digest.hexdigest():
    raise SystemExit('Source code differs from the completed build')

results = []
for module, task in [('engine-core', 'test'), ('connectors', 'testDebugUnitTest'), ('app-ui', 'testDebugUnitTest')]:
    files = sorted((ROOT / module / 'build' / 'test-results' / task).glob('TEST-*.xml'))
    if not files:
        raise SystemExit(f'Missing executed test results: {module}')
    for file in files:
        node = E.parse(file).getroot()
        result = {k: node.get(k) for k in ['name', 'tests', 'failures', 'errors', 'skipped', 'time', 'timestamp']}
        if int(result['failures'] or 0) or int(result['errors'] or 0):
            raise SystemExit(f'Failing test suite: {file.name}')
        if int(result['skipped'] or 0):
            raise SystemExit(f'Skipped test suite: {file.name}')
        results.append(result)
        shutil.copy2(file, evidence / file.name)

apk = ROOT / 'app-ui/build/outputs/apk/preview/app-ui-preview.apk'
if not apk.is_file():
    raise SystemExit('No APK was built')
lint_file = ROOT / 'app-ui/build/reports/lint-results-preview.xml'
if not lint_file.is_file():
    raise SystemExit('Missing executed Android lint report')
lint_issues = E.parse(lint_file).getroot().findall('issue')
lint_errors = [issue for issue in lint_issues if issue.get('severity') in {'Error', 'Fatal'}]
if lint_errors:
    raise SystemExit('Android lint contains blocking issues')
shutil.copy2(lint_file, evidence / lint_file.name)
sdk = Path(os.environ['ANDROID_HOME']) / 'build-tools/36.0.0'
java = Path(os.environ['JAVA_HOME']) / 'bin/java'
signature = subprocess.check_output([str(java), '-jar', str(sdk / 'lib/apksigner.jar'), 'verify', '--verbose', '--print-certs', str(apk)], text=True)
manifest = subprocess.check_output([str(sdk / 'aapt2'), 'dump', 'badging', str(apk)], text=True)
expected_signing = json.loads((ROOT / 'docs/preview-signing.json').read_text())
if expected_signing['certificate_sha256'] not in signature:
    raise SystemExit('Preview certificate differs from the saved development identity')
if ("package: name='com.programmesport.adaptive.preview'" not in manifest
        or f"versionName='{VERSION}'" not in manifest
        or f"versionCode='{VERSION_CODE}'" not in manifest):
    raise SystemExit('Wrong APK variant or version')
security = audit(apk, sdk / 'aapt2')
(evidence / 'apk-security.json').write_text(json.dumps(security, ensure_ascii=False, indent=2) + '\n')
if not security['passed']:
    raise SystemExit('APK security gate failed: ' + ', '.join(c['check'] for c in security['checks'] if not c['passed']))
(evidence / 'apk-signature.txt').write_text(signature)
(evidence / 'apk-manifest.txt').write_text(manifest)
artifact = OUT / f'Programme-Sport-{VERSION}-essai2.apk'
if not INTERNAL:
    shutil.copy2(apk, artifact)
summary = {
    'version': VERSION,
    'packaged_at_utc': datetime.now(timezone.utc).isoformat(),
    'type': 'internal verified checkpoint' if INTERNAL else 'preview / essai 2 séparé',
    'apk_sent_to_user': False,
    'apk_prepared_for_delivery': not INTERNAL,
    'application_id': expected_signing['application_id'],
    'certificate_sha256': expected_signing['certificate_sha256'],
    'updates_previous_debug_installation': False,
    'updates_preview_0_4_2_installation': True,
    'source_sha256': digest.hexdigest(),
    'tests': results,
    'total_tests': sum(int(r['tests']) for r in results),
    'security_gate_tests': {'executed': gate_result.testsRun, 'failures': len(gate_result.failures), 'errors': len(gate_result.errors), 'skipped': len(gate_result.skipped)},
    'lint': {'errors': len(lint_errors), 'reported_issues': len(lint_issues)},
    'apk_sha256': hashlib.sha256(apk.read_bytes()).hexdigest(),
    'previous_live_long_route_response_m': 210354,
    'historical_live_probe_0_4_3': json.loads((evidence / 'recheck-0.4.3-public-200km/result.json').read_text()),
    'historical_live_overlay_probes_0_5_0': json.loads((evidence / 'ign-layers-050/layers.json').read_text()),
    'historical_live_public_viewport_0_5_0': json.loads((evidence / 'ign-layers-050/viewport.json').read_text()),
    'topo25_access': 'official external viewer, no private WMTS key embedded',
    'long_route_test_mode': 'replay of previously received provider geometry',
    'long_route_requested_m': 200000,
    'health_connect': {
        'sdk': 'androidx.health.connect:connect-client:1.1.0',
        'mode': 'optional foreground/background incremental reads with encrypted review before journal confirmation',
        'categories': ['exercise', 'weight', 'steps', 'sleep', 'resting_heart_rate', 'hrv_rmssd'],
        'window_days': [7, 14, 28],
        'physical_provider_validation': False,
        'background_sync': 'opt-in; separate runtime permission and feature check; approximate configurable windows',
        'work_manager': '2.11.2',
        'automatic_journal_confirmation': False,
        'incremental_raw_categories': True,
        'encrypted_durable_review': True,
        'keystore_physical_validation': False,
        'remote_deletions': 'explicit review, intact imported copies only; no reconstruction after token expiry',
        'checkpoint_in_journal_export': False,
        'app_origin_preference': 'Samsung for strong raw exercise/cardiac duplicates; scale weight excluded; exact Samsung coverage with provider-aggregated gaps for steps and sleep',
        'duplicate_audit': 'raw copies retained, retirement revision names preferred entity; explicit separate choices protected',
    },
    'data_protection': {
        'journal': 'SQLCipher Android 4.19.0, random key wrapped with Android Keystore AES-GCM',
        'portable_backup': 'PSBACKUP v1, AES-256-GCM, PBKDF2-HMAC-SHA256 600000 iterations',
        'csv_and_gpx': 'explicit plaintext exports; CSV requires confirmation',
        'legacy_json_import': True,
        'native_migration_evidence': 'docs/evidence/encryption-0.21.0/',
    },
    'apk_security': security,
    'dependency_advisories': {k: dependencies[k] for k in ['checked_at', 'coordinates', 'status', 'findings', 'lock_sha256']},
    'physical_galaxy_s25_plus_validation': False,
    'tooling_advisories': {k: tooling_dependencies[k] for k in ['checked_at', 'coordinates', 'status', 'findings', 'inventory_sha256']},
    'historical_audit_0_27_1': {'report': 'docs/AUDIT-SECURITE-0.27.1.md', 'tooling_advisory_coordinates_at_that_date': 7},
    'coach_cycle_0_29': {'lots': 10, 'separate_series': True, 'goal_revision_limit': 100,
        'offline_drafts': 'restricted grammar; reviewed atomic creation; no generative dependency',
        'preference_expiry_hours': 24, 'time_budget': 'whole prescriptions, estimated minutes excluding transitions',
        'async_computation': 'Today/Coach/selected analysis/quality; stale results discarded',
        'new_schema': False, 'previous_checkpoint_version': '0.28.0 / code37',
        'physical_current_beta_tested': False},
    'v1_9_1_complete': False,
    'release_go': False,
    'user_reported_physical_checks_0_22': ['encrypted export and restore', 'app lock and unlock', 'screenshot protection while app lock enabled'],
    'play_protect': {'historical_0_22_scan': 'incomplete, network message', 'historical_user_pass': {'version_context': '0.23.0', 'scan_passed': True, 'evidence': 'user statement, no new APK diagnostic'}, 'latest_user_report': {'version_context': '0.27.0', 'scan_passed': True, 'status': 'passed according to user; application seems functional', 'evidence': 'user report in audit request, 2026-09-17'}, 'cooper_sound_user_reported_passed': True, 'current_internal_apk_verdict_verified': False},
}
(evidence / 'verification.json').write_text(json.dumps(summary, ensure_ascii=False, indent=2))
for file in (ROOT / 'app-ui/build/screenshots').glob('*.png'):
    shutil.copy2(file, evidence / file.name)
if '{{VERIFICATION_RESULT}}' in (ROOT / 'docs/BILAN.md').read_text() or '{{VERIFICATION_RESULT}}' in (ROOT / 'docs/RECETTE.md').read_text():
    raise SystemExit('Verification report has not been completed')
report = OUT / f'Bilan-Programme-Sport-{VERSION}.md'
shutil.copy2(ROOT / 'docs/BILAN.md', report)
archive_pending = OUT / 'Programme-Sport-sources.pending.zip'
fixture_allowlist = allowed_fixtures()
with ZipFile(archive_pending, 'w', ZIP_DEFLATED) as archive:
    for file in sorted(ROOT.rglob('*')):
        if not file.is_file() or any(p in {'.gradle', '.kotlin', 'build', '.git', '__pycache__', '.rsync-tmp'} for p in file.parts):
            continue
        if '.openai-download' in file.name or file.name in {'local.properties'} or file.suffix in {'.jks', '.keystore', '.pyc'}:
            continue
        relative = file.relative_to(ROOT).as_posix()
        if private_path(relative):
            continue
        if scan_content(file.read_bytes(), relative, fixture_allowlist):
            raise SystemExit('Source archive blocked by credential audit; inspect privately: ' + relative)
        archive.write(file, Path(ROOT.name) / file.relative_to(ROOT))
with ZipFile(archive_pending) as completed_archive:
    if completed_archive.testzip() is not None:
        raise SystemExit('Source archive failed its CRC check')
archive_pending.replace(OUT / 'Programme-Sport-sources.zip')
(OUT / 'SHA256SUMS.txt').write_text('\n'.join(
    hashlib.sha256(file.read_bytes()).hexdigest() + '  ' + file.name
    for file in ([artifact] if not INTERNAL else []) + [OUT / 'Programme-Sport-sources.zip', report]
) + '\n')
print(json.dumps(summary, ensure_ascii=False, indent=2))
