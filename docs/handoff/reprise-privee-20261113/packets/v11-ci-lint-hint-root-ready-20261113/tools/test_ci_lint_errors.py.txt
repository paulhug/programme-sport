"""Host-only synthetic Lint/provenance archives; no CI or Android execution."""
import copy
import hashlib
import io
import json
from pathlib import Path
import stat
import subprocess
import sys
import tempfile
import unittest
import zipfile

sys.path.insert(0,str(Path(__file__).parent))
import ci_lint_errors as lint

SOURCE='a'*40
XML=b'''<issues format="6" by="lint 31"><issue id="First" severity="Error" message="first exact error" errorLine1="val actual = source">
<location file="app-ui/src/main/A.kt" line="73" column="9"/></issue>
<issue id="Warn" severity="Warning" message="not an error"><location file="Warning.kt" line="1"/></issue>
<issue id="Second" severity="Fatal" message="second exact error"><location file="B.kt" line="19"/><location file="C.kt" line="21"/></issue></issues>'''


def sarif():
    return {'version':'2.1.0','runs':[{'tool':{'driver':{'name':'Android Lint','rules':[
        {'id':'DefaultError','defaultConfiguration':{'level':'error'}},{'id':'DefaultWarning'}]}},
        'results':[{'ruleId':'ExplicitError','level':'error','message':{'text':'exact SARIF error'},'locations':[
            {'physicalLocation':{'artifactLocation':{'uri':'file:///checkout/My%20File.kt'},'region':{'startLine':5,'startColumn':2,'snippet':{'text':'exact()'}}}}]},
        {'ruleIndex':0,'message':{'text':'default explicitly error'},'locations':[]},
        {'ruleIndex':1,'message':{'text':'SARIF defaults warning, not error'}},
        {'ruleId':'Suppressed','level':'error','message':{'text':'reported but suppressed'},'suppressions':[{'status':'accepted'}]}]}]}


def archive(entries=None):
    out=io.BytesIO()
    with zipfile.ZipFile(out,'w') as z:
        for name,data in entries or [('lint-results-debug.xml',XML),('lint-results-debug.sarif',json.dumps(sarif()))]:z.writestr(name,data)
    return out.getvalue()


def metadata(data):
    return {'id':55,'expired':False,'name':f'samsung-lint-{SOURCE}-44-2','size_in_bytes':len(data),
        'digest':'sha256:'+hashlib.sha256(data).hexdigest(),
        'url':'https://api.github.com/repos/paulhug/programme-sport/actions/artifacts/55',
        'workflow_run':{'id':44,'head_sha':SOURCE}}


def provenance(data,meta=None):
    return lint.verify_provenance(data,meta or metadata(data),source=SOURCE,run=44,attempt=2,artifact=55,repository='paulhug/programme-sport')


