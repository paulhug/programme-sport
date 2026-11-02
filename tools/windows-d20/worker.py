"""One explicit native-queue invocation; no polling, runner, checkout or candidate code.

Install reviewed controls outside the bench. CLI uses its EXISTING configured auth;
no token is extracted. Disabled local policy and an absent ENABLED marker refuse.
"""
import argparse
import contextlib
import hashlib
import importlib.util
import io
import json
import os
from pathlib import Path
import re
import sys
import subprocess
import threading
import zipfile

sys.path.insert(0, str(Path(__file__).resolve().parent))

from contract import REPO, QUEUE, WORKFLOW, Refused, require, validate_policy, validate_request, result_check, FAILURE_CODES

LIMIT = 65536

def loads(raw):
    require(len(raw) <= LIMIT, 'OVERSIZE')
    def unique(pairs):
        value = {}
        for key, item in pairs:
            require(key not in value, 'DUPLICATE_JSON_KEY')
            value[key] = item
        return value
    value = json.loads(raw.decode('utf-8-sig'), object_pairs_hook=unique)
    require(type(value) is dict, 'JSON_OBJECT_REQUIRED')
    return value

def read_pinned(path, expected):
    raw = Path(path).read_bytes()
    require(hashlib.sha256(raw).hexdigest() == expected, 'POLICY_CHANGED')
    return loads(raw)

def command(argv, *, env, limit=LIMIT):
    """Bounded bytes, fixed argv, never shell. No tool stderr or error message escapes."""
    process = subprocess.Popen(argv, stdout=subprocess.PIPE, stderr=subprocess.DEVNULL, env=env, shell=False)
    expired = threading.Event()
    def timeout():
        expired.set(); process.kill()
    timer = threading.Timer(30, timeout)
    timer.start()
    try:
        data = process.stdout.read(limit + 1)
        if len(data) > limit:
            process.kill(); raise Refused('OVERSIZE')
        process.wait(timeout=3)
        require(not expired.is_set(), 'TIMEOUT')
        require(process.returncode == 0, 'API_OR_TOOL_FAILED')
        return data
    finally:
        timer.cancel()
        if process.poll() is None: process.kill()
        process.wait()

class GitHub:
    def __init__(self, config):
        self.exe = config['ghExe']
        self.env = {key: value for key, value in os.environ.items() if key not in {'GH_TOKEN', 'GITHUB_TOKEN', 'GH_ENTERPRISE_TOKEN', 'GITHUB_ENTERPRISE_TOKEN', 'GH_HOST'}}
        self.env.update(GH_CONFIG_DIR=config['ghConfigDir'], GH_PROMPT_DISABLED='1', GH_HOST='github.com')
    def raw(self, endpoint, limit=LIMIT):
        require(endpoint.startswith(f'repos/{REPO}/'), 'API_ENDPOINT')
        return command([self.exe, 'api', '--hostname', 'github.com', endpoint], env=self.env, limit=limit)
    def json(self, endpoint): return loads(self.raw(endpoint))
    def comment(self, body):
        require(body.startswith('/d20 result ') and len(body.encode()) <= 8192, 'RESULT_BOUND')
        return loads(command([self.exe, 'api', '--hostname', 'github.com', f'repos/{REPO}/issues/{QUEUE}/comments', '--method', 'POST', '-f', 'body='+body], env=self.env))

def archive_request(data):
    require(len(data) <= 32768, 'ARTIFACT_SIZE')
    with zipfile.ZipFile(io.BytesIO(data)) as archive:
        files = archive.infolist()
        require(len(files) == 1 and files[0].filename == 'request.json', 'ARTIFACT_MEMBERS')
        require(not files[0].is_dir() and files[0].file_size <= 4096, 'ARTIFACT_SIZE')
        return loads(archive.read(files[0]))

def trusted_run(policy, run):
    validate_policy(policy)
    require(run.get('repository', {}).get('private') is True, 'PRIVATE_REPOSITORY_REQUIRED')
    require(run.get('workflow_id') == policy['workflowId'] and run.get('path') == WORKFLOW, 'RUN_IDENTITY')
    require(run.get('head_sha') == policy['controllerSha'] and run.get('head_branch') == 'main', 'UNTRUSTED_CONTROLLER')
    require(run.get('event') == 'issue_comment' and run.get('status') == 'completed' and run.get('conclusion') == 'success', 'RUN_EVENT_OR_STATE')

