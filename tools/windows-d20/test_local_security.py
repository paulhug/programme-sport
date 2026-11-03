"""Offline counterexamples only: no Windows API, real socket, ADB, or device."""
import copy
import contextlib
import hashlib
import io
import json
from pathlib import Path
import tempfile
import unittest
from types import SimpleNamespace
from unittest.mock import patch

from contract import Refused
from local_security import (ACCOUNT, ACL, SERVER, UNVERIFIED, ADMINS, SYSTEM,
    LocalSecurity, WindowsProbe, account_admitted, acl_admitted)
import test_worker
import test_contract
from worker import execute
import worker

EXECUTOR = 'S-1-5-21-100-200-300-1001'
CONTROLLER = 'S-1-5-21-100-200-300-1002'


def fixture():
    config = dict(controlRoot=r'C:\D20-control', _localConfigPath=r'C:\D20-control\local.json',
        policyPath=r'C:\D20-control\policy.json', nativePolicyPath=r'C:\D20-control\native.json',
        preflightPath=r'C:\D20-control\local_preflight.py', pythonExe=r'C:\Tools\python.exe',
        ghExe=r'C:\Tools\gh.exe', ghConfigDir=r'C:\D20-auth', adbReadOnlyServerApproved=True,
        adbServerSocket='tcp:127.0.0.1:5038', allowResultComment=False,
        localSecurity=dict(executorSid=EXECUTOR, controllerOwnerSid=CONTROLLER, adbServerOwnerSid=EXECUTOR, adbServerPid=123,
            adbServerStartedFiletime='123456789', adbServerImageSha256='a' * 64))
    native = dict(sdk=r'C:\Android\Sdk', git=r'C:\Tools\git.exe')
    return config, native


class Probe:
    def __init__(self):
        self.user = dict(sid=EXECUTOR, administrator=False, elevated=False)
        self.permissions = dict(owner=CONTROLLER, reparse=False, localFixedDrive=True, daclPresent=True,
            aces=[dict(type=0, mask=0x1F01FF, sid=CONTROLLER), dict(type=0, mask=0x120089, sid=EXECUTOR)])
        self.server = dict(pid=123, ownerSid=EXECUTOR, image=r'C:\Android\Sdk\platform-tools\adb.exe',
            imageSha256='a' * 64, alive=True, startedFiletime='123456789')
        self.peer = 123; self.missing = False; self.paths = []
    def account(self): return copy.deepcopy(self.user)
    def acl(self, path): self.paths.append(path); return copy.deepcopy(self.permissions)
    def listener_pid(self, port):
        if self.missing: raise Refused(SERVER)
        return 123
    def peer_pid(self, port, client_port): return self.peer
    def process(self, pid):
        value = copy.deepcopy(self.server); value['pid'] = pid; return value


class Connection:
    def __init__(self, payload): self.payload=bytearray(payload); self.sent=[]; self.closed=False
    def __enter__(self): return self
    def __exit__(self, *_): self.closed=True
    def settimeout(self, value): pass
    def getsockname(self): return ('127.0.0.1', 45123)
    def recv(self, size):
        value=bytes(self.payload[:size]); del self.payload[:size]; return value
    def sendall(self, value): self.sent.append(value)