class LintErrorsTest(unittest.TestCase):
    def test_agp_hint_is_counted_without_hiding_any_actual_error_or_accepting_unknown_severity(self):
        xml=XML.replace(b'</issues>',b'<issue id="HintOnly" severity="Hint" message="AGP informational hint"/></issues>')
        rows,counts=lint.xml_errors(xml,'lint.xml')
        self.assertEqual(['First','Second'],[row['id'] for row in rows])
        self.assertEqual(1,counts['hint'])
        self.assertEqual(1,counts['warning'])
        for bad in (b'severity="NotASeverity"',b''):
            with self.subTest(bad=bad),self.assertRaises(ValueError):
                lint.xml_errors(xml.replace(b'severity="Hint"',bad),'lint.xml')

    def test_all_xml_errors_include_exact_locations_ids_source_not_first_only(self):
        rows,counts=lint.xml_errors(XML,'lint.xml')
        self.assertEqual(['First','Second'],[r['id'] for r in rows])
        self.assertEqual((73,9),(rows[0]['locations'][0]['line'],rows[0]['locations'][0]['column']))
        self.assertEqual('val actual = source',rows[0]['locations'][0]['source_code'])
        self.assertEqual(['B.kt','C.kt'],[x['file'] for x in rows[1]['locations']])
        self.assertEqual(1,counts['warning']);self.assertEqual(1,counts['fatal'])

    def test_sarif_rule_default_is_followed_but_warning_never_promoted(self):
        rows,counts=lint.sarif_errors(json.dumps(sarif()).encode(),'lint.sarif')
        self.assertEqual(['ExplicitError','DefaultError','Suppressed'],[r['id'] for r in rows])
        self.assertEqual('/checkout/My File.kt',rows[0]['locations'][0]['file'])
        self.assertEqual('exact()',rows[0]['locations'][0]['source_code'])
        self.assertEqual([],rows[1]['locations']);self.assertTrue(rows[2]['suppressed'])
        self.assertEqual(1,counts['warning'])

    def test_zip_enumerates_all_reports_without_claiming_unique_errors_or_lint_pass(self):
        data=archive();result=lint.extract(data,'artifact.zip',provenance(data))
        self.assertEqual(5,result['reported_error_rows']);self.assertEqual(4,result['active_error_rows'])
        self.assertEqual(2,len(result['reports']));self.assertFalse(result['cross_format_deduplication'])
        self.assertFalse(result['lint_pass_claim']);self.assertTrue(result['all_supported_reports_parsed'])
        self.assertTrue(all(row['source_sha']==SOURCE for row in result['errors']))
        self.assertEqual(73,result['errors'][0]['line'])

    def test_each_source_run_attempt_repo_digest_size_or_artifact_mismatch_refused(self):
        data=archive();good=metadata(data)
        for field,bad in [('id',56),('expired',True),('name',f'samsung-lint-{SOURCE}-44-1'),
                          ('digest','sha256:'+'b'*64),('size_in_bytes',len(data)+1),
                          ('url','https://api.github.com/repos/other/repo/actions/artifacts/55')]:
            changed=copy.deepcopy(good);changed[field]=bad
            with self.subTest(field=field),self.assertRaises(ValueError):provenance(data,changed)
        for field,bad in [('id',45),('head_sha','b'*40)]:
            changed=copy.deepcopy(good);changed['workflow_run'][field]=bad
            with self.subTest(field=field),self.assertRaises(ValueError):provenance(data,changed)

    def test_raw_xml_sarif_receipt_binds_actual_report_not_parent_zip_digest(self):
        raw=dict(contract='ci-lint-report-source-v1',repository='paulhug/programme-sport',source_sha=SOURCE,
                 run_id=44,run_attempt=2,artifact_id=55,input_sha256=hashlib.sha256(XML).hexdigest())
        self.assertEqual(2,len(lint.extract(XML,'lint.xml',provenance(XML,raw))['errors']))
        raw['input_sha256']=hashlib.sha256(archive()).hexdigest()
        with self.assertRaises(ValueError):provenance(XML,raw)

    def test_raw_sarif_unknown_location_stays_unknown_never_line_zero(self):
        rows,_=lint.sarif_errors(json.dumps(sarif()).encode(),'lint.sarif')
        self.assertEqual([],rows[1]['locations'])
        data=json.dumps(sarif()).encode()
        receipt=dict(contract='ci-lint-report-source-v1',repository='paulhug/programme-sport',source_sha=SOURCE,
                 run_id=44,run_attempt=2,artifact_id=55,input_sha256=hashlib.sha256(data).hexdigest())
        result=lint.extract(data,'lint.sarif',provenance(data,receipt))
        self.assertIsNone(result['errors'][1]['line'])

    def test_html_only_empty_or_warning_only_is_not_a_lint_pass(self):
        for data in (archive([('lint-results.html','<html>2 errors</html>')]),archive([('readme.txt','no report')])):
            with self.subTest(),self.assertRaisesRegex(ValueError,'No Lint'):lint.extract(data,'x.zip',provenance(data))
        data=b'<issues><issue id="OnlyWarning" severity="Warning" message="warning"/></issues>'
        result=lint.extract(data,'lint.xml',{'source_sha':SOURCE})
        self.assertEqual([],result['errors']);self.assertFalse(result['lint_pass_claim'])

    def test_malformed_supported_report_cannot_disappear_beside_a_valid_report(self):
        data=archive([('lint.xml',XML),('lint.sarif','not-json')])
        with self.assertRaises(ValueError):lint.extract(data,'x.zip',provenance(data))
        with self.assertRaises(Exception):lint.xml_errors(b'<issues><issue>','lint.xml')

    def test_unknown_severity_rule_index_or_conflicting_rule_id_refused(self):
        with self.assertRaises(ValueError):lint.xml_errors(XML.replace(b'severity="Error"',b'severity="Unknown"'),'lint.xml')
        value=sarif();value['runs'][0]['results'][0]['level']='fatal'
        with self.assertRaises(ValueError):lint.sarif_errors(json.dumps(value).encode(),'lint.sarif')
        value=sarif();value['runs'][0]['results'][0]['ruleIndex']=20
        with self.assertRaises(ValueError):lint.sarif_errors(json.dumps(value).encode(),'lint.sarif')
        value=sarif();value['runs'][0]['results'][0]['ruleIndex']=0
        with self.assertRaises(ValueError):lint.sarif_errors(json.dumps(value).encode(),'lint.sarif')

    def test_entities_and_duplicate_json_keys_refused(self):
        with self.assertRaises(ValueError):lint.xml_errors(b'<!DOCTYPE issues [<!ENTITY x "secret">]><issues/>','lint.xml')
        with self.assertRaises(ValueError):lint.sarif_errors(b'{"version":"2.1.0","runs":[],"runs":[]}','lint.sarif')

    def test_duplicate_zip_members_traversal_and_symlinks_refused_without_extraction(self):
        for name in ('../lint.xml','/lint.xml','bad\\lint.xml'):
            data=archive([(name,XML)])
            with self.subTest(name=name),self.assertRaises(ValueError):lint.extract(data,'x.zip',provenance(data))
        import warnings
        with warnings.catch_warnings():
            warnings.simplefilter('ignore');data=archive([('lint.xml',XML),('lint.xml',XML)])
        with self.assertRaisesRegex(ValueError,'Duplicate ZIP'):lint.extract(data,'x.zip',provenance(data))
        out=io.BytesIO()
        with zipfile.ZipFile(out,'w') as z:
            info=zipfile.ZipInfo('lint.xml');info.external_attr=(stat.S_IFLNK|0o777)<<16;z.writestr(info,'outside')
        with self.assertRaisesRegex(ValueError,'symlink'):lint.extract(out.getvalue(),'x.zip',{'source_sha':SOURCE})

    def test_sarif_indexed_artifact_uses_the_declared_file_and_rejects_invalid_index(self):
        value=sarif();run=value['runs'][0]
        run['artifacts']=[{'location':{'uri':'app-ui/Exact.kt'}}]
        run['results'][0]['locations'][0]['physicalLocation']['artifactLocation']={'index':0}
        rows,_=lint.sarif_errors(json.dumps(value).encode(),'lint.sarif')
        self.assertEqual('app-ui/Exact.kt',rows[0]['locations'][0]['file'])
        run['results'][0]['locations'][0]['physicalLocation']['artifactLocation']={'index':1}
        with self.assertRaisesRegex(ValueError,'artifact index'):lint.sarif_errors(json.dumps(value).encode(),'lint.sarif')

    def test_decoded_report_budget_and_windows_zip_roots_are_refused(self):
        from unittest.mock import patch
        data=archive([('lint.xml',XML)])
        with patch.object(lint,'MAX_REPORT',16),self.assertRaisesRegex(ValueError,'Report byte budget'):
            lint.extract(data,'x.zip',provenance(data))
        data=archive([('C:/lint.xml',XML)])
        with self.assertRaisesRegex(ValueError,'Unsafe ZIP'):lint.extract(data,'x.zip',provenance(data))

    def test_boolean_identifiers_are_not_integer_provenance(self):
        data=archive();value=metadata(data);value['id']=True
        with self.assertRaises(ValueError):provenance(data,value)

    def test_cli_emits_both_exact_errors_and_refuses_overwriting_evidence(self):
        with tempfile.TemporaryDirectory() as directory:
            root=Path(directory);data=archive([('lint.xml',XML)])
            (root/'lint.zip').write_bytes(data);(root/'metadata.json').write_text(json.dumps(metadata(data)))
            command=[sys.executable,str(Path(lint.__file__)),'--input',str(root/'lint.zip'),'--metadata',str(root/'metadata.json'),
                     '--source',SOURCE,'--run','44','--attempt','2','--artifact','55','--output',str(root/'errors.json')]
            result=subprocess.run(command,capture_output=True,text=True)
            self.assertEqual(0,result.returncode,result.stderr)
            self.assertEqual(['First','Second'],[x['id'] for x in json.loads((root/'errors.json').read_text())['errors']])
            self.assertEqual(2,subprocess.run(command,capture_output=True).returncode)


