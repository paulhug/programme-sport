#!/usr/bin/env python3
"""Linux D20 QA packaging, never installation or final delivery.

The existing D20 key and both pinned baseline APKs must already be available to
this executor. No key download/copy/generation and no override of its certificate.
"""
from __future__ import annotations
import argparse
import hashlib
import json
import os
from pathlib import Path
import re
import subprocess
import sys
import time

import d20_upgrade as d20

ROOT = Path(__file__).resolve().parents[2]
KEY_VARS = ('SPORT_PREVIEW_KEYSTORE', 'SPORT_PREVIEW_STORE_PASSWORD',
            'SPORT_PREVIEW_KEY_ALIAS', 'SPORT_PREVIEW_KEY_PASSWORD')
SDK_HASH = 'f5d3d83cf00b97d0bb1b1db4da076e861eb1c3e6e704d89a34e68909d2f38654'


def require(condition, error):
    if not condition:
        raise ValueError(error)


def configured_key(env):
    missing = [name for name in KEY_VARS if not env.get(name)]
    require(not missing, 'HISTORICAL_D20_KEY_NOT_CONFIGURED')
    path = Path(env[KEY_VARS[0]])
    require(path.is_file() and not path.is_symlink(), 'HISTORICAL_D20_KEY_FILE_UNAVAILABLE')
    require(not path.resolve().is_relative_to(ROOT), 'KEY_MUST_REMAIN_OUTSIDE_CHECKOUT')
    return path.resolve()


def tool(java_home: Path, name: str):
    path = java_home / 'bin' / (name + ('.exe' if os.name == 'nt' else ''))
    require(path.is_file(), 'JAVA_TOOL_UNAVAILABLE')
    return str(path)


def run(command, *, capture=False, cwd=ROOT, env=None, timeout=3600):
    # Never echo commands: signing arguments can contain a private local key path.
    result = subprocess.run(list(map(str, command)), cwd=cwd, check=False,
        stdout=subprocess.PIPE if capture else None, stderr=subprocess.PIPE if capture else None,
        env=env, timeout=timeout)
    require(result.returncode == 0, 'COMMAND_FAILED_' + str(result.returncode))
    return result.stdout if capture else b''


def verify_key(java_home: Path, env):
    path = configured_key(env)
    # Export the PUBLIC certificate only; never private key material or store bytes.
    public_der = run([tool(java_home, 'keytool'), '-exportcert', '-keystore', path,
        '-alias', env['SPORT_PREVIEW_KEY_ALIAS'], '-storepass:env', 'SPORT_PREVIEW_STORE_PASSWORD'], capture=True, timeout=30)
    require(0 < len(public_der) <= 128 * 1024, 'PUBLIC_CERTIFICATE_SIZE_REFUSED')
    require(hashlib.sha256(public_der).hexdigest() == d20.CERT_SHA256,
        'CONFIGURED_CERTIFICATE_IS_NOT_HISTORICAL_D20')
    return path


def source_identity(source: str):
    require(bool(re.fullmatch('[0-9a-f]{40}', source)) and source != '0' * 40, 'EXACT_SOURCE_SHA_REQUIRED')
    require(run(['git', 'rev-parse', 'HEAD'], capture=True).decode().strip() == source, 'CHECKOUT_SOURCE_DIFFERS')
    require(not run(['git', 'status', '--porcelain', '--untracked-files=normal'], capture=True).strip(), 'CLEAN_COMMITTED_SOURCE_REQUIRED')
    if os.environ.get('GITHUB_ACTIONS') == 'true':
        require(os.environ.get('GITHUB_SHA') == source == os.environ.get('GITHUB_WORKFLOW_SHA'), 'SOURCE_WORKFLOW_SHA_DIFFER')
        require(os.environ.get('GITHUB_REF') == 'refs/heads/codex/convergence-experience-20261102', 'CENTRAL_BRANCH_REQUIRED')


def explicit_sdk_checkout():
    # AGP reads local sdk.dir before its SDK environment. Refuse the entire
    # ignored file rather than misparse Java Properties or alter the checkout.
    local = ROOT / 'local.properties'
    require(not local.exists() and not local.is_symlink(),
        'LOCAL_PROPERTIES_NOT_ALLOWED_FOR_EXPLICIT_SDK')


def select_apk(directory: Path, started: int):
    files = list(directory.rglob('*.apk'))
    require(len(files) == 1 and files[0].is_file() and not files[0].is_symlink(), 'ONE_NEW_REGULAR_APK_REQUIRED')
    require(files[0].stat().st_mtime_ns >= started, 'STALE_APK_REFUSED')
    return files[0]


