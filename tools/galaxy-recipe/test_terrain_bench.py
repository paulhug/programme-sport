import importlib.util,json,pathlib,unittest,hashlib
ROOT=pathlib.Path(__file__).resolve().parents[2]
spec=importlib.util.spec_from_file_location('terrain_bench',ROOT/'tools/galaxy-recipe/terrain_bench.py');bench=importlib.util.module_from_spec(spec);spec.loader.exec_module(bench)
class PublicTerrainBenchTest(unittest.TestCase):
 def test_exact_responses_and_network_are_replayable_with_provenance(self):
  m=json.loads((bench.OUT/'requests.json').read_text())
  self.assertEqual(15,len(m['ign']))
  for request in m['ign']:
   self.assertEqual(request['sha256'],hashlib.sha256(bench.response_bytes(request['file'])).hexdigest())
  self.assertEqual(m['osm']['sha256'],hashlib.sha256(bench.response_bytes('osm-network.json')).hexdigest())
 def test_road_avoidance_does_not_turn_a_long_unassessed_trail_into_a_green_light(self):
  d=json.loads((bench.OUT/'analysis.json').read_text());rows=d['route_comparisons']
  base=next(x for x in rows if x['leg']==1 and x['variant']=='shortest');avoid=next(x for x in rows if x['leg']==1 and x['variant']=='ban-carriageways-experiment')
  self.assertGreater(base['road_nature_m'],1600);self.assertGreater(avoid['distance_m'],base['distance_m']*5)
  self.assertEqual('NOT_EVALUATED',avoid['adaptation_safety'])
  self.assertTrue(all(not s['osm_link_verified'] and 'technical_suitability' in s['unknown'] for s in avoid['segments']))
  self.assertTrue(any(r.get('http')=='404' and not r['evaluated'] for r in rows))
 def test_marked_relations_and_sac_coverage_are_not_route_safety_proofs(self):
  d=json.loads((bench.OUT/'analysis.json').read_text());osm=d['osm_network_coverage']
  self.assertTrue(osm['available']);self.assertGreater(osm['relations'],0)
  self.assertLess(osm['tag_present_way_counts']['sac_scale'],osm['ways'])
  self.assertTrue(osm['relations_are_not_safety_proofs'])
  self.assertTrue(d['no_controlled_policy_causality_claim'])
if __name__=='__main__':unittest.main()
