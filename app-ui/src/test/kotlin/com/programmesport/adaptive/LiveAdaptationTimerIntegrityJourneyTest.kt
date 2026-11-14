package com.programmesport.adaptive

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import java.time.Duration
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowSystemClock

/** Vrais gestes, réducteur/runtime et Room : l'adaptation ne réécrit ni le fait ni son origine de temps. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LiveAdaptationTimerIntegrityJourneyTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    // Cached after the first read on Main: repository fixtures call vm() off Main, where the Activity is unreachable.
    private var vmCached: AppModel? = null
    private fun vm(): AppModel = vmCached ?: ViewModelProvider(compose.activity)[AppModel::class.java].also { vmCached = it }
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
        return requireNotNull(node.fetchSemanticsNode().config[SemanticsActions.OnClick].action)
    }
    private fun settle() = compose.awaitOrDump("commande engagée", 30_000) { !vm().busy.value }
    private fun start(withNext: Boolean = false): Session {
        val model = vm()
        val clock = model.activeSession.runtime.clock.now()
        val warm = model.pack.templates.single { it.id == "foundation" }.steps.first { it.block == Block.WARMUP }
            .copy(seconds = 10, rest = 0)
        val exercise = model.pack.exercises.single { it.id == "front_plank" }
        val work = Step("SYNTHETIC-timed", exercise.id, Block.CORE, if (withNext) 1 else 4,
            seconds = 60, rest = 90, dependsOn = setOf(warm.id), instruction = exercise.technique.execution,
            purpose = "Travail chronométré synthétique")
        val next = work.copy(id = "SYNTHETIC-next", seconds = 30)
        val plan = Plan("SYNTHETIC-timer-integrity-plan", "Séance synthétique chronométrée", "strength",
            listOf(warm, work) + if (withNext) listOf(next) else emptyList())
        val session = SessionReducer.start("SYNTHETIC-timer-integrity", plan, clock.wall, clock)
        compose.repositoryFixture {
            model.repo.reset()
            model.repo.start(session, Decision("SYNTHETIC-timer-start", clock.wall, plan.id, emptyList()))
        }
        compose.runOnUiThread { model.activeSession.startFromVisibleUi(session.id) }
        compose.openProductDestination("training")
        compose.awaitOrDump("séance disponible", 30_000) { has("training-live") || has("live-session-bar") }
        if (!has("training-live")) tap("live-session-bar")
        tap("training-validate")
        compose.awaitOrDump("échauffement réellement validé", 30_000) { model.state.value.live?.actual?.size == 1 && !model.busy.value }
        tap("training-ready"); settle()
        return session
    }
    private fun sports() = compose.repositoryFixture { vm().repo.currentKinds(setOf("session", "activity", "decision")) }

    @Test fun reducingAfterARecordedTimedSetKeepsItsRestAndCorrectionNeverRestartsOrDuplicatesTheDose() {
        val started = start()
        val model = vm()
        val work = started.plan.steps.last()
        val oldStart = click("training-timer-start")
        tap("training-timer-start"); settle()
        val firstTimer = requireNotNull(model.state.value.live!!.workTimer)
        val oldReset = click("training-timer-reset")
        compose.runOnIdle { ShadowSystemClock.advanceBy(Duration.ofSeconds(60)) }
        assertEquals(1, model.state.value.live!!.actual.size)
        tap("training-rpe-8")
        tap("training-validate")
        compose.awaitOrDump("série de gainage déclarée", 30_000) { model.state.value.live?.actual?.size == 2 && !model.busy.value }
        val recorded = model.state.value.live!!.actual.last()
        val rest = requireNotNull(model.state.value.live)
        val oldUndo = click("training-undo-last")
        tap("training-fatigue")
        tap("training-adaptation-review")
        tap("training-adaptation-apply")
        compose.awaitOrDump("reste adapté", 30_000) { model.state.value.live?.retired?.contains(work.id) == true && !model.busy.value }
        val adapted = requireNotNull(model.state.value.live)
        val replacement = adapted.plan.steps.single { it.id == adapted.current }
        assertEquals(2, replacement.sets)
        assertEquals(rest.actual, adapted.actual)
        assertEquals(rest.timer, adapted.timer)
        val clock = model.activeSession.runtime.clock.now()
        assertEquals(SessionTime.reading(rest, clock).exactMillis, SessionTime.reading(adapted, clock).exactMillis)
        compose.onNodeWithTag("training-undo-last").assertDoesNotExist()
        val beforeStaleUndo = sports()
        compose.runOnUiThread { oldUndo() }
        compose.waitForIdle()
        assertEquals(beforeStaleUndo, sports())
        assertEquals(adapted, model.state.value.live)
        tap("training-last-set-source")
        tap("training-live-correct-${recorded.id}")
        tap("training-correct-seconds-plus")
        tap("training-correct-save")
        compose.awaitOrDump("correction de la source remplacée", 30_000) {
            model.state.value.live?.actual?.lastOrNull()?.seconds == 65 && !model.busy.value && !has("training-correction")
        }
        val corrected = requireNotNull(model.state.value.live)
        assertEquals(recorded.id, corrected.actual.last().id)
        assertEquals(recorded.at, corrected.actual.last().at)
        assertEquals(recorded.load, corrected.actual.last().load)
        assertEquals(8.0, corrected.actual.last().rpe!!, 0.0)
        assertEquals(adapted.plan, corrected.plan)
        assertEquals(adapted.current, corrected.current)
        assertEquals(rest.timer, corrected.timer)
        assertTrue(work.id in corrected.retired)
        compose.onNodeWithTag("training-undo-last").assertDoesNotExist()
        compose.onNodeWithTag("training-reset-step-${work.id}").assertDoesNotExist()
        tap("training-ready"); settle()
        val ready = requireNotNull(model.state.value.live)
        assertEquals(replacement.id, ready.current)
        assertEquals(corrected.actual, ready.actual)
        assertNull(ready.workTimer)
        compose.onNodeWithTag("training-seconds-value", useUnmergedTree = true).assertTextEquals(HumanDuration.seconds(60, HumanDuration.Precision.SECONDS))
        val beforeOldStart = sports()
        compose.runOnUiThread { oldStart() }
        compose.waitForIdle()
        assertEquals(beforeOldStart, sports())
        assertNull(model.state.value.live!!.workTimer)
        tap("training-timer-start"); settle()
        val newTimer = requireNotNull(model.state.value.live!!.workTimer)
        assertNotEquals(firstTimer, newTimer)
        val beforeOldReset = sports()
        compose.runOnUiThread { oldReset() }
        compose.waitForIdle()
        assertEquals(beforeOldReset, sports())
        assertEquals(newTimer, model.state.value.live!!.workTimer)
        assertEquals(corrected.actual, model.state.value.live!!.actual)
        val now = model.activeSession.runtime.clock.now()
        assertEquals(now.mono - started.timing!!.anchor.mono, SessionTime.reading(model.state.value.live!!, now).exactMillis)
    }

    @Test fun skippingAnUnvalidatedTimedStepPreservesElapsedTimeButDoesNotCarryItsTimerOrCallbacksToTheNextStep() {
        val started = start(withNext = true)
        val model = vm()
        val skippedId = model.state.value.live!!.current!!
        val oldStart = click("training-timer-start")
        tap("training-timer-start"); settle()
        val oldReset = click("training-timer-reset")
        compose.runOnIdle { ShadowSystemClock.advanceBy(Duration.ofSeconds(5)) }
        val before = requireNotNull(model.state.value.live)
        tap("training-skip"); settle()
        val skipped = requireNotNull(model.state.value.live)
        assertEquals(before.actual, skipped.actual)
        assertTrue(skippedId in skipped.skipped)
        assertFalse(skippedId in skipped.done)
        assertNull(skipped.workTimer)
        val clock = model.activeSession.runtime.clock.now()
        assertEquals(SessionTime.reading(before, clock).exactMillis, SessionTime.reading(skipped, clock).exactMillis)
        tap("training-ready"); settle()
        assertEquals("SYNTHETIC-next", model.state.value.live!!.current)
        assertNull(model.state.value.live!!.workTimer)
        val facts = sports()
        compose.runOnUiThread { oldStart() }
        compose.waitForIdle()
        assertEquals(facts, sports())
        tap("training-timer-start"); settle()
        val timer = model.state.value.live!!.workTimer
        val current = sports()
        compose.runOnUiThread { oldReset() }
        compose.waitForIdle()
        assertEquals(current, sports())
        assertEquals(timer, model.state.value.live!!.workTimer)
        assertEquals(before.actual, model.state.value.live!!.actual)
        assertTrue(model.state.value.live!!.actual.none { it.step == skippedId })
        val now = model.activeSession.runtime.clock.now()
        assertEquals(now.mono - started.timing!!.anchor.mono, SessionTime.reading(model.state.value.live!!, now).exactMillis)
    }

    @Test fun aResetConfirmationCannotSilentlyExpandToAConcurrentlyValidatedSetAndAFreshResetStillWorks() {
        val started = start()
        val model = vm()
        val target = started.plan.steps.last()
        tap("training-validate")
        compose.awaitOrDump("première série déclarée", 30_000) { model.state.value.live?.actual?.size == 2 && !model.busy.value }
        val warm = model.state.value.live!!.actual.first()
        tap("training-ready"); settle()
        tap("training-timer-start"); settle()
        tap("training-rail-${target.id}")
        tap("training-reset-step-${target.id}")
        val oldConfirm = click("training-reset-step-confirm")
        val source = requireNotNull(model.state.value.live)
        val clock = model.activeSession.runtime.clock.now()
        val concurrent = SetResult("SYNTHETIC-concurrent", target.id, target.exercise, target.block, 2, clock.wall,
            target.load, seconds = 55, rpe = 7.0)
        compose.repositoryFixture {
            assertEquals(SessionCommit.APPLIED, model.repo.commitSession(model.activeSession.runtime.action(source,
                ActionKind.VALIDATE, concurrent)))
        }
        compose.awaitOrDump("confirmation ancienne retirée", 30_000) {
            model.state.value.live?.actual?.size == 3 && has("training-reset-step-stale") && !has("training-reset-step-confirm")
        }
        val canonical = requireNotNull(model.state.value.live)
        assertEquals(concurrent, canonical.actual.last())
        assertNotNull(canonical.timer)
        val beforeOldConfirm = sports()
        compose.runOnUiThread { oldConfirm() }
        compose.waitForIdle()
        assertEquals(beforeOldConfirm, sports())
        assertEquals(canonical, model.state.value.live)
        tap("training-reset-step-${target.id}")
        val beforeFreshReset = requireNotNull(model.state.value.live)
        tap("training-reset-step-confirm")
        compose.awaitOrDump("remise à zéro actuelle confirmée", 30_000) {
            model.state.value.live?.actual == listOf(warm) && model.state.value.live?.stage == Stage.TRANSITION && !model.busy.value
        }
        val reset = requireNotNull(model.state.value.live)
        assertEquals(beforeFreshReset.plan, reset.plan)
        assertEquals(target.id, reset.current)
        assertFalse(target.id in reset.done)
        assertNull(reset.timer)
        assertNull(reset.workTimer)
        val now = model.activeSession.runtime.clock.now()
        assertEquals(SessionTime.reading(beforeFreshReset, now).exactMillis, SessionTime.reading(reset, now).exactMillis)
        assertNull(reset.finished)
    }

    @Test fun aCancelledCorrectionCannotWriteFromItsOldSaveAfterTheSameSeriesReopens() {
        val started = start()
        val model = vm()
        val target = started.plan.steps.last()
        tap("training-validate")
        compose.awaitOrDump("série chronométrée déclarée", 30_000) { model.state.value.live?.actual?.size == 2 && !model.busy.value }
        val source = requireNotNull(model.state.value.live)
        val actual = source.actual.last()
        tap("training-rail-${target.id}")
        tap("training-live-correct-${actual.id}")
        tap("training-correct-seconds-plus")
        val oldSave = click("training-correct-save")
        tap("training-correct-cancel")
        compose.onNodeWithTag("training-correction").assertDoesNotExist()
        tap("training-live-correct-${actual.id}")
        val before = sports()
        compose.runOnUiThread { oldSave() }
        compose.waitForIdle()
        assertEquals(before, sports())
        assertEquals(source, model.state.value.live)
        compose.onNodeWithTag("training-correct-seconds-value", useUnmergedTree = true)
            .assertTextEquals(HumanDuration.seconds(60, HumanDuration.Precision.SECONDS))
        compose.onNodeWithTag("training-correct-save").assertIsNotEnabled()
        tap("training-correct-seconds-plus")
        tap("training-correct-save")
        compose.awaitOrDump("nouvelle correction confirmée", 30_000) {
            model.state.value.live?.actual?.lastOrNull()?.seconds == 65 && !model.busy.value && !has("training-correction")
        }
        val corrected = requireNotNull(model.state.value.live)
        assertEquals(actual.id, corrected.actual.last().id)
        assertEquals(actual.at, corrected.actual.last().at)
        assertEquals(actual.load, corrected.actual.last().load)
        assertNull(corrected.actual.last().rpe)
        assertNull(corrected.actual.last().rir)
        assertEquals(source.timer, corrected.timer)
        assertEquals(source.current, corrected.current)
        assertEquals(source.actual.size, corrected.actual.size)
    }
}
