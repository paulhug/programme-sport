#!/usr/bin/env python3
"""Second, conditional oracle; no SDK replay and no fabricated prerequisite receipt."""
import hashlib
import json
from pathlib import Path
import subprocess
import sys
import native_ready_recovery_ci as sdk
import prepare_native_ready_recovery as disk

# Known INFRA pin: root must replace source/run only after a future genuine four-PASS receipt.
SDK_SOURCE = '21ea99cfdf97c11ba44af0f06c3619d0308dd854'
SDK_RUN_ID = 41944911632
COMPOSE_HASH = 'e4b752dde474356c77b54ab29186eef09c4a499756d3b8cc56ce1218671fe2fb'
PREREQUISITE = 'tools/native-durability/fixtures/sdk-recovery-21ea-summary.json'
PROVENANCE = 'tools/native-durability/fixtures/sdk-recovery-21ea-provenance.json'


def validate_sdk_summary(data):
    if not isinstance(data, dict) or data.get('source') != SDK_SOURCE or data.get('status') != 'NON_REPRODUCTION_NO_CULPRIT' or data.get('smokePatchSha256') != sdk.PATCH_HASH or data.get('oracle') != 'SDK':
        raise ValueError('SDK_SOURCE_OR_NON_REPRODUCTION_REQUIRED')
    rows = data.get('rows')
    if not isinstance(rows, list) or len(rows) != 4:
        raise ValueError('FOUR_REAL_SDK_PASSES_REQUIRED')
    observed = set()
    for row in rows:
        if not isinstance(row, dict):
            raise ValueError('SDK_ROW_REQUIRED')
        source, repeat = row.get('source'), row.get('repeat')
        if source not in (sdk.BASELINE, sdk.FINAL) or type(repeat) is not int or repeat not in (0, 1) or (source, repeat) in observed:
            raise ValueError('EXACT_SDK_CALIBRATION_SOURCES_REQUIRED')
        observed.add((source, repeat))
        receipt = row.get('receipt')
        if row.get('verdict') != 'PASS' or type(row.get('instrumentationExit')) is not int or row['instrumentationExit'] != 0 or not isinstance(receipt, dict):
            raise ValueError('REAL_SDK_PASS_REQUIRED')
        elapsed = receipt.get('callbackElapsedNs')
        if not (receipt.get('targetHostPackageMatches') is True and receipt.get('completedWithinWait') is True and receipt.get('stageAtDeadline') == 'CALLBACK' and type(elapsed) is int and 0 <= elapsed < 5_000_000_000 and type(receipt.get('testPid')) is int and receipt['testPid'] > 0 and type(receipt.get('mainPid')) is int and receipt['mainPid'] == receipt['testPid']):
            raise ValueError('EXACT_SDK_CALLBACK_PROOF_REQUIRED')
    return True


def validate_provenance(data, raw_summary):
    if not isinstance(data, dict):
        raise ValueError('REAL_RECOVERY_PROVENANCE_REQUIRED')
    expected = {'repository': 'paulhug/programme-sport', 'headSha': SDK_SOURCE,
                'headBranch': 'diagnostic/native-ready-v1-recovery-20261105', 'event': 'push',
                'path': '.github/workflows/native-ready-v1-recovery.yml',
                'status': 'completed', 'conclusion': 'success'}
    if any(data.get(key) != value for key, value in expected.items()):
        raise ValueError('EXACT_RECOVERY_RUN_PROVENANCE_REQUIRED')
    if data.get('runId') != SDK_RUN_ID:
        raise ValueError('EXACT_RECEIVED_RECOVERY_RUN_REQUIRED')
    for field in ('runId', 'runAttempt', 'artifactId'):
        if type(data.get(field)) is not int or data[field] <= 0:
            raise ValueError('REAL_RECOVERY_IDENTIFIERS_REQUIRED')
    if data.get('htmlUrl') != f"https://github.com/paulhug/programme-sport/actions/runs/{data['runId']}":
        raise ValueError('RECOVERY_RUN_URL_MISMATCH')
    import re
    if not isinstance(data.get('artifactSha256'), str) or not re.fullmatch(r'[0-9a-f]{64}', data['artifactSha256']):
        raise ValueError('ROOT_RECEIVED_ARTIFACT_HASH_REQUIRED')
    if data.get('summarySha256') != hashlib.sha256(raw_summary).hexdigest():
        raise ValueError('EXACT_RECEIVED_SUMMARY_HASH_REQUIRED')
    return True


def prerequisite(root):
    # Both files must be received from the real completed recovery run and committed by root.
    # They are intentionally absent from preparation; no fallback or remote API mutation.
    values = []
    for relative in (PREREQUISITE, PROVENANCE):
        subprocess.run(['git', 'ls-files', '--error-unmatch', relative], cwd=root, check=True,
                       stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
        path = root / relative
        if path.is_symlink() or path.stat().st_size > 1_048_576:
            raise ValueError('RECOVERY_RECEIPT_SIZE_OR_SYMLINK_REFUSED')
        values.append(path.read_bytes())
    raw_summary, raw_provenance = values
    data = json.loads(raw_summary)
    provenance = json.loads(raw_provenance)
    validate_sdk_summary(data)
    validate_provenance(provenance, raw_summary)
    return {'source': SDK_SOURCE, 'summarySha256': hashlib.sha256(raw_summary).hexdigest(),
            'provenanceSha256': hashlib.sha256(raw_provenance).hexdigest(),
            'rootVerifiedRun': provenance['runId'], 'rootReceivedArtifactSha256': provenance['artifactSha256'],
            'independentAuthenticationClaim': False}


if __name__ == '__main__':
    root = Path(__file__).resolve().parents[2]
    if sys.argv[1:] == ['--verify-sdk-prerequisite']:
        print(json.dumps(prerequisite(root), sort_keys=True))
    elif sys.argv[1:]:
        raise SystemExit('NO_ADDITIONAL_ARGUMENTS_ACCEPTED')
    else:
        raise SystemExit(sdk.main(oracle='COMPOSE',
            required_ref=disk.COMPOSE_REF,
            test_class='com.programmesport.adaptive.NativeRouteMapReadySmokeTest',
            overlay_specs=[('tools/native-durability/fixtures/native-ready-smoke-status-0b592.patch', sdk.PATCH_HASH),
                           ('tools/native-durability/fixtures/native-compose-ready-smoke-status-0b592.patch', COMPOSE_HASH)],
            prerequisite=prerequisite, output_name='native-compose-ready-ci', reuse_build=True))
