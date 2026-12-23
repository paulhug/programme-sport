"""Offline counterproofs only: no GitHub request, ADB call or physical result."""
import base64
import json
import unittest

from contract import Refused, digest
from result_receiver import DEVICE_ALIAS, PREFIX, encode_result, receive


class ResultReceiverTest(unittest.TestCase):
    def setUp(self):
        self.sha = '9' * 40
        self.controller = 'a' * 40
        self.user = dict(login='paulhug', id=330796707)
        self.issue = 'https://api.github.com/repos/paulhug/programme-sport/issues/347'
        self.approval = dict(id=101, user=self.user, issue_url=self.issue,
                             created_at='2026-11-02T20:00:00Z', updated_at='2026-11-02T20:00:00Z',
                             body=f'/d20 approve precheck {self.sha} pr=285')
        self.execution = dict(id=102, user=self.user, issue_url=self.issue,
                              created_at='2026-11-02T20:01:00Z', updated_at='2026-11-02T20:01:00Z',
                              body='/d20 run 101')
        approved = dict(commentId=101, scenario='precheck', sha=self.sha, pr=285,
                        bodySha256=digest(self.approval['body']))
        self.policy = dict(schema=1, disabled=False, repository='paulhug/programme-sport', queueIssue=347,
                           controllerSha=self.controller, workflowId=11, approvals=[approved], deviceAlias=DEVICE_ALIAS)
        self.request = dict(schema=1, runId=201, approvalId=101, executionId=102,
                            scenario='precheck', sha=self.sha, pr=285, bodySha256=approved['bodySha256'])
        self.run = dict(id=201, workflow_id=11, path='.github/workflows/windows-d20-request.yml',
                        head_sha=self.controller, head_branch='main', event='issue_comment',
                        display_title='D20 request 102',
                        status='completed', conclusion='success', repository=dict(full_name='paulhug/programme-sport'),
                        actor=self.user, triggering_actor=self.user)
        self.result = dict(schema=1, runId=201, sha=self.sha, scenario='precheck', pr=285,
                           deviceAlias=DEVICE_ALIAS, api=35, exit=0, status='passed', firstFailure=None,
                           checks=dict(adb=True, device=True, sdk=True, gradle=True),
                           source_code_executed=False, apk_installed=False, application_tests_executed=0)
        self.comment = dict(id=103, user=self.user, issue_url=self.issue,
                            created_at='2026-11-02T20:02:00Z', updated_at='2026-11-02T20:02:00Z',
                            body=encode_result(self.result))

    def received(self):
        return receive(self.policy, self.request, self.run, self.approval, self.execution, self.comment)

    def raw(self, data):
        self.comment['body'] = PREFIX + base64.b64encode(json.dumps(data).encode()).decode()

    def test_valid_receipt_remains_a_precheck_never_application_qualification(self):
        value = self.received()
        self.assertEqual(self.result, value['result'])
        self.assertEqual('physical-readonly-precheck', value['level'])
        self.assertFalse(value['sourceCodeExecuted'])
        self.assertFalse(value['apkInstalled'])
        self.assertFalse(value['androidApplicationQualified'])

    def test_result_from_another_actor_issue_or_edited_comment_is_refused(self):
        for change in (dict(user=dict(login='paulhug', id=12)), dict(issue_url=self.issue + '1'),
                       dict(updated_at='2026-11-02T20:03:00Z'), dict(id=True)):
            with self.subTest(change=change):
                comment = dict(self.comment, **change)
                with self.assertRaises(Refused):
                    receive(self.policy, self.request, self.run, self.approval, self.execution, comment)

    def test_each_result_identity_must_match_the_authorized_request(self):
        for change in (dict(runId=202), dict(sha='8' * 40), dict(pr=286)):
            with self.subTest(change=change):
                self.raw(dict(self.result, **change))
                with self.assertRaises(Refused):
                    self.received()

    def test_workflow_branch_event_sha_and_policy_are_checked_again(self):
        for change in (dict(event='pull_request'), dict(head_branch='agent'), dict(head_sha='b' * 40),
                       dict(workflow_id=22), dict(conclusion='failure'), dict(display_title='D20 request 999')):
            with self.subTest(change=change), self.assertRaises(Refused):
                receive(self.policy, self.request, dict(self.run, **change), self.approval, self.execution, self.comment)
        with self.assertRaises(Refused):
            receive(dict(self.policy, disabled=True), self.request, self.run, self.approval, self.execution, self.comment)

    def test_no_raw_tool_output_secret_serial_path_or_free_error_field(self):
        for field in ('stdout', 'stderr', 'serial', 'apiKey', 'path', 'logcat'):
            with self.subTest(field=field), self.assertRaises(Refused):
                encode_result(dict(self.result, **{field: 'SYNTHETIC_SENSITIVE_DO_NOT_PUBLISH'}))
        for change in (dict(deviceAlias='SYNTHETIC_SERIAL'), dict(firstFailure='C:\\personal\\secret'),
                       dict(firstFailure='Bearer SYNTHETIC'), dict(schema=True)):
            with self.subTest(change=change), self.assertRaises(Refused):
                encode_result(dict(self.result, **change))

    def test_failure_timeout_and_missing_tools_can_never_be_turned_green(self):
        for status in ('failed', 'timeout', 'blocked'):
            data = dict(self.result, status=status, exit=2, firstFailure='TOOL_UNAVAILABLE_OR_TIMEOUT')
            self.comment['body'] = encode_result(data)
            self.assertEqual(status, self.received()['result']['status'])
        for change in (dict(exit=2), dict(api=None), dict(firstFailure='FAILED'),
                       dict(checks=dict(adb=True, device=True, sdk=False, gradle=True))):
            with self.subTest(change=change), self.assertRaises(Refused):
                encode_result(dict(self.result, **change))

    def test_oversize_invalid_base64_duplicate_keys_and_untyped_json_are_refused(self):
        variants = [PREFIX + 'A' * 6001, PREFIX + 'not base64!', PREFIX + 'e30=\n',
                    PREFIX + base64.b64encode(b'{"schema":1,"schema":1}').decode(),
                    PREFIX + base64.b64encode(b'[]').decode(),
                    PREFIX + base64.b64encode(b'{"schema":NaN}').decode()]
        for body in variants:
            with self.subTest(body=body[:60]), self.assertRaises(Refused):
                receive(self.policy, self.request, self.run, self.approval, self.execution, dict(self.comment, body=body))
        for checks in (None, [{}], 'adb'):
            with self.subTest(checks=checks), self.assertRaises(Refused):
                self.raw(dict(self.result, checks=checks))
                self.received()

    def test_a_precheck_never_claims_code_execution_installation_or_instrumentation(self):
        for change in (dict(source_code_executed=True), dict(apk_installed=True),
                       dict(application_tests_executed=1), dict(application_tests_executed=False)):
            with self.subTest(change=change), self.assertRaises(Refused):
                encode_result(dict(self.result, **change))

    def test_naive_or_pre_request_timestamp_is_refused(self):
        for when in ('2026-11-02T19:00:00Z', '2026-11-02T20:02:00', 'invalid'):
            with self.subTest(when=when), self.assertRaises(Refused):
                receive(self.policy, self.request, self.run, self.approval, self.execution,
                        dict(self.comment, created_at=when, updated_at=when))


if __name__ == '__main__':
    unittest.main()