class LocalSecurityTests(unittest.TestCase):
    def guard(self, payload=b''):
        config, native=fixture(); probe=Probe(); connection=Connection(payload)
        connect=lambda *args, **kwargs: connection
        return LocalSecurity(config,native,probe,connect),probe,connection

    def test_only_explicit_separate_nonadmin_executor_is_admitted(self):
        expected=dict(sid=EXECUTOR,administrator=False,elevated=False)
        account_admitted(expected,EXECUTOR)
        for change in ({'sid':CONTROLLER},{'administrator':True},{'elevated':True},
                       {'administrator':None},{'elevated':0}):
            with self.subTest(change=change), self.assertRaisesRegex(Refused,ACCOUNT):
                account_admitted(expected|change,EXECUTOR)

    def test_missing_policy_or_same_owner_and_executor_never_proves_separation(self):
        for change in ({'localSecurity':None},{'localSecurity':{}},
                       {'localSecurity':fixture()[0]['localSecurity']|{'controllerOwnerSid':EXECUTOR}},
                       {'localSecurity':{k:v for k,v in fixture()[0]['localSecurity'].items() if k!='adbServerOwnerSid'}},
                       {'localSecurity':fixture()[0]['localSecurity']|{'adbServerOwnerSid':'S-1-5-21-100-200-300-1999'}},
                       {'allowResultComment':True},{'adbReadOnlyServerApproved':False}):
            config,native=fixture();config.update(change)
            with self.subTest(change=change),self.assertRaises(Refused):LocalSecurity(config,native,Probe())

    def test_control_and_policy_ancestors_are_checked_not_only_leaf_files(self):
        guard,probe,_=self.guard()
        self.assertIn(r'C:\D20-control\policy.json',probe.paths)
        self.assertIn('C:\\',probe.paths)
        self.assertIn(r'C:\D20-auth',probe.paths)
        self.assertIn(r'C:\Tools\git.exe',probe.paths)

    def test_executor_or_world_writable_acl_is_refused_even_with_a_deny_ace(self):
        base=Probe().permissions
        for sid,mask in ((EXECUTOR,2),('S-1-1-0',0x40000000),('S-1-5-11',0x40000)):
            value=copy.deepcopy(base)
            value['aces'] += [dict(type=1,mask=mask,sid=sid),dict(type=0,mask=mask,sid=sid)]
            with self.subTest(sid=sid),self.assertRaisesRegex(Refused,ACL):
                acl_admitted(value,{SYSTEM,ADMINS,CONTROLLER})

    def test_null_unknown_reparse_remote_or_executor_owned_acl_is_refused(self):
        for change in ({'owner':EXECUTOR},{'daclPresent':False},{'aces':[]},{'reparse':True},
                       {'localFixedDrive':False},{'aces':[dict(type=9,mask=0,sid=CONTROLLER)]}):
            with self.subTest(change=change),self.assertRaisesRegex(Refused,ACL):
                acl_admitted(Probe().permissions|change,{SYSTEM,ADMINS,CONTROLLER})

    def test_parent_delete_child_permission_cannot_replace_protected_controls(self):
        value=Probe().permissions
        value['aces'].append(dict(type=0,mask=0x40,sid=EXECUTOR))
        with self.assertRaisesRegex(Refused,ACL):acl_admitted(value,{SYSTEM,ADMINS,CONTROLLER},ancestor=True)

    def test_server_pid_owner_start_time_image_hash_and_liveness_all_must_match(self):
        for change in ({'pid':124},{'ownerSid':CONTROLLER},{'startedFiletime':'123456790'},
                       {'image':r'C:\other\adb.exe'},{'imageSha256':'b'*64},{'alive':False}):
            config,native=fixture();probe=Probe();probe.server.update(change)
            if 'pid' in change:probe.peer=124;probe.listener_pid=lambda _:124
            with self.subTest(change=change),self.assertRaisesRegex(Refused,SERVER):
                LocalSecurity(config,native,probe)

    def test_existing_controller_owned_adb_server_is_reused_only_with_its_explicit_owner_pin(self):
        config,native=fixture();config['localSecurity']['adbServerOwnerSid']=CONTROLLER
        probe=Probe();probe.server['ownerSid']=CONTROLLER
        connection=Connection(b'OKAY0006device')
        with patch('subprocess.Popen',side_effect=AssertionError('spawn forbidden')):
            guard=LocalSecurity(config,native,probe,lambda *_args,**_kwargs:connection)
            self.assertEqual('device',guard.adb('-s','SYNTHETIC','get-state'))
        self.assertEqual(EXECUTOR,probe.user['sid'])
        self.assertFalse(probe.user['administrator'])
        self.assertEqual(123,probe.server['pid'])
        self.assertEqual(CONTROLLER,probe.server['ownerSid'])
        self.assertEqual(1,len(connection.sent))

    def test_same_adb_pid_with_a_different_preapproved_owner_still_refuses_the_exact_pin(self):
        config,native=fixture();config['localSecurity']['adbServerOwnerSid']=CONTROLLER
        probe=Probe() # Same PID, but owner is executor B rather than pinned controller A.
        with self.assertRaisesRegex(Refused,'^'+SERVER+'$'):LocalSecurity(config,native,probe)

    def test_probe_failure_is_closed_and_never_leaks_raw_exception(self):
        def fail(*_):raise OSError('PRIVATE PATH OR KEY MUST NOT ESCAPE')
        for method in ('account','acl','listener_pid','process'):
            config,native=fixture();probe=Probe();setattr(probe,method,fail)
            with self.subTest(method=method),self.assertRaisesRegex(Refused,'^'+UNVERIFIED+'$'):
                LocalSecurity(config,native,probe)

    def test_missing_existing_server_never_connects_or_starts_an_executable(self):
        config,native=fixture();probe=Probe();probe.missing=True
        with patch('subprocess.Popen',side_effect=AssertionError('spawn forbidden')), \
             patch('socket.create_connection',side_effect=AssertionError('connect forbidden')), \
             self.assertRaisesRegex(Refused,SERVER):LocalSecurity(config,native,probe)

    def test_devices_uses_only_a_bounded_fixed_host_query(self):
        payload=b'SYNTHETIC\tdevice\n';guard,probe,connection=self.guard(b'OKAY'+f'{len(payload):04x}'.encode()+payload)
        with patch('subprocess.Popen',side_effect=AssertionError('spawn forbidden')):
            self.assertEqual('List of devices attached\nSYNTHETIC\tdevice',guard.adb('devices'))
        self.assertEqual([b'000chost:devices'],connection.sent)
        self.assertTrue(connection.closed)

    def test_get_state_uses_the_pinned_existing_server_connection(self):
        guard,_,connection=self.guard(b'OKAY0006device')
        self.assertEqual('device',guard.adb('-s','SYNTHETIC','get-state'))
        self.assertEqual(1,len(connection.sent))
        self.assertIn(b'host-serial:SYNTHETIC:get-state',connection.sent[0])

    def test_only_the_original_getprop_properties_can_be_read(self):
        guard,_,connection=self.guard(b'OKAYOKAYSM-G996B\n')
        self.assertEqual('SM-G996B',guard.adb('-s','SYNTHETIC','shell','getprop','ro.product.model'))
        self.assertEqual([b'0018host:transport:SYNTHETIC',b'001eshell:getprop ro.product.model'],connection.sent)

    def test_no_shell_install_path_user_data_or_free_serial_command_is_accepted(self):
        for args in (('start-server',),('kill-server',),('install','x.apk'),('-s','SYNTHETIC','shell','id'),
                     ('-s','SYNTHETIC','shell','getprop','persist.secret'),
                     ('-s','SYNTHETIC;id','get-state'),('-s','SYNTHETIC','shell','getprop','ro.product.model;id')):
            guard,_,connection=self.guard()
            with self.subTest(args=args),self.assertRaises(Refused):guard.adb(*args)
            self.assertEqual([],connection.sent)

    def test_tcp_peer_pid_cannot_be_replaced_between_listener_check_and_connection(self):
        guard,probe,connection=self.guard(b'OKAY0006device');probe.peer=124
        with self.assertRaisesRegex(Refused,SERVER):guard.adb('-s','SYNTHETIC','get-state')
        self.assertEqual([],connection.sent)

    def test_server_restart_is_refused_before_the_next_transaction_without_autostart(self):
        guard,probe,connection=self.guard(b'OKAYOKAY35\n')
        original=connection.sendall
        def stop_after_transport(value):
            original(value);probe.server['startedFiletime']='999'
        connection.sendall=stop_after_transport
        with patch('subprocess.Popen',side_effect=AssertionError('spawn forbidden')),self.assertRaisesRegex(Refused,SERVER):
            guard.adb('-s','SYNTHETIC','shell','getprop','ro.build.version.sdk')
        self.assertEqual(1,len(connection.sent))

    def test_truncated_failure_or_oversized_adb_reply_remains_an_error(self):
        for payload in (b'OK',b'FAIL0004oops',b'OKAYffff'):
            guard,_,_=self.guard(payload)
            with self.subTest(payload=payload),self.assertRaisesRegex(Refused,SERVER):guard.adb('devices')

    def test_changed_acl_or_account_is_checked_again_before_any_query(self):
        for change in ('account','acl'):
            guard,probe,connection=self.guard()
            if change=='account':probe.user['administrator']=True
            else:probe.permissions['owner']=EXECUTOR
            with self.subTest(change=change),self.assertRaises(Refused):guard.adb('devices')
            self.assertEqual([],connection.sent)

    def test_non_windows_does_not_simulate_a_real_windows_probe(self):
        with patch('local_security.os.name','posix'),self.assertRaisesRegex(Refused,UNVERIFIED):WindowsProbe()

    def test_worker_refuses_persistent_result_publication_even_with_observation_test_seam(self):
        api=test_worker.FakeAPI(test_contract.ContractTests().fixture())
        with tempfile.TemporaryDirectory() as temp:
            config=test_worker.WorkerTests().setup_config(Path(temp),api);config['allowResultComment']=True
            with self.assertRaisesRegex(Refused,UNVERIFIED):execute(config,api,100,lambda *_:self.fail('observation forbidden'))
        self.assertEqual([],api.posts)

    def test_cli_preserves_only_closed_security_refusal_codes(self):
        with tempfile.TemporaryDirectory() as temp:
            config=Path(temp)/'local.json';config.write_text('{}')
            for code in (ACCOUNT,ACL,UNVERIFIED,'PRIVATE PATH OR KEY MUST NOT ESCAPE'):
                output=io.StringIO()
                with patch('worker.os',SimpleNamespace(name='nt')),patch('worker.Path',return_value=config), \
                     patch('worker.GitHub'),patch('worker.execute',side_effect=Refused(code)), \
                     patch('sys.argv',['worker','--config','reviewed-path','--run-id','100']),contextlib.redirect_stdout(output):
                    self.assertEqual(3,worker.main())
                result=json.loads(output.getvalue())
                self.assertEqual(code if code in (ACCOUNT,ACL,UNVERIFIED) else 'PRECHECK_FAILED',result['firstFailure'])
                self.assertIs(result['source_code_executed'],False)

    def test_worker_reuses_original_preflight_but_never_spawns_its_adb_executable(self):
        api=test_worker.FakeAPI(test_contract.ContractTests().fixture())
        class Guard:
            def __init__(self):self.commands=[];self.checks=0
            def recheck(self):self.checks+=1
            def adb(self,*args):self.commands.append(args);return 'List of devices attached\nSYNTHETIC\tdevice'
        guard=Guard()
        with tempfile.TemporaryDirectory() as temp:
            config=test_worker.WorkerTests().setup_config(Path(temp),api)
            config['adbServerSocket']='tcp:127.0.0.1:5038'
            native_path=Path(config['nativePolicyPath']);native=json.loads(native_path.read_text())
            native.update(sdk=str(Path(temp)/'sdk'),git=str(Path(temp)/'git.exe'));native_path.write_text(json.dumps(native))
            config['nativePolicySha256']=hashlib.sha256(native_path.read_bytes()).hexdigest()
            preflight=Path(config['preflightPath']);preflight.write_text('''
from pathlib import Path
def admit(*_):pass
def run(exe,*args):
    assert str(exe).endswith('git.exe') and args[0]=='-C', 'ADB EXECUTABLE MUST NOT START'
    return 'a'*40
def observe(policy):
    assert 'SYNTHETIC' in run(Path(policy['sdk'])/'platform-tools'/'adb.exe','devices')
    run(policy['git'],'-C',policy['bench'],'rev-parse','HEAD')
    return dict(verdict='PASS',api=35,tools=dict(java=True,gradle_cached=True,sdk=True))
''')
            config['preflightSha256']=hashlib.sha256(preflight.read_bytes()).hexdigest()
            with patch('worker.admit_local_security',return_value=guard):result=execute(config,api,100)
        self.assertEqual('passed',result['status']);self.assertEqual([('devices',)],guard.commands)
        self.assertGreater(guard.checks,2);self.assertEqual([],api.posts)


if __name__=='__main__':unittest.main()
