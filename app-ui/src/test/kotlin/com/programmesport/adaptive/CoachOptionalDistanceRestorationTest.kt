package com.programmesport.adaptive

import android.provider.Settings
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** An unfinished optional measurement must never become a measured metre on recreation. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CoachOptionalDistanceRestorationTest {
    @get:Rule(order = 0) val restoreOwner = RestoreBackupOwnerRule()
    @get:Rule(order = 1) val compose = createAndroidComposeRule<MainActivity>()
    // Cached after the first read on Main: repository fixtures call vm() off Main, where the Activity is unreachable.
    private var vmCached: AppModel? = null
    private fun vm(): AppModel = vmCached ?: ViewModelProvider(compose.activity)[AppModel::class.java].also { vmCached = it }
    private fun waitTag(tag: String) = compose.awaitOrDump(tag) {
        !vm().busy.value && compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    }
    private fun tap(tag: String) {
        waitTag(tag)
        val node = compose.onNodeWithTag(tag)
        if (!node.isDisplayed()) node.performScrollTo()
        node.performClick()
    }

    @Test fun unfinishedDistanceStaysBlockedAfterRecreationThenOnlyEnteredDistanceReachesJournal() {
        val model = vm()
        Settings.Global.putFloat(compose.activity.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        val clock = model.activeSession.runtime.clock.now()
        val step = Step("SYNTHETIC_SWIM_STEP", "swim_freestyle", Block.MAIN, 1, seconds = 60, rest = 0,
            instruction = "Consigne synthétique", purpose = "Mesure synthétique")
        val plan = Plan("SYNTHETIC_SWIM_PLAN", "Séance synthétique", "swim", listOf(step))
        val session = SessionReducer.start("SYNTHETIC_SWIM_SESSION", plan, clock.wall, clock)
            .copy(current = step.id, stage = Stage.WORK)
        compose.repositoryFixture {
            model.repo.reset()
            model.repo.start(session, Decision("SYNTHETIC_SWIM_DECISION", clock.wall, plan.id, emptyList()))
        }
        waitTag("training-live")
        tap("training-more")
        compose.onNodeWithText("Noter une distance mesurée").performScrollTo().performClick()
        compose.onNodeWithTag("training-validate").assertIsNotEnabled()
        compose.activityRule.scenario.recreate()
        waitTag("training-live")
        compose.onNodeWithTag("training-validate").assertIsNotEnabled()
        assertTrue(vm().state.value.live!!.actual.isEmpty())

        compose.onNodeWithText("Distance réellement nagée (mètres)")
            .performScrollTo().performTextReplacement("25")
        compose.onNodeWithTag("training-validate").assertIsEnabled().assertTextContains("25 m", substring = true)
        compose.activityRule.scenario.recreate()
        waitTag("training-live")
        compose.onNodeWithTag("training-validate").assertIsEnabled().assertTextContains("25 m", substring = true)
        tap("training-validate")
        compose.awaitOrDump("série canonique") { vm().state.value.live?.actual?.size == 1 && !vm().busy.value }
        tap("training-finish")
        tap("training-finish-confirm")
        waitTag("training-recap")
        compose.awaitOrDump("journal canonique") { vm().state.value.activities.any { it.id == session.id } }
        val repository = vm().repo
        val current = compose.repositoryFixture { Snapshot(repository.current(), true) }
        assertEquals(25.0, current.sessions.single { it.id == session.id }.actual.single().distanceM!!, 0.0)
        assertEquals(1, current.activities.count { it.id == session.id })
        assertEquals(25.0, current.activities.single { it.id == session.id }.sets.single().distanceM!!, 0.0)
    }
}
