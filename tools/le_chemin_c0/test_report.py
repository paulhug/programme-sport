from copy import deepcopy
import hashlib
import json
import os
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest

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
        self.invalid('reader/gate/container cannot count as a method')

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
        self.assertIn('METHOD_TEST_SCOPE_MISMATCH',row['gap_codes'])

    def test_many_exercises_alone_do_not_qualify_eccentric_tolerance(self):
        row=next(c for c in report.coverage(self.data)['capacities'] if c['capacity_id']=='muscle.eccentric_tolerance')
        self.assertTrue(row['exercise_ids'])
        self.assertEqual('SANS_METHODE_OU_TEST_FIABLE',row['status'])

    def test_hanging_endurance_does_not_qualify_grip_force(self):
        rows={c['capacity_id']:c for c in report.coverage(self.data)['capacities']}
        self.assertEqual('COUVERTE',rows['muscle.grip_endurance']['status'])
        self.assertNotEqual('COUVERTE',rows['muscle.grip_strength']['status'])

    def test_readers_schedulers_and_gates_are_visible_but_not_methods(self):
        row=next(c for c in report.coverage(self.data)['capacities'] if c['capacity_id']=='skill.combat')
        self.assertIn('legacy.combat_training',{s['solver_id'] for s in row['support_only_owners']})
        self.assertFalse(row['method_support'])
        self.assertEqual('SANS_METHODE_OU_TEST_FIABLE',row['status'])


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


if __name__=='__main__':
    unittest.main()
