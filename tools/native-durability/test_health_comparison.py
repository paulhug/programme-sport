import copy,json,tempfile,unittest
from pathlib import Path
from compare_health import compare
from phase_costs import READ_NAMES,READ_PHASES

class PairedHealthEvidenceTest(unittest.TestCase):
    def fixture(self,root):
        before='a'*40;after='b'*40
        (root/'baseline-source.json').write_text(json.dumps(dict(production_sha=before,test_driver_sha=after,runtime_diff=[])))
        for side,sha,n,m in [('baseline',before,2,100),('optimized',after,6,60)]:
            d=root/side;d.mkdir()
            (d/'accelerated.json').write_text(json.dumps(dict(source_sha=sha,api=34,acceleration='KVM required',emulatorVersion='37.2.12',gpuMode='software',samsungOfficialSdk=False,status='VALIDÉ INSTRUMENTATION, PAS GALAXY')))
            for name,pid in [('native-dense-health',100),('native-health-process',200)]:
                a=d/name;a.mkdir();(a/'progress.json').write_text(json.dumps(dict(process_pid=pid)))
                (a/'results.json').write_text(json.dumps(dict(complete=True,failure_count=0,ignored_count=0,run_count=1)))
            if n==6:(d/'other-results.json').write_text(json.dumps(dict(complete=True,failure_count=0,ignored_count=0,run_count=4)))
            (d/'native-dense-health/fine-history.json').write_text(json.dumps(dict(complete=True,originalExact=True,records=3652,finePoints=1095600,sources=2,openKeyAuthSchemaMs=1,ingestAndConfirmMs=m)))
            profile={p:dict(count=0,nanos=0) for p in READ_PHASES}
            (d/'native-dense-health/read-profile.json').write_text(json.dumps(dict(schema=4,synthetic=True,complete=True,revocationArchiveOpens=0,revocationMatchesDeniedBaseline=True,revocationStatusFactCount=2,timingsMs={k:m for k in READ_NAMES|{'revoked'}},sampledPeakPssKb=1,sampledPeakJavaHeapBytes=1,queryPlans=dict(sqliteVersion='3.46.0',cipherVersion='4.6.1',plans={k:['SEARCH r USING INDEX revisions_key (key=?)'] for k in ('overlap','stamp','chunks')}),readings={k:profile for k in READ_NAMES})))
            (d/'native-health-process/process-read.json').write_text(json.dumps(dict(schema=1,synthetic=True,complete=True,source_sha=sha,openMs=1,readMs=m,points=1096199,sources=2,originalExact=True,profile=profile)))
    def test_comparison_uses_current_receipts_and_reports_the_actual_gain(self):
        with tempfile.TemporaryDirectory() as t:
            p=Path(t);self.fixture(p);r=compare(p)
            self.assertEqual(40,r['coldMedianReductionPercent']);self.assertTrue(r['firstAggregationGoalMet'])
    def test_missing_failed_or_mixed_evidence_cannot_become_a_speedup(self):
        for case in ('sha','pid','failed','partial','points','revocation','environment','ignored','status'):
            with self.subTest(case=case),tempfile.TemporaryDirectory() as t:
                p=Path(t);self.fixture(p)
                name,field,value={'sha':('accelerated.json','source_sha','c'*40),'pid':('native-health-process/progress.json','process_pid',100),'failed':('native-dense-health/results.json','failure_count',1),'partial':('native-dense-health/read-profile.json','complete',False),'points':('native-health-process/process-read.json','points',1096198),'revocation':('native-dense-health/read-profile.json','revocationArchiveOpens',1),'environment':('accelerated.json','emulatorVersion','37.2.13'),'ignored':('native-dense-health/results.json','ignored_count',1),'status':('accelerated.json','status','NOT_COMPLETED')}[case]
                f=p/'optimized'/name;v=json.loads(f.read_text());v[field]=value;f.write_text(json.dumps(v))
                with self.assertRaises((AssertionError,ValueError)):compare(p)

    def test_zero_duration_never_becomes_a_fictitious_hundred_percent_gain(self):
        with tempfile.TemporaryDirectory() as t:
            p=Path(t);self.fixture(p)
            for side in ('baseline','optimized'):
                f=p/side/'native-dense-health/read-profile.json'
                v=json.loads(f.read_text());v['timingsMs']['revoked']=0;f.write_text(json.dumps(v))
            self.assertIsNone(compare(p)['comparison']['revoked']['reductionPercent'])
