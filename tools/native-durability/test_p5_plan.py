import unittest
from accelerated import suite_plan

class P5PlanTest(unittest.TestCase):
    def test_targeted_campaign_does_not_replay_the_eight_old_instrumentations(self):
        cases=suite_plan('p5-continuity')
        self.assertEqual(1,len(cases))
        self.assertIn('NativeFunctionalConvergenceTest#timelineP5ReadsCivilHistoryAndDeclaredFutureWithoutWritingTheJournal',cases[0][1][-1])
        self.assertFalse(cases[0][3])
