from copy import deepcopy
import hashlib
import json
import os
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest
from unittest.mock import patch

sys.path.insert(0, str(Path(__file__).resolve().parent))
import report


class ProposalTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.original = report.load()

    def setUp(self):
        self.data = deepcopy(self.original)

    def invalid(self, message):
        with self.assertRaisesRegex(report.InvalidProposal, message):
            report.validate(self.data)

    def row(self, collection, key, value):
        return next(x for x in self.data['bindings'][collection] if x[key] == value)

    def test_complete_inventory_and_schema_are_valid_without_runtime_changes(self):
        proof = report.validate(self.data)
        self.assertEqual([], proof['protected_changes'])
        for target, source, key in [('quality_compatibility','qualities','quality_id'),
                                    ('exercises','exercises','exercise_id'),('tests','tests','test_id'),('sports','sports','sport_id')]:
            self.assertEqual({x['id'] for x in self.data['pack'][source]}, {x[key] for x in self.data['bindings'][target]})

    def test_c1_reception_still_rejects_untracked_application_code(self):
        self.assertTrue((report.ROOT/report.C1_CONTEXT).is_file())
        original_git=report.git
        def listed(root,*args):
            value=original_git(root,*args)
            if args==('ls-files','--others','--exclude-standard'):
                value+='\napp-ui/src/main/SYNTHETIC-Forbidden.kt'
            return value
        with patch.object(report,'git',side_effect=listed):
            with self.assertRaisesRegex(report.InvalidProposal,'Protected Android/runtime'):
                report.runtime_protection(report.ROOT,report.ANDROID_BASELINE)

    def test_report_is_deterministic_from_independently_loaded_inputs(self):
        self.assertEqual(report.rendered(report.load()), report.rendered(report.load()))

    def test_generation_does_not_mutate_application_or_proposal_inputs(self):
        paths = report.git(report.ROOT,'ls-files').splitlines()
        paths = [p for p in paths if '/src/' in p or p.endswith(('.gradle.kts','.properties'))]
        paths += [str(report.PROPOSAL/n) for n in ('ontology.proposal.json','bindings.proposal.json','solver-registry.proposal.json')]
        before = {p:report.digest(report.ROOT/p) for p in paths}
        report.rendered(self.data)
        self.assertEqual(before, {p:report.digest(report.ROOT/p) for p in paths})

    def test_cli_reproduces_identical_outputs_in_two_directories(self):
        with tempfile.TemporaryDirectory() as directory:
            a,b = Path(directory)/'a',Path(directory)/'b'
            for path in (a,b):
                subprocess.run([sys.executable,str(report.ROOT/'tools/le_chemin_c0/report.py'),'--write','--report-dir',str(path)],check=True,capture_output=True)
            self.assertEqual({p.name:report.digest(p) for p in a.iterdir()}, {p.name:report.digest(p) for p in b.iterdir()})

    def test_cli_check_rejects_an_edited_generated_report(self):
        with tempfile.TemporaryDirectory() as directory:
            path=Path(directory)
            for name,text in report.rendered(self.data).items():(path/name).write_text(text)
            (path/'COVERAGE.json').write_text('{}\n')
            with self.assertRaisesRegex(report.InvalidProposal,'Stale generated report'):
                report.main(['--check','--report-dir',str(path)])

    def test_missing_exercise_is_named(self):
        self.data['bindings']['exercises'] = self.data['bindings']['exercises'][1:]
        self.invalid('missing=.*walk')

    def test_extra_exercise_is_rejected(self):
        row=deepcopy(self.data['bindings']['exercises'][0]);row['exercise_id']='invented'
        self.data['bindings']['exercises'].append(row)
        self.invalid('extra=.*invented')

    def test_duplicate_exercise_is_rejected(self):
        self.data['bindings']['exercises'].append(deepcopy(self.data['bindings']['exercises'][0]))
        self.invalid('duplicate identifier')

    def test_no_exercise_can_be_attached_to_nothing(self):
        self.data['bindings']['exercises'][0]['capacity_links']=[]
        self.invalid('Unattached source')

    def test_missing_test_is_rejected(self):
        self.data['bindings']['tests'].pop()
        self.invalid('tests: missing=')

    def test_missing_quality_is_rejected(self):
        self.data['bindings']['quality_compatibility'].pop()
        self.invalid('quality_compatibility: missing=')

    def test_missing_sport_is_rejected(self):
        self.data['bindings']['sports'].pop()
        self.invalid('sports: missing=')

    def test_dangling_capacity_is_rejected(self):
        self.data['bindings']['exercises'][0]['capacity_links'][0]['capacity_id']='energy.invented'
        self.invalid('Dangling capacity')

    def test_unknown_parent_family_is_rejected(self):
        self.data['ontology']['capacities'][0]['family_id']='invented'
        self.invalid('Unknown family')

    def test_duplicate_capacity_is_rejected(self):
        self.data['ontology']['capacities'].append(deepcopy(self.data['ontology']['capacities'][0]))
        self.invalid('capacities: duplicate')

    def test_existing_transfer_weights_cannot_be_reallocated(self):
        self.data['bindings']['exercises'][0]['source_transfers']['aerobic']=99
        self.invalid('Invented transfer weight')

    def test_legacy_direct_attachment_cannot_be_promoted(self):
        self.data['bindings']['exercises'][0]['source_direct']=['aerobic']
        self.invalid('Changed legacy direct attachment')

    def test_legacy_fatigue_weights_cannot_change(self):
        self.data['bindings']['sports'][0]['source_fatigue']['aerobic']=99
        self.invalid('Changed legacy fatigue weights')

    def test_existing_recovery_parameters_cannot_change(self):
        self.data['bindings']['quality_compatibility'][0]['legacy_parameters']['hc']=99
        self.invalid('Legacy recovery parameters changed')

    def test_protocol_unit_cannot_change(self):
        self.row('tests','test_id','hang_max')['source_unit']='kg'
        self.invalid('Changed test protocol')

    def test_protocol_version_cannot_change(self):
        self.row('tests','test_id','hang_max')['source_version']='invented'
        self.invalid('Changed test protocol')

    def test_seconds_of_hanging_cannot_be_claimed_as_measured_grip_force(self):
        row=self.row('tests','test_id','hang_max')
        next(e for e in row['capacity_links'] if e['capacity_id']=='muscle.grip_strength')['assessment_kind']='QUALIFIED_PROTOCOL'
        self.invalid('Protocol unit cannot directly measure')

    def test_shuttle_count_cannot_be_claimed_as_measured_aerobic_watts(self):
        self.row('tests','test_id','leger_20m')['capacity_links'][0]['assessment_kind']='QUALIFIED_PROTOCOL'
        self.invalid('Protocol unit cannot directly measure')

    def test_unguided_submaximal_reference_is_not_silently_standardized(self):
        self.row('tests','test_id','pushup_submax')['capacity_links'][0]['assessment_kind']='QUALIFIED_PROTOCOL'
        self.invalid('No identified guided protocol')

    def test_undeclared_motion_facet_is_rejected(self):
        row=self.row('exercises','exercise_id','hip90')
        next(e for e in row['capacity_links'] if 'facets' in e)['facets']['axis']='invented'
        self.invalid('Undeclared facet')

    def test_owner_fingerprint_cannot_be_stale(self):
        self.data['registry']['solvers'][0]['owner']['sha256']='0'*64
        self.invalid('Owner fingerprint mismatch')

    def test_source_path_cannot_escape_the_core(self):
        self.data['registry']['solvers'][0]['owner']['path']='engine-core/src/main/../../secret.kt'
        self.invalid('Owner must reference existing core')

    def test_qualification_anchor_must_exist(self):
        self.data['registry']['solvers'][0]['qualification_test_paths']=['engine-core/src/test/kotlin/com/programmesport/InventedTest.kt']
        self.invalid('Missing qualification anchor')

    def test_required_existing_owner_cannot_be_omitted(self):
        self.data['registry']['solvers']=[s for s in self.data['registry']['solvers'] if s['id']!='legacy.swim_school']
        self.invalid('Existing owner omitted')

    def test_safety_gate_cannot_be_promoted_to_prescription_method(self):
        next(s for s in self.data['registry']['solvers'] if s['id']=='legacy.combat_training')['counts_as_method']=True
        self.invalid('registry:')

    def test_c0_does_not_add_dose_methods(self):
        self.data['registry']['method_records']=[{'id':'invented-dose'}]
        self.invalid('registry:')

    def test_registry_dispatch_cannot_be_enabled_by_the_proposal(self):
        self.data['registry']['dispatch_enabled']=True
        self.invalid('registry:')

    def test_ontology_cannot_be_activated_by_the_proposal(self):
        self.data['ontology']['runtime_enabled']=True
        self.invalid('ontology:')

    def test_android_baseline_cannot_be_replaced_to_mask_runtime_changes(self):
        self.data['baseline']['source_sha']='0'*40
        self.invalid('qualified Android baseline cannot be replaced')

    def test_matching_protocol_and_method_scopes_are_required(self):
        solver=next(s for s in self.data['registry']['solvers'] if s['id']=='legacy.grip_programs')
        next(s for s in solver['supports'] if s['capacity_id']=='muscle.grip_endurance')['scope_id']='another_scope'
        row=next(c for c in report.coverage(self.data)['capacities'] if c['capacity_id']=='muscle.grip_endurance')
        self.assertEqual('PARTIELLE',row['status'])
        self.invalid('Unknown registered scope')

    def test_many_exercises_alone_do_not_qualify_eccentric_tolerance(self):
        row=next(c for c in report.coverage(self.data)['capacities'] if c['capacity_id']=='muscle.eccentric_tolerance')
        self.assertTrue(row['exercise_ids'])
        self.assertEqual('SANS_METHODE_OU_TEST_FIABLE',row['status'])

    def test_hanging_endurance_does_not_qualify_grip_force(self):
        rows={c['capacity_id']:c for c in report.coverage(self.data)['capacities']}
        self.assertEqual('PARTIELLE',rows['muscle.grip_endurance']['status'])
        self.assertNotEqual('COUVERTE',rows['muscle.grip_strength']['status'])

    def test_readers_schedulers_and_gates_are_visible_but_not_methods(self):
        row=next(c for c in report.coverage(self.data)['capacities'] if c['capacity_id']=='skill.combat')
        self.assertIn('legacy.combat_training',{s['solver_id'] for s in row['support_only_owners']})
        self.assertFalse(row['method_support'])
        self.assertEqual('SANS_METHODE_OU_TEST_FIABLE',row['status'])


    def test_m1_definitions_are_distinct_and_have_no_invented_duration(self):
        caps={c['id']:c for c in self.data['ontology']['capacities']}
        texts=[caps[c]['definition_fr'] for c in ('muscle.power','energy.anaerobic_power','energy.anaerobic_capacity')]
        self.assertEqual(3,len(set(texts)))
        self.assertTrue(all(not any(char.isdigit() for char in text) for text in texts))
        self.assertIn('geste isolé',texts[0]);self.assertIn('répété ou non',texts[1]);self.assertIn('prolonger',texts[2])

    def test_skill_aliases_keep_historical_ids(self):
        for sport,cid in [('run','skill.running'),('bike','skill.cycling'),('swim','skill.swimming'),('climb','skill.climbing'),('combat','skill.combat')]:
            self.assertEqual(cid,report.resolve_capacity(self.data,'skill.'+sport)['id'])

    def test_versioned_sport_extension_needs_no_engine_change(self):
        self.assertIsNone(report.resolve_capacity(self.data,'skill.row'))
        self.data['ontology']['sport_catalogue']['version']='1.1-proposal'
        self.data['ontology']['sport_catalogue']['extensions'].append('row')
        self.assertEqual('skill.row',report.resolve_capacity(self.data,'skill.row')['id'])
        report.validate(self.data)

    def test_unmapped_discipline_remains_unqualified(self):
        cap=report.resolve_capacity(self.data,'skill.unmapped:parachutisme')
        self.assertTrue(cap['unqualified']);self.assertIsNone(report.resolve_capacity(self.data,'skill.unmapped:'))
        edge=self.row('tests','test_id','run_5k')['capacity_links'][0]
        edge.update(capacity_id=cap['id'],assessment_kind='QUALIFIED_PROTOCOL',facets={})
        self.invalid('Unknown discipline is unqualified')

    def test_stable_identifier_cannot_be_renamed(self):
        self.data['ontology']['capacities'][0]['id']='energy.replacement'
        self.invalid('Stable capacity identifier removed')

    def test_energy_modality_is_not_optional_on_the_capability(self):
        del self.data['ontology']['capacities'][0]['facets']['modality']
        self.invalid('Energy modality missing')

    def test_protocol_cannot_claim_a_different_modality(self):
        row=self.row('tests','test_id','run_5k');row['capacity_links'][0]['facets']['modality']='swim'
        self.invalid('Protocol scope capability/facet mismatch')

    def test_unknown_modality_is_rejected(self):
        self.row('sports','sport_id','run')['capacity_links'][0]['facets']={'modality':'invented'}
        self.invalid('Undeclared facet')

    def test_scope_typo_cannot_create_a_new_scope(self):
        self.data['registry']['solvers'][0]['supports'][0]['scope_id']='typo'
        self.invalid('Unknown registered scope')

    def test_approval_cannot_be_invented(self):
        self.data['scopes']['scopes'][0]['status']='APPROVED_BY_CLAUDE'
        self.invalid('scopes:')

    def test_contains_cannot_implicitly_transfer_between_modalities(self):
        sc=self.data['scopes']['scopes'][0]
        sc['contains']=[{'scope_id':sc['id'],'status':'PROPOSED','justification_fr':'candidate','limitation_fr':'none'}]
        self.invalid('reflexive')

    def test_relation_requires_justification_and_explicit_status(self):
        sc=next(sc for sc in self.data['scopes']['scopes'] if sc['adapts_to'])
        del sc['adapts_to'][0]['justification_fr']
        self.invalid('scopes:')

    def test_preparer_is_never_a_method(self):
        sol=next(s for s in self.data['registry']['solvers'] if s['role']=='PREPARER')
        sol['counts_as_method']=True
        self.invalid('registry:')

    def test_filename_only_cannot_qualify_scope(self):
        sol=self.data['registry']['solvers'][0]
        sol['supports'][0]['support_kind']='QUALIFIED_SCOPED'
        self.invalid('needs named scope test|registry:')

    def test_arbitrary_named_test_is_not_an_audited_proof(self):
        edge=self.data['registry']['solvers'][0]['supports'][0]
        edge['support_kind']='QUALIFIED_SCOPED'
        edge['qualification_tests']=[dict(id='fake',path='private',name='unrelated',scope_id=edge['scope_id'],capacity_id=edge['capacity_id'],facets=edge['facets'],protocol_ids=[],body_sha256='0'*64,relevance_fr='Claim is not proof')]
        self.invalid('No audited named scope test')

    def test_scope_protocol_must_link_back_to_the_same_scope(self):
        self.data['scopes']['scopes'][0]['protocol_ids']=['hang_max']
        self.invalid('unrelated protocol|missing from scope|not associated')

    def test_proposed_scope_does_not_prove_constructed_even_with_a_claimed_support(self):
        sol=next(s for s in self.data['registry']['solvers'] if s['id']=='legacy.grip_programs')
        edge=next(e for e in sol['supports'] if e['capacity_id']=='muscle.grip_endurance')
        edge['support_kind']='QUALIFIED_SCOPED';edge['qualification_tests']=[{'name':'claimed'}]
        row=next(c for c in report.coverage(self.data)['capacities'] if c['capacity_id']==edge['capacity_id'])
        self.assertNotEqual('COUVERTE',row['status']);self.assertIn('SCOPE_APPROVAL_PENDING',row['gap_codes'])

    def test_c1_candidates_are_not_scope_approvals(self):
        self.assertEqual(202,len(self.data['c1']['candidates']))
        self.assertTrue(all(c['status']=='PROPOSED' for c in self.data['c1']['candidates']))
        self.data['c1']['candidates'][0]['status']='APPROVED_BY_CLAUDE'
        self.invalid('c1:')

    def test_scope_facet_must_match_conditions(self):
        sc=next(c for c in self.data['scopes']['scopes'] if c['facets'].get('modality')=='run')
        sc['conditions']['modality']='swim'
        self.invalid('Scope modality disagrees')


    def named_record(self):
        import re
        solver=self.data['registry']['solvers'][0];edge=solver['supports'][0]
        path=solver['qualification_test_paths'][0];text=(report.ROOT/path).read_text()
        matches=list(re.finditer(r'@Test(?:\([^)]*\))?\s+fun\s+(?:`([^`]+)`|([A-Za-z_][A-Za-z0-9_]*))\s*\(',text))
        name=matches[0][1] or matches[0][2];body=text[matches[0].start():matches[1].start() if len(matches)>1 else len(text)]
        return edge,dict(id=path+'#'+name,path=path,name=name,capacity_id=edge['capacity_id'],scope_id=edge['scope_id'],facets=edge['facets'],protocol_ids=[],body_sha256=hashlib.sha256(body.encode()).hexdigest(),relevance_fr='Candidate only, not a reviewed qualification')

    def test_named_test_wrong_scope_cannot_prove_support(self):
        edge,test=self.named_record();test['scope_id']='other';edge['qualification_tests']=[test]
        self.invalid('Named test scope/facet mismatch')

    def test_named_test_wrong_protocol_is_rejected(self):
        edge,test=self.named_record();test['protocol_ids']=['hang_max'];edge['qualification_tests']=[test]
        self.invalid('Named test protocol mismatch')

    def test_named_test_must_exist_as_an_annotated_test(self):
        edge,test=self.named_record();test['name']='Invented';edge['qualification_tests']=[test]
        self.invalid('Named @Test does not exist')

    def test_named_test_body_cannot_be_stale(self):
        edge,test=self.named_record();test['body_sha256']='0'*64;edge['qualification_tests']=[test]
        self.invalid('Named test body fingerprint mismatch')

    def test_c1_swimming_cannot_map_to_running_scope(self):
        c=next(c for c in self.data['c1']['candidates'] if 'energy.aerobic_base' in c['capacityIds'] and 'modality=swim' in c['candidateScopeId'])
        c['candidate_scope_ids']=['energy.aerobic_base:flat_running_performance:modality_run']
        self.invalid('C1 modality mismatch|Unknown energetic modality')

    def test_trail_is_not_mapped_to_flat_running_automatically(self):
        c=next(c for c in self.data['c1']['candidates'] if 'energy.aerobic_base' in c['capacityIds'] and '__disc=trail' in c['candidateScopeId'])
        self.assertEqual([],c['candidate_scope_ids'])
        c['candidate_scope_ids']=['energy.aerobic_base:flat_running_performance:modality_run']
        self.invalid('Unknown energetic modality or distinct discipline')

    def test_proxy_protocol_is_not_exported_as_qualified_for_c1(self):
        sc=next(sc for sc in self.data['scopes']['scopes'] if sc['capacity_id']=='muscle.grip_strength' and 'hang_max' in sc['associated_protocol_ids'])
        self.assertNotIn('hang_max',sc['protocol_ids'])
        sc['protocol_ids'].append('hang_max')
        self.invalid('unqualified protocol')

    def test_unit_families_are_not_free_strings(self):
        self.data['ontology']['capacities'][0]['indicator_unit_ids']=['invented']
        self.invalid('Unknown indicator unit')

