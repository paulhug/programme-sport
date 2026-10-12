import copy
import json
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch

import build_outdoor_inventory as inventory
from capabilities import CARDS
from record_local_proof import read_suite
from datetime import datetime,timezone


class OutdoorInventoryTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.data=inventory.build()

    def test_all_unique_capabilities_and_source_locators_resolve(self):
        inventory.validate_cards(inventory.ROOT)
        self.assertEqual({c['id'] for c in CARDS},{c['id'] for c in self.data['capabilities']})
        self.assertEqual(len(CARDS),len({c['id'] for c in CARDS}))

    def test_duplicate_capability_is_rejected(self):
        with self.assertRaisesRegex(ValueError,'Duplicate'):
            inventory.validate_cards(inventory.ROOT,[CARDS[0],CARDS[0]])

    def test_unknown_source_reference_is_rejected(self):
        card=copy.deepcopy(CARDS[0]);card['sources'][0]['path']='absent-outdoor.kt'
        with self.assertRaisesRegex(ValueError,'Unknown/stale'):
            inventory.validate_cards(inventory.ROOT,[card])

    def test_unknown_anchor_or_contract_is_rejected(self):
        for key,value in [('anchor','absent method'),('contract','docs/ABSENT-OUTDOOR.md')]:
            card=copy.deepcopy(CARDS[0])
            if key=='anchor':card['sources'][0]['anchor']=value
            else:card['contracts']=[value]
            with self.assertRaises(ValueError):inventory.validate_cards(inventory.ROOT,[card])

    def test_unknown_test_reference_is_rejected(self):
        card=copy.deepcopy(CARDS[0]);card['test_classes']=['AbsentOutdoorTest']
        with self.assertRaisesRegex(ValueError,'Unknown test'):
            inventory.validate_cards(inventory.ROOT,[card])

    def test_source_drift_never_silently_refreshes_review_or_proof(self):
        review=json.loads(inventory.REVIEW.read_text());proof=json.loads(inventory.PROOF.read_text())
        review['sources']['future-outdoor.kt']='0'*64
        proof['sources']['future-outdoor.kt']='0'*64
        changed=inventory.build(review=review,proof=proof)
        self.assertFalse(changed['review_current']);self.assertFalse(changed['proof_current'])
        self.assertIn('future-outdoor.kt',changed['changed_since_review'])
        self.assertTrue(all(c['review_status'].startswith('STALE') for c in changed['capabilities']))
        self.assertTrue(all(c['last_local_execution_utc'] is None for c in changed['capabilities']))

    def test_no_jvm_or_compose_proof_becomes_native_physical_or_global_readiness(self):
        self.assertIsNone(self.data['physical_evidence'])
        self.assertEqual(0,self.data['production_ready_global_count'])
        self.assertNotIn('PRODUCTION READY LOCALE',{c['maturity'] for c in self.data['capabilities']})
        self.assertTrue(inventory.select(self.data,galaxy=True))
        self.assertEqual(inventory.select(self.data,galaxy=True),inventory.select(self.data,maturity='À VALIDER GALAXY'))

    def test_queries_are_subsets_of_the_actual_inventory(self):
        for topic in ['gestures','gps','offline','navigation','savedstate','sources','obsolete']:
            rows=inventory.select(self.data,topic=topic)
            self.assertTrue(rows)
            self.assertTrue(all(topic in c['topics'] for c in rows))

    def test_private_routes_are_not_invented(self):
        self.assertIsNone(self.data['lexical_facts']['offline_private_zones'])
        self.assertFalse(self.data['private_storage_observed'])

    def test_candidate_interfaces_do_not_count_as_android_integration(self):
        rows=self.data['candidate_integrations']
        self.assertEqual(set(inventory.CANDIDATES),{r['module'] for r in rows})
        self.assertTrue(all(not r['app_ui_import'] and not r['app_ui_direct_dependency'] for r in rows))

    def test_generator_is_deterministic_in_every_written_format(self):
        with tempfile.TemporaryDirectory() as folder:
            a,b=Path(folder)/'a',Path(folder)/'b'
            inventory.write(inventory.build(),a);inventory.write(inventory.build(),b)
            self.assertEqual({p.name:p.read_bytes() for p in a.iterdir()},{p.name:p.read_bytes() for p in b.iterdir()})

    def test_incomplete_failing_or_old_xml_cannot_be_recorded_as_proof(self):
        with tempfile.TemporaryDirectory() as folder:
            p=Path(folder)/'test.xml'
            for xml in ['<testsuite tests="0"/>','<testsuite tests="1" failures="1"><testcase/></testsuite>',
                        '<testsuite tests="1" skipped="1"><testcase/></testsuite>',
                        '<testsuite tests="2"><testcase/></testsuite>']:
                p.write_text(xml)
                with self.assertRaises(ValueError):read_suite(p,datetime(2000,1,1,tzinfo=timezone.utc))
            p.write_text('<testsuite tests="1"><testcase/></testsuite>')
            with self.assertRaisesRegex(ValueError,'Old XML'):
                read_suite(p,datetime(2100,1,1,tzinfo=timezone.utc))


if __name__=='__main__':unittest.main()
