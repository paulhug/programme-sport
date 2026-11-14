package com.programmesport.adaptive

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import kotlinx.coroutines.sync.Mutex
import org.junit.After
import org.junit.Before
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.util.ReflectionHelpers

/** Real Main, Room, canonical edits and retained RAM receipts. No timer or adaptation validates a set. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LiveSheetContinuityJourneyTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    @Before fun before() = releaseDeviceLock()
    @After fun after() = releaseDeviceLock()
    // Cached after the first read on Main: repository fixtures call vm() off Main, where the Activity is unreachable.
    private var vmCached: AppModel? = null
    private fun vm(): AppModel = vmCached ?: ViewModelProvider(compose.activity)[AppModel::class.java].also { vmCached = it }
    private fun has(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    private fun tap(tag: String) {
        compose.awaitOrDump(tag, 45_000) { has(tag) }
        val node = compose.onNodeWithTag(tag)
        runCatching { node.performScrollTo() }
        node.assertIsDisplayed().performClick()
    }
    private fun click(tag: String): () -> Boolean = requireNotNull(compose.onNodeWithTag(tag)
        .fetchSemanticsNode().config[SemanticsActions.OnClick].action)
    private fun start(record: Boolean = false): Session {
        val model = vm()
        val base = model.pack.templates.single { it.id == "foundation" }
        val warm = base.steps.first { it.block == Block.WARMUP }
        val work = base.steps.single { it.exercise == "wall_pushup" }.copy(rest = 90, dependsOn = setOf(warm.id))
        val future = base.steps.single { it.exercise == "squat" }.copy(sets = 4, reps = 20, rest = 120, dependsOn = setOf(warm.id))
        val other = base.steps.single { it.exercise == "bridge" }.copy(sets = 4, reps = 20, rest = 120, dependsOn = setOf(warm.id))
        val plan = base.copy(id = "SYNTHETIC-continuity-plan", steps = listOf(warm, work, future, other, base.steps.last { it.block == Block.COOLDOWN }))
        val now = model.activeSession.runtime.clock.now()
        val source = SessionReducer.start("SYNTHETIC-continuity", plan, now.wall, now).copy(current = work.id, stage = Stage.WORK, done = setOf(warm.id))
        compose.repositoryFixture { model.repo.reset(); model.repo.start(source, Decision("SYNTHETIC-start", now.wall, plan.id, emptyList())) }
        compose.runOnUiThread { model.activeSession.startFromVisibleUi(source.id) }
        compose.openProductDestination("training")
        compose.awaitOrDump("séance disponible", 30_000) { has("training-live") || has("live-session-bar") }
        if (!has("training-live")) tap("live-session-bar")
        if (record) {
            tap("training-validate")
            compose.awaitOrDump("série réellement enregistrée", 30_000) { model.state.value.live?.actual?.size == 1 && !model.busy.value }
        }
        return requireNotNull(model.state.value.live)
    }
    private fun budget() {
        tap("training-budget-open")
        compose.onNodeWithTag("live-budget-minutes").performScrollTo().performTextReplacement("12")
        tap("live-budget-remaining")
        tap("live-budget-calculate")
        tap("live-budget-review")
        compose.awaitOrDump("revue canonique", 30_000) { has("live-budget-apply") && !vm().busy.value }
    }
    private fun entries() = compose.repositoryFixture { vm().repo.backup().entries }

    @Test fun aFatigueSignalKeepsItsOriginalStepAndCannotRebaseAfterReadyAndRotation() {
        val original = start(record = true)
        tap("training-fatigue")
        compose.awaitOrDump("proposition moteur", 30_000) { has("training-adaptation-review") }
        val oldReview = click("training-adaptation-review")
        val now = vm().activeSession.runtime.clock.now()
        compose.repositoryFixture { assertEquals(SessionCommit.APPLIED, vm().repo.act(Action("next-set", original.id, ActionKind.READY,
            now.wall, now.mono, now.boot), expectedSessionRevision = SessionRevision.of(original))) }
        compose.awaitOrDump("source remplacée signalée", 30_000) { has("training-adaptation-source-changed") }
        val before = entries()
        compose.runOnIdle { oldReview() }
        assertEquals(before, entries())
        compose.onAllNodes(hasTestTag("training-adaptation-review") and SemanticsMatcher.keyNotDefined(SemanticsProperties.Disabled)).assertCountEquals(0)
        compose.activityRule.scenario.recreate()
        compose.awaitOrDump("même signal reste périmé après rotation", 30_000) { has("training-adaptation-source-changed") }
        compose.onAllNodes(hasTestTag("training-adaptation-review") and SemanticsMatcher.keyNotDefined(SemanticsProperties.Disabled)).assertCountEquals(0)
        tap("training-adaptation-keep")
        val current = requireNotNull(vm().state.value.live)
        assertEquals(original.actual, current.actual)
        assertEquals(original.plan, current.plan)
        assertEquals(0, current.timelineActions.count { it.kind == ActionKind.EDIT_PLAN })
        assertNull(current.finished)
    }

    @Test fun oldBudgetControlsCannotReuseNewMinutesAndCancelPreservesTheWorkingDraft() {
        val original = start()
        tap("training-reps-plus"); tap("training-effort-mode-rpe"); tap("training-rpe-9")
        budget()
        val oldApply = click("live-budget-apply")
        compose.onNodeWithTag("live-budget-minutes").performScrollTo().performTextReplacement("11")
        val before = entries()
        compose.runOnIdle { oldApply() }
        assertEquals(before, entries())
        assertEquals(original, vm().state.value.live)
        assertFalse(vm().busy.value)
        tap("live-budget-cancel")
        compose.onNodeWithTag("training-reps-value", useUnmergedTree = true).assertTextEquals("7")
        compose.onNodeWithTag("training-validate").assertTextContains("RPE 9", substring = true)
        assertTrue(vm().state.value.live!!.actual.isEmpty())
    }

    @Test fun acceptedBudgetReceiptSurvivesRotationClosesItsSheetAndPreservesTheDraftWithoutASecondWrite() {
        val original = start()
        tap("training-reps-plus"); tap("training-effort-mode-rpe"); tap("training-rpe-9")
        budget()
        val oldApply = click("live-budget-apply")
        val gate = ReflectionHelpers.getField<Mutex>(vm().repo, "mutex")
        compose.repositoryFixture { gate.lock() }
        try {
            tap("live-budget-apply")
            compose.awaitOrDump("confirmation admise avant tx", 30_000) { vm().busy.value }
            compose.activityRule.scenario.recreate()
            compose.awaitOrDump("feuille en attente conservée", 30_000) { has("live-budget-sheet") }
            compose.runOnIdle { oldApply() }
        } finally { gate.unlock() }
        compose.awaitOrDump("reçu réel réconcilié après rotation", 45_000) {
            !has("live-budget-sheet") && !vm().busy.value && vm().state.value.live?.timelineActions?.any { it.kind == ActionKind.EDIT_PLAN } == true
        }
        val changed = requireNotNull(vm().state.value.live)
        assertEquals(original.actual, changed.actual)
        assertEquals(original.stage, changed.stage)
        assertEquals(original.current, changed.current)
        assertEquals(original.timer, changed.timer); assertEquals(original.workTimer, changed.workTimer)
        assertEquals(0, changed.timelineActions.count { it.kind == ActionKind.RESUME || it.kind == ActionKind.VALIDATE })
        compose.onNodeWithTag("training-reps-value", useUnmergedTree = true).assertTextEquals("7")
        compose.onNodeWithTag("training-validate").assertTextContains("RPE 9", substring = true)
        assertNull(changed.finished)
        val after = entries()
        compose.runOnIdle { oldApply() }
        assertEquals(after, entries())
    }

    @Test fun acceptedFutureRemovalDuringPausedRestKeepsItsTimerAndDoesNotResumeAfterRotation() {
        start(record = true)
        tap("training-pause")
        compose.awaitOrDump("pause utilisateur", 30_000) { vm().state.value.live?.stage == Stage.PAUSED && !vm().busy.value }
        val paused = requireNotNull(vm().state.value.live)
        val target = paused.plan.steps.single { it.exercise == "squat" }
        tap("training-rail-${target.id}")
        tap("training-remove-${target.id}")
        tap("live-edit-check")
        compose.awaitOrDump("suppression future relue", 30_000) { has("live-edit-apply") && !vm().busy.value }
        val gate = ReflectionHelpers.getField<Mutex>(vm().repo, "mutex")
        compose.repositoryFixture { gate.lock() }
        try {
            tap("live-edit-apply")
            compose.awaitOrDump("confirmation admise", 30_000) { vm().busy.value }
            compose.activityRule.scenario.recreate()
        } finally { gate.unlock() }
        compose.awaitOrDump("éditeur fermé par son reçu", 45_000) { !has("live-session-editor-v2") && !vm().busy.value && vm().state.value.live?.retired?.contains(target.id) == true }
        val changed = requireNotNull(vm().state.value.live)
        assertEquals(Stage.PAUSED, changed.stage); assertEquals(Stage.REST, changed.previous)
        assertEquals(paused.timer, changed.timer); assertEquals(paused.workTimer, changed.workTimer)
        assertEquals(paused.actual, changed.actual)
        assertEquals(1, changed.timelineActions.count { it.kind == ActionKind.EDIT_PLAN })
        assertEquals(0, changed.timelineActions.count { it.kind == ActionKind.RESUME })
        assertNull(changed.finished)
    }
}
