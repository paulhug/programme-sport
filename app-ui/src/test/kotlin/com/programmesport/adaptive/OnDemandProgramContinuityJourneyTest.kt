package com.programmesport.adaptive

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import com.programmesport.experience.today.DayActions
import kotlinx.serialization.encodeToString
import kotlinx.coroutines.sync.Mutex
import org.robolectric.util.ReflectionHelpers
import org.junit.After
import org.junit.Before
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** SDK written only. Real Main/VM/Room: rejected and cancelled free-session reviews cannot launch the old programme preview. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OnDemandProgramContinuityJourneyTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    @Before fun before() = releaseDeviceLock()
    @After fun after() = releaseDeviceLock()
    // Cached after the first read on Main: repository fixtures call vm() off Main, where the Activity is unreachable.
    private var vmCached: AppModel? = null
    private fun vm(): AppModel = vmCached ?: ViewModelProvider(compose.activity)[AppModel::class.java].also { vmCached = it }
    private fun has(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    private fun ready(label: String, predicate: () -> Boolean) = compose.awaitOrDump(label, 45000, predicate)
    private fun tap(tag: String) {
        ready(tag) { has(tag) }
        val node = compose.onNodeWithTag(tag)
        runCatching { node.performScrollTo() }
        node.assertIsEnabled().performClick()
    }
    private fun callback(tag: String) = compose.onNodeWithTag(tag).performScrollTo().assertIsDisplayed().captureApplicationClick()
    private fun sportHeads(): List<Entry> {
        val model = vm()
        return compose.repositoryFixture { model.repo.currentKinds(setOf("goal", "goal_program", "session", "activity", "decision", "test", "observation")) }
    }
    private fun seed(): Session {
        val model = vm()
        val current = model.activeSession.runtime.clock.now()
        val clock = current.copy(wall = current.wall - 86400000, mono = 1000, boot = "SYNTHETIC-programme-boot")
        val base = model.pack.templates.single { it.id == "foundation" }
        val step = base.steps.single { it.exercise == "wall_pushup" }.copy(id = "SYNTHETIC-programme-work", sets = 2, rest = 90)
        val plan = base.copy(id = "SYNTHETIC-programme-plan", name = "SYNTHETIC programme conservé", steps = listOf(step))
        val initial = SessionReducer.start("SYNTHETIC-programme-session", plan, clock.wall, clock)
        val actual = SetResult("SYNTHETIC-programme-result", step.id, step.exercise, step.block, 1, clock.wall + 1000,
            step.load, reps = 7, rpe = 8.0)
        val rest = SessionReducer.apply(initial, Action("program-validate", initial.id, ActionKind.VALIDATE,
            clock.wall + 1000, clock.mono + 1000, clock.boot, actual))
        val finished = SessionReducer.apply(rest, Action("program-finish", initial.id, ActionKind.ABORT,
            clock.wall + 2000, clock.mono + 2000, clock.boot))
        compose.repositoryFixture {
            model.repo.reset()
            model.repo.put("settings", "preferences", Codec.json.encodeToString(Settings(timeZoneId = "UTC", coachMaxMinutes = 180,
                weeklyMinutes = (1..7).associateWith { 180 }, windows = listOf("00:00", "23:59"))))
            model.pack.equipment.forEach { model.repo.put("equipment", it.id, Codec.json.encodeToString(it.copy(confirmed = true))) }
            model.repo.saveGoalProgram(CompositeAxesFixture.parent, listOf(CompositeAxesFixture.goal), mapOf(CompositeAxesFixture.goal.id to null))
            model.repo.put("session", finished.id, Codec.json.encodeToString(finished))
            model.repo.put("activity", finished.id, Codec.json.encodeToString(SessionReducer.activity(finished, "UTC")))
        }
        ready("actual old programme session loaded") { model.state.value.sessions.any { it == finished } && model.state.value.goalPrograms.size == 1 }
        return finished
    }
    private fun chooseWalk(minutes: Int) {
        tap("training-home-choose-session")
        tap("switch-tile-walk"); tap("switch-tile-WALK:ENDURANCE"); tap("switch-tile-$minutes")
        ready("actual free-session proposal") { has("switch-proposal") && vm().sessionSwitchRetention.controller.displayed != null }
    }

    @Test fun failedThenCancelledFreeReviewLeavesProgrammeUntouchedAndOnlyFreshStartLaunchesItsOwnPlanOnce() {
        val old = seed()
        compose.openProductDestination("training")
        ready("actual programme/coach preview entry") { has("training-home-next") }
        compose.onNodeWithText(DayActions.VIEW_SESSION_FR, substring = false).performScrollTo().performClick()
        ready("old programme preview") { has("training-preview") }
        val previousStart = callback("training-start")
        val previewPlan = requireNotNull(ViewModelProvider(compose.activity)[CentralNavigationMemory::class.java].previewPlan.value)
        val before = sportHeads()
        tap("training-preview-close")
        chooseWalk(45)
        tap("switch-detail")
        ready("free full preview, not the old programme") { has("training-preview") }
        val rejectedStart = callback("training-start")
        compose.runOnUiThread {
            vm().busy.value = true
            try { rejectedStart() } finally { vm().busy.value = false }
        }
        ready("real VM busy refusal displayed") { has("switch-start-error") || has("plan-start-error") }
        assertEquals(before, sportHeads())
        assertNull(vm().state.value.live)
        assertEquals(old, vm().state.value.sessions.single { it.id == old.id })
        tap("training-preview-close")
        tap("switch-keep")
        ready("cancelled review returned to training") { !has("switch") }
        chooseWalk(20)
        val shown = requireNotNull(vm().sessionSwitchRetention.controller.displayed)
        val plan = requireNotNull(shown.consultation.proposal.plan).plan
        assertNotEquals(previewPlan, plan)
        assertEquals("Marche · endurance", plan.name)
        val currentReview = shown
        compose.runOnUiThread { previousStart(); rejectedStart() }
        assertSame(currentReview, vm().sessionSwitchRetention.controller.displayed)
        assertEquals(before, sportHeads())
        assertNull(vm().state.value.live)
        tap("switch-detail")
        ready("current free-session exact preview") { has("training-preview") }
        compose.activityRule.scenario.recreate()
        ready("same RAM review after rotation") { has("training-preview") }
        assertSame(shown, vm().sessionSwitchRetention.controller.displayed)
        val start = callback("training-start")
        compose.runOnUiThread { start(); start() }
        ready("one new free session admitted") { has("training-live") && vm().state.value.live != null && !vm().busy.value }
        val live = requireNotNull(vm().state.value.live)
        assertEquals(plan, live.plan)
        assertNotEquals(old.id, live.id)
        assertEquals(2, vm().state.value.sessions.size)
        assertTrue(live.actual.isEmpty()); assertNull(live.finished)
        assertEquals(old, vm().state.value.sessions.single { it.id == old.id })
        assertEquals(old.actual, vm().state.value.activities.single { it.id == old.id }.sets)
        assertEquals(1, vm().state.value.activities.size) // Starting the new session is not a completed activity.
        assertEquals(listOf(CompositeAxesFixture.goal), vm().state.value.goals)
        tap("training-minimize")
        compose.openProductDestination("training")
        tap("training-home-resume")
        ready("same free session resumed") { has("training-live") }
        assertEquals(live, vm().state.value.live)
        assertEquals(old, vm().state.value.sessions.single { it.id == old.id })
        assertEquals(2, vm().state.value.sessions.size)
    }

    @Test fun anAdmittedDepartureCanFinishAfterCancelButDoesNotCloseOrNavigateAwayFromTheNewReview() {
        val old = seed()
        compose.openProductDestination("training")
        ready("training choice entry") { has("training-home-choose-session") }
        chooseWalk(45)
        val acceptedPlan = requireNotNull(vm().sessionSwitchRetention.controller.displayed?.consultation?.proposal?.plan).plan
        val repositoryGate = ReflectionHelpers.getField<Mutex>(vm().repo, "mutex")
        compose.repositoryFixture { repositoryGate.lock() }
        var heldByTest = true
        try {
            tap("switch-start")
            ready("write admitted and waiting for actual Room mutex") { vm().busy.value && has("switch-starting") }
            tap("switch-keep") // Navigation does not cancel the already admitted transaction.
            ready("old review closed") { !has("switch") }
            chooseWalk(20)
            val choice = vm().sessionSwitchRetention.choiceState.value
            assertEquals(20, choice.minutes)
            compose.repositoryFixture { repositoryGate.unlock() }
            heldByTest = false
            ready("accepted departure published, new review stays visible") { vm().state.value.live != null && !vm().busy.value }
            assertTrue(has("switch"))
            assertFalse(has("training-live"))
            assertEquals(choice, vm().sessionSwitchRetention.choiceState.value)
            val started = requireNotNull(vm().state.value.live)
            assertEquals(acceptedPlan, started.plan)
            assertTrue(started.actual.isEmpty())
            assertEquals(2, vm().state.value.sessions.size)
            assertEquals(old, vm().state.value.sessions.single { it.id == old.id })
            tap("switch-keep")
            ready("new review explicitly closed") { !has("switch") }
            tap("training-home-resume")
            ready("explicit resume reaches the actual admitted session") { has("training-live") }
            assertEquals(started.id, vm().state.value.live!!.id)
            assertEquals(acceptedPlan, vm().state.value.live!!.plan)
            assertEquals(old.actual, vm().state.value.activities.single { it.id == old.id }.sets)
        } finally {
            if (heldByTest) compose.repositoryFixture { repositoryGate.unlock() }
        }
    }
}
