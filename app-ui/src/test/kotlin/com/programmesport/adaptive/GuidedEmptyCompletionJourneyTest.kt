package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.*
import com.programmesport.experience.training.*
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class GuidedEmptyCompletionJourneyTest {
    @get:Rule val compose = createComposeRule()
    private class Memory {
        val pack = ContentPack.load()
        val wall = 1_800_000_000_000L
        var mono by mutableLongStateOf(0)
        var boot by mutableStateOf("boot")
        val warm = Step("warm", "wall_pushup", Block.WARMUP, 1, seconds = 30, rest = 0, instruction = "", purpose = "")
        val work = Step("work", "wall_pushup", Block.MAIN, 2, reps = 8, rest = 60, instruction = "", purpose = "")
        val plan = Plan("plan", "Source", "strength", listOf(warm, work))
        var source by mutableStateOf(SessionReducer.start("source", plan, wall, BenchmarkClock(wall, mono, boot)))
        var writes = 0
        fun send(command: TrainingCommand) {
            check(expectedTrainingSource(command) == source)
            mono += 1000
            val action = when (command) {
                is TrainingCommand.Act -> Action("a-${++writes}", source.id, command.kind, wall + mono, mono, boot, target = command.target)
                is TrainingCommand.Validate -> Action("a-${++writes}", source.id, ActionKind.VALIDATE, wall + mono, mono, boot, command.result)
                else -> error("Commande inattendue")
            }
            source = SessionReducer.apply(source, action)
        }
        fun report(): SessionReport {
            val time = SessionTime.reading(source, BenchmarkClock(wall + mono, mono, boot))
            val duration = time.exactMillis?.let { DurationView.Measured(it - (time.byStageMillis[Stage.PAUSED] ?: 0), time.byStageMillis[Stage.PAUSED] ?: 0) }
                ?: DurationView.Unknown(time.issue?.name ?: "origine inconnue")
            return TrainingReports.of(source, pack.exercises.associateBy { it.id }, duration, ZoneId.of("Europe/Paris"))
        }
    }
    private fun show(memory: Memory) = StateRestorationTester(compose).also { restoration ->
        restoration.setContent { MaterialTheme {
            val frame = memory.source
            CompositionLocalProvider(LocalTrainingSource provides frame, LocalTrainingSourceCurrent provides { it == memory.source }) {
                if (frame.finished == null) TrainingLive2027(
                    LiveSessions.scene(LiveInputs(frame, memory.pack.exercises.associateBy { it.id }, ProbeClock(memory.wall + memory.mono, memory.mono, memory.boot))),
                    TimerReader { SessionTime.remaining(it, BenchmarkClock(memory.wall + memory.mono, memory.mono, memory.boot)).millis },
                    false, memory::send, {}, now = { memory.wall + memory.mono })
                else TrainingRecap2027(memory.report(), {}, {}, correction = { id ->
                    frame.actual.find { it.id == id }?.let { result -> SetDraft.correcting(frame.plan.steps.first { it.id == result.step }, result) }
                }, saveCorrection = { revised, _ ->
                    memory.mono += 1000
                    memory.source = SessionReducer.apply(memory.source, Action("correct-${++memory.writes}", frame.id,
                        ActionKind.EDIT_RESULT, memory.wall + memory.mono, memory.mono, memory.boot, revised, revised.id))
                })
            }
        } }
    }
    private fun tap(tag: String) {
        val node = compose.onNodeWithTag(tag)
        runCatching { node.performScrollTo() }
        node.performScrollTo().assertIsDisplayed().performClick()
    }

    @Test fun anEmptyAbortRequiresConfirmationAndShowsSessionTimeWithoutInventingEffortOrSeries() {
        val memory = Memory()
        show(memory)
        compose.runOnIdle { memory.mono = 60_000 }
        tap("training-finish")
        assertNull(memory.source.finished)
        assertTrue(memory.source.actual.isEmpty())
        compose.onNodeWithTag("training-finish-confirm").assertTextEquals("Arrêter sans rien compter")
        tap("training-finish-confirm")
        assertEquals(Stage.ABORTED, memory.source.stage)
        assertTrue(memory.source.actual.isEmpty())
        compose.onNodeWithTag("training-recap-outcome").assertTextContains("avant la première série", substring = true)
        compose.onNodeWithTag("training-recap-duration").assertTextContains("hors pause, repos inclus", substring = true)
        compose.onNodeWithTag("training-recap-work-breakdown").assertTextContains("0 séries de travail", substring = true)
        compose.onAllNodesWithTag("training-correct-save").assertCountEquals(0)
    }

    @Test fun warmupThenExplicitSkipAndFinishKeepsOnlyWarmupAndOldValidationCannotAddWork() {
        val memory = Memory()
        show(memory)
        val oldValidate = requireNotNull(compose.onNodeWithTag("training-validate").fetchSemanticsNode().config[SemanticsActions.OnClick].action)
        tap("training-validate")
        assertEquals(Block.WARMUP, memory.source.actual.single().block)
        tap("training-ready")
        tap("training-tools")
        tap("training-skip")
        tap("training-finish")
        assertNull(memory.source.finished)
        tap("training-finish-confirm")
        compose.runOnIdle { oldValidate() }
        assertEquals(Stage.COMPLETE, memory.source.stage)
        assertEquals(1, memory.source.actual.size)
        assertEquals(memory.warm.id, memory.source.actual.single().step)
        assertEquals(memory.plan, memory.source.plan)
        compose.onNodeWithTag("training-recap-outcome").assertTextContains("aucune série de travail", substring = true)
        compose.onNodeWithTag("training-recap-work-breakdown").assertTextContains("0 séries de travail", substring = true)
        assertTrue(memory.report().lines.last().sets.isEmpty())
        assertNull(memory.report().totals.loadVolumeKg)
    }

    @Test fun correctingWarmupAfterClosureAndRestorationDoesNotCreateWorkOrReplaceUnknownSessionTime() {
        val memory = Memory()
        val actual = SetResult("warm-result", memory.warm.id, memory.warm.exercise, memory.warm.block, 1, memory.wall + 1000,
            memory.warm.load, seconds = 30)
        memory.source = SessionReducer.apply(memory.source, Action("warm", memory.source.id, ActionKind.VALIDATE,
            memory.wall + 1000, 1000, "boot", actual))
        memory.source = SessionReducer.apply(memory.source, Action("reboot-close", memory.source.id, ActionKind.ABORT,
            memory.wall + 2000, 100, "new-boot"))
        memory.boot = "new-boot"
        memory.mono = 3000
        val closedAt = memory.source.finished
        val restoration = show(memory)
        tap("training-correct-warm-result")
        compose.onNodeWithTag("training-correct-seconds-input").performScrollTo().performTextReplacement("20")
        restoration.emulateSavedInstanceStateRestore()
        assertEquals(actual, memory.source.actual.single())
        assertTrue(memory.source.corrections.isEmpty())
        tap("training-correct-save")
        assertEquals(actual.copy(seconds = 20), memory.source.actual.single())
        assertEquals(closedAt, memory.source.finished)
        assertEquals(Stage.ABORTED, memory.source.stage)
        assertEquals(0, memory.report().totals.workSetsDone)
        compose.onNodeWithTag("training-recap-duration").assertTextContains("Durée inconnue", substring = true)
        compose.onNodeWithTag("training-recap-outcome").assertTextContains("aucune série de travail", substring = true)
    }
}
