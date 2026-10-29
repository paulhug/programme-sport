"""Independent reception probes. Hypothetical approvals exist only in copied memory."""
import copy
import json
from pathlib import Path
import sys
import unittest

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parent))
import seal_calc as S

FLAT = 'energy.aerobic_base:flat_running_performance:modality_run'
FIELD = 'energy.aerobic_base:field_running_proxy:modality_run'
RUN_TEST = 'engine-core/src/test/kotlin/com/programmesport/RunningProgramsTest.kt'
RUN_NAME = 'EveryRunningGoalGetsSpecificWorkOnlyFromItsOwnStandardizedResult'

def demand(sid=FIELD, cap='energy.aerobic_base', facets=None):
    return {'requiredScopes':[{'scopeId':sid,'capacityId':cap,
        'facets':{'modality':'run'} if facets is None else facets,'determining':True}]}

def hypothetical():
    r = copy.deepcopy(S.load_registries())
    r['source'] = 'SYNTHETIC-DERIVED-RECEPTION'
    for sid in (FLAT,FIELD):r['scopes'][sid]['status']=S.APPROVED
    r['scopes'][FLAT]['adapts_to'][0]['status']=S.APPROVED
    return r

def named_fixture():
    r=hypothetical()
    solver=next(s for s in r['solvers']['solvers'] if s['id']=='legacy.running_programs')
    r['solvers']['solvers']=[solver]
    sup=next(s for s in solver['supports'] if s['scope_id']==FLAT)
    proof={'id':'SYNTHETIC-RECEPTION-NOT-AN-AUDIT-ADMISSION','path':RUN_TEST,'name':RUN_NAME,
        'capacity_id':'energy.aerobic_base','facets':{'modality':'run'},'scope_id':FLAT,
        'protocol_ids':['run_5k'],'body_sha256':S._test_body_digest(str(S.REPO),RUN_TEST,RUN_NAME),
        'relevance_fr':'SYNTHETIC positive control of the metadata contract, not a scope approval.'}
    sup['support_kind']='QUALIFIED_SCOPED';sup['qualification_tests']=[proof]
    r['audit']['technical_qualifications']=[copy.deepcopy(proof)]
    return r,sup,proof

class ReceptionContract(unittest.TestCase):
    def test_approved_adaptation_does_not_rewrite_wrong_target_capacity(self):
        self.assertEqual('HORS_CHAMP',S.compute_seal_from_case(demand(cap='energy.threshold'),registries=hypothetical())['computedSeal'])

    def test_approved_adaptation_does_not_rewrite_wrong_target_modality(self):
        self.assertEqual('HORS_CHAMP',S.compute_seal_from_case(demand(facets={'modality':'swim'}),registries=hypothetical())['computedSeal'])

    def test_valid_target_adaptation_remains_adapte(self):
        self.assertEqual('ADAPTE',S.compute_seal_from_case(demand(),registries=hypothetical())['computedSeal'])

    def test_future_role_without_future_contract_is_not_a_method(self):
        r=hypothetical();r['solvers']['solvers']=[s for s in r['solvers']['solvers'] if s['id']=='legacy.running_programs']
        r['solvers']['solvers'][0]['role']='FUTURE_VERSIONED_METHOD'
        self.assertEqual('HORS_CHAMP',S.compute_seal_from_case(demand(FLAT),registries=r)['computedSeal'])

    def test_named_proof_contract_positive_control(self):
        r,_,_=named_fixture()
        self.assertEqual('CONSTRUIT',S.compute_seal_from_case(demand(FLAT),registries=r)['computedSeal'])

    def test_named_proof_forgery_variants_fail_closed(self):
        mutations={
            'filename':lambda r,s,p:s.update(qualification_tests=[RUN_TEST]),
            'absent-audit':lambda r,s,p:r['audit'].update(technical_qualifications=[]),
            'stale-hash':lambda r,s,p:p.update(body_sha256='0'*64),
            'wrong-protocol':lambda r,s,p:p.update(protocol_ids=['hang_max']),
            'wrong-scope':lambda r,s,p:p.update(scope_id=FIELD),
            'nonexistent-test':lambda r,s,p:p.update(name='SYNTHETIC_NonexistentTest'),
            'wrong-facet':lambda r,s,p:p.update(facets={'modality':'swim'}),
        }
        for label,mutate in mutations.items():
            with self.subTest(label):
                r,s,p=named_fixture();mutate(r,s,p)
                # Keep the altered metadata in the hypothetical audit too: stale body,
                # wrong tuple/protocol and nonexistent @Test must still be rejected.
                if label not in ('filename','absent-audit'):r['audit']['technical_qualifications']=[copy.deepcopy(p)]
                self.assertEqual('HORS_CHAMP',S.compute_seal_from_case(demand(FLAT),registries=r)['computedSeal'])

    def test_all_actual_scopes_stay_proposed_and_hors_champ(self):
        r=S.load_registries()
        self.assertEqual(str(S.REPO/'proposals/le-chemin/c0-v1/scopes.proposal.json'),r['scopesPath'])
        self.assertTrue(r['verifyTestBodies']);self.assertEqual([],r['audit']['technical_qualifications'])
        self.assertEqual(47,len(r['scopes']))
        for sid,s in r['scopes'].items():
            self.assertEqual('PROPOSED',s['status'])
            self.assertEqual('HORS_CHAMP',S.compute_seal_from_case(demand(sid,s['capacity_id'],s['facets']),registries=r)['computedSeal'])

    def test_selftest_accepts_real_documentary_registry_presence(self):
        import evaluate_semantic as E
        out=E.self_test_seal_calc_synthetic()
        self.assertTrue(out['ok']);self.assertFalse(out['productRegistriesUnavailable'])
        self.assertTrue(out['registryContextVerified'])

if __name__=='__main__':unittest.main(verbosity=2)