class RuntimeBoundaryTest(unittest.TestCase):
    def setUp(self):
        self.tmp=tempfile.TemporaryDirectory();self.addCleanup(self.tmp.cleanup)
        self.root=Path(self.tmp.name)
        self.env=dict(os.environ,GIT_CONFIG_GLOBAL=os.devnull,GIT_CONFIG_NOSYSTEM='1')
        for key in ('GIT_DIR','GIT_WORK_TREE','GIT_INDEX_FILE'):self.env.pop(key,None)
        self.command('init','-q')
        self.source=self.root/'engine-core/src/main/Synthetic.kt';self.source.parent.mkdir(parents=True)
        self.source.write_text('// SYNTHETIC C0 boundary fixture\n')
        self.command('add','.')
        self.command('-c','user.name=C0 fixture','-c','user.email=c0-fixture@example.invalid','commit','-qm','synthetic baseline')
        self.baseline=self.command('rev-parse','HEAD').strip()

    def command(self,*args):
        return subprocess.check_output(['git','-C',str(self.root),*args],env=self.env,text=True,stderr=subprocess.STDOUT)

    def test_modified_runtime_file_is_refused(self):
        self.source.write_text('// changed\n')
        with self.assertRaisesRegex(report.InvalidProposal,'Protected Android/runtime'):
            report.unchanged_runtime(self.root,self.baseline)

    def test_untracked_runtime_file_is_also_refused(self):
        new=self.root/'app-ui/src/main/Unexpected.kt';new.parent.mkdir(parents=True);new.write_text('// new runtime code\n')
        with self.assertRaisesRegex(report.InvalidProposal,'Protected Android/runtime'):
            report.unchanged_runtime(self.root,self.baseline)

    def test_isolated_proposal_file_is_allowed(self):
        new=self.root/'proposals/le-chemin/c0-v1/proposal.json';new.parent.mkdir(parents=True);new.write_text('{}\n')
        self.assertEqual([],report.unchanged_runtime(self.root,self.baseline)['protected_changes'])

    def received_overlay(self):
        self.source.write_text('// SYNTHETIC reviewed backup delta\n')
        self.command('add','.')
        self.command('-c','user.name=C0 fixture','-c','user.email=c0-fixture@example.invalid','commit','-qm','reviewed backup')
        return {'receiving_baseline_sha':self.baseline, 'backup_source_sha':self.command('rev-parse','HEAD').strip(),
                'backup_files_sha256':{str(self.source.relative_to(self.root)):report.digest(self.source)}}

    def test_integration_checks_actual_receiving_base_and_exact_backup_delta(self):
        proof=report.integration_runtime(self.root,self.received_overlay())
        self.assertEqual(self.baseline,proof['baseline_sha'])
        self.assertEqual([],proof['protected_changes'])

    def test_integration_rejects_changed_reviewed_backup_bytes(self):
        context=self.received_overlay();self.source.write_text('// unreviewed runtime change\n')
        with self.assertRaisesRegex(report.InvalidProposal,'Received backup fingerprint mismatch'):
            report.integration_runtime(self.root,context)

    def test_integration_rejects_unrelated_runtime_changes(self):
        context=self.received_overlay()
        new=self.root/'app-ui/src/main/Unexpected.kt';new.parent.mkdir(parents=True);new.write_text('// unreviewed\n')
        with self.assertRaisesRegex(report.InvalidProposal,'Protected Android/runtime'):
            report.integration_runtime(self.root,context)

    def test_integration_allowlist_cannot_exceed_source_diff(self):
        context=self.received_overlay();context['backup_files_sha256']['app-ui/src/main/Unexpected.kt']='0'*64
        with self.assertRaisesRegex(report.InvalidProposal,'Backup allowlist differs'):
            report.integration_runtime(self.root,context)


if __name__=='__main__':
    unittest.main()
