package com.programmesport.adaptive

import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Same real repository/P4/concurrent-source/rotation/gesture guarantees with 200% text. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h800dp", fontScale = 2f, application = TestSportApplication::class)
class ResponsivePlannedWorkoutMoveJourneyTest : PlannedWorkoutMoveJourneyTest()
