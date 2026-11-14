package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.*
import com.programmesport.experience.training.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Actual live form, savers and reducer; a draft or a running clock is never an actual set. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TrainingSetDeclarationJourneyTest {
    @get:Rule val compose = createComposeRule()
    private class Memory(timed: Boolean = false) {
        val pack = ContentPack.load()
        var boot by mutableStateOf("SYNTHETIC-boot")
        var mono by mutableLongStateOf(1000)
        val wall = 1_800_000_000_000L
        val step = Step("SYNTHETIC-step", "bench", Block.MAIN, 2, reps = if (timed) null else 8,
            seconds = if (timed) 60 else null, rir = 4, rest = 60,
            load = Load(LoadKind.BAR_TOTAL, 60.0001, "bar20", 20.0), instruction = "", purpose = "")
        var session by mutableStateOf(SessionReducer.start("SYNTHETIC-session", Plan("SYNTHETIC-plan", "Saisie", "strength", listOf(step)), wall, clock()))
        var actions = 0
        fun clock() = BenchmarkClock(wall, mono, boot)
        fun send(command: TrainingCommand) {
            check(expectedTrainingSource(command) == session)
            val action = when (command) {
                is TrainingCommand.Act -> Action("action-${++actions}", session.id, command.kind, wall, mono, boot, target = command.target)
                is TrainingCommand.Validate -> Action("action-${++actions}", session.id, ActionKind.VALIDATE, wall, mono, boot, command.result)
                else -> error("Commande inattendue")
            }
            session = SessionReducer.apply(session, action)
        }
    }
    private fun show(memory: Memory): StateRestorationTester = StateRestorationTester(compose).also { restoration ->
        restoration.setContent { MaterialTheme {
            CompositionLocalProvider(LocalTrainingSource provides memory.session, LocalTrainingSourceCurrent provides { it == memory.session }) {
                TrainingLive2027(LiveSessions.scene(LiveInputs(memory.session, memory.pack.exercises.associateBy { it.id },
                    ProbeClock(memory.wall, memory.mono, memory.boot))), TimerReader { SessionTime.remaining(it, memory.clock()).millis },
                    false, memory::send, {}, inventory = memory.pack.equipment, now = { memory.wall })
            }
        } }
    }
    private fun tap(tag: String) {
        val node = compose.onNodeWithTag(tag)
        runCatching { node.performScrollTo() }
        node.performScrollTo().assertIsDisplayed().performClick()
    }

    @Test fun exactPrefillAndRirSurviveScaleInspectionStaleChipPauseAndRestorationUntilExplicitValidation() {
        val memory = Memory()
        val restoration = show(memory)
        compose.onNodeWithTag("training-load-input").performScrollTo().assertTextContains("60,0001")
        tap("training-rir-2")
        val oldPick = requireNotNull(compose.onNodeWithTag("training-rir-1").fetchSemanticsNode().config[SemanticsActions.OnClick].action)
        val oldValidate = requireNotNull(compose.onNodeWithTag("training-validate").fetchSemanticsNode().config[SemanticsActions.OnClick].action)
        compose.onNodeWithTag("training-load-input").performScrollTo().performTextReplacement("55,125")
        compose.runOnIdle { oldPick(); oldValidate() }
        assertTrue(memory.session.actual.isEmpty())
        compose.onNodeWithTag("training-validate").assertTextContains("55,125 kg", substring = true).assertTextContains("RIR 2", substring = true)
        tap("training-effort-mode-rpe")
        compose.onNodeWithTag("training-effort-retained").assertTextContains("RIR 2", substring = true)
        compose.onNodeWithTag("training-validate").assertTextContains("RIR 2", substring = true)
        assertTrue(memory.session.actual.isEmpty())
        tap("training-pause")
        restoration.emulateSavedInstanceStateRestore()
        tap("training-resume")
        compose.onNodeWithTag("training-load-input").performScrollTo().assertTextContains("55,125")
        assertTrue(memory.session.actual.isEmpty())
        tap("training-validate")
        val result = memory.session.actual.single()
        assertEquals(55.125, result.load.kg!!, 0.0)
        assertEquals(2, result.rir)
        assertNull(result.rpe); assertNull(result.realRest); assertNull(result.seconds)
    }

    @Test fun rebootedTimerLeavesActualsEmptyAndOnlyManualDeclaredSecondsReachTheResult() {
        val memory = Memory(timed = true)
        show(memory)
        tap("training-timer-start")
        compose.runOnIdle { memory.boot = "SYNTHETIC-reboot"; memory.mono += 90_000 }
        compose.onNodeWithTag("training-work-timer-value", useUnmergedTree = true).assertTextEquals("—")
        assertTrue(memory.session.actual.isEmpty())
        tap("training-set-review-toggle")
        compose.onNodeWithTag("training-set-review").assertTextContains("RIR : inconnu", substring = true)
        compose.onNodeWithTag("training-set-preparation").assertTextContains("minuteurs ne valident aucune mesure", substring = true)
        repeat(3) { tap("training-seconds-minus") }
        compose.onNodeWithTag("training-validate").assertTextContains("45 s", substring = true)
        assertTrue(memory.session.actual.isEmpty())
        tap("training-validate")
        val result = memory.session.actual.single()
        assertEquals(45, result.seconds)
        assertNull(result.rir); assertNull(result.rpe); assertNull(result.realRest)
    }
}
