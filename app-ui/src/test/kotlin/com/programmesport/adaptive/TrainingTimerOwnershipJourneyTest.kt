package com.programmesport.adaptive

import androidx.compose.ui.semantics.SemanticsActions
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

/** Vrai Host/Room : un callback conservé ne devient pas une commande pour le repos ou le minuteur suivant. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TrainingTimerOwnershipJourneyTest {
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
    private fun callback(tag: String): () -> Boolean {
        val node = compose.onNodeWithTag(tag)
        runCatching { node.performScrollTo() }
        return node.capturedClick()
    }
    private fun settled() = compose.awaitOrDump("commande réellement engagée", 30_000) { !vm().busy.value }
    private fun start(steps: List<Step>): Session {
        val model = vm()
        val clock = model.activeSession.runtime.clock.now()
        val plan = Plan("SYNTHETIC-timer-plan", "Minuteurs synthétiques", "strength", steps)
        val session = SessionReducer.start("SYNTHETIC-timer-session", plan, clock.wall, clock).copy(stage = Stage.WORK)
        compose.repositoryFixture {
            model.repo.reset()
            model.repo.start(session, Decision("SYNTHETIC-timer-start", clock.wall, plan.id, emptyList()))
        }
        compose.runOnUiThread { model.activeSession.startFromVisibleUi(session.id) }
        compose.openProductDestination("training")
        compose.awaitOrDump("séance ouverte", 30_000) { has("training-live") || has("live-session-bar") }
        if (!has("training-live")) tap("live-session-bar")
        compose.awaitOrDump("séance ouverte", 30_000) { has("training-live") }
        return session
    }

    @Test fun delayedExtendAndReadyCannotChangeTheFollowingRestOfTheSameSession() {
        start(listOf(Step("SYNTHETIC-work", "squat", Block.MAIN, 3, reps = 8, rest = 60,
            tempo = "3 / 1 / 2", rir = 4, instruction = "Consigne synthétique", purpose = "Repos synthétique")))
        val model = vm()
        tap("training-validate")
        compose.awaitOrDump("premier repos", 30_000) { model.state.value.live?.stage == Stage.REST && !model.busy.value }
        val oldExtend = callback("training-extend")
        val oldReady = callback("training-ready")
        tap("training-pause"); settled()
        val oldResume = callback("training-resume")
        tap("training-resume"); settled()
        tap("training-extend"); settled()
        tap("training-ready")
        compose.awaitOrDump("deuxième série", 30_000) { model.state.value.live?.stage == Stage.WORK && !model.busy.value }
        tap("training-reps-plus")
        tap("training-validate")
        compose.awaitOrDump("deuxième repos", 30_000) { model.state.value.live?.actual?.size == 2 && !model.busy.value }
        tap("training-pause"); settled()
        val before = requireNotNull(model.state.value.live)
        val entries = compose.repositoryFixture { model.repo.backup().entries }
        compose.runOnUiThread { oldExtend(); oldReady(); oldResume() }
        compose.waitForIdle()
        assertEquals(before, model.state.value.live)
        assertEquals(entries, compose.repositoryFixture { model.repo.backup().entries })
        assertTrue(requireNotNull(model.message.value).contains("a changé"))
        assertEquals(Stage.PAUSED, model.state.value.live!!.stage)
        assertEquals(9, before.actual.last().reps)
        tap("training-resume"); settled()
        tap("training-ready")
        compose.awaitOrDump("troisième série explicite", 30_000) { model.state.value.live?.stage == Stage.WORK && !model.busy.value }
        assertEquals(before.actual, model.state.value.live!!.actual)
    }

    @Test fun delayedStartAndResetCannotOperateTheTimerOfAnotherStepAndRotationKeepsTheDeclaredDose() {
        val first = Step("SYNTHETIC-first", "front_plank", Block.CORE, 1, seconds = 30, rest = 0,
            instruction = "Consigne synthétique", purpose = "Minuteur synthétique")
        val second = first.copy(id = "SYNTHETIC-second", seconds = 45)
        start(listOf(first, second))
        val model = vm()
        val oldStart = callback("training-timer-start")
        tap("training-timer-start"); settled()
        val oldReset = callback("training-timer-reset")
        tap("training-validate")
        compose.awaitOrDump("première durée déclarée", 30_000) { model.state.value.live?.actual?.size == 1 && !model.busy.value }
        tap("training-ready")
        compose.awaitOrDump("autre étape", 30_000) { model.state.value.live?.let { it.stage == Stage.WORK && it.current == second.id } == true && !model.busy.value }
        val secondWork = requireNotNull(model.state.value.live)
        compose.runOnUiThread { oldStart() }
        compose.waitForIdle()
        assertEquals(secondWork, model.state.value.live)
        tap("training-timer-start"); settled()
        val ticking = requireNotNull(model.state.value.live)
        assertNotNull(ticking.workTimer)
        compose.runOnUiThread { oldReset() }
        compose.waitForIdle()
        assertEquals(ticking, model.state.value.live)
        tap("training-seconds-plus")
        compose.activityRule.scenario.recreate()
        compose.awaitOrDump("séance reprise après recréation", 30_000) { has("training-live") }
        compose.onNodeWithTag("training-seconds-value", useUnmergedTree = true).assertTextEquals(
            HumanDuration.seconds(50, HumanDuration.Precision.SECONDS))
        assertEquals(ticking.workTimer, vm().state.value.live!!.workTimer)
        assertEquals(ticking.actual, vm().state.value.live!!.actual)
        tap("training-validate")
        compose.awaitOrDump("validation explicite de la deuxième durée", 30_000) { vm().state.value.live?.actual?.size == 2 && !vm().busy.value }
        assertEquals(50, vm().state.value.live!!.actual.last().seconds)
        assertEquals(ticking.actual.first(), vm().state.value.live!!.actual.first())
    }
}
