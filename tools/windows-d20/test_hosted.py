import copy
import json
import unittest
import xml.etree.ElementTree as ET
import test_contract
from contract import Refused
from hosted import produce,junit,hosted_policy
class HostedTests(unittest.TestCase):
    def fixture(self):
        p,r,run,a,e=test_contract.ContractTests().fixture()
        event=dict(action='created',repository=dict(full_name=p['repository'],private=True),issue=dict(number=347),comment=e,sender=e['user'])
        return p,r,run,a,event
    def test_policy_is_data_independent_of_controller_commit_with_exact_pin(self):
        p,r,run,a,event=self.fixture()
        environment=dict(D20_APPROVED_POLICY_JSON=json.dumps(p),GITHUB_WORKFLOW_SHA=p['controllerSha'])
        self.assertEqual(p,hosted_policy(environment))
        for patch in [dict(GITHUB_WORKFLOW_SHA='a'*40),dict(D20_APPROVED_POLICY_JSON='x'*8193),dict(D20_APPROVED_POLICY_JSON='{}'),dict(D20_APPROVED_POLICY_JSON='$(arbitrary shell)')]:
            with self.assertRaises((Refused,ValueError)):hosted_policy(dict(environment,**patch))
    def test_producer_exact_bound_request(self):
        p,r,run,a,event=self.fixture();self.assertEqual(r,produce(p,event,run,a))
    def test_pr_comment_other_actor_edit_and_other_control_refused(self):
        for kind in ('pr','actor','edit','control','disabled'):
            p,r,run,a,e=self.fixture()
            if kind=='pr':e['issue']['pull_request']={}
            if kind=='actor':e['sender']['id']=1
            if kind=='edit':e['comment']['updated_at']='changed'
            if kind=='control':run['head_sha']='a'*40
            if kind=='disabled':p['disabled']=True
            with self.assertRaises(Refused):produce(p,e,run,a)
    def test_junit_is_generated_from_closed_result_and_red_stays_red(self):
        xml=junit(dict(result=dict(status='timeout',firstFailure='TIMEOUT')))
        root=ET.fromstring(xml);self.assertEqual('1',root.attrib['failures']);self.assertEqual('TIMEOUT',root.find('testcase/failure').attrib['message'])
