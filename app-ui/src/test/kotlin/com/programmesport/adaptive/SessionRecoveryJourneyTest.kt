package com.programmesport.adaptive

import android.provider.Settings as AndroidSettings
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import org.junit.After
import org.junit.Before
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Real production clock reader, Room and Main; BOOT_COUNT is synthetic, no OS restart claim. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SessionRecoveryJourneyTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private var previousBoot: String? = null
    // Read once on Main: repository fixtures run off Main, where the Activity cannot be reached.
    // The ViewModel survives Activity recreation, so this is the same model throughout.
    private lateinit var model: AppModel
    private fun vm() = model
    @Before fun before() {
        model = ViewModelProvider(compose.activity)[AppModel::class.java]
        previousBoot = AndroidSettings.Global.getString(compose.activity.contentResolver, AndroidSettings.Global.BOOT_COUNT)
        AndroidSettings.Global.putInt(compose.activity.contentResolver, AndroidSettings.Global.BOOT_COUNT, 41)
    }
    @After fun after() { AndroidSettings.Global.putString(compose.activity.contentResolver, AndroidSettings.Global.BOOT_COUNT, previousBoot) }
    private fun has(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    private fun tap(tag: String) {
        compose.awaitOrDump(tag, 30_000) { has(tag) }
        val node = compose.onNodeWithTag(tag)
        runCatching { node.performScrollTo() }
        node.assertIsDisplayed().assertIsEnabled().performClick()
    }
    private fun click(tag: String): () -> Boolean {
        val node = compose.onNodeWithTag(tag)
        runCatching { node.performScrollTo() }
        return requireNotNull(node.fetchSemanticsNode().config[SemanticsActions.OnClick].action)
    }
    private fun source(paused: Boolean = false, workRunning: Boolean = false): Session {
        val model = vm()
        val clock = model.activeSession.runtime.clock.now()
        assertEquals("41", clock.boot)
        val warm = model.pack.templates.single { it.id == "foundation" }.steps.first { it.block == Block.WARMUP }
        val work = Step("SYNTHETIC-recovery-work", "front_plank", Block.CORE, 2, seconds = 60, rest = 90,
            dependsOn = setOf(warm.id), instruction = "Consigne synthétique", purpose = "Reprise synthétique")
        val plan = Plan("SYNTHETIC-recovery-plan", "Reprise synthétique", "strength", listOf(warm, work))
        val actual = SetResult("SYNTHETIC-recovery-actual", work.id, work.exercise, work.block, 1, clock.wall,
            work.load, seconds = 50, rpe = 7.5)
        val source = SessionReducer.start("SYNTHETIC-recovery-session", plan, clock.wall, clock).copy(
            current = work.id, stage = if (paused) Stage.PAUSED else if (workRunning) Stage.WORK else Stage.REST,
            previous = if (paused) Stage.REST else null, done = setOf(warm.id), actual = listOf(actual),
            timer = if (workRunning) null else Timer(clock.wall, clock.mono, clock.boot, 90,
                frozen = if (paused) 45 else null, durationMillis = 90_000),
            workTimer = if (workRunning) Timer(clock.wall, clock.mono, clock.boot, 60) else null)
        compose.repositoryFixture {
            model.repo.reset()
            model.repo.start(source, Decision("SYNTHETIC-recovery-start", clock.wall, plan.id, emptyList()))
        }
        compose.runOnUiThread { model.activeSession.startFromVisibleUi(source.id) }
        compose.openProductDestination("training")
        compose.awaitOrDump("séance conservée ouverte", 30_000) { has("training-live") || has("live-session-bar") }
        if (!has("training-live")) tap("live-session-bar")
        return source
    }
    private fun reboot() {
        compose.runOnIdle { AndroidSettings.Global.putInt(compose.activity.contentResolver, AndroidSettings.Global.BOOT_COUNT, 42) }
        compose.awaitOrDump("nouvelle origine détectée sans mutation", 30_000) { has("training-recovery-total-unknown") }
    }
    private fun history() = compose.repositoryFixture { vm().repo.backup().entries }

    @Test fun aLegacyFrozenRestSurvivesRecreationAndResumesItsExactRemainderWithoutASecondValidation() {
        val original = source(paused = true)
        val before = history()
        reboot()
        assertEquals(original, vm().state.value.live); assertEquals(before, history())
        compose.onNodeWithTag("training-recovery-rest").performScrollTo().assertTextContains("45 s", substring = true)
        compose.activityRule.scenario.recreate()
        compose.awaitOrDump("même séance après recréation", 30_000) { has("training-recovery-resume") }
        assertEquals(original, vm().state.value.live)
        tap("training-recovery-resume")
        compose.awaitOrDump("reste exact repris", 30_000) { vm().state.value.live?.stage == Stage.REST && !vm().busy.value }
        val resumed = requireNotNull(vm().state.value.live)
        assertEquals(original.id, resumed.id); assertEquals(original.actual, resumed.actual); assertEquals(original.plan, resumed.plan)
        assertEquals(45_000L, resumed.timer!!.durationMillis); assertEquals(45, resumed.timer!!.seconds)
        assertTrue(SessionTime.valid(resumed.timer!!))
        assertNull(SessionTime.reading(resumed, vm().activeSession.runtime.clock.now()).exactMillis)
        assertNull(resumed.finished); assertTrue(vm().state.value.activities.isEmpty())
        val reopened = compose.repositoryFixture { vm().repo.activeSession() }
        assertEquals(resumed, reopened)
    }

    @Test fun anUnknownRunningRestNeverRestartsOrAdvancesUntilThePersonChoosesTheCanonicalNextAction() {
        val original = source()
        val before = history()
        reboot()
        compose.onNodeWithTag("training-recovery-rest").performScrollTo().assertTextContains("Repos restant inconnu", substring = true)
        assertEquals(original, vm().state.value.live); assertEquals(before, history())
        compose.onNodeWithTag("training-extend").assertDoesNotExist()
        compose.activityRule.scenario.recreate()
        compose.awaitOrDump("reprise manuelle proposée", 30_000) { has("training-recovery-ready") }
        assertEquals(before, history())
        tap("training-recovery-ready")
        compose.awaitOrDump("suite volontaire", 30_000) { vm().state.value.live?.stage == Stage.WORK && !vm().busy.value }
        val next = requireNotNull(vm().state.value.live)
        assertEquals(original.actual, next.actual); assertEquals(original.current, next.current); assertNull(next.timer)
        assertEquals(1, next.timelineActions.count { it.kind == ActionKind.READY })
        assertTrue(next.timelineActions.none { it.kind in setOf(ActionKind.VALIDATE, ActionKind.RESET_SESSION, ActionKind.RESET_STEP) })
        assertNull(SessionTime.reading(next, vm().activeSession.runtime.clock.now()).exactMillis)
        assertNull(next.finished); assertTrue(vm().state.value.activities.isEmpty())
    }

    @Test fun concurrentCorrectionRevokesOldRecoveryAndFinishCallbacksThenExplicitPartialStopKeepsTheCorrectedFact() {
        val original = source(workRunning = true)
        reboot()
        val oldReset = click("training-recovery-reset-work")
        tap("training-recovery-finish")
        val oldFinish = click("training-finish-confirm")
        val revised = original.actual.single().copy(seconds = 55, rpe = 8.0)
        compose.repositoryFixture {
            val source = requireNotNull(vm().repo.activeSession())
            assertEquals(SessionCommit.APPLIED, vm().repo.commitSession(vm().activeSession.runtime.action(source,
                ActionKind.EDIT_RESULT, revised, revised.id)))
        }
        compose.awaitOrDump("confirmation de clôture périmée retirée", 30_000) {
            vm().state.value.live?.actual == listOf(revised) && !has("training-finish-confirm") && !vm().busy.value
        }
        val corrected = requireNotNull(vm().state.value.live)
        val beforeOldCallbacks = history()
        compose.runOnIdle { oldReset(); oldFinish() }
        compose.waitForIdle()
        assertEquals(beforeOldCallbacks, history()); assertEquals(corrected, vm().state.value.live)
        tap("training-recovery-reset-work")
        compose.awaitOrDump("seul minuteur réinitialisé explicitement", 30_000) { vm().state.value.live?.workTimer == null && !vm().busy.value }
        val reset = requireNotNull(vm().state.value.live)
        assertEquals(corrected.actual, reset.actual); assertEquals(corrected.plan, reset.plan)
        assertEquals(corrected.done, reset.done); assertEquals(corrected.timer, reset.timer)
        assertTrue(reset.timelineActions.none { it.kind in setOf(ActionKind.RESET_SESSION, ActionKind.RESET_STEP, ActionKind.VALIDATE) })
        tap("training-recovery-finish"); tap("training-finish-confirm")
        compose.awaitOrDump("bilan partiel réel", 30_000) { has("training-recap") && vm().state.value.live == null && !vm().busy.value }
        val activity = vm().state.value.activities.single { it.id == original.id }
        assertEquals(ActivityState.PARTIAL, activity.state); assertEquals(listOf(revised), activity.sets)
        assertNull(activity.duration); assertEquals(original.plan.steps, activity.targets)
        assertEquals(original.actual.single().id, activity.sets.single().id)
        assertEquals(original.actual.single().at, activity.sets.single().at)
        assertEquals(original.actual.single().load, activity.sets.single().load)
    }
}
