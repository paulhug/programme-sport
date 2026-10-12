import importlib.util,pathlib,unittest
ROOT=pathlib.Path(__file__).resolve().parents[2]
spec=importlib.util.spec_from_file_location('evidence',ROOT/'tools/galaxy-recipe/terrain_evidence.py');e=importlib.util.module_from_spec(spec);spec.loader.exec_module(e)
def way(id,nodes,points,tags=None):return {'type':'way','id':id,'nodes':nodes,'geometry':[{'lon':x,'lat':y} for x,y in points],'tags':tags or {'highway':'path'}}
A=(6.77,44.66);B=(6.78,44.66);C=(6.79,44.66)
class TerrainEvidenceTest(unittest.TestCase):
 def test_shared_nodes_and_matching_coordinates_establish_only_geometry(self):
  t=e.Topology([way(1,[10,11],[A,B]),way(2,[11,12],[B,C])])
  self.assertTrue(t.chain([(1,False),(2,False)])['topology_proven'])
  self.assertTrue(t.chain([(2,True),(1,True)])['topology_proven'])
  association=t.associate([A,B,C]);self.assertTrue(association['verified'])
  self.assertFalse(association['identity_verified']);self.assertFalse(association['tags_transfer_allowed'])
 def test_nearby_same_coordinate_or_conflicting_node_is_not_a_proven_junction(self):
  t=e.Topology([way(1,[10,11],[A,B]),way(2,[20,21],[B,C])])
  self.assertFalse(t.chain([(1,False),(2,False)])['topology_proven'])
  self.assertEqual('UNPROVEN_NODE_JUNCTION',t.associate([A,B,C])['reason'])
  conflict=e.Topology([way(1,[10,11],[A,B]),way(2,[11,12],[(B[0],B[1]+.000001),C])])
  self.assertFalse(conflict.chain([(1,False),(2,False)])['topology_proven'])
 def test_missing_members_parallel_geometry_and_coordinate_rounding_never_create_identity(self):
  t=e.Topology([way(1,[10,11],[A,B]),way(2,[20,21],[A,B])])
  self.assertEqual('AMBIGUOUS_EDGE',t.associate([A,B])['reason'])
  self.assertFalse(t.chain([(1,False),(3,False)])['topology_proven'])
  self.assertEqual('NO_EXACT_EDGE',t.associate([A,(B[0]+.000001,B[1])])['reason'])
 def test_access_and_technical_axes_are_independent_and_marking_never_implies_safety(self):
  result=e.axes(way(1,[10,11],[A,B],{'highway':'path','access':'private','foot':'yes','sac_scale':'alpine_hiking','trail_visibility':'no','osmc:symbol':'red:white:red_bar'}))
  self.assertEqual('ALLOWED_BY_TAG',result['regulatory_access']['state'])
  self.assertIn('ALPINE_TECHNICAL_GRADE',result['flags']);self.assertIn('POOR_TRAIL_VISIBILITY',result['flags'])
  self.assertEqual('NOT_EVALUATED',result['safety']);self.assertIn('exposure',result['unknown'])
  self.assertEqual('CONDITIONAL_UNRESOLVED',e.access({'foot':'yes','access:conditional':'no @ (Dec 01-May 14)'})['state'])
  self.assertFalse(e.axes(way(1,[10,11],[A,B],{'highway':'path','sac_scale':'Hiking'}))['technical']['recognised'])
 def test_public_replay_has_no_fabricated_ign_osm_identity_and_reports_incomplete_relations(self):
  result=e.analyse();self.assertEqual(2034,result['ways'])
  self.assertTrue(result['no_nearest_neighbour_join']);self.assertTrue(result['connected_public_witness']['result']['topology_proven'])
  self.assertGreater(sum(r['available_way_members']<r['way_members'] for r in result['relation_coverage']),0)
  self.assertTrue(all(not j['association'].get('tags_transfer_allowed',False) for j in result['associations']))
if __name__=='__main__':unittest.main()