def fetch_request(api, policy, run_id):
    require(type(run_id) is int and run_id > 0, 'RUN_ID')
    run = api.json(f'repos/{REPO}/actions/runs/{run_id}')
    trusted_run(policy, run) # Before downloading ANY artifact, independent of its claims.
    listing = api.json(f'repos/{REPO}/actions/runs/{run_id}/artifacts?per_page=100')
    artifacts = listing.get('artifacts', [])
    require(listing.get('total_count') == len(artifacts) and len(artifacts) <= 100, 'ARTIFACT_ENUMERATION')
    selected = [a for a in artifacts if a.get('name') == 'd20-request']
    require(len(selected) == 1, 'ARTIFACT_IDENTITY')
    artifact = selected[0]
    require(artifact.get('expired') is False and type(artifact.get('id')) is int and 0 < artifact['size_in_bytes'] <= 32768, 'ARTIFACT_SIZE')
    origin = artifact.get('workflow_run', {})
    require(origin.get('id') == run_id and origin.get('head_sha') == policy['controllerSha'], 'ARTIFACT_RUN_BINDING')
    request = archive_request(api.raw(f"repos/{REPO}/actions/artifacts/{artifact['id']}/zip", limit=32768))
    require(request.get('runId') == run_id, 'REQUEST_RUN_BINDING')
    for key in ('approvalId', 'executionId'):
        require(type(request.get(key)) is int and request[key] > 0, 'COMMENT_ID')
    approval = api.json(f"repos/{REPO}/issues/comments/{request['approvalId']}")
    execution = api.json(f"repos/{REPO}/issues/comments/{request['executionId']}")
    key = validate_request(policy, request, run, approval, execution)
    return request, key

def claim(root, key):
    require(re.fullmatch(r'pr[1-9][0-9]*-[0-9a-f]{40}-precheck', key), 'CLAIM_KEY')
    try:
        with (Path(root)/(key+'.claim')).open('x', encoding='ascii') as target:
            target.write('claimed\n'); target.flush(); os.fsync(target.fileno())
    except FileExistsError:
        raise Refused('ALREADY_CLAIMED_OR_EXECUTED') from None

def make_result(request, alias, observed=None, error=None):
    tools = (observed or {}).get('tools', {})
    ok = observed is not None and observed.get('verdict') == 'PASS'
    code = error if error in FAILURE_CODES else ('BLOCKED_TOOLS' if observed is not None and not ok else 'PRECHECK_FAILED')
    value = dict(schema=1, runId=request['runId'], sha=request['sha'], scenario='precheck', pr=request['pr'],
                 deviceAlias=alias, api=(observed or {}).get('api'), exit=0 if ok else 2,
                 status='passed' if ok else ('timeout' if code in {'TIMEOUT','TOOL_UNAVAILABLE_OR_TIMEOUT'} else 'blocked'),
                 firstFailure=None if ok else code,
                 checks=dict(adb=observed is not None, device=observed is not None,
                             sdk=bool(tools) and all(v for k,v in tools.items() if k != 'gradle_cached'),
                             gradle=tools.get('gradle_cached') is True),
                 source_code_executed=False, apk_installed=False, application_tests_executed=0)
    return result_check(value)

def admit_local_security(config, native_policy):
    """The new control is pinned before importing; no candidate checkout supplies it."""
    require(os.name == 'nt', 'WINDOWS_ONLY')
    path = Path(__file__).resolve().with_name('local_security.py')
    expected = config.get('localSecuritySha256')
    require(type(expected) is str and re.fullmatch('[0-9a-f]{64}', expected) and
            hashlib.sha256(path.read_bytes()).hexdigest() == expected, 'LOCAL_SECURITY_UNVERIFIED')
    require(Path(config['controlRoot']).resolve() == path.parent, 'LOCAL_SECURITY_UNVERIFIED')
    spec = importlib.util.spec_from_file_location('reviewed_d20_local_security', path)
    module = importlib.util.module_from_spec(spec); spec.loader.exec_module(module)
    return module.LocalSecurity(config, native_policy)