def preflight(args):
    require(not any(os.environ.get(name) for name in KEY_VARS), 'RUN_PREFLIGHT_WITHOUT_SIGNING_VARIABLES')
    source_identity(args.source)
    explicit_sdk_checkout()
    # All complete-history/scanner gates run before any keystore is accessed.
    output = args.output.resolve()
    require(not output.exists(), 'FRESH_OUTPUT_DIRECTORY_REQUIRED')
    require(output.is_relative_to(ROOT / 'build'), 'OUTPUT_MUST_BE_IGNORED_BUILD_DIRECTORY')
    output.mkdir(parents=True)
    for script, options in (
        ('check_ci_supply_chain.py', []),
        ('verify_ci_checkout.py', ['--expected-sha', args.source, '--output', output / 'checkout.json']),
        ('check_repository.py', ['--history', '--output', output / 'repository-history.json']),
    ):
        run([sys.executable, ROOT / 'tools' / script, *options])
    aar = args.samsung_aar.resolve(strict=True)
    require(aar.stat().st_size == 501608 and hashlib.sha256(aar.read_bytes()).hexdigest() == SDK_HASH,
        'OFFICIAL_SAMSUNG_1_1_0_REQUIRED')
    inspector = d20.Inspector(args.sdk, Path(tool(args.java_home, 'java')), args.build_tools)
    old_hashes = tuple(hashlib.sha256(p.read_bytes()).hexdigest() for p in (args.old_app, args.old_test))
    baseline = d20.baseline_for_hashes(*old_hashes)
    old_app = inspector.inspect(args.old_app, 'app', baseline.app_sha256)
    old_test = inspector.inspect(args.old_test, 'test', baseline.test_sha256)
    (output / 'preflight.json').write_text(json.dumps({'source': args.source,
        'baseline_source': baseline.source, 'app_sha256': old_app.sha256,
        'test_sha256': old_test.sha256, 'official_samsung_sha256': SDK_HASH,
        'historical_scan_before_key': True}, indent=2) + '\n')


