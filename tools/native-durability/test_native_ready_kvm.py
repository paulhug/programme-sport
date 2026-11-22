"""Synthetic syscall fixtures only; no real KVM, sudo, group or emulator operation."""
import os
import errno
from pathlib import Path
import stat
import subprocess
import sys
from types import SimpleNamespace
import unittest
from unittest.mock import patch
sys.path.insert(0, str(Path(__file__).parent))
import prepare_native_ready_recovery as module

class NativeReadyKvmTest(unittest.TestCase):
    def run_case(self, *, accesses=(True,True), nodes=None, acl_exit=0, repair_exit=0, env=None, uid=1001, open_errors=(None,None), close_error=None, opened_nodes=None, fstat_error=None):
        node=SimpleNamespace(st_mode=stat.S_IFCHR|0o660,st_uid=0,st_gid=993,st_dev=1,st_ino=2,st_rdev=3)
        calls=[]
        snapshots = nodes or [node]*2
        opening_errors = iter(open_errors)
        def open_device(*args):
            error = next(opening_errors)
            if error is not None:raise OSError(error,'SYNTHETIC_ONLY')
            return 57
        def close_device(fd):
            if close_error is not None:raise OSError(close_error,'SYNTHETIC_ONLY')

        def child(command, **kwargs):
            calls.append(command)
            is_acl=command[0]=='getfacl'
            return subprocess.CompletedProcess(command,acl_exit if is_acl else repair_exit,
                b'user::rw-\nuser:1001:rw-\ngroup::rw-\nmask::rw-\nother::---\n' if is_acl else b'',b'')
        environment=dict(GITHUB_ACTIONS='true',RUNNER_ENVIRONMENT='github-hosted',GITHUB_REF=module.REF)
        environment.update(env or {})
        with patch.dict(os.environ,environment,clear=True),patch.object(module.os,'getuid',return_value=uid),patch.object(module.os,'geteuid',return_value=uid),patch.object(module.os,'lstat',side_effect=snapshots),patch.object(module.os,'access',side_effect=accesses),patch.object(module.os,'open',side_effect=open_device) as opened,patch.object(module.os,'fstat',side_effect=OSError(fstat_error,'SYNTHETIC_ONLY') if fstat_error else opened_nodes or snapshots),patch.object(module.os,'close',side_effect=close_device) as closed,patch.object(module.subprocess,'run',side_effect=child):
            result=module.ensure_kvm()
        if result.get('before',{}).get('openReturned'):
            self.assertGreaterEqual(closed.call_count,1)
        for call in opened.call_args_list:
            self.assertEqual(('/dev/kvm',os.O_RDWR|os.O_CLOEXEC|os.O_NOFOLLOW),call.args)
        return result,calls
    def test_existing_current_user_rw_never_changes_acl(self):
        result,calls=self.run_case()
        self.assertTrue(result['ready']);self.assertFalse(result['repairAttempted']);self.assertFalse(result['postRepairRechecked'])
        self.assertEqual([['getfacl','-cpn','--','/dev/kvm']]*2,calls)
    def test_lost_permissions_repair_only_current_uid_and_recheck(self):
        result,calls=self.run_case(accesses=(False,True),open_errors=(errno.EACCES,None))
        self.assertTrue(result['ready']);self.assertTrue(result['postRepairRechecked']);self.assertEqual('UNKNOWN',result['causeOfPriorPermissionLoss'])
        self.assertEqual(['sudo','--non-interactive','setfacl','-m','u:1001:rw','--','/dev/kvm'],calls[1])
        self.assertEqual(3,len(calls));self.assertFalse(result['before']['readWrite']);self.assertTrue(result['after']['readWrite'])
    def test_failed_acl_or_failed_recheck_remains_infra_without_retry(self):
        for repair_exit,access in [(1,True),(0,False)]:
            result,calls=self.run_case(accesses=(False,access),repair_exit=repair_exit,open_errors=(errno.EACCES,None))
            self.assertFalse(result['ready']);self.assertEqual(1,sum(x[0]=='sudo' for x in calls))
    def test_replaced_device_is_refused_even_with_rw_after_repair(self):
        nodes=[SimpleNamespace(st_mode=stat.S_IFCHR|0o660,st_uid=0,st_gid=993,st_dev=1,st_ino=x,st_rdev=3) for x in (2,4)]
        result,_=self.run_case(accesses=(False,True),nodes=nodes,open_errors=(errno.EACCES,None),opened_nodes=[nodes[1]])
        self.assertFalse(result['deviceIdentityStable']);self.assertFalse(result['ready'])
    def test_symlink_regular_file_or_unreadable_acl_never_changes_permissions(self):
        for kind in (stat.S_IFLNK,stat.S_IFREG):
            node=SimpleNamespace(st_mode=kind|0o660,st_uid=0,st_gid=993,st_dev=1,st_ino=2,st_rdev=3)
            result,calls=self.run_case(nodes=[node])
            self.assertFalse(result['ready']);self.assertEqual([],calls)
        result,calls=self.run_case(accesses=(False,),acl_exit=1,open_errors=(errno.EACCES,))
        self.assertFalse(result['ready']);self.assertEqual(1,len(calls));self.assertEqual('getfacl',calls[0][0])
    def test_other_ref_self_hosted_and_root_never_mutate(self):
        for env in ({'GITHUB_REF':'refs/heads/main'},{'RUNNER_ENVIRONMENT':'self-hosted'}):
            with self.assertRaises(RuntimeError):self.run_case(env=env)
        result,calls=self.run_case(uid=0)
        self.assertFalse(result['ready']);self.assertEqual([],calls)

    def test_non_permission_open_refusal_does_not_change_acl_or_allow_boot(self):
        result,calls=self.run_case(open_errors=(errno.ENODEV,None))
        self.assertFalse(result['ready']);self.assertFalse(result['repairAttempted'])
        self.assertEqual(errno.ENODEV,result['before']['openErrno'])
        self.assertEqual(2,len(calls));self.assertTrue(all(x[0]=='getfacl' for x in calls))
    def test_opened_node_identity_or_close_failure_never_admits_boot(self):
        changed=SimpleNamespace(st_mode=stat.S_IFCHR|0o660,st_uid=0,st_gid=993,st_dev=1,st_ino=999,st_rdev=3)
        result,calls=self.run_case(opened_nodes=[changed,changed])
        self.assertFalse(result['ready']);self.assertFalse(result['repairAttempted'])
        result,calls=self.run_case(close_error=errno.EIO)
        self.assertFalse(result['ready']);self.assertFalse(result['repairAttempted'])
        self.assertEqual(errno.EIO,result['before']['closeErrno'])

    def test_fstat_failure_closes_opened_fd_without_permission_repair(self):
        result,calls=self.run_case(fstat_error=errno.EIO)
        self.assertFalse(result['ready']);self.assertFalse(result['repairAttempted'])
        self.assertTrue(result['before']['openReturned']);self.assertTrue(result['before']['closeSucceeded'])
        self.assertEqual(errno.EIO,result['before']['fstatErrno']);self.assertIsNone(result['before']['openErrno'])