def _execute(config, api, run_id, observe=None):
    require(config.get('disabled') is False, 'DISABLED')
    # A persistent PC credential is not an approved result-publication channel.
    require(config.get('allowResultComment') is False, 'LOCAL_SECURITY_UNVERIFIED')
    policy = read_pinned(config['policyPath'], config['policySha256'])
    validate_policy(policy)
    state = Path(config['stateRoot'])
    require(state.is_dir() and (state/'ENABLED').is_file(), 'DISABLED')
    native_policy = read_pinned(config['nativePolicyPath'], config['nativePolicySha256'])
    bench = Path(native_policy['bench']).resolve()
    for path in [Path(__file__).resolve(), Path(config['policyPath']).resolve(), Path(config['nativePolicyPath']).resolve(), state.resolve()]:
        require(not path.is_relative_to(bench), 'CONTROLS_INSIDE_BENCH')
    native_path = Path(config['preflightPath']).resolve()
    require(not native_path.is_relative_to(bench) and hashlib.sha256(native_path.read_bytes()).hexdigest() == config['preflightSha256'], 'CONTROL_HASH_MISMATCH')
    local_security = admit_local_security(config, native_policy) if observe is None else None
    request, key = fetch_request(api, policy, run_id)
    require(request['sha'] in native_policy['approved_reference_shas'], 'NOT_APPROVED')
    claim(state, key) # Crash/duplicate never silently retries.
    def fresh():
        require((state/'ENABLED').is_file(), 'DISABLED')
        if local_security is not None: local_security.recheck()
        current = read_pinned(config['policyPath'], config['policySha256'])
        require(current == policy, 'POLICY_CHANGED')
        again, again_key = fetch_request(api, current, run_id)
        require(again == request and again_key == key, 'AUTHORITY_CHANGED')
    try:
        fresh()
        if observe is None:
            spec = importlib.util.spec_from_file_location('reviewed_d20_preflight', native_path)
            module = importlib.util.module_from_spec(spec); spec.loader.exec_module(module)
            underlying = module.run
            def guarded(exe, *args):
                fresh() # Revocation checked again before EACH existing read-only call.
                if Path(exe).resolve() == Path(native_policy['sdk']).resolve()/'platform-tools'/'adb.exe':
                    # Smart socket only: a vanished server can NEVER auto-start adb.
                    return local_security.adb(*args)
                require(Path(exe).resolve() == Path(native_policy['git']).resolve() and
                        args == ('-C', native_policy['bench'], 'rev-parse', 'HEAD'), 'LOCAL_SECURITY_UNVERIFIED')
                return underlying(exe, *args)
            module.run = guarded
            module.admit(dict(repository=REPO, issue=QUEUE, scenario='adb-readonly-preflight-v1', source_sha=request['sha']), native_policy)
            # Explicit server selection, never an implicit personal default. No candidate wrapper.
            overrides = dict(ADB_SERVER_SOCKET=config['adbServerSocket'], GIT_CONFIG_GLOBAL=os.devnull, GIT_CONFIG_NOSYSTEM='1', GIT_TERMINAL_PROMPT='0')
            previous = {environment_key: os.environ.get(environment_key) for environment_key in overrides}
            os.environ.update(overrides)
            try: observed = module.observe(native_policy)
            finally:
                for environment_key, value in previous.items():
                    if value is None: os.environ.pop(environment_key, None)
                    else: os.environ[environment_key] = value
        else:
            observed = observe(native_policy, fresh) # Test seam, never supplied through CLI/JSON.
        fresh()
        result = make_result(request, policy['deviceAlias'], observed)
    except Exception as error:
        code = str(error).upper() if isinstance(error, Refused) else 'PRECHECK_FAILED'
        # Native Refused belongs to the reviewed module; use only its CLOSED code set.
        if type(error).__name__ == 'Refused' and type(error).__module__ == 'reviewed_d20_preflight': code = str(error).upper()
        result = make_result(request, policy['deviceAlias'], error=code)
    (state/(key+'.result.json')).write_text(json.dumps(result, sort_keys=True)+'\n', encoding='utf-8')
    return result

def execute(config, api, run_id, observe=None):
    require(config.get('disabled') is False, 'DISABLED')
    state = Path(config['stateRoot'])
    require(state.is_dir() and (state/'ENABLED').is_file(), 'DISABLED')
    lock = state/'device-active.claim'
    try:
        with lock.open('x', encoding='ascii') as target:
            target.write('active\n'); target.flush(); os.fsync(target.fileno())
    except FileExistsError:
        raise Refused('DEVICE_BUSY_OR_ABANDONED') from None
    try:
        return _execute(config, api, run_id, observe)
    finally:
        lock.unlink() # Crash leaves the lock, requiring reviewed manual recovery.

def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--config', required=True)
    parser.add_argument('--run-id', required=True, type=int)
    args=parser.parse_args()
    try:
        config=loads(Path(args.config).read_bytes())
        # Internal origin, never trusted from a JSON field.
        config['_localConfigPath'] = str(Path(args.config).resolve())
        require(os.name == 'nt', 'WINDOWS_ONLY')
        result=execute(config, GitHub(config), args.run_id)
        print(json.dumps(result))
        return result['exit']
    except Refused as error:
        code = str(error) if str(error) in FAILURE_CODES else 'PRECHECK_FAILED'
        print(json.dumps(dict(status='blocked',firstFailure=code,source_code_executed=False)))
        return 3
    except Exception:
        print('{"status":"blocked","firstFailure":"PRECHECK_FAILED","source_code_executed":false}')
        return 3

if __name__=='__main__':raise SystemExit(main())
