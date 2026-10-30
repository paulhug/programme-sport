import sys
import unittest
from accelerated import suite_plan


class ExperienceBatchPlanTest(unittest.TestCase):
    def test_only_origin_and_health_only_use_the_existing_disposable_runner(self):
        rows = suite_plan('experience-batch')
        self.assertEqual(2, len(rows))
        expected = ['originReturnAfterLongConversationSurvivesShortLandscapeFontAndRealIme',
                    'healthOnlyTimelineKeepsItsOriginFreshAndDropsItWhenConsentIsRevoked']
        for row, method in zip(rows, expected):
            self.assertEqual([sys.executable, 'tools/native-durability/ui_platform.py',
                              '--disposable-install', '--classes'], row[1][:-1])
            self.assertEqual('com.programmesport.adaptive.NativeFunctionalConvergenceTest#' + method, row[1][-1])
            self.assertFalse(row[3])
