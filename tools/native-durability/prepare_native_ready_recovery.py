#!/usr/bin/env python3
"""Fixed unused-tool removal on the one authorized, disposable GitHub runner only."""
import argparse
import errno
import json
import os
from pathlib import Path
import shutil
import stat
import subprocess

REF = 'refs/heads/diagnostic/native-ready-v1-recovery-20261105'
COMPOSE_REF = 'refs/heads/diagnostic/native-compose-ready-v1-20261105'
COMPOSE35_REF = 'refs/heads/diagnostic/native-compose-ready-api35-v1-20261105'
SURFACE_CYCLE_REF = 'refs/heads/diagnostic/native-map-surface-cycle-v1-20261105'
TARGETS = (Path('/usr/share/dotnet'), Path('/usr/share/swift'), Path('/usr/local/swift'))
MINIMUM_FREE_BYTES = 8_500_000_000  # Decimal GB; no emulator partition reduction.
PROTECTED_ENV = ('ANDROID_HOME', 'ANDROID_SDK_ROOT', 'JAVA_HOME', 'SPORT_TEST_JAVA_HOME',
                 'GRADLE_USER_HOME', 'GITHUB_WORKSPACE', 'RUNNER_TEMP')


def require_runner():
    if os.environ.get('GITHUB_ACTIONS') != 'true' or os.environ.get('RUNNER_ENVIRONMENT') != 'github-hosted' or os.environ.get('GITHUB_REF') not in (REF, COMPOSE_REF, COMPOSE35_REF, SURFACE_CYCLE_REF):
        raise RuntimeError('EXACT_DISPOSABLE_RECOVERY_RUNNER_REQUIRED')


KVM_DEVICE = '/dev/kvm'


def ensure_kvm():
    """Recheck fixed KVM node per boot; only current-user ACL may be repaired once."""
    require_runner()
    uid = os.getuid()
    report = {'kind': 'recovery_kvm_preflight', 'path': KVM_DEVICE, 'currentUid': uid,
              'repairAttempted': False, 'setfaclExit': None, 'ready': False,
              'causeOfPriorPermissionLoss': 'UNKNOWN'}
    if uid == 0 or os.geteuid() != uid:
        report['refusal'] = 'UNPRIVILEGED_CURRENT_USER_REQUIRED'
        return report
    def observe():
        try:
            node = os.lstat(KVM_DEVICE)
            data = {'characterDevice': stat.S_ISCHR(node.st_mode),
                    'symlink': stat.S_ISLNK(node.st_mode), 'mode': oct(stat.S_IMODE(node.st_mode)),
                    'uid': node.st_uid, 'gid': node.st_gid,
                    'identity': [node.st_dev, node.st_ino, node.st_rdev],
                    'readWrite': False, 'acl': None, 'aclExit': None,
                    'openReturned': False, 'openSucceeded': False, 'openErrno': None, 'fstatErrno': None, 'closeSucceeded': None, 'closeErrno': None}
            if not data['characterDevice'] or data['symlink']:
                return data
            data['readWrite'] = os.access(KVM_DEVICE, os.R_OK | os.W_OK, effective_ids=True)
            acl = subprocess.run(['getfacl', '-cpn', '--', KVM_DEVICE], capture_output=True, timeout=5)
            data['aclExit'] = acl.returncode
            if acl.returncode == 0 and 0 < len(acl.stdout) <= 8192:
                data['acl'] = acl.stdout.decode('ascii')
            fd = None
            try:
                fd = os.open(KVM_DEVICE, os.O_RDWR | os.O_CLOEXEC | os.O_NOFOLLOW)
                data['openReturned'] = True
                try:
                    opened = os.fstat(fd)
                    data['openedIdentity'] = [opened.st_dev, opened.st_ino, opened.st_rdev]
                    data['openSucceeded'] = stat.S_ISCHR(opened.st_mode) and data['openedIdentity'] == data['identity']
                    if not data['openSucceeded']:
                        data['openRefusal'] = 'OPENED_NODE_CHANGED_OR_NOT_CHARACTER_DEVICE'
                except OSError as error:
                    data['fstatErrno'] = error.errno
            except OSError as error:
                data['openErrno'] = error.errno
            finally:
                if fd is not None:
                    try:
                        os.close(fd)
                        data['closeSucceeded'] = True
                    except OSError as error:
                        data['closeSucceeded'] = False
                        data['closeErrno'] = error.errno
            return data
        except (OSError, subprocess.SubprocessError, UnicodeError) as error:
            return {'observationErrorClass': type(error).__name__, 'characterDevice': False,
                    'readWrite': False, 'acl': None}
    before = observe()
    report['before'] = before
    if not before['characterDevice'] or before.get('symlink') or before['acl'] is None:
        report['refusal'] = 'KVM_CHARACTER_NODE_AND_READABLE_ACL_REQUIRED'
        return report
    initial_ready = before['readWrite'] and before.get('openSucceeded') and before.get('closeSucceeded')
    permission_gap = ((not before['readWrite'] or not before.get('openSucceeded')) and
                      (before.get('openErrno') in (errno.EACCES, errno.EPERM) or
                       (before.get('openSucceeded') and before.get('closeSucceeded'))))
    if permission_gap:
        report['repairAttempted'] = True
        try:
            result = subprocess.run(['sudo', '--non-interactive', 'setfacl', '-m', f'u:{uid}:rw', '--', KVM_DEVICE],
                                    capture_output=True, timeout=10)
            report['setfaclExit'] = result.returncode
        except (OSError, subprocess.SubprocessError) as error:
            report['repairErrorClass'] = type(error).__name__
    after = observe()
    report['after'] = after
    report['postRepairRechecked'] = report['repairAttempted']
    report['deviceIdentityStable'] = before.get('identity') == after.get('identity')
    report['ready'] = (after['characterDevice'] and not after.get('symlink') and after['acl'] is not None and
                       after['readWrite'] and after.get('openSucceeded') and after.get('closeSucceeded') and
                       (initial_ready or permission_gap) and report['deviceIdentityStable'] and
                       (not report['repairAttempted'] or report['setfaclExit'] == 0))
    if not report['ready']:
        report['refusal'] = 'KVM_RECHECK_FAILED_NO_EMULATOR_BOOT'
    return report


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
