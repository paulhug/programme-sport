import copy
import json
from pathlib import Path
import tempfile
import unittest
from phase_costs import collect, validate, collect_fine_history


def sample():
    return dict(schema=1, synthetic=True, complete=False, elapsedMs=21,
                phases=[dict(phase='INGEST_PAGE', ordinal=0, status='running', startedMs=3, durationMs=None)])


class PhaseTests(unittest.TestCase):
    def test_timeout_metadata_is_retained_as_incomplete(self):
        with tempfile.TemporaryDirectory() as directory:
            output = Path(directory)
            collect(lambda *a, **k: json.dumps(sample()), output)
            self.assertFalse(json.loads((output/'health-phases.json').read_text())['complete'])

    def test_unknown_payload_fields_are_never_saved(self):
        for mutate in [lambda d: d.update(payload='PRIVATE'), lambda d: d['phases'][0].update(source='PRIVATE')]:
            with tempfile.TemporaryDirectory() as directory:
                data=sample(); mutate(data); output=Path(directory)
                collect(lambda *a, **k: json.dumps(data), output)
                self.assertFalse((output/'health-phases.json').exists())
                self.assertNotIn('PRIVATE', (output/'health-phases-unavailable.json').read_text())

    def test_fake_completion_bad_ordinals_and_costs_are_refused(self):
        for mutate in [lambda d: d.update(complete=True), lambda d: d['phases'][0].update(ordinal=4),
                       lambda d: d['phases'][0].update(status='passed', durationMs=50),
                       lambda d: d.update(elapsedMs=True), lambda d: d.update(phases=[])]:
            data=sample(); mutate(data)
            with self.assertRaises(ValueError): validate(data)

    def test_failed_collector_does_not_hide_native_failure(self):
        def unavailable(*a, **k): raise RuntimeError('PRIVATE')
        with tempfile.TemporaryDirectory() as directory:
            collect(unavailable, Path(directory))
            self.assertFalse(json.loads((Path(directory)/'health-phases-unavailable.json').read_text())['complete'])

    def test_fine_costs_require_complete_exact_metadata_and_reject_private_payload(self):
        data=dict(synthetic=True,complete=True,records=3652,finePoints=1095600,sources=2,
                  originalExact=True,openKeyAuthSchemaMs=10,ingestAndConfirmMs=20,pssKbNotPeak=None)
        for prefix in ('coldYear','warmMonth','reopenDay'):
            data.update({prefix+'Ms':30,prefix+'FirstUsefulMs':30,prefix+'FirstIndexProgressMs':None})
        with tempfile.TemporaryDirectory() as directory:
            collect_fine_history(lambda *a, **k: json.dumps(data),Path(directory))
            self.assertEqual(data,json.loads((Path(directory)/'fine-history.json').read_text()))
        for mutate in (lambda d:d.update(complete=False),lambda d:d.update(coordinates='PRIVATE'),
                       lambda d:d.update(finePoints=18000),lambda d:d.update(coldYearMs=True)):
            bad=copy.deepcopy(data);mutate(bad)
            with tempfile.TemporaryDirectory() as directory:
                collect_fine_history(lambda *a, **k:json.dumps(bad),Path(directory))
                self.assertFalse((Path(directory)/'fine-history.json').exists())
                self.assertNotIn('PRIVATE',(Path(directory)/'fine-history-unavailable.json').read_text())


if __name__ == '__main__': unittest.main()


class ReadProfilePrivacyTest(unittest.TestCase):
    def test_profile_accepts_only_fixed_numeric_counters_and_query_plans(self):
        from phase_costs import READ_PHASES, READ_NAMES, validate_read_profile
        import copy
        value=dict(schema=4,synthetic=True,complete=True,revocationArchiveOpens=0,revocationMatchesDeniedBaseline=True,revocationStatusFactCount=2,timingsMs={n:0 for n in READ_NAMES|{'revoked'}},sampledPeakPssKb=0,sampledPeakJavaHeapBytes=0,queryPlans=dict(sqliteVersion='3.46.0',cipherVersion='4.6.1 community',plans={k:['SEARCH r USING INDEX revisions_type_end_time (type=? AND endSecond>?)'] for k in ('overlap','stamp','chunks')}),readings={n:{p:dict(count=0,nanos=0) for p in READ_PHASES} for n in READ_NAMES})
        self.assertEqual(value,validate_read_profile(value))
        for change in (lambda v:v.update(payload='PRIVATE'),lambda v:v['readings']['coldYear']['POINTS'].update(count='PRIVATE'),lambda v:v['queryPlans']['plans']['stamp'].append('PRIVATE\nPAYLOAD'),lambda v:v.update(complete=False),lambda v:v.update(revocationArchiveOpens=1),lambda v:v.update(revocationMatchesDeniedBaseline=False),lambda v:v.update(revocationStatusFactCount='PRIVATE')):
            bad=copy.deepcopy(value);change(bad)
            with self.assertRaises(ValueError):validate_read_profile(bad)

    def test_fresh_process_receipt_keeps_source_and_counts_and_rejects_payload(self):
        from phase_costs import READ_PHASES,validate_process_read
        value=dict(schema=1,synthetic=True,complete=True,source_sha='a'*40,openMs=1,readMs=1,points=1096199,sources=2,originalExact=True,profile={p:dict(count=0,nanos=0) for p in READ_PHASES})
        self.assertEqual(value,validate_process_read(value))
        for key,val in [('payload','PRIVATE'),('source_sha','PRIVATE'),('points',1096200),('complete',False)]:
            bad=dict(value);bad[key]=val
            with self.assertRaises(ValueError):validate_process_read(bad)
