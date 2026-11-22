"""Synthetic in-memory instrumentation frames only; no native/SDK result is created."""
import importlib.util
import json
from pathlib import Path
import unittest
spec=importlib.util.spec_from_file_location('status_receipt_runtime',Path(__file__).with_name('native_ready_recovery_ci.py'))
module=importlib.util.module_from_spec(spec)
# Direct execution adds the sibling directory just like the production entry point.
import sys
sys.path.insert(0,str(Path(__file__).parent))
spec.loader.exec_module(module)

class NativeStatusReceiptTest(unittest.TestCase):
    def payload(self, oracle='SDK', **changes):
        value=dict(testPid=77,mainPid=77,targetHostPackageMatches=True,completedWithinWait=True,
                   callbackElapsedNs=123,stageAtDeadline='CALLBACK')
        if oracle=='COMPOSE':
            value.update(stageAtDeadline='MAP_READY_CALLBACK',failureClass=None,productionCallbackSeparatelyObserved=False)
        value.update(changes)
        return json.dumps(value,separators=(',',':'))
    def frame(self,payload=None,oracle='SDK'):
        key='nativeMapReadySmokeReceipt' if oracle=='SDK' else 'nativeComposeMapReadySmokeReceipt'
        return 'INSTRUMENTATION_STATUS: '+key+'='+(payload if payload is not None else self.payload(oracle))+'\nINSTRUMENTATION_STATUS_CODE: 0\n'
    def test_each_exact_key_is_sufficient_without_a_println_or_logcat_copy(self):
        for oracle in ('SDK','COMPOSE'):
            self.assertEqual('PASS',module.classify(self.frame(oracle=oracle)+'OK (1 test)\n',oracle=oracle)[0])
    def test_duplicate_custom_or_cross_oracle_keys_are_ambiguous(self):
        frame=self.frame()
        self.assertEqual('INFRA',module.classify(frame*2+'OK (1 test)')[0])
        self.assertEqual('INFRA',module.classify(frame+self.frame(oracle='COMPOSE')+'OK (1 test)')[0])
        self.assertEqual('INFRA',module.classify(self.frame(oracle='COMPOSE')+'OK (1 test)')[0])
    def test_key_must_match_exact_status_prefix(self):
        for frame in (self.frame().replace('Receipt=','ReceiptExtra='),self.frame().replace('INSTRUMENTATION_STATUS: native','INSTRUMENTATION_RESULT: native'),self.frame().replace('INSTRUMENTATION_STATUS: native','INSTRUMENTATION_STATUS: stream=native')):
            self.assertEqual('INFRA',module.classify(frame+'OK (1 test)')[0])
    def test_identical_custom_and_legacy_are_one_measurement_but_conflicts_refuse(self):
        value=self.payload();legacy='MAP_READY_SMOKE '+value+'\n'
        logged='11-05 01:00:00.000 77 88 I System.out: '+legacy
        self.assertEqual('PASS',module.classify(self.frame(value)+legacy+'OK (1 test)',logged)[0])
        self.assertEqual('INFRA',module.classify(self.frame(value)+legacy.replace('123','124')+'OK (1 test)')[0])
        self.assertEqual('INFRA',module.classify(self.frame(value)+'OK (1 test)',logged.replace('77 88','1 88'))[0])
    def test_payload_and_logcat_never_supply_the_junit_verdict(self):
        self.assertEqual('INFRA',module.classify(self.frame())[0])
        for suffix in ('FAILURES!!!\n','INSTRUMENTATION_STATUS_CODE: -2\n','INSTRUMENTATION_RESULT: shortMsg=Process crashed.\n'):
            self.assertEqual('INFRA',module.classify(self.frame()+'OK (1 test)\n'+suffix)[0])
        self.assertEqual('INFRA',module.classify(self.frame(), 'OK (1 test)')[0])
        self.assertEqual('INFRA',module.classify(self.frame(self.payload(javaTerminal='OK (1 test)')))[0])
        self.assertEqual('INFRA',module.classify(self.frame()+'OK (1 test)\nOK (1 test)\n')[0])
    def test_malformed_nonobject_or_duplicate_fields_do_not_fall_back(self):
        for value in ('{','[]','null',self.payload()[:-1]+',"testPid":77}'):
            self.assertEqual('INFRA',module.classify(self.frame(value)+'OK (1 test)')[0])
            self.assertEqual('INFRA',module.classify(self.frame(value)+'MAP_READY_SMOKE '+self.payload()+'\nOK (1 test)')[0])
    def test_pid_and_deadline_are_unchanged(self):
        self.assertEqual('INFRA',module.classify(self.frame(self.payload(mainPid=1))+'OK (1 test)')[0])
        for oracle in ('SDK','COMPOSE'):
            payload=self.payload(oracle,callbackElapsedNs=5_000_000_000)
            self.assertEqual('RED',module.classify(self.frame(payload,oracle)+'FAILURES!!!\n',oracle=oracle)[0])
        self.assertEqual('INFRA',module.classify('OK (1 test)\n')[0])
    def test_custom_receipt_survives_absent_rolling_logcat_marker(self):
        self.assertEqual('PASS',module.classify(self.frame()+'OK (1 test)', 'Unrelated bounded rolling logs only')[0])

    def test_malformed_contract_is_infra_but_a_real_typed_timeout_is_red(self):
        for field,value in [('completedWithinWait','false'),('completedWithinWait',0),('callbackElapsedNs','123'),('callbackElapsedNs',True),('callbackElapsedNs',-1),('stageAtDeadline',None)]:
            payload=self.payload(**{field:value})
            self.assertEqual('INFRA',module.classify(self.frame(payload)+'FAILURES!!!\n')[0])
        data=json.loads(self.payload(completedWithinWait=False));data.pop('callbackElapsedNs')
        self.assertEqual('INFRA',module.classify(self.frame(json.dumps(data))+'FAILURES!!!\n')[0])
        valid=self.payload(completedWithinWait=False,callbackElapsedNs=None,stageAtDeadline='GET_MAP_ASYNC_REGISTERED')
        self.assertEqual('RED',module.classify(self.frame(valid)+'FAILURES!!!\n')[0])