def build(args):
    source_identity(args.source)
    explicit_sdk_checkout()
    output = args.output.resolve(strict=True)
    require(output.is_relative_to(ROOT / 'build'), 'OUTPUT_MUST_BE_IGNORED_BUILD_DIRECTORY')
    receipt = json.loads((output / 'preflight.json').read_text())
    checkout = json.loads((output / 'checkout.json').read_text())
    history = json.loads((output / 'repository-history.json').read_text())
    require(receipt.get('source') == checkout.get('source_sha') == args.source and
        receipt.get('historical_scan_before_key') is True and
        checkout.get('object_graph_complete') is True and history.get('complete') is True and
        history.get('scope') == 'reachable-history' and not history.get('findings'), 'PREFLIGHT_RECEIPT_REQUIRED')
    require(not list(output.glob('*.apk')), 'STALE_CANDIDATE_OUTPUTS_REFUSED')
    aar = args.samsung_aar.resolve(strict=True)
    require(aar.stat().st_size == 501608 and hashlib.sha256(aar.read_bytes()).hexdigest() == SDK_HASH,
        'OFFICIAL_SAMSUNG_1_1_0_REQUIRED')
    inspector = d20.Inspector(args.sdk, Path(tool(args.java_home, 'java')), args.build_tools)
    baseline = d20.baseline_for_hashes(*(hashlib.sha256(p.read_bytes()).hexdigest() for p in (args.old_app, args.old_test)))
    old_app = inspector.inspect(args.old_app, 'app', baseline.app_sha256)
    old_test = inspector.inspect(args.old_test, 'test', baseline.test_sha256)
    for module in ROOT.iterdir():
        if module.is_dir() and (module / 'build.gradle.kts').is_file():
            require(not (module / 'build').exists(), 'FRESH_CHECKOUT_OUTPUTS_REQUIRED')
    key = verify_key(args.java_home, os.environ)
    started = time.time_ns()
    wrapper = ROOT / ('gradlew.bat' if os.name == 'nt' else 'gradlew')
    command = [wrapper, ':app-ui:assembleD20', ':app-ui:assembleD20AndroidTest',
        '-Pd20Qualification=true', '-Pd20TestBuildType=d20', '-PrequireSamsungSdk=true',
        '-PsamsungSdkAar=' + str(aar), '--init-script', ROOT / 'tools/native-durability/unsigned-d20.init.gradle',
        '--dependency-verification=strict', '--no-daemon', '--no-build-cache']
    # The unsigned Gradle subprocess never receives signing paths/passwords.
    build_env = {k: v for k, v in os.environ.items() if k not in KEY_VARS}
    build_env.update(JAVA_HOME=str(args.java_home.resolve(strict=True)),
        ANDROID_HOME=str(args.sdk.resolve(strict=True)),
        ANDROID_SDK_ROOT=str(args.sdk.resolve(strict=True)))
    run(command, env=build_env)
    artifacts = []
    for role, directory in (('app', 'app-ui/build/outputs/apk/d20'), ('test', 'app-ui/build/outputs/apk/androidTest/d20')):
        unsigned = select_apk(ROOT / directory, started)
        signed = output / ('Programme-Sport-D20-' + role + '.apk')
        signer = [tool(args.java_home, 'java'), '-jar', inspector.signer]
        # An unexpected AGP signing fallback is refused, never silently re-signed.
        probe = subprocess.run([*signer, 'verify', str(unsigned)], capture_output=True)
        require(probe.returncode != 0, 'UNEXPECTED_PRE_SIGNED_APK_REFUSED')
        run([*signer, 'sign', '--ks', key, '--ks-key-alias', os.environ['SPORT_PREVIEW_KEY_ALIAS'],
            '--ks-pass', 'env:SPORT_PREVIEW_STORE_PASSWORD', '--key-pass', 'env:SPORT_PREVIEW_KEY_PASSWORD',
            '--out', signed, unsigned], capture=True)
        artifacts.append(inspector.inspect(signed, role))
    d20.validate(old_app, old_test, *artifacts, args.source)
    run([sys.executable, ROOT / 'tools/check_samsung_recipe_apk.py', output / 'Programme-Sport-D20-app.apk',
        '--output', output / 'samsung-sdk.json'])
    source_identity(args.source)
    report = {'classification': 'QA_D20_CANDIDATE_ONLY', 'source': args.source,
        'source_tree': run(['git', 'rev-parse', 'HEAD^{tree}'], capture=True).decode().strip(),
        'workflow_sha': os.environ.get('GITHUB_WORKFLOW_SHA'),
        'certificate_sha256': d20.CERT_SHA256, 'baseline_source': baseline.source,
        'app_sha256': artifacts[0].sha256, 'test_sha256': artifacts[1].sha256,
        'packages': [d20.APP, d20.TEST], 'room18_matches_baseline': True,
        'installation_performed': False, 'final_delivery_visa': False,
        'next': 'Codex Test Local must inspect installed pair/UIDs/providers/marker before any approved update.'}
    (output / 'candidate.json').write_text(json.dumps(report, indent=2) + '\n')
    (output / 'SHA256SUMS.txt').write_text(''.join(a.sha256 + '  Programme-Sport-D20-' + a.role + '.apk\n' for a in artifacts))
    print(json.dumps(report, indent=2))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('mode', choices=('readiness', 'verify-key', 'preflight', 'build'))
    parser.add_argument('--source')
    parser.add_argument('--java-home', type=Path, default=Path(os.environ.get('JAVA_HOME', '/nonexistent')))
    parser.add_argument('--sdk', type=Path)
    parser.add_argument('--samsung-aar', type=Path)
    parser.add_argument('--old-app', type=Path)
    parser.add_argument('--old-test', type=Path)
    parser.add_argument('--build-tools', default='37.0.0')
    parser.add_argument('--output', type=Path, default=ROOT / 'build/d20-candidate')
    args = parser.parse_args()
    try:
        if args.mode == 'readiness':
            # Presence only: no secret values, filesystem search or keystore read.
            present = [name for name in KEY_VARS if os.environ.get(name)]
            print(json.dumps({'key_configuration_complete': len(present) == len(KEY_VARS),
                'configured_variable_names': present, 'certificate_checked': False, 'build_started': False}))
            return 0 if len(present) == len(KEY_VARS) else 2
        if args.mode == 'verify-key':
            verify_key(args.java_home, os.environ)
            print(json.dumps({'historical_d20_certificate_verified': True, 'signature_performed': False}))
        else:
            require(all((args.source, args.sdk, args.samsung_aar, args.old_app, args.old_test)), 'BUILD_PREREQUISITES_REQUIRED')
            (preflight if args.mode == 'preflight' else build)(args)
        return 0
    except (ValueError, OSError, subprocess.SubprocessError):
        # Do not leak keytool/signer output, passwords, private paths or store bytes.
        print('D20_QA_REFUSED: prerequisites, source/history, official SDK, historical certificate or artifact checks failed.', file=sys.stderr)
        return 1


if __name__ == '__main__':
    raise SystemExit(main())
