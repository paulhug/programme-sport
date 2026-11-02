"""Closed D20 transport contract. No subprocess, shell, device or credentials here."""
import hashlib
import json
import re

REPO = 'paulhug/programme-sport'
OWNER = 'paulhug'
OWNER_ID = 330796707
QUEUE = 347
WORKFLOW = '.github/workflows/windows-d20-request.yml'
SCENARIOS = {'precheck', 'd10', 'c10'}
FAILURE_CODES = {
    'TOOL_FAILED', 'TOOL_UNAVAILABLE_OR_TIMEOUT', 'PHYSICAL_DEVICE_NOT_AUTHORIZED',
    'PHYSICAL_DEVICE_SELECTION_AMBIGUOUS', 'UNEXPECTED_PHYSICAL_TARGET',
    'UNEXPECTED_ANDROID_VERSION', 'UNEXPECTED_ABI', 'INVALID_BENCH_HEAD',
    'BLOCKED_TOOLS', 'PRECHECK_FAILED', 'TIMEOUT', 'APPROVAL_REVOKED',
    'POLICY_CHANGED', 'DISABLED', 'ADB_SERVER_NOT_APPROVED', 'AUTHORITY_CHANGED',
    'LOCAL_ACCOUNT_REFUSED', 'LOCAL_ACL_REFUSED', 'LOCAL_SECURITY_UNVERIFIED'
}
SHA = re.compile(r'[0-9a-f]{40}\Z')
APPROVE = re.compile(r'/d20 approve (precheck|d10|c10) ([0-9a-f]{40}) pr=([1-9][0-9]{0,7})\Z')
RUN = re.compile(r'/d20 run ([1-9][0-9]{0,17})\Z')

class Refused(ValueError):
    pass

def require(value, code):
    if not value:
        raise Refused(code)

def digest(text):
    return hashlib.sha256(text.encode('utf-8')).hexdigest()

def owner(user):
    require(isinstance(user, dict) and user.get('login') == OWNER and type(user.get('id')) is int and user['id'] == OWNER_ID, 'ACTOR_NOT_OWNER')

def parse_approval(comment):
    owner(comment.get('user'))
    require(comment.get('issue_url') == f'https://api.github.com/repos/{REPO}/issues/{QUEUE}', 'WRONG_QUEUE')
    require(comment.get('created_at') and comment.get('created_at') == comment.get('updated_at'), 'APPROVAL_EDITED')
    require(type(comment.get('id')) is int and comment['id'] > 0, 'COMMENT_ID')
    match = APPROVE.fullmatch(comment.get('body', ''))
    require(match is not None, 'APPROVAL_COMMAND')
    scenario, sha, pr = match.groups()
    return dict(commentId=comment['id'], scenario=scenario, sha=sha, pr=int(pr), bodySha256=digest(comment['body']))

def validate_policy(policy, expected_digest=None, raw=None):
    if expected_digest is not None:
        require(raw is not None and hashlib.sha256(raw).hexdigest() == expected_digest, 'POLICY_CHANGED')
    require(policy.get('schema') == 1 and policy.get('repository') == REPO and policy.get('queueIssue') == QUEUE, 'POLICY_IDENTITY')
    require(policy.get('disabled') is False, 'DISABLED')
    require(SHA.fullmatch(policy.get('controllerSha', '')) and policy['controllerSha'] != '0' * 40, 'CONTROL_SHA')
    require(type(policy.get('workflowId')) is int and policy['workflowId'] > 0, 'WORKFLOW_ID')
    require(policy.get('deviceAlias') == 's21-precheck', 'DEVICE_ALIAS_POLICY')
    require(type(policy.get('approvals')) is list and len(policy['approvals']) <= 100, 'APPROVAL_LIST')
    for entry in policy['approvals']:
        require(set(entry) == {'commentId', 'scenario', 'sha', 'pr', 'bodySha256'}, 'APPROVAL_FIELDS')
        require(entry['scenario'] in SCENARIOS and SHA.fullmatch(entry['sha']), 'SHA_OR_SCENARIO')
        require(type(entry['commentId']) is int and entry['commentId'] > 0 and type(entry['pr']) is int and entry['pr'] > 0, 'APPROVAL_ID')
        require(re.fullmatch('[0-9a-f]{64}', entry['bodySha256']), 'APPROVAL_HASH')
    require(len({e['commentId'] for e in policy['approvals']}) == len(policy['approvals']), 'DUPLICATE_APPROVAL')

