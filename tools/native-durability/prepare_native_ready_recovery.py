#!/usr/bin/env python3
"""Fixed unused-tool removal on the one authorized, disposable GitHub runner only."""
import argparse
import json
import os
from pathlib import Path
import shutil

REF = 'refs/heads/diagnostic/native-ready-v1-recovery-20261105'
TARGETS = (Path('/usr/share/dotnet'), Path('/usr/share/swift'), Path('/usr/local/swift'))
MINIMUM_FREE_BYTES = 8_500_000_000  # Decimal GB; no emulator partition reduction.
PROTECTED_ENV = ('ANDROID_HOME', 'ANDROID_SDK_ROOT', 'JAVA_HOME', 'SPORT_TEST_JAVA_HOME',
                 'GRADLE_USER_HOME', 'GITHUB_WORKSPACE', 'RUNNER_TEMP')


def require_runner():
    if os.environ.get('GITHUB_ACTIONS') != 'true' or os.environ.get('RUNNER_ENVIRONMENT') != 'github-hosted' or os.environ.get('GITHUB_REF') != REF:
        raise RuntimeError('EXACT_DISPOSABLE_RECOVERY_RUNNER_REQUIRED')


def spaces(workspace, avd_home):
    paths = {'workspace': Path(workspace), 'avdFilesystem': Path(avd_home)}
    return {name: {'path': str(path), 'freeBytes': shutil.disk_usage(path).free} for name, path in paths.items()}


def check_space(workspace, avd_home):
    require_runner()
    observed = spaces(workspace, avd_home)
    return {'kind': 'recovery_disk_preflight', 'observed': observed,
            'requiredFreeBytes': MINIMUM_FREE_BYTES,
            'ready': all(x['freeBytes'] >= MINIMUM_FREE_BYTES for x in observed.values()),
            'emulatorPartitionChanged': False, 'deletionPerformed': False}


def prepare(workspace, temporary):
    require_runner()
    workspace, temporary = Path(workspace).resolve(strict=True), Path(temporary).resolve(strict=True)
    protected = [workspace, temporary] + [Path(os.environ[name]).resolve() for name in PROTECTED_ENV if os.environ.get(name)]
    # Validate the ENTIRE fixed plan first, so an unsafe second target cannot cause partial deletion.
    for target in TARGETS:
        for ancestor in (target, *target.parents):
            if ancestor.is_symlink():
                raise ValueError('UNUSED_TOOL_SYMLINK_REFUSED')
        if any(p == target or p.is_relative_to(target) or target.is_relative_to(p) for p in protected):
            raise ValueError('PROTECTED_DIRECTORY_OVERLAP')
        if target.exists() and (not target.is_dir() or target.is_mount()):
            raise ValueError('UNUSED_TOOL_TYPE_OR_MOUNT_REFUSED')
    before = spaces(workspace, temporary)
    removed = []
    # Unconditional before build: sufficient pre-build free space did not protect the original run.
    for target in TARGETS:
        if target.exists():
            shutil.rmtree(target)
            removed.append(str(target))
    after = spaces(workspace, temporary)
    return {'kind': 'recovery_unused_tools_only', 'before': before, 'after': after,
            'fixedTargets': [str(p) for p in TARGETS], 'removed': removed,
            'androidSdkTouched': False, 'jdkTouched': False, 'repositoryTouched': False,
            'gradleCacheTouched': False, 'resultsTouched': False,
            'requiredFreeBytes': MINIMUM_FREE_BYTES,
            'ready': all(x['freeBytes'] >= MINIMUM_FREE_BYTES for x in after.values())}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--output', type=Path, required=True)
    args = parser.parse_args()
    report = prepare(Path.cwd(), os.environ['RUNNER_TEMP'])
    args.output.parent.mkdir(parents=True, exist_ok=True)
    args.output.write_text(json.dumps(report, indent=2) + '\n')
    print(json.dumps(report, sort_keys=True))
    if not report['ready']:
        raise SystemExit('RECOVERY_PREBUILD_DISK_INSUFFICIENT')

if __name__ == '__main__':
    main()
