"""GitHub-HOSTED only request/receipt adapter. Never installed/executed on Windows.

Controls come from github.workflow_sha. Tested SHA remains inert data. The
workflow templates are intentionally disabled and require a separate review.
"""
import argparse
import base64
import json
import os
from pathlib import Path
import sys
import xml.etree.ElementTree as ET
sys.path.insert(0, str(Path(__file__).resolve().parent))
from contract import OWNER, OWNER_ID, QUEUE, REPO, RUN, WORKFLOW, owner, parse_approval, require, validate_policy
from worker import GitHub, command, fetch_request, loads
from result_receiver import PREFIX, receive

class HostedGitHub(GitHub):
    def __init__(self):
        require(os.environ.get('GITHUB_ACTIONS') == 'true' and os.environ.get('RUNNER_ENVIRONMENT') == 'github-hosted', 'HOSTED_ONLY')
        self.exe='gh'
        self.env=dict(os.environ,GH_HOST='github.com',GH_PROMPT_DISABLED='1')
        # Here ONLY the hosted job's short-lived GITHUB_TOKEN is authorized.
        self.env['GH_TOKEN']=os.environ['GITHUB_TOKEN']
        self.env.pop('GITHUB_TOKEN',None)
        for key in ('GH_ENTERPRISE_TOKEN','GITHUB_ENTERPRISE_TOKEN'):self.env.pop(key,None)

def produce(policy, event, run, approval):
    validate_policy(policy)
    require(event.get('repository',{}).get('full_name') == REPO and event['repository'].get('private') is True,'REPOSITORY')
    issue=event.get('issue',{})
    require(issue.get('number') == QUEUE and 'pull_request' not in issue,'QUEUE_ONLY')
    require(event.get('action') == 'created','CREATED_ONLY')
    execution=event['comment'];owner(execution.get('user'));owner(event.get('sender'))
    require(execution.get('created_at') and execution['created_at'] == execution.get('updated_at'),'EXECUTION_EDITED')
    match=RUN.fullmatch(execution.get('body',''));require(match is not None,'EXECUTION_COMMAND')
    approved=parse_approval(approval)
    require(approved['commentId'] == int(match[1]) and approved in policy['approvals'],'NOT_APPROVED')
    require(approved['scenario'] == 'precheck','SCENARIO_NOT_READY')
    require(execution.get('issue_url') == approval['issue_url'],'WRONG_QUEUE')
    require(run.get('path') == WORKFLOW and run.get('workflow_id') == policy['workflowId'],'RUN_IDENTITY')
    require(run.get('head_sha') == policy['controllerSha'] and run.get('head_branch') == 'main','UNTRUSTED_CONTROLLER')
    require(run.get('event') == 'issue_comment' and run.get('display_title') == f"D20 request {execution['id']}",'EXECUTION_RUN_BINDING')
    owner(run.get('actor'));owner(run.get('triggering_actor',run.get('actor')))
    require(type(run.get('id')) is int and run['id'] > 0,'RUN_ID')
    return dict(schema=1,runId=run['id'],approvalId=approved['commentId'],executionId=execution['id'],scenario=approved['scenario'],sha=approved['sha'],pr=approved['pr'],bodySha256=approved['bodySha256'])

def junit(receipt):
    result=receipt['result'];good=result['status']=='passed'
    root=ET.Element('testsuite',name='D20-readonly-precheck',tests='1',failures='0' if good else '1')
    case=ET.SubElement(root,'testcase',name='precheck',classname='D20')
    if not good:ET.SubElement(case,'failure',message=result['firstFailure'] or 'PRECHECK_FAILED')
    return ET.tostring(root,encoding='unicode')

def hosted_policy(environment):
    # Policy is independently owner-configured AFTER the controller commit exists.
    # It is data, never interpolated into a shell or executable source.
    raw=environment.get('D20_APPROVED_POLICY_JSON','').encode('utf-8')
    require(0 < len(raw) <= 8192,'POLICY_BOUND')
    value=loads(raw);validate_policy(value)
    require(value['controllerSha'] == environment.get('GITHUB_WORKFLOW_SHA'),'UNTRUSTED_CONTROLLER')
    return value

def main():
    parser=argparse.ArgumentParser();parser.add_argument('mode',choices=['request','receive']);parser.add_argument('--out',required=True);args=parser.parse_args()
    api=HostedGitHub();policy=hosted_policy(os.environ)
    event=loads(Path(os.environ['GITHUB_EVENT_PATH']).read_bytes())
    out=Path(args.out);out.mkdir(exist_ok=True)
    if args.mode=='request':
        comment=event['comment'];match=RUN.fullmatch(comment.get('body',''));require(match is not None,'EXECUTION_COMMAND')
        approval=api.json(f'repos/{REPO}/issues/comments/{int(match[1])}')
        run=api.json(f"repos/{REPO}/actions/runs/{int(os.environ['GITHUB_RUN_ID'])}")
        # API reread, not event-only authority (withdrawal/edit races fail closed).
        event['comment']=api.json(f"repos/{REPO}/issues/comments/{comment['id']}")
        value=produce(policy,event,run,approval)
        (out/'request.json').write_text(json.dumps(value,sort_keys=True)+'\n')
    else:
        require(event.get('action')=='created' and event.get('issue',{}).get('number')==QUEUE and 'pull_request' not in event['issue'],'QUEUE_ONLY')
        owner(event.get('sender'));owner(event.get('comment',{}).get('user'))
        comment=api.json(f"repos/{REPO}/issues/comments/{int(event['comment']['id'])}")
        body=comment.get('body','');require(body.startswith(PREFIX) and len(body)<=6000,'RESULT_BOUND')
        untrusted=loads(base64.b64decode(body[len(PREFIX):],validate=True))
        require(type(untrusted.get('runId')) is int and untrusted['runId']>0,'RUN_ID')
        request,key=fetch_request(api,policy,untrusted['runId'])
        run=api.json(f"repos/{REPO}/actions/runs/{request['runId']}")
        approval=api.json(f"repos/{REPO}/issues/comments/{request['approvalId']}")
        execution=api.json(f"repos/{REPO}/issues/comments/{request['executionId']}")
        receipt=receive(policy,request,run,approval,execution,comment)
        (out/'receipt.json').write_text(json.dumps(receipt,sort_keys=True)+'\n')
        (out/'junit.xml').write_text(junit(receipt)+'\n')
        # Job output is a bounded internal numeric target/key, no result text.
        with open(os.environ['GITHUB_OUTPUT'],'a') as target:target.write(f"pr={request['pr']}\nkey={key}\n")
    return 0
if __name__=='__main__':
    try:raise SystemExit(main())
    except Exception:print('D20_HOSTED_REFUSED',file=sys.stderr);raise SystemExit(2)
