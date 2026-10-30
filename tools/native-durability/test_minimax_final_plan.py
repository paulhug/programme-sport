import unittest
from accelerated import suite_plan

class MinimaxFinalPlanTest(unittest.TestCase):
    def test_origin_and_received_keyboard_context_paths_are_the_only_native_cases(self):
        rows=suite_plan('minimax-final-reception')
        self.assertEqual(3,len(rows))
        self.assertIn('originReturnAfterLongConversation',rows[0][1][-1])
        self.assertEqual((600,False),rows[0][2:])
        self.assertEqual(suite_plan('experience-week-review'),rows[1:])
        self.assertTrue(all('NativeFunctionalConvergenceTest#' in r[1][-1] for r in rows))
