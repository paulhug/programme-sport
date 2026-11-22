package com.programmesport.adaptive

import androidx.compose.ui.test.*
import androidx.lifecycle.ViewModelProvider
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Real first launch and recreation. Dismissing a presentation is never goal adoption. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h640dp", application = TestSportApplication::class)
class CreationWelcomeLaterJourneyTest {
    @get:org.junit.Rule(order = -10) val firstVisitWelcome = FirstVisitWelcomeRule()
    @get:Rule val compose = androidx.compose.ui.test.junit4.v2.createAndroidComposeRule<MainActivity>()

    @Test fun laterOpensTodayWithoutCreatingAnythingAndSurvivesRecreation() {
        compose.awaitOrDump("optional welcome visible") {
            compose.onAllNodesWithTag("creation-welcome-later").fetchSemanticsNodes().isNotEmpty()
        }
        val model = ViewModelProvider(compose.activity)[AppModel::class.java]
        val before = compose.repositoryFixture { model.repo.backup().entries }
        compose.onNodeWithTag("creation-welcome-later").performScrollTo().performClick()
        compose.awaitOrDump("Today opened without an ambition") {
            compose.todaySurfaceNodes().fetchSemanticsNodes().isNotEmpty()
        }
        compose.onAllNodesWithTag("creation-welcome").assertCountEquals(0)
        compose.onAllNodesWithTag("ambition-phrase").assertCountEquals(0)
        assertTrue(model.state.value.goals.isEmpty())
        assertTrue(model.state.value.activities.isEmpty())
        // Today records which editorial it showed (a display marker, not a creation): compare everything else.
        assertEquals(before.filterNot { it.kind == "editorial_shown" },
            compose.repositoryFixture { model.repo.backup().entries }.filterNot { it.kind == "editorial_shown" })
        compose.activityRule.scenario.recreate()
        compose.awaitOrDump("dismissed welcome stays dismissed after recreation") {
            compose.todaySurfaceNodes().fetchSemanticsNodes().isNotEmpty()
        }
        compose.onAllNodesWithTag("creation-welcome").assertCountEquals(0)
        val restored = ViewModelProvider(compose.activity)[AppModel::class.java]
        assertEquals(before.filterNot { it.kind == "editorial_shown" }, compose.repositoryFixture { restored.repo.backup().entries }.filterNot { it.kind == "editorial_shown" })
    }
}
