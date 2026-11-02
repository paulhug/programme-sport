import copy
import unittest
import xml.etree.ElementTree as ET
import test_contract
from contract import Refused
from hosted import produce,junit
class HostedTests(unittest.TestCase):
    def fixture(self):
        p,r,run,a,e=test_contract.ContractTests().fixture()
        event=dict(action='created',repository=dict(full_name=p['repository'],private=True),issue=dict(number=347),comment=e,sender=e['user'])
        return p,r,run,a,event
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
