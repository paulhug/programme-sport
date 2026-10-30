import json
import unittest
from accelerated import suite_plan
from ui_platform import outdoor_metrics
from platform_progress import validate

class OutdoorReliabilityPlanTest(unittest.TestCase):
    def test_combined_campaign_preserves_four_received_paths_and_adds_only_existing_chapters(self):
        rows = suite_plan('cross-integration')
        self.assertEqual(suite_plan('outdoor-reliability'), rows[:4])
        self.assertEqual(5, len(rows))
        self.assertIn('NativeFunctionalConvergenceTest#widgetHostAndChapterImage', rows[4][1][-1])
        self.assertEqual((300, False), rows[4][2:])
    def test_incomplete_outdoor_case_keeps_strict_identity_even_before_its_first_phase(self):
        cls='com.programmesport.adaptive.NativeOutdoorReliabilityTest'
        selection=[cls+'#syntheticCase']
        row=dict(level='Android instrumentation',api=34,abi='x86_64',process_pid=123,device_model='synthetic',hardware='ranchu',
                 complete=False,run_count=0,failure_count=0,ignored_count=0,tests=[],
                 active_case=dict(**{'class':cls},test='syntheticCase',status='running',duration_ms=1,last_phase=None))
        self.assertEqual(row,validate(row,selection))
        with self.assertRaises(ValueError):validate(row,[cls+'#anotherCase'])
        row['active_case']['last_phase']='UNKNOWN'
        with self.assertRaises(ValueError):validate(row,selection)
    def test_only_four_outdoor_native_paths_are_selected(self):
        cases=suite_plan('outdoor-reliability')
        self.assertEqual(4,len(cases))
        self.assertTrue(all(not row[3] and row[2]==360 for row in cases))
        self.assertEqual(4,len({row[1][-1] for row in cases}))
        self.assertTrue(any('NativeOutdoorReliabilityTest#' in row[1][-1] for row in cases))
        self.assertTrue(all('Session' not in row[1][-1] and 'Health' not in row[1][-1] for row in cases))

    def test_the_export_rejects_coordinates_urls_and_non_numeric_payload(self):
        row=dict(synthetic_only=True,first_frame_ms=1,first_neutral_pixels_ms=2,first_red_pixels_ms=3,
                 blue_pixels_after_retry_ms=4,network_calls=12,complete_frames=10,pss_kib=400000)
        self.assertEqual(row,outdoor_metrics(json.dumps(row)))
        for patch in [dict(latitude=45.0),dict(url='private'),dict(synthetic_only=False),dict(network_calls='private'),dict(pss_kib=-1)]:
            self.assertIsNone(outdoor_metrics(json.dumps(dict(row,**patch))))
        camera=dict(synthetic_only=True,camera_stayed_free=True,state_to_queried_marker_ms=12,resume_to_queried_marker_ms=20,frames=4)
        self.assertEqual(camera,outdoor_metrics(json.dumps(camera),camera=True))
        self.assertIsNone(outdoor_metrics(json.dumps(dict(camera,camera_stayed_free=False)),camera=True))