def validate_request(policy, request, run, approval, execution_comment):
    """API run/comments must be freshly read independently, never supplied by the artifact."""
    validate_policy(policy)
    require(set(request) == {'schema', 'runId', 'approvalId', 'executionId', 'scenario', 'sha', 'pr', 'bodySha256'}, 'REQUEST_FIELDS')
    require(request['schema'] == 1 and type(request['runId']) is int and request['runId'] > 0, 'REQUEST_ID')
    require(type(request['executionId']) is int and request['executionId'] > 0, 'EXECUTION_ID')
    require(run.get('display_title') == f"D20 request {request['executionId']}", 'EXECUTION_RUN_BINDING')
    require(run.get('id') == request['runId'] and run.get('workflow_id') == policy['workflowId'], 'RUN_IDENTITY')
    require(run.get('path') == WORKFLOW and run.get('head_sha') == policy['controllerSha'] and run.get('head_branch') == 'main', 'UNTRUSTED_CONTROLLER')
    require(run.get('event') == 'issue_comment' and run.get('status') == 'completed' and run.get('conclusion') == 'success', 'RUN_EVENT_OR_STATE')
    require(run.get('repository', {}).get('full_name') == REPO, 'RUN_REPOSITORY')
    owner(run.get('actor'))
    if 'triggering_actor' in run:
        owner(run['triggering_actor'])
    exact = parse_approval(approval)
    require(exact['commentId'] == request['approvalId'], 'APPROVAL_MISMATCH')
    for field in ('scenario', 'sha', 'pr', 'bodySha256'):
        require(request[field] == exact[field], 'APPROVAL_MISMATCH')
    require(exact in policy['approvals'], 'NOT_APPROVED')
    require(exact['scenario'] == 'precheck', 'SCENARIO_NOT_READY')
    owner(execution_comment.get('user'))
    require(execution_comment.get('id') == request['executionId'] and execution_comment.get('issue_url') == approval['issue_url'], 'EXECUTION_IDENTITY')
    require(execution_comment.get('created_at') == execution_comment.get('updated_at') and execution_comment.get('created_at'), 'EXECUTION_EDITED')
    require(execution_comment.get('body') == f"/d20 run {exact['commentId']}", 'EXECUTION_COMMAND')
    return f"pr{exact['pr']}-{exact['sha']}-{exact['scenario']}"

def safe_profile(user_id, profile_name, marker, packages_by_user, packages):
    require(type(user_id) is int and user_id > 0 and profile_name == 'D20-qualification', 'UNSAFE_PROFILE')
    require(marker == 'programme-sport:D20:qualification', 'D20_MARKER')
    require(0 in packages_by_user and user_id in packages_by_user, 'USER_ENUMERATION_INCOMPLETE')
    for uid, installed in packages_by_user.items():
        require(type(uid) is int and type(installed) is list, 'USER_ENUMERATION')
        require(uid == user_id or not set(installed).intersection(packages), 'PACKAGE_PRESENT_OUTSIDE_PROFILE')

def result_check(data):
    require(set(data) == {'schema', 'runId', 'sha', 'scenario', 'pr', 'deviceAlias', 'api', 'exit', 'status', 'firstFailure', 'checks', 'source_code_executed', 'apk_installed', 'application_tests_executed'}, 'RESULT_FIELDS')
    require(data['schema'] == 1 and SHA.fullmatch(data['sha']) and data['scenario'] == 'precheck', 'RESULT_IDENTITY')
    require(type(data['runId']) is int and data['runId'] > 0 and type(data['pr']) is int and data['pr'] > 0, 'RESULT_IDS')
    require(re.fullmatch(r'[A-Za-z0-9_-]{1,32}', data['deviceAlias']), 'DEVICE_ALIAS')
    require(data['api'] is None or type(data['api']) is int and 21 <= data['api'] <= 100, 'API')
    require(type(data['exit']) is int and 0 <= data['exit'] <= 255, 'EXIT')
    require(data['status'] in {'passed', 'failed', 'blocked', 'timeout'}, 'STATUS')
    require(data['firstFailure'] is None or data['firstFailure'] in FAILURE_CODES, 'FAILURE_CODE')
    require(data['source_code_executed'] is False and data['apk_installed'] is False and type(data['application_tests_executed']) is int and data['application_tests_executed'] == 0, 'PRECHECK_ONLY')
    require(set(data['checks']) == {'adb', 'device', 'sdk', 'gradle'} and all(type(v) is bool for v in data['checks'].values()), 'CHECKS')
    require((data['status'] == 'passed') == (data['exit'] == 0 and all(data['checks'].values()) and data['api'] is not None and data['firstFailure'] is None), 'FALSE_GREEN')
    require(len(json.dumps(data).encode()) <= 4096, 'RESULT_TOO_LARGE')
    return data
