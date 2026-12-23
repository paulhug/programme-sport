import copy
import hashlib
import io
import json
from pathlib import Path
import tempfile
import os
import subprocess
import sys
import unittest
import zipfile
from unittest.mock import patch
import test_contract
from contract import Refused, REPO
from worker import GitHub, archive_request, execute, fetch_request, make_result

class FakeAPI:
    def __init__(self, values):
        self.policy,self.request,self.run,self.approval,self.execution=copy.deepcopy(values)
        self.run['repository']['private']=True
        self.posts=[];self.revoked=False;self.downloads=0
    def json(self,path):
        if '/actions/runs/100/artifacts?' in path:return {'total_count':1,'artifacts':[dict(id=7,name='d20-request',expired=False,size_in_bytes=500,workflow_run=dict(id=100,head_sha=self.policy['controllerSha']))]}
        if path.endswith('/actions/runs/100'):return self.run
        if path.endswith('/comments/91'):
            if self.revoked:raise Refused('APPROVAL_REVOKED')
            return self.approval
        if path.endswith('/comments/92'):return self.execution
        raise AssertionError(path)
    def raw(self,path,limit):
        self.downloads+=1
        data=io.BytesIO()
        with zipfile.ZipFile(data,'w') as z:z.writestr('request.json',json.dumps(self.request))
        return data.getvalue()
    def comment(self,body):self.posts.append(body)

