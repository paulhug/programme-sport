import json,unittest
from accelerated import suite_plan
from ui_platform import p6_metrics

class P6PlanTest(unittest.TestCase):
    def test_only_the_affected_native_case_runs(self):
        cases=suite_plan('p6-functional')
        self.assertEqual(1,len(cases))
        self.assertEqual('com.programmesport.adaptive.NativeFunctionalConvergenceTest#timelineP6ComparesThreeHypothesesAndInvalidatesWithoutWriting',cases[0][1][-1])
        self.assertEqual(900,cases[0][2]);self.assertFalse(cases[0][3])
    def test_numeric_receipt_rejects_private_payload_or_invented_profile(self):
        good=dict(activities=36,hypotheses=3,horizon_days=2000,compute_ms=10,request_to_visible_ms=100,font_scale=2,screen_width_dp=800,
            selection_preserved=True,journal_read_only=True,source_invalidated=True)
        self.assertEqual(good,p6_metrics(json.dumps(good)))
        for changes in (dict(text='private'),dict(activities=2000),dict(compute_ms='private'),dict(font_scale=float('nan'))):
            self.assertIsNone(p6_metrics(json.dumps(dict(good,**changes))))
