package com.programmesport.adaptive

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.test.platform.app.InstrumentationRegistry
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

/** Actual Main/Room callbacks: an unchanged Session is not authority for a later foreground epoch. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TrainingForegroundGestureJourneyTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    // Cached after the first read on Main: repository fixtures call vm() off Main, where the Activity is unreachable.
    private var vmCached: AppModel? = null
    private fun vm(): AppModel = vmCached ?: ViewModelProvider(compose.activity)[AppModel::class.java].also { vmCached = it }
    private val lock get() = ViewModelProvider(compose.activity)[AppLockModel::class.java].controller
    @Before fun before() = releaseDeviceLock()
    @After fun after() = releaseDeviceLock()
    private fun has(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    private fun tap(tag: String) {
        compose.awaitOrDump(tag, 30_000) { has(tag) }
        val node = compose.onNodeWithTag(tag)
        runCatching { node.performScrollTo() }
        node.performScrollTo().assertIsDisplayed().performClick()
    }
    private fun click(tag: String): () -> Boolean {
        val node = compose.onNodeWithTag(tag)
        runCatching { node.performScrollTo() }
        return node.capturedClick()
    }
    private fun start(): Session {
        val model = vm()
        val base = model.pack.templates.single { it.id == "foundation" }
        val warm = base.steps.first { it.block == Block.WARMUP }
        val work = base.steps.single { it.exercise == "wall_pushup" }
        val future = base.steps.single { it.exercise == "squat" }.copy(sets = 4)
        val plan = base.copy(id = "SYNTHETIC-foreground-plan", steps = listOf(warm, work, future, base.steps.last { it.block == Block.COOLDOWN }))
        val now = model.activeSession.runtime.clock.now()
        val source = SessionReducer.start("SYNTHETIC-foreground", plan, now.wall, now).copy(
            current = work.id, stage = Stage.WORK, done = setOf(warm.id))
        compose.repositoryFixture { model.repo.reset(); model.repo.start(source, Decision("SYNTHETIC-start", now.wall, plan.id, emptyList())) }
        compose.runOnUiThread { model.activeSession.startFromVisibleUi(source.id) }
        compose.openProductDestination("training")
        compose.awaitOrDump("séance réelle", 30_000) { has("training-live") || has("live-session-bar") }
        if (!has("training-live")) tap("live-session-bar")
        compose.awaitOrDump("séance ouverte", 30_000) { has("training-live") }
        return source
    }
    private fun entries() = compose.repositoryFixture { vm().repo.backup().entries }
    private fun pauseAndResume(old: () -> Boolean) {
        val source = requireNotNull(vm().state.value.live)
        val before = entries()
        val generation = lock.authorizationGeneration
        compose.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
        InstrumentationRegistry.getInstrumentation().runOnMainSync { old(); assertFalse(vm().busy.value) }
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        compose.runOnIdle { old(); assertFalse(vm().busy.value) }
        assertEquals(generation, lock.authorizationGeneration)
        assertEquals(source, vm().state.value.live)
        assertEquals(before, entries())
    }
    private fun record() {
        tap("training-validate")
        compose.awaitOrDump("série enregistrée", 30_000) { vm().state.value.live?.actual?.size == 1 && !vm().busy.value }
    }
    private fun budgetReview() {
        tap("training-budget-open")
        compose.onNodeWithTag("live-budget-minutes").performScrollTo().performTextReplacement("6")
        tap("live-budget-remaining"); tap("live-budget-calculate")
        tap("live-budget-review")
        compose.awaitOrDump("revue budget", 30_000) { has("live-budget-apply") && !vm().busy.value }
    }

    @Test fun unchangedSourceAfterPauseRejectsOldValidateAndFreshClickRecordsThePreservedDraft() {
        val source = start()
        tap("training-reps-plus"); tap("training-effort-mode-rpe"); tap("training-rpe-9")
        val oldValidate = click("training-validate")
        val oldIncrement = click("training-reps-plus")
        pauseAndResume { oldIncrement(); oldValidate() }
        compose.onNodeWithTag("training-reps-value", useUnmergedTree = true).assertTextEquals("7")
        compose.onNodeWithTag("training-validate").assertTextContains("RPE 9", substring = true)
        record()
        val actual = vm().state.value.live!!.actual.single()
        assertEquals(7, actual.reps)
        assertEquals(9.0, actual.rpe!!, 0.0)
        assertEquals(source.plan, vm().state.value.live!!.plan)
    }

    @Test fun lockAndUnlockNeverReviveAnOldValidateForTheSameCanonicalSession() {
        val source = start()
        val old = click("training-validate")
        val before = entries()
        compose.runOnIdle { lock.success(requireNotNull(lock.begin(LockAction.ENABLE))) }
        compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        InstrumentationRegistry.getInstrumentation().runOnMainSync { old() }
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        compose.onNodeWithText("Programme Sport verrouillé").assertExists()
        compose.runOnIdle { old(); assertFalse(vm().busy.value) }
        compose.runOnIdle { lock.success(requireNotNull(lock.begin(LockAction.UNLOCK))) }
        compose.awaitOrDump("séance déverrouillée", 30_000) { has("training-validate") }
        compose.runOnIdle { old(); assertFalse(vm().busy.value) }
        assertEquals(source, vm().state.value.live)
        // Lock settings may acquire their own revisions; the sport journal remains identical.
        assertEquals(before.filter { it.kind in setOf("session", "activity", "decision") }, entries().filter { it.kind in setOf("session", "activity", "decision") })
        record()
        assertEquals(1, vm().state.value.live!!.actual.size)
    }

    @Test fun correctionAndResetKeepTheirDraftAndConfirmationButRejectCallbacksFromBeforePause() {
        start(); record()
        val recorded = requireNotNull(vm().state.value.live)
        val actual = recorded.actual.single()
        // Juste après la série, la ligne propose « Annuler » (undoLast) au lieu du lien source : on ouvre l’étape depuis le rail.
        tap("training-rail-${actual.step}"); tap("training-live-correct-${actual.id}")
        tap("training-correct-reps-plus")
        val oldSave = click("training-correct-save")
        val oldIncrement = click("training-correct-reps-plus")
        pauseAndResume { oldIncrement(); oldSave() }
        compose.onNodeWithTag("training-correct-reps-value", useUnmergedTree = true).assertTextEquals("7")
        tap("training-correct-save")
        compose.awaitOrDump("correction fraîche", 30_000) { vm().state.value.live?.actual?.singleOrNull()?.reps == 7 && !vm().busy.value && !has("training-correction") }
        val corrected = requireNotNull(vm().state.value.live)
        assertEquals(recorded.timer, corrected.timer)
        assertEquals(actual.id, corrected.actual.single().id)
        assertEquals(actual.at, corrected.actual.single().at)
        assertEquals(actual.load, corrected.actual.single().load)
        tap("training-reset-step-${actual.step}")
        pauseAndResume(click("training-reset-step-confirm"))
        compose.onNodeWithTag("training-reset-step-confirm").assertExists()
        tap("training-reset-step-confirm")
        compose.awaitOrDump("reset actuel", 30_000) { vm().state.value.live?.actual?.isEmpty() == true && !vm().busy.value }
        assertEquals(corrected.plan, vm().state.value.live!!.plan)
        assertNull(vm().state.value.live!!.finished)
    }

    @Test fun budgetApplyAndItsUndoRequireNewGesturesAfterPauseEvenWhenTheSourceIsUnchanged() {
        val original = start()
        budgetReview()
        pauseAndResume(click("live-budget-apply"))
        compose.onNodeWithTag("live-budget-apply").assertExists()
        tap("live-budget-apply")
        compose.awaitOrDump("budget engagé", 30_000) { vm().state.value.live?.retired?.isNotEmpty() == true && !vm().busy.value }
        val adapted = requireNotNull(vm().state.value.live)
        assertEquals(original.actual, adapted.actual)
        assertEquals(original.current, adapted.current)
        tap("training-tools")
        pauseAndResume(click("training-undo-edit"))
        compose.onNodeWithTag("training-undo-edit").assertExists()
        tap("training-undo-edit")
        compose.awaitOrDump("annulation actuelle", 30_000) { vm().state.value.live?.plan == original.plan && !vm().busy.value }
        assertEquals(original.actual, vm().state.value.live!!.actual)
        assertEquals(original.timer, vm().state.value.live!!.timer)
        assertNull(vm().state.value.live!!.finished)
    }

    @Test fun aFatigueProposalCannotApplyFromItsPrePauseCallbackButItsNewButtonCan() {
        val original = start()
        tap("training-fatigue")
        tap("training-adaptation-review")
        compose.awaitOrDump("revue fatigue", 30_000) { has("training-adaptation-apply") && !vm().busy.value }
        pauseAndResume(click("training-adaptation-apply"))
        compose.onNodeWithTag("training-adaptation-apply").assertExists()
        tap("training-adaptation-apply")
        compose.awaitOrDump("adaptation fraîche", 30_000) {
            vm().state.value.live?.timelineActions?.count { it.kind == ActionKind.EDIT_PLAN } == 1 && !vm().busy.value
        }
        val changed = requireNotNull(vm().state.value.live)
        assertEquals(original.actual, changed.actual)
        assertEquals(original.timer, changed.timer)
        assertNull(changed.finished)
        assertTrue(vm().state.value.activities.isEmpty())
    }

}
