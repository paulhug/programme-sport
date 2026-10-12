import copy
import importlib.util
import json
from pathlib import Path
import tempfile
import unittest

spec=importlib.util.spec_from_file_location('packets',Path(__file__).with_name('exercise_packets.py'))
module=importlib.util.module_from_spec(spec);spec.loader.exec_module(module)


class PacketTests(unittest.TestCase):
    def test_all_current_ids_export_without_merging_variants_or_inventing_rigs(self):
        pack=json.loads((module.ROOT/module.PACK).read_text())
        tiers=[]
        for e in pack['exercises']:
            data=module.packet(module.ROOT,e['id']);tiers.append(data['pedagogy']['tier'])
            self.assertEqual(e,data['catalogue']['data'])
            self.assertEqual(e['id'],data['pedagogy']['data']['exerciseId'])
            self.assertFalse(data['gaps']['professionalReviewEstablishedByThisTool'])
            if data['pedagogy']['tier']=='ESSENTIAL':
                self.assertIsNone(data['structuredVariants'])
                self.assertNotIn('phases',data['pedagogy']['data'])
        self.assertEqual(201,len(tiers));self.assertEqual(5,tiers.count('FULL'))

    def test_paths_unknown_ids_and_synthetic_review_are_refused(self):
        for eid in ['../bench','BENCH','unknown_exercise']:
            with self.assertRaises(ValueError): module.packet(module.ROOT,eid)
        data=module.packet(module.ROOT,'bench')
        data['gaps']['professionalReviewEstablishedByThisTool']=True
        with self.assertRaises(ValueError): module.validate_packet(module.ROOT,data)

    def test_stale_anatomical_source_is_refused_even_if_json_is_valid(self):
        original=module.digest
        def stale(path): return '0'*64 if path.name=='ExerciseAnatomy.kt' else original(path)
        module.digest=stale
        try:
            with self.assertRaises(ValueError): module.packet(module.ROOT,'bench')
        finally: module.digest=original

    def test_determinism_and_source_prose_are_preserved(self):
        for eid in ['bench','neutral_pullup','bird_dog']:
            a=module.packet(module.ROOT,eid);b=module.packet(module.ROOT,eid)
            self.assertEqual(module.encoded(a),module.encoded(b))
            self.assertEqual(json.loads((module.ROOT/a['pedagogy']['source']).read_text()),a['pedagogy']['data'])
            module.validate_packet(module.ROOT,a)


if __name__=='__main__':unittest.main()
