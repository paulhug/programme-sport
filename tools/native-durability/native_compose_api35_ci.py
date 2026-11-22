#!/usr/bin/env python3
"""Prepared API35 Compose profile. Unknown API34 Compose provenance keeps it closed."""
import hashlib
import json
from pathlib import Path
import re
import subprocess
import sys
import native_compose_ready_ci as api34
import native_ready_recovery_ci as engine
import prepare_native_ready_recovery as disk

# Root may pin these ONLY after C/F authenticate the actual four-PASS Compose API34 run.
COMPOSE34_SOURCE = '0f283ba2dc21a0d1b90ec72359634b312ef77090'
COMPOSE34_RUN_ID = 41958882742
SUMMARY = 'tools/native-durability/fixtures/compose-api34-required-summary.json'
PROVENANCE = 'tools/native-durability/fixtures/compose-api34-required-provenance.json'


def require_received_pin():
    if not isinstance(COMPOSE34_SOURCE, str) or not re.fullmatch(r'[0-9a-f]{40}', COMPOSE34_SOURCE) or type(COMPOSE34_RUN_ID) is not int or COMPOSE34_RUN_ID <= 0:
        raise ValueError('ACTUAL_COMPOSE_API34_RUN_NOT_RECEIVED')


def read_tracked(root, relative):
    subprocess.run(['git', 'ls-files', '--error-unmatch', relative], cwd=root, check=True,
                   stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
    path = root / relative
    if path.is_symlink() or path.stat().st_size > 1_048_576:
        raise ValueError('API34_RECEIPT_SIZE_OR_SYMLINK_REFUSED')
    return path.read_bytes()


def require_api34_rows(data):
    rows = data.get('rows') if isinstance(data, dict) else None
    if not isinstance(data, dict) or not isinstance(rows, list) or len(rows) != 4 or any(not isinstance(row, dict) or type(row.get('api')) is not int or row['api'] != 34 for row in rows):
        raise ValueError('FOUR_API34_ROWS_REQUIRED')
    return rows


def prerequisite(root):
    require_received_pin()  # Before SDK access, cleanup, build or emulator invocation.
    sdk_receipt = api34.prerequisite(root)  # Existing exact SDK source/run/API-origin/hash gate.
    sdk_rows = require_api34_rows(json.loads(read_tracked(root, api34.PREREQUISITE)))
    if any(row.get('oracle') != 'SDK' or row.get('smokePatchSha256') != engine.PATCH_HASH for row in sdk_rows):
        raise ValueError('SDK_API34_ORACLE_AND_OVERLAY_REQUIRED')
    raw = read_tracked(root, SUMMARY)
    data = json.loads(raw)
    if not isinstance(data, dict) or data.get('source') != COMPOSE34_SOURCE or data.get('status') != 'NON_REPRODUCTION_NO_CULPRIT' or data.get('oracle') != 'COMPOSE' or data.get('smokePatchSha256') != api34.COMPOSE_HASH or data.get('prerequisite') != sdk_receipt:
        raise ValueError('EXACT_COMPOSE_API34_AND_SDK_LINK_REQUIRED')
    seen = set()
    for row in require_api34_rows(data):
        source, repeat = row.get('source'), row.get('repeat')
        if source not in (engine.BASELINE, engine.FINAL) or type(repeat) is not int or repeat not in (0, 1) or (source, repeat) in seen:
            raise ValueError('EXACT_COMPOSE_API34_CALIBRATION_REQUIRED')
        seen.add((source, repeat))
        receipt = row.get('receipt')
        if row.get('oracle') != 'COMPOSE' or row.get('smokePatchSha256') != api34.COMPOSE_HASH or row.get('verdict') != 'PASS' or type(row.get('instrumentationExit')) is not int or row['instrumentationExit'] != 0 or not isinstance(receipt, dict):
            raise ValueError('REAL_COMPOSE_API34_PASS_REQUIRED')
        elapsed = receipt.get('callbackElapsedNs')
        if not (receipt.get('completedWithinWait') is True and receipt.get('stageAtDeadline') == 'MAP_READY_CALLBACK' and type(elapsed) is int and 0 <= elapsed < 5_000_000_000 and receipt.get('failureClass') is None and receipt.get('productionCallbackSeparatelyObserved') is False and type(receipt.get('testPid')) is int and receipt['testPid'] > 0 and type(receipt.get('mainPid')) is int and receipt['mainPid'] == receipt['testPid']):
            raise ValueError('EXACT_COMPOSE_API34_CALLBACK_REQUIRED')
    raw_provenance = read_tracked(root, PROVENANCE)
    provenance = json.loads(raw_provenance)
    expected = dict(repository='paulhug/programme-sport', headSha=COMPOSE34_SOURCE,
                    headBranch='diagnostic/native-compose-ready-v1-20261105', event='push',
                    path='.github/workflows/native-compose-ready-v1-diagnostic.yml',
                    status='completed', conclusion='success', runId=COMPOSE34_RUN_ID)
    if not isinstance(provenance, dict) or any(provenance.get(key) != value for key, value in expected.items()):
        raise ValueError('EXACT_COMPOSE_API34_PROVENANCE_REQUIRED')
    if any(type(provenance.get(key)) is not int or provenance[key] <= 0 for key in ('runId', 'runAttempt', 'artifactId')) or provenance.get('htmlUrl') != f'https://github.com/paulhug/programme-sport/actions/runs/{COMPOSE34_RUN_ID}' or not isinstance(provenance.get('artifactSha256'), str) or not re.fullmatch(r'[0-9a-f]{64}', provenance['artifactSha256']) or provenance.get('summarySha256') != hashlib.sha256(raw).hexdigest():
        raise ValueError('COMPOSE_API34_RECEIVED_IDENTIFIERS_OR_HASH_REQUIRED')
    return dict(sdkApi34=sdk_receipt, composeApi34=dict(source=COMPOSE34_SOURCE,
        runId=COMPOSE34_RUN_ID, summarySha256=hashlib.sha256(raw).hexdigest(),
        provenanceSha256=hashlib.sha256(raw_provenance).hexdigest(),
        artifactSha256=provenance['artifactSha256']), independentAuthenticationClaim=False)


def main(args=None):
    args = sys.argv[1:] if args is None else args
    if args not in ([], ['--verify-api34-prerequisites']):
        raise SystemExit('NO_ADDITIONAL_ARGUMENTS_ACCEPTED')
    root = Path(__file__).resolve().parents[2]
    proof = prerequisite(root)  # Keep direct invocation closed even before official SDK lookup.
    if args:
        print(json.dumps(proof, sort_keys=True))
        return 0
    return engine.main(oracle='COMPOSE', required_ref=disk.COMPOSE35_REF, api=35,
        test_class='com.programmesport.adaptive.NativeRouteMapReadySmokeTest',
        overlay_specs=[('tools/native-durability/fixtures/native-ready-smoke-status-0b592.patch', engine.PATCH_HASH),
                       ('tools/native-durability/fixtures/native-compose-ready-smoke-status-0b592.patch', api34.COMPOSE_HASH)],
        prerequisite=prerequisite, output_name='native-compose-api35-ci', reuse_build=True)


if __name__ == '__main__':
    raise SystemExit(main())