class WorkerTests(unittest.TestCase):
    def test_isolated_cli_help_never_needs_cwd_imports_or_api(self):
        result=subprocess.run([sys.executable,'-I',str(Path(__file__).with_name('worker.py')),'--help'],capture_output=True,text=True,cwd='/tmp')
        self.assertEqual(0,result.returncode,result.stderr)
        self.assertIn('--run-id',result.stdout)
    def test_cli_auth_uses_only_reviewed_config_on_github_com(self):
        with patch.dict(os.environ,dict(GH_TOKEN='never-read',GITHUB_TOKEN='never-read',GH_HOST='other.invalid')):
            api=GitHub(dict(ghExe='fixed-gh',ghConfigDir='reviewed-config'))
        self.assertNotIn('GH_TOKEN',api.env);self.assertNotIn('GITHUB_TOKEN',api.env)
        self.assertEqual('github.com',api.env['GH_HOST'])
        with patch('worker.command',return_value=b'{}') as command:
            api.json('repos/'+REPO+'/actions/runs/100')
        self.assertEqual(['fixed-gh','api','--hostname','github.com'],command.call_args.args[0][:4])
    def setup_config(self,root,api):
        control=root/'control';control.mkdir();state=root/'state';state.mkdir();(state/'ENABLED').write_text('approved')
        bench=root/'bench';bench.mkdir()
        policy=control/'policy.json';policy.write_text(json.dumps(api.policy))
        native=control/'native.json';native.write_text(json.dumps(dict(bench=str(bench),approved_reference_shas=['a'*40])))
        preflight=control/'local_preflight.py';preflight.write_text('# exact fixture control')
        return dict(disabled=False,policyPath=str(policy),policySha256=hashlib.sha256(policy.read_bytes()).hexdigest(),nativePolicyPath=str(native),nativePolicySha256=hashlib.sha256(native.read_bytes()).hexdigest(),stateRoot=str(state),preflightPath=str(preflight),preflightSha256=hashlib.sha256(preflight.read_bytes()).hexdigest(),allowResultComment=False)
    def observed(self,policy,fresh):
        fresh()
        return dict(verdict='PASS',api=35,tools=dict(java=True,gradle_cached=True,sdk=True))
    def test_one_explicit_request_has_no_candidate_code_and_is_claimed_once(self):
        api=FakeAPI(test_contract.ContractTests().fixture())
        with tempfile.TemporaryDirectory() as temp:
            cfg=self.setup_config(Path(temp),api)
            result=execute(cfg,api,100,self.observed)
            self.assertEqual(0,result['exit']);self.assertIs(result['source_code_executed'],False);self.assertEqual([],api.posts)
            with self.assertRaisesRegex(Refused,'ALREADY_CLAIMED'):execute(cfg,api,100,self.observed)
    def test_untrusted_controller_is_refused_before_artifact_download_or_precheck(self):
        api=FakeAPI(test_contract.ContractTests().fixture());api.run['head_sha']='c'*40
        with self.assertRaisesRegex(Refused,'UNTRUSTED_CONTROLLER'):fetch_request(api,api.policy,100)
        self.assertEqual(0,api.downloads)
    def test_artifact_cannot_claim_another_run(self):
        api=FakeAPI(test_contract.ContractTests().fixture());api.request['runId']=101
        with self.assertRaisesRegex(Refused,'REQUEST_RUN_BINDING'):fetch_request(api,api.policy,100)
    def test_archive_never_extracts_paths_symlinks_or_unbounded_json(self):
        for name,payload in [('../request.json','{}'),('request.json','x'*4097)]:
            b=io.BytesIO()
            with zipfile.ZipFile(b,'w') as z:z.writestr(name,payload)
            with self.assertRaises(Refused):archive_request(b.getvalue())
    def test_revocation_during_observation_cannot_publish_a_late_success(self):
        api=FakeAPI(test_contract.ContractTests().fixture())
        with tempfile.TemporaryDirectory() as temp:
            cfg=self.setup_config(Path(temp),api)
            def revoked(policy,fresh):api.revoked=True;fresh();raise AssertionError('not reached')
            r=execute(cfg,api,100,revoked)
            self.assertNotEqual(0,r['exit']);self.assertEqual('APPROVAL_REVOKED',r['firstFailure']);self.assertEqual([],api.posts)
    def test_policy_changed_or_marker_removed_blocks_before_observation(self):
        for mode in ['policy','marker']:
            api=FakeAPI(test_contract.ContractTests().fixture())
            with tempfile.TemporaryDirectory() as temp:
                cfg=self.setup_config(Path(temp),api)
                if mode=='policy':Path(cfg['policyPath']).write_text('{}')
                else:(Path(cfg['stateRoot'])/'ENABLED').unlink()
                with self.assertRaises(Refused):execute(cfg,api,100,lambda *_:self.fail('ADB called'))
    def test_private_or_public_raw_exception_text_cannot_escape(self):
        api=FakeAPI(test_contract.ContractTests().fixture())
        with tempfile.TemporaryDirectory() as temp:
            cfg=self.setup_config(Path(temp),api)
            def bad(*_):raise RuntimeError('https://private.invalid/key C:/Users/person 48.1122,2.333')
            result=execute(cfg,api,100,bad)
            self.assertEqual('PRECHECK_FAILED',result['firstFailure']);self.assertNotIn('private',json.dumps(result))
    def test_device_exclusion_is_independent_of_sha_and_fail_closed_after_crash(self):
        api=FakeAPI(test_contract.ContractTests().fixture())
        with tempfile.TemporaryDirectory() as temp:
            cfg=self.setup_config(Path(temp),api)
            (Path(cfg['stateRoot'])/'device-active.claim').write_text('active')
            with self.assertRaisesRegex(Refused,'DEVICE_BUSY_OR_ABANDONED'):
                execute(cfg,api,100,lambda *_:self.fail('ADB called'))
    def test_no_false_green_for_missing_tools_or_timeout(self):
        request=test_contract.ContractTests().fixture()[1]
        for observed,error in [(dict(verdict='BLOCKED_TOOLS',api=35,tools=dict(gradle_cached=False)),None),(None,'TIMEOUT')]:
            r=make_result(request,'s21-precheck',observed,error);self.assertNotEqual(0,r['exit']);self.assertNotEqual('passed',r['status'])

if __name__=='__main__':unittest.main()
