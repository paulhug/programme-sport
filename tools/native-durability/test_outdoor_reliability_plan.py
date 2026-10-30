import json
import unittest
from accelerated import suite_plan
from ui_platform import outdoor_metrics

class OutdoorReliabilityPlanTest(unittest.TestCase):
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
