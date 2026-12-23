import copy
import hashlib
import json
import pathlib
import unittest
from contract import *

class ContractTests(unittest.TestCase):
    def fixture(self):
        user = dict(login=OWNER, id=OWNER_ID)
        body = '/d20 approve precheck ' + 'a' * 40 + ' pr=346'
        approval = dict(id=91, user=user, issue_url=f'https://api.github.com/repos/{REPO}/issues/347', created_at='2026-11-02T00:00:00Z', updated_at='2026-11-02T00:00:00Z', body=body)
        allowed = parse_approval(approval)
        policy = dict(schema=1, disabled=False, repository=REPO, queueIssue=347, controllerSha='b'*40, workflowId=73, deviceAlias='s21-precheck', approvals=[allowed])
        run = dict(display_title='D20 request 92', id=100, workflow_id=73, path=WORKFLOW, head_sha='b'*40, head_branch='main', event='issue_comment', status='completed', conclusion='success', repository=dict(full_name=REPO), actor=user)
        command = dict(approval, id=92, body='/d20 run 91')
        request = dict(schema=1, runId=100, approvalId=91, executionId=92, **{k:allowed[k] for k in ('scenario','sha','pr','bodySha256')})
        return policy, request, run, approval, command
    def reject(self, values, code):
        with self.assertRaisesRegex(Refused, code): validate_request(*values)
    def test_exact_approved_request(self):
        self.assertEqual('pr346-'+'a'*40+'-precheck', validate_request(*self.fixture()))
    def test_disabled_by_default(self):
        policy=json.loads((pathlib.Path(__file__).parent/'policy.disabled.json').read_text())
        with self.assertRaisesRegex(Refused,'DISABLED'): validate_policy(policy)
    def test_arbitrary_branch_or_control_sha_cannot_impersonate_artifact(self):
        for field,value in [('head_branch','a-pr'),('head_sha','c'*40),('path','other.yml'),('workflow_id',74)]:
            v=list(copy.deepcopy(self.fixture()));v[2][field]=value;self.reject(v,'RUN_IDENTITY|UNTRUSTED_CONTROLLER')
    def test_pr_event_and_bot_are_rejected(self):
        for event in ['pull_request','pull_request_target','workflow_run','workflow_dispatch']:
            v=list(copy.deepcopy(self.fixture()));v[2]['event']=event;self.reject(v,'RUN_EVENT')
        v=list(copy.deepcopy(self.fixture()));v[2]['actor']['id']=41898282;self.reject(v,'ACTOR_NOT_OWNER')
    def test_missing_approval_is_not_ancestry_authority(self):
        v=list(copy.deepcopy(self.fixture()));v[0]['approvals']=[];self.reject(v,'NOT_APPROVED')
    def test_sha_ref_shell_and_scenario_are_data_not_commands(self):
        for sha in ['main','refs/pull/2/head','a'*39,'A'*40,'a'*40+';whoami']:
            v=list(copy.deepcopy(self.fixture()));v[1]['sha']=sha;self.reject(v,'APPROVAL_MISMATCH')
        v=list(copy.deepcopy(self.fixture()));v[1]['scenario']='precheck; cmd';self.reject(v,'APPROVAL_MISMATCH')
    def test_edited_revoked_or_wrong_issue_approval(self):
        for field,value in [('updated_at','2026-11-02T00:00:01Z'),('issue_url',f'https://api.github.com/repos/{REPO}/issues/348'),('body','/d20 approve precheck '+'c'*40+' pr=346')]:
            v=list(copy.deepcopy(self.fixture()));v[3][field]=value;self.reject(v,'APPROVAL_EDITED|WRONG_QUEUE|APPROVAL_MISMATCH')
    def test_approval_hash_pin_detects_policy_mutation(self):
        raw=json.dumps(self.fixture()[0]).encode()
        validate_policy(json.loads(raw),hashlib.sha256(raw).hexdigest(),raw)
        with self.assertRaisesRegex(Refused,'POLICY_CHANGED'):validate_policy(json.loads(raw),hashlib.sha256(raw+b' ').hexdigest(),raw)
    def test_d10_c10_are_not_ready(self):
        for scenario in ['d10','c10']:
            v=list(copy.deepcopy(self.fixture()));v[3]['body']=v[3]['body'].replace('precheck',scenario);a=parse_approval(v[3]);v[0]['approvals']=[a];v[1].update({k:a[k] for k in ('scenario','sha','pr','bodySha256')});self.reject(v,'SCENARIO_NOT_READY')
    def test_unsafe_profile_marker_or_global_package_blocks(self):
        for uid,name,marker,users in [(0,'D20-qualification','programme-sport:D20:qualification',{0:[]}),(10,'Personal','programme-sport:D20:qualification',{0:[],10:[]}),(10,'D20-qualification','missing',{0:[],10:[]}),(10,'D20-qualification','programme-sport:D20:qualification',{0:['com.programmesport.adaptive'],10:[]})]:
            with self.assertRaises(Refused):safe_profile(uid,name,marker,users,['com.programmesport.adaptive'])
    def test_exact_isolated_profile(self):safe_profile(10,'D20-qualification','programme-sport:D20:qualification',{0:[],10:['com.programmesport.datalocal.test']},['com.programmesport.datalocal.test'])
    def test_result_never_exports_raw_text(self):
        r=dict(schema=1,runId=100,sha='a'*40,scenario='precheck',pr=346,deviceAlias='s21-d20',api=34,exit=0,status='passed',firstFailure=None,checks=dict(adb=True,device=True,sdk=True,gradle=True),source_code_executed=False,apk_installed=False,application_tests_executed=0);result_check(r)
        for field,value in [('firstFailure','https://private.invalid/token'),('deviceAlias','serial/secret'),('status','timeout')]:
            v=copy.deepcopy(r);v[field]=value
            with self.assertRaises(Refused):result_check(v)

if __name__=='__main__':unittest.main()
