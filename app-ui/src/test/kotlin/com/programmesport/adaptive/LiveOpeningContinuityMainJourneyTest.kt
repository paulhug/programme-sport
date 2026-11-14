package com.programmesport.adaptive

import androidx.compose.ui.semantics.SemanticsProperties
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
import org.robolectric.util.ReflectionHelpers

/** Real Main/Room: original signal source, saved detail draft, canonical replacement and historical correction. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LiveOpeningContinuityMainJourneyTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    @Before fun before() = releaseDeviceLock()
    @After fun after() = releaseDeviceLock()
    // Cached after the first read on Main: repository fixtures call vm() off Main, where the Activity is unreachable.
    private var vmCached: AppModel? = null
    private fun vm(): AppModel = vmCached ?: ViewModelProvider(compose.activity)[AppModel::class.java].also { vmCached = it }
    private fun has(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    private fun await(tag: String) = compose.awaitOrDump(tag, 45000) { has(tag) }
    private fun settle() = compose.awaitOrDump("commande publiée", 30000) { !vm().busy.value }
    private fun tap(tag: String) {
        await(tag)
        val node = compose.onNodeWithTag(tag)
        runCatching { node.performScrollTo() }
        node.assertIsEnabled().performClick()
    }
    private fun click(tag: String) = compose.onNodeWithTag(tag).captureApplicationClick()
    private fun entries() = vm().let { model -> compose.repositoryFixture { model.repo.backup().entries } }
    private fun start(): Session {
        val model = vm()
        val base = model.pack.templates.single { it.id == "foundation" }
        val warm = base.steps.first { it.block == Block.WARMUP }.copy(rest = 0)
        val a = base.steps.single { it.exercise == "wall_pushup" }.copy(sets = 3, rest = 90, dependsOn = setOf(warm.id))
        val b = base.steps.single { it.exercise == "squat" }.copy(sets = 3, dependsOn = setOf(warm.id))
        val clock = model.activeSession.runtime.clock.now()
        val source = SessionReducer.start("SYNTHETIC-opening", base.copy(id = "SYNTHETIC-opening-plan", steps = listOf(warm, a, b)), clock.wall, clock)
        compose.repositoryFixture { model.repo.reset(); model.repo.start(source, Decision("SYNTHETIC-opening-start", clock.wall, source.plan.id, emptyList())) }
        compose.runOnUiThread { model.activeSession.startFromVisibleUi(source.id) }
        compose.openProductDestination("training")
        compose.awaitOrDump("séance réelle", 30000) { has("training-live") || has("live-session-bar") }
        if (!has("training-live")) tap("live-session-bar")
        tap("training-validate")
        compose.awaitOrDump("échauffement réellement enregistré", 30000) { model.state.value.live?.actual?.size == 1 && !model.busy.value }
        tap("training-ready"); settle()
        return requireNotNull(model.state.value.live)
    }

    @Test fun aSignalFromBeforeSkipCannotOpenOnTheNewExerciseButANewClickCan() {
        val original = start()
        val oldSignal = click("training-too-hard")
        tap("training-skip"); settle()
        val moved = requireNotNull(vm().state.value.live)
        assertNotEquals(original.current, moved.current)
        val before = entries()
        compose.runOnUiThread { oldSignal() }
        compose.waitForIdle()
        assertFalse(has("training-adaptation-review"))
        assertEquals(before, entries())
        assertEquals(moved, vm().state.value.live)
        tap("training-too-hard")
        await("training-adaptation-review")
        assertEquals(moved.actual, vm().state.value.live!!.actual)
        tap("training-adaptation-keep")
        assertEquals(before, entries())
    }

    @Test fun theClickStoresItsSourceBeforeSheetMountAndRotationDoesNotBlessAConcurrentPause() {
        val original = start()
        val signal = click("training-fatigue")
        compose.runOnUiThread {
            signal()
            // No Compose frame has yet mounted the sheet; the source must already exist in the Activity RAM.
            val memory = ViewModelProvider(compose.activity).get("training-live-opening-reviews", LiveSheetReceiptMemory::class.java)
            val records = ReflectionHelpers.getField<Map<String, LiveSheetReceiptMemory.Record>>(memory, "records")
            assertEquals(original, records.values.single().source)
        }
        val model = vm()
        val now = model.activeSession.runtime.clock.now()
        compose.repositoryFixture { model.repo.act(Action("concurrent-pause", original.id, ActionKind.PAUSE, now.wall, now.mono, now.boot),
            expectedSessionRevision = SessionRevision.of(original)) }
        compose.awaitOrDump("pause canonique", 30000) { vm().state.value.live?.stage == Stage.PAUSED }
        compose.activityRule.scenario.recreate()
        await("training-adaptation-source-changed")
        val before = entries()
        compose.onAllNodes(hasTestTag("training-adaptation-review") and
            SemanticsMatcher.keyNotDefined(SemanticsProperties.Disabled)).assertCountEquals(0)
        assertEquals(original.actual, vm().state.value.live!!.actual)
        assertEquals(Stage.PAUSED, vm().state.value.live!!.stage)
        tap("training-adaptation-keep")
        assertEquals(before, entries())
    }

    @Test fun aHistoricalDraftSurvivesDetailRemovalCancelAndPartialReplacementWithoutDeclaringTheNewStep() {
        val original = start()
        val step = original.plan.steps.single { it.id == original.current }
        tap("training-effort-mode-rpe"); tap("training-rpe-6")
        tap("training-validate"); settle()
        val recorded = vm().state.value.live!!.actual.last()
        tap("training-rail-${step.id}")
        tap("training-live-correct-${recorded.id}")
        compose.onNodeWithTag("training-correct-rpe-input").performScrollTo().performTextReplacement("7,5")
        tap("training-correct-rest-open")
        compose.onNodeWithTag("training-correct-rest-input").performScrollTo().performTextReplacement("83")
        val oldClose = compose.onNode(hasText("Fermer") and hasAnyAncestor(hasTestTag("training-step-detail"))).captureApplicationClick()
        tap("training-replace-${step.id}")
        await("live-session-editor-v2"); settle()
        // The editor owns a Dialog window: dispatching Back to the Activity bypasses it and closes the live page.
        compose.onNode(hasText("Fermer") and hasAnyAncestor(hasTestTag("form-dialog"))).assertIsDisplayed().performClick()
        compose.waitForIdle()
        if (compose.onAllNodesWithText("Abandonner", substring = false).fetchSemanticsNodes().isNotEmpty())
            compose.onNodeWithText("Abandonner", substring = false).performClick()
        compose.awaitOrDump("revue annulée", 30000) { !has("live-session-editor-v2") }
        tap("training-rail-${step.id}")
        compose.onNodeWithTag("training-correct-rpe-input").performScrollTo().assertTextContains("7,5")
        compose.onNodeWithTag("training-correct-rest-input").performScrollTo().assertTextContains("83")
        compose.runOnUiThread { oldClose() }
        compose.onNodeWithTag("training-correct-rpe-input").assertExists()
        assertEquals(recorded, vm().state.value.live!!.actual.last())
        val rest = vm().state.value.live!!.timer
        tap("training-fatigue"); tap("training-adaptation-review"); tap("training-adaptation-apply")
        compose.awaitOrDump("réduction partielle réelle", 45000) { !vm().busy.value && vm().state.value.live?.retired?.contains(step.id) == true }
        val adapted = requireNotNull(vm().state.value.live)
        assertEquals(original.actual + recorded, adapted.actual)
        assertEquals(rest, adapted.timer)
        compose.onNodeWithTag("training-correct-rpe-input").performScrollTo().assertTextContains("7,5")
        tap("training-ready"); settle()
        val next = requireNotNull(vm().state.value.live!!.current)
        assertNotEquals(step.id, next)
        tap("training-correct-save")
        compose.awaitOrDump("correction de la source historique seulement", 30000) {
            !vm().busy.value && vm().state.value.live?.actual?.lastOrNull()?.rpe == 7.5
        }
        val saved = requireNotNull(vm().state.value.live)
        assertEquals(recorded.copy(rpe = 7.5, realRest = 83), saved.actual.last())
        assertEquals(recorded.id, saved.actual.last().id); assertEquals(recorded.at, saved.actual.last().at)
        assertEquals(next, saved.current)
        assertTrue(saved.actual.none { it.step == next })
        assertNull(saved.workTimer)
        assertNull(saved.finished)
    }
}
