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

/** Vrai SportApp/Room : l'Assistant explique l'objet rendu, puis rend la séance sans valider un effort. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h800dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LiveStepGuidanceJourneyTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    // Cached after the first read on Main: repository fixtures call vm() off Main, where the Activity is unreachable.
    private var vmCached: AppModel? = null
    private fun vm(): AppModel = vmCached ?: ViewModelProvider(compose.activity)[AppModel::class.java].also { vmCached = it }
    private fun has(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    private fun await(tag: String) = compose.awaitOrDump(tag, 60_000) { has(tag) }
    private fun tap(tag: String) {
        await(tag)
        val node = compose.onNodeWithTag(tag)
        runCatching { node.performScrollTo() }
        node.performScrollTo().assertIsDisplayed().performClick()
    }
    private fun backToSession() {
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        await("training-live")
    }
    private fun sendAndReadSelection(): AssistantContextSelection? {
        val model = vm()
        val turns = model.assistantTurns.value
        tap("assistant-send")
        compose.awaitOrDump("question contextuelle traitée", 60_000) {
            model.assistantPending.value == null && model.assistantTurns.value > turns
        }
        return compose.repositoryFixture { model.repo.conversation(model.assistantConversation.value).last().selectedContext }
    }

    private fun start(): Session {
        val model = vm()
        val warm = model.pack.exercises.first { it.type == "mobility" && !it.unilateral && it.technique.setup.isNotBlank() }
        val work = model.pack.exercises.single { it.id == "squat" }
        val clock = model.activeSession.runtime.clock.now()
        val preparation = Step("SYNTHETIC-warm", warm.id, Block.WARMUP, 1, reps = 5, rest = 0,
            instruction = warm.technique.execution, purpose = "Préparation synthétique")
        val main = Step("SYNTHETIC-work", work.id, Block.MAIN, 3, reps = 8, rest = 90,
            tempo = "3 / 1 / 2", rir = 4,
            dependsOn = setOf(preparation.id), instruction = work.technique.execution, purpose = "Travail synthétique")
        val plan = Plan("SYNTHETIC-guidance-plan", "Séance guidée synthétique", "strength", listOf(preparation, main))
        val session = SessionReducer.start("SYNTHETIC-guidance-session", plan, clock.wall, clock)
        compose.repositoryFixture {
            model.repo.reset()
            model.repo.start(session, Decision("SYNTHETIC-guidance-start", clock.wall, plan.id, emptyList()))
        }
        compose.runOnUiThread { model.activeSession.startFromVisibleUi(session.id) }
        compose.openProductDestination("training")
        compose.awaitOrDump("séance disponible", 30_000) { has("training-live") || has("live-session-bar") }
        if (!has("training-live")) tap("live-session-bar")
        await("training-guidance")
        return session
    }

    @Test fun warmupTransitionAndRestAskAboutExactSourcesAndReturnWithTheDraftAndClockIntact() {
        val started = start()
        val model = vm()
        val warm = started.plan.steps.first()
        val work = started.plan.steps.last()
        compose.onNodeWithTag("training-explain-recorded-set").assertDoesNotExist()
        tap("training-explain-movement")
        await("assistant-selected-context")
        assertEquals(AssistantContextSelection("exercise", warm.exercise, reading = "technique"), sendAndReadSelection())
        backToSession()
        assertEquals(started, model.state.value.live)
        tap("training-validate")
        compose.awaitOrDump("échauffement réellement validé", 20_000) { model.state.value.live?.actual?.size == 1 && !model.busy.value }
        await("training-transition")
        compose.onNodeWithTag("training-explain-recorded-set").assertDoesNotExist()
        compose.onNodeWithTag("training-guidance-prerequisite").assertTextContains("réalisée", substring = true)
        tap("training-ready")
        tap("training-reps-minus")
        tap("training-effort-mode-rpe")
        tap("training-rpe-9")
        val beforeQuestion = requireNotNull(model.state.value.live)
        tap("training-explain-planned-load")
        assertEquals(AssistantContextSelection("session", started.id, reading = "step:${work.id}"), sendAndReadSelection())
        backToSession()
        assertEquals(beforeQuestion, model.state.value.live)
        compose.onNodeWithTag("training-reps-value", useUnmergedTree = true).assertTextEquals("7")
        compose.onNodeWithTag("training-validate").assertTextContains("RPE 9", substring = true)
        tap("training-validate")
        compose.awaitOrDump("série de travail réellement validée", 20_000) { model.state.value.live?.actual?.size == 2 && !model.busy.value }
        val rest = requireNotNull(model.state.value.live)
        val recorded = rest.actual.last()
        assertEquals(work.id, recorded.step)
        assertEquals(7, recorded.reps)
        assertEquals(9.0, recorded.rpe!!, 0.0)
        tap("training-explain-recovery")
        assertEquals(AssistantContextSelection("session", started.id, reading = "step:${work.id}"), sendAndReadSelection())
        backToSession()
        tap("training-explain-recorded-set")
        assertEquals(AssistantContextSelection("set", "${started.id}/${recorded.id}", reading = "set-load"), sendAndReadSelection())
        backToSession()
        assertEquals(rest, model.state.value.live)
        assertEquals(Stage.REST, model.state.value.live!!.stage)
        assertEquals(rest.timer, model.state.value.live!!.timer)
        assertEquals(rest.actual, model.state.value.live!!.actual)
        compose.onNodeWithTag("training-ready").assertExists()
    }

    @Test fun anOldExplanationCallbackCannotOpenAnotherContextAfterARealAdaptation() {
        val started = start()
        val model = vm()
        tap("training-validate")
        compose.awaitOrDump("échauffement conservé", 20_000) { model.state.value.live?.actual?.size == 1 && !model.busy.value }
        tap("training-ready")
        val oldStep = started.plan.steps.last()
        val oldClick = compose.onNodeWithTag("training-explain-planned-load").performScrollTo().capturedClick()
        val before = requireNotNull(model.state.value.live)
        tap("training-too-hard")
        tap("training-adaptation-review")
        tap("training-adaptation-apply")
        compose.awaitOrDump("adaptation réellement engagée", 30_000) {
            model.state.value.live?.retired?.contains(oldStep.id) == true && !model.busy.value
        }
        val adapted = requireNotNull(model.state.value.live)
        assertEquals(before.actual, adapted.actual)
        val replacement = adapted.plan.steps.single { it.id !in started.plan.steps.map { step -> step.id } }
        val persisted = compose.repositoryFixture { model.repo.backup().entries }
        compose.runOnUiThread { oldClick() }
        compose.onNodeWithTag("assistant-input").assertDoesNotExist()
        assertEquals(persisted, compose.repositoryFixture { model.repo.backup().entries })
        assertTrue(requireNotNull(model.message.value).contains("a changé"))
        tap("training-explain-planned-load")
        assertEquals(AssistantContextSelection("session", started.id, reading = "step:${replacement.id}"), sendAndReadSelection())
        backToSession()
        assertEquals(adapted, model.state.value.live)
        assertEquals(before.actual, model.state.value.live!!.actual)
    }

    @Test fun aDismissedAdaptationCannotBeAppliedFromItsOldCallbackEvenAfterReopeningTheSameSignal() {
        val started = start()
        val model = vm()
        tap("training-validate")
        compose.awaitOrDump("préparation terminée", 20_000) { model.state.value.live?.actual?.size == 1 && !model.busy.value }
        tap("training-ready")
        tap("training-too-hard")
        tap("training-adaptation-review")
        await("training-adaptation-apply")
        val oldApply = compose.onNodeWithTag("training-adaptation-apply").capturedClick()
        tap("training-adaptation-keep")
        val before = requireNotNull(model.state.value.live)
        val entries = compose.repositoryFixture { model.repo.backup().entries }
        tap("training-too-hard")
        await("training-adaptation-review")
        compose.runOnUiThread { oldApply() }
        compose.waitForIdle()
        assertFalse(model.busy.value)
        assertEquals(before, model.state.value.live)
        assertEquals(entries, compose.repositoryFixture { model.repo.backup().entries })
        compose.onNodeWithTag("training-adaptation-apply").assertDoesNotExist()
        tap("training-adaptation-review")
        tap("training-adaptation-apply")
        compose.awaitOrDump("nouvelle adaptation explicitement confirmée", 30_000) {
            model.state.value.live?.retired?.contains(started.plan.steps.last().id) == true && !model.busy.value
        }
        assertEquals(before.actual, model.state.value.live!!.actual)
        assertEquals(1, model.state.value.live!!.timelineActions.count { it.kind == ActionKind.EDIT_PLAN })
    }
}
