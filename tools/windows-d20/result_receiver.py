"""Pure hosted-side receipt validation; no shell, network or device access.

Callers must fetch the run and all three comments independently from GitHub.
The request artifact is never evidence of the actor or execution environment.
This accepts a PRECHECK receipt, never an Android application qualification.
"""
import base64
import binascii
from datetime import datetime
import json

from contract import OWNER, QUEUE, REPO, Refused, owner, require, result_check, validate_request

PREFIX = '/d20 result '
DEVICE_ALIAS = 's21-precheck'


def _unique(pairs):
    value = {}
    for key, item in pairs:
        require(key not in value, 'DUPLICATE_RESULT_KEY')
        value[key] = item
    return value


def _reject_constant(_):
    raise Refused('INVALID_JSON_CONSTANT')


def _instant(value):
    require(isinstance(value, str), 'RESULT_TIME')
    try:
        parsed = datetime.fromisoformat(value.replace('Z', '+00:00'))
    except ValueError:
        raise Refused('RESULT_TIME') from None
    require(parsed.utcoffset() is not None, 'RESULT_TIME')
    return parsed


def encode_result(data):
    """The worker publishes only this closed JSON, never stdout/logcat/paths."""
    _checked_result(data)
    raw = json.dumps(data, ensure_ascii=True, sort_keys=True, separators=(',', ':')).encode('ascii')
    require(len(raw) <= 4096, 'RESULT_TOO_LARGE')
    return PREFIX + base64.b64encode(raw).decode('ascii')


def _checked_result(data):
    require(isinstance(data, dict), 'RESULT_OBJECT')
    try:
        result_check(data)
    except (TypeError, KeyError):
        raise Refused('RESULT_SHAPE') from None
    require(type(data['schema']) is int and data['deviceAlias'] == DEVICE_ALIAS, 'RESULT_TARGET')
    require(data.get('source_code_executed') is False and data.get('apk_installed') is False and
            type(data.get('application_tests_executed')) is int and data['application_tests_executed'] == 0,
            'PRECHECK_ONLY')


def receive(policy, request, run, approval, execution_comment, result_comment):
    """Return a closed receipt only after independent authority/provenance checks.

    Success means the device/tools precheck passed. It says nothing about an
    installed APK, model generation, API call, MapLibre pixels or GPU performance.
    """
    key = validate_request(policy, request, run, approval, execution_comment)
    owner(result_comment.get('user'))
    require(result_comment.get('issue_url') == f'https://api.github.com/repos/{REPO}/issues/{QUEUE}', 'RESULT_QUEUE')
    require(type(result_comment.get('id')) is int and result_comment['id'] > 0, 'RESULT_COMMENT_ID')
    created = result_comment.get('created_at')
    require(created and created == result_comment.get('updated_at'), 'RESULT_EDITED')
    require(_instant(created) >= _instant(execution_comment.get('created_at')), 'RESULT_BEFORE_REQUEST')
    body = result_comment.get('body')
    require(isinstance(body, str) and body.startswith(PREFIX) and len(body) <= 6000, 'RESULT_COMMAND')
    try:
        raw = base64.b64decode(body[len(PREFIX):], validate=True)
        require(len(raw) <= 4096, 'RESULT_TOO_LARGE')
        data = json.loads(raw.decode('utf-8'), object_pairs_hook=_unique, parse_constant=_reject_constant)
    except (ValueError, UnicodeError, binascii.Error):
        raise Refused('RESULT_ENCODING') from None
    _checked_result(data)
    require(data['deviceAlias'] == policy['deviceAlias'], 'RESULT_TARGET')
    for result_field, request_field in (('runId', 'runId'), ('sha', 'sha'), ('scenario', 'scenario'), ('pr', 'pr')):
        require(data[result_field] == request[request_field], 'RESULT_REQUEST_MISMATCH')
    return dict(schema=1, repository=REPO, queueIssue=QUEUE, key=key,
                controllerSha=policy['controllerSha'], approvalId=request['approvalId'],
                executionId=request['executionId'], resultCommentId=result_comment['id'],
                reportedBy=OWNER, level='physical-readonly-precheck',
                sourceCodeExecuted=False, apkInstalled=False,
                androidApplicationQualified=False, result=data)
