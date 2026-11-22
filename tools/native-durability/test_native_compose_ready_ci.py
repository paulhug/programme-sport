"""Synthetic parser fixtures only: never installed at the executed prerequisite path."""
import json
from pathlib import Path
import sys
import unittest
sys.path.insert(0, str(Path(__file__).parent))
import native_ready_recovery_ci as sdk
import native_compose_ready_ci as compose

class NativeComposeReadyCiTest(unittest.TestCase):
    def receipt(self, **changes):
        value = dict(testPid=77, mainPid=77, completedWithinWait=True, callbackElapsedNs=123,
                     stageAtDeadline='MAP_READY_CALLBACK', failureClass=None, productionCallbackSeparatelyObserved=False)
        value.update(changes)
        return 'COMPOSE_MAP_READY_SMOKE ' + json.dumps(value) + '\n'
    def summary(self):
        rows = []
        for source in (sdk.BASELINE, sdk.FINAL):
            for repeat in (0, 1):
                rows.append(dict(source=source, repeat=repeat, verdict='PASS', instrumentationExit=0,
                    receipt=dict(testPid=77,mainPid=77,targetHostPackageMatches=True,completedWithinWait=True,callbackElapsedNs=100,stageAtDeadline='CALLBACK')))
        return dict(oracle='SDK',source=compose.SDK_SOURCE,status='NON_REPRODUCTION_NO_CULPRIT',smokePatchSha256=sdk.PATCH_HASH,rows=rows)
    def test_oracles_cannot_be_confused(self):
        text=self.receipt()+'OK (1 test)'
        self.assertEqual('INFRA',sdk.classify(text)[0])
        self.assertEqual('PASS',sdk.classify(text,oracle='COMPOSE')[0])
        self.assertEqual('INFRA',sdk.classify(text.replace('COMPOSE_MAP_READY_SMOKE','MAP_READY_SMOKE'),oracle='COMPOSE')[0])
    def test_exact_deadline_failure_and_metadata_not_timing(self):
        self.assertEqual('RED',sdk.classify(self.receipt(callbackElapsedNs=5_000_000_000)+'FAILURES!!!',oracle='COMPOSE')[0])
        self.assertEqual('RED',sdk.classify(self.receipt(completedWithinWait=False,callbackElapsedNs=None,stageAtDeadline='MAP_VIEW_FOUND')+'FAILURES!!!',oracle='COMPOSE')[0])
        self.assertEqual('PASS',sdk.classify(self.receipt(javaTerminal='UNKNOWN_MAIN_NOT_RESPONDING')+'OK (1 test)',oracle='COMPOSE')[0])
    def test_logcat_pid_and_junit_separate(self):
        logcat='11-04 22:00:00.000 77 88 I System.out: '+self.receipt()
        self.assertEqual('PASS',sdk.classify('OK (1 test)',logcat,oracle='COMPOSE')[0])
        self.assertEqual('INFRA',sdk.classify('',logcat+'OK (1 test)',oracle='COMPOSE')[0])
        self.assertEqual('INFRA',sdk.classify('OK (1 test)',logcat.replace('77 88','1 88'),oracle='COMPOSE')[0])
    def test_exact_four_sdk_passes_are_prerequisite(self):
        self.assertTrue(compose.validate_sdk_summary(self.summary()))
        for mutate in [lambda x:x.update(source='0'*40),lambda x:x.update(status='BISECT'),lambda x:x.update(rows=x['rows'][:3]),lambda x:x['rows'][0].update(verdict='RED'),lambda x:x['rows'][0].update(receipt=None),lambda x:x['rows'][0].update(repeat=1),lambda x:x['rows'][0]['receipt'].update(callbackElapsedNs=5_000_000_000),lambda x:x.update(oracle='COMPOSE'),lambda x:x.update(source='375a95d15c64011f841c3238eb7edc015dc0517f'),lambda x:x.update(source='e371a853eefa56f2405a63e07ae7bcff1168441b'),lambda x:x.update(source='ea871246115174229b292e7d2d20b708a9c17e62')]:
            value=self.summary();mutate(value)
            with self.assertRaises(ValueError):compose.validate_sdk_summary(value)
    def test_absent_prerequisite_refuses_without_starting_emulator(self):
        import tempfile
        import subprocess
        with tempfile.TemporaryDirectory() as directory:
            with self.assertRaises(subprocess.CalledProcessError):
                compose.prerequisite(Path(directory))

    def test_future_real_run_provenance_must_match_source_path_and_summary_bytes(self):
        import hashlib
        raw=json.dumps(self.summary()).encode()
        # Explicitly synthetic in-memory metadata; never written at the execution paths.
        data=dict(repository='paulhug/programme-sport',headSha=compose.SDK_SOURCE,
                  headBranch='diagnostic/native-ready-v1-recovery-20261105',event='push',
                  path='.github/workflows/native-ready-v1-recovery.yml',status='completed',conclusion='success',
                  runId=compose.SDK_RUN_ID,runAttempt=1,artifactId=34,artifactSha256='a'*64,
                  htmlUrl=f'https://github.com/paulhug/programme-sport/actions/runs/{compose.SDK_RUN_ID}',
                  summarySha256=hashlib.sha256(raw).hexdigest())
        self.assertTrue(compose.validate_provenance(data,raw))
        for field,value in [('headSha','375a95d15c64011f841c3238eb7edc015dc0517f'),('event','workflow_dispatch'),('path','.github/workflows/validate-cycle.yml'),('conclusion','failure'),('runId',True),('runId',compose.SDK_RUN_ID+1),('runId',41939036847),('summarySha256','0'*64),('artifactSha256','not-a-hash')]:
            changed=dict(data);changed[field]=value
            with self.assertRaises(ValueError):compose.validate_provenance(changed,raw)
        with self.assertRaises(ValueError):compose.validate_provenance(data,raw+b' ')
    def test_same_disk_repair_is_admitted_only_for_the_two_exact_branches(self):
        import os
        from unittest.mock import patch
        import prepare_native_ready_recovery as disk
        env=dict(GITHUB_ACTIONS='true',RUNNER_ENVIRONMENT='github-hosted')
        with patch.dict(os.environ,{**env,'GITHUB_REF':disk.COMPOSE_REF},clear=True):
            disk.require_runner()
        with patch.dict(os.environ,{**env,'GITHUB_REF':'refs/heads/diagnostic/other'},clear=True):
            with self.assertRaises(RuntimeError):disk.require_runner()