class LocalBuildReportTest(unittest.TestCase):
    def setUp(self):
        self.tmp=tempfile.TemporaryDirectory();self.addCleanup(self.tmp.cleanup)
        self.root=Path(self.tmp.name);self.report=self.root/'build/lint.xml';self.receipt=self.root/'build/source.json'
        self.identity=lint.local_identity(SOURCE,44,2,'paulhug/programme-sport',environment={})
    def start(self,inputs=None):
        return lint.start_local(self.root,inputs or [self.report],self.receipt,self.identity)
    def write(self):
        self.report.parent.mkdir(parents=True,exist_ok=True);self.report.write_bytes(XML)
    def extract(self,**kwargs):
        return lint.extract_local(self.root,[self.report],self.receipt,self.identity,**kwargs)

    def test_current_local_report_has_no_invented_artifact_metadata_or_lint_pass(self):
        self.start();self.write();result=self.extract()
        self.assertEqual(['First','Second'],[r['id'] for r in result['errors']])
        self.assertNotIn('artifact_id',result['provenance'])
        self.assertEqual('LOCAL_BUILD_FILES',result['provenance']['origin'])
        self.assertEqual('EXPLICIT_CALLER_BUILD_IDENTITY',result['provenance']['source_binding'])
        self.assertFalse(result['lint_pass_claim'])
        self.assertTrue(result['provenance']['report_files']['build/lint.xml']['sha256'])

    def test_existing_unchanged_report_cannot_gain_retroactive_current_build_provenance(self):
        self.write();self.start()
        with self.assertRaisesRegex(ValueError,'Unchanged report'):self.extract()

    def test_changed_source_run_attempt_or_build_root_refused(self):
        self.start();self.write()
        for key,value in [('source_sha','b'*40),('run_id',45),('run_attempt',3),('repository','other/repo')]:
            changed={**self.identity,key:value}
            with self.subTest(key=key),self.assertRaisesRegex(ValueError,'differs'):
                lint.extract_local(self.root,[self.report],self.receipt,changed)
        other=self.root/'other';other.mkdir()
        with self.assertRaises(ValueError):lint.extract_local(other,[other/'lint.xml'],self.receipt,self.identity)

    def test_report_selection_missing_file_and_build_zip_cannot_be_silently_substituted(self):
        self.start();self.write();other=self.root/'other.sarif';other.write_text(json.dumps(sarif()))
        with self.assertRaisesRegex(ValueError,'selection differs'):
            lint.extract_local(self.root,[self.report,other],self.receipt,self.identity)
        self.report.unlink()
        with self.assertRaises(OSError):self.extract()
        self.report.write_bytes(archive())
        with self.assertRaisesRegex(ValueError,'not an artifact ZIP'):self.extract()

    def test_actual_ci_environment_must_agree_with_explicit_build_identity(self):
        environment=dict(GITHUB_ACTIONS='true',GITHUB_SHA=SOURCE,GITHUB_RUN_ID='44',GITHUB_RUN_ATTEMPT='2',GITHUB_REPOSITORY='paulhug/programme-sport')
        identity=lint.local_identity(SOURCE,44,2,'paulhug/programme-sport',environment)
        self.assertEqual('EXACT_CI_ENVIRONMENT',identity['source_binding'])
        for key in ('GITHUB_SHA','GITHUB_RUN_ID','GITHUB_RUN_ATTEMPT','GITHUB_REPOSITORY'):
            changed={**environment,key:'wrong'}
            with self.subTest(key=key),self.assertRaisesRegex(ValueError,'CI environment'):
                lint.local_identity(SOURCE,44,2,'paulhug/programme-sport',changed)

    def test_failed_real_lint_process_ledger_is_preserved_not_required_to_be_green(self):
        self.start();self.write()
        ledger=self.root/'build/result.json'
        ledger.write_text(json.dumps(dict(scope='lint',sourceCommit=SOURCE,runId='44',runAttempt='2',exitCode=1,cause='lint-failure')))
        result=self.extract(gradle_result=ledger)
        self.assertEqual(1,result['provenance']['gradle_exit_code'])
        self.assertTrue(result['provenance']['gradle_process_ledger_checked'])
        self.assertEqual(2,result['reported_error_rows']);self.assertFalse(result['lint_pass_claim'])
        bad=json.loads(ledger.read_text());bad['sourceCommit']='b'*40;ledger.write_text(json.dumps(bad))
        with self.assertRaisesRegex(ValueError,'ledger source'):self.extract(gradle_result=ledger)

    def test_stale_or_future_file_and_duplicate_input_are_refused(self):
        import os,time
        self.start();self.write();os.utime(self.report,ns=(1,1))
        with self.assertRaisesRegex(ValueError,'Stale/future'):self.extract()
        future=time.time_ns()+10_000_000_000;os.utime(self.report,ns=(future,future))
        with self.assertRaisesRegex(ValueError,'Stale/future'):self.extract()
        with self.assertRaisesRegex(ValueError,'Duplicate local'):lint.local_paths(self.root,[self.report,self.report])

    def test_console_prints_every_error_as_one_safe_line_not_only_the_first(self):
        import contextlib
        self.start();self.write();result=self.extract()
        result['errors'][0]['message']='exact\n::error::not a workflow command'
        out=io.StringIO()
        with contextlib.redirect_stdout(out):lint.emit(result,None,True)
        lines=out.getvalue().splitlines()
        self.assertEqual(3,len(lines));self.assertTrue(lines[0].startswith('LINT_ERROR '));self.assertTrue(lines[1].startswith('LINT_ERROR '))
        self.assertEqual(['First','Second'],[json.loads(line[len('LINT_ERROR '):])['id'] for line in lines[:2]])
        self.assertNotIn('\n::error::',out.getvalue())

    def test_current_build_can_report_both_xml_and_sarif_with_exact_source_paths(self):
        second=self.root/'build/lint.sarif'
        self.start([self.report,second]);self.write();second.write_text(json.dumps(sarif()))
        result=lint.extract_local(self.root,[second,self.report],self.receipt,self.identity)
        self.assertEqual(5,result['reported_error_rows']);self.assertEqual(2,len(result['reports']))
        self.assertEqual({'build/lint.xml','build/lint.sarif'},{r['file'] for r in result['reports']})
        self.assertTrue(all(row['source_sha']==SOURCE for row in result['errors']))
        self.assertNotIn('artifact_id',result['provenance'])

    def test_local_start_and_report_cli_work_without_any_artifact_id(self):
        import os
        environment={**os.environ,'GITHUB_ACTIONS':'false'}
        common=[sys.executable,str(Path(lint.__file__)),'--input',str(self.report),'--build-root',str(self.root),
            '--build-receipt',str(self.receipt),'--source',SOURCE,'--run','44','--attempt','2']
        before=subprocess.run([*common,'--mode','local-start'],capture_output=True,text=True,env=environment)
        self.assertEqual(0,before.returncode,before.stderr)
        self.write();output=self.root/'all-errors.json'
        after=subprocess.run([*common,'--mode','local','--output',str(output),'--console'],capture_output=True,text=True,env=environment)
        self.assertEqual(0,after.returncode,after.stderr)
        self.assertEqual(2,len([line for line in after.stdout.splitlines() if line.startswith('LINT_ERROR ')]))
        self.assertEqual(2,json.loads(output.read_text())['reported_error_rows'])
        bad=subprocess.run([*common,'--mode','local','--artifact','55'],capture_output=True,env=environment)
        self.assertEqual(2,bad.returncode)


if __name__=='__main__':unittest.main()
