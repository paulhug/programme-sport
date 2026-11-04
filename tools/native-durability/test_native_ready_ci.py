import importlib.util
import json
from pathlib import Path
import unittest
spec = importlib.util.spec_from_file_location('native_ready_ci', Path(__file__).with_name('native_ready_ci.py'))
module = importlib.util.module_from_spec(spec)
spec.loader.exec_module(module)

class NativeReadyCiTest(unittest.TestCase):
    def receipt(self, **changes):
        row = dict(targetHostPackageMatches=True, testPid=77, mainPid=77, completedWithinWait=True, callbackElapsedNs=100, stageAtDeadline='CALLBACK')
        row.update(changes)
        return 'MAP_READY_SMOKE ' + json.dumps(row) + '\n'
    def test_real_pass_requires_instrumentation_success(self):
        self.assertEqual('PASS', module.classify(self.receipt()+'OK (1 test)')[0])
        self.assertEqual('INFRA', module.classify(self.receipt())[0])
    def test_threshold_not_relaxed_and_missing_evidence_not_red(self):
        self.assertEqual('RED', module.classify(self.receipt(callbackElapsedNs=5_000_000_000)+'FAILURES!!!')[0])
        self.assertEqual('RED', module.classify(self.receipt(completedWithinWait=False, callbackElapsedNs=None, stageAtDeadline='GET_MAP_ASYNC_REGISTERED')+'FAILURES!!!')[0])
        self.assertEqual('INFRA', module.classify('INSTRUMENTATION_FAILED: crash')[0])
    def test_wrong_process_and_duplicate_receipt_are_infra(self):
        self.assertEqual('INFRA', module.classify(self.receipt(mainPid=1)+'FAILURES!!!')[0])
        self.assertEqual('INFRA', module.classify(self.receipt()*2+'OK (1 test)')[0])
    def test_only_stable_calibration_authorizes_search(self):
        self.assertEqual('BISECT', module.decision(['PASS']*2,['RED']*2))
        self.assertEqual('NON_REPRODUCTION_NO_CULPRIT',module.decision(['PASS']*2,['PASS']*2))
        self.assertEqual('BASELINE_NOT_REPRODUCED_STOP',module.decision(['RED']*2,['RED']*2))
        self.assertEqual('UNSTABLE_ORACLE_STOP',module.decision(['PASS']*2,['RED','PASS']))
        self.assertEqual('INFRASTRUCTURE_STOP',module.decision(['INFRA'],['PASS']*2))

    def test_logcat_receipt_requires_matching_pid_and_real_instrumentation_verdict(self):
        logcat = '11-04 22:00:00.000 77 88 I System.out: ' + self.receipt()
        self.assertEqual('PASS', module.classify('OK (1 test)', logcat)[0])
        self.assertEqual('INFRA', module.classify('', logcat + 'OK (1 test)')[0])
        self.assertEqual('INFRA', module.classify('OK (1 test)', logcat.replace('77 88', '1 88'))[0])
        self.assertEqual('INFRA', module.classify('OK (1 test)', logcat*2)[0])
        red = '11-04 22:00:00.000 77 88 I System.out: ' + self.receipt(completedWithinWait=False, callbackElapsedNs=None, stageAtDeadline='GET_MAP_ASYNC_REGISTERED')
        self.assertEqual('RED', module.classify('FAILURES!!!', red)[0])
        self.assertEqual('INFRA', module.classify('', red+'FAILURES!!!')[0])
