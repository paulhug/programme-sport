#!/usr/bin/env python3
"""Compare validated native receipts; absent or mixed evidence is never a speedup."""
import argparse,json,statistics
from pathlib import Path
from phase_costs import validate_read_profile,validate_process_read

def compare(root):
    root=Path(root);pairs=[]
    environments=[]
    source=json.loads((root/'baseline-source.json').read_text())
    assert source['runtime_diff']==[]
    for side,sha in [('baseline',source['production_sha']),('optimized',source['test_driver_sha'])]:
        d=root/side
        run=json.loads((d/'accelerated.json').read_text())
        assert run['source_sha']==sha and run['api']==34
        assert run['status']=='VALIDÉ INSTRUMENTATION, PAS GALAXY'
        assert 'KVM' in run['acceleration']
        assert run.get('emulatorVersion') and run.get('gpuMode')=='software' and run.get('samsungOfficialSdk') is False
        environments.append({k:run.get(k) for k in ('api','emulatorVersion','gpuMode','samsungOfficialSdk')})
        f=json.loads((d/'native-dense-health/fine-history.json').read_text())
        assert f['complete'] is True and f['originalExact'] is True
        assert (f['records'],f['finePoints'],f['sources'])==(3652,1095600,2)
        p=validate_read_profile(json.loads((d/'native-dense-health/read-profile.json').read_text()))
        process=validate_process_read(json.loads((d/'native-health-process/process-read.json').read_text()))
        assert process['source_sha']==sha
        progress=[json.loads((d/name/'progress.json').read_text()) for name in ('native-dense-health','native-health-process')]
        assert progress[0]['process_pid']!=progress[1]['process_pid'],'Same process cannot prove a process reopen'
        results=list(d.glob('**/*results.json'));assert results
        count=0
        for r in results:
            v=json.loads(r.read_text());assert v['complete'] is True and v['failure_count']==0 and v['ignored_count']==0
            count+=v['run_count']
        assert count==(2 if side=='baseline' else 6),(side,count)
        pairs.append(dict(source_sha=sha,tests=count,openMs=f['openKeyAuthSchemaMs'],ingestMs=f['ingestAndConfirmMs'],
            timingsMs=p['timingsMs'],revocationArchiveOpens=p['revocationArchiveOpens'],revocationMatchesDeniedBaseline=p['revocationMatchesDeniedBaseline'],revocationStatusFactCount=p['revocationStatusFactCount'],sampledPeakPssKb=p['sampledPeakPssKb'],sampledPeakJavaHeapBytes=p['sampledPeakJavaHeapBytes'],
            processOpenMs=process['openMs'],processReadMs=process['readMs'],profile=p['readings'],queryPlans=p['queryPlans']))
    assert environments[0]==environments[1],'Environment mismatch'
    before,after=pairs
    changes={key:dict(before=before['timingsMs'][key],after=after['timingsMs'][key],
        reductionPercent=(round(100*(1-after['timingsMs'][key]/before['timingsMs'][key]),2) if before['timingsMs'][key]>0 else None)) for key in before['timingsMs']}
    medians=[statistics.median(v['timingsMs'][k] for k in ('coldYear','coldRebuild1','coldRebuild2')) for v in pairs]
    return dict(schema=1,classification='PAIRED_SQLCIPHER_ART_API34_KVM_SYNTHETIC_NOT_GALAXY',
        environment=environments[0],baseline=before,optimized=after,comparison=changes,coldMedianMs=dict(before=medians[0],after=medians[1]),
        coldMedianReductionPercent=round(100*(1-medians[1]/medians[0]),2),
        firstAggregationGoalMet=changes['coldYear']['reductionPercent']>=30,
        memory='200ms sampled maxima, not an absolute peak',
        limitations=['Disposable emulator; no physical Galaxy or TalkBack claim','Independent archive transactions; PHANTOM-02 and SEC-O2 unchanged'])
if __name__=='__main__':
    p=argparse.ArgumentParser(description=__doc__);p.add_argument('--root',required=True,type=Path);a=p.parse_args()
    result=compare(a.root);(a.root/'health-comparison.json').write_text(json.dumps(result,indent=2)+'\n')
    print('HEALTH_COMPARISON '+json.dumps(result,ensure_ascii=False))
