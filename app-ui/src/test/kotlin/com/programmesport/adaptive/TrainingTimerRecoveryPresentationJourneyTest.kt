package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.*
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.programmesport.*
import com.programmesport.experience.training.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** SDK written only: real reducer/clock and lifecycle restoration; no countdown declares a measure. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TrainingTimerRecoveryPresentationJourneyTest {
    @get:Rule val compose = createComposeRule()
    private class Owner : LifecycleOwner {
        val registry = LifecycleRegistry.createUnsafe(this)
        override val lifecycle: Lifecycle get() = registry
    }
    private class Memory {
        val pack = ContentPack.load()
        var wall by mutableLongStateOf(1800000000000)
        var mono by mutableLongStateOf(1000)
        var boot by mutableStateOf("SYNTHETIC-boot")
        val step = Step("SYNTHETIC-timed", "front_plank", Block.CORE, 2, seconds = 60, rest = 60, instruction = "", purpose = "")
        var session by mutableStateOf(SessionReducer.start("SYNTHETIC-recovery-display",
            Plan("SYNTHETIC-plan", "Reprise des minuteurs", "strength", listOf(step)), wall, clock()))
        fun clock() = BenchmarkClock(wall, mono, boot)
        fun advance(millis: Long) { wall += millis; mono += millis }
        fun act(kind: ActionKind, result: SetResult? = null, target: String? = null) {
            session = SessionReducer.apply(session, Action("action-${session.actions.size}", session.id, kind, wall, mono, boot, result, target))
        }
        fun send(command: TrainingCommand) {
            check(expectedTrainingSource(command) == session)
            val operation = command as TrainingCommand.Act
            act(operation.kind, target = operation.target)
        }
    }
    private fun show(memory: Memory, owner: Owner, haptics: MutableList<HapticFeedbackType>): StateRestorationTester {
        val restoration = StateRestorationTester(compose)
        val feedback = object : HapticFeedback {
            override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) { haptics += hapticFeedbackType }
        }
        restoration.setContent { MaterialTheme {
            CompositionLocalProvider(LocalLifecycleOwner provides owner, LocalTrainingSource provides memory.session,
                LocalTrainingSourceCurrent provides { it == memory.session }, LocalSportHaptics provides true,
                LocalHapticFeedback provides feedback) {
                TrainingLive2027(LiveSessions.scene(LiveInputs(memory.session, memory.pack.exercises.associateBy { it.id },
                    ProbeClock(memory.wall, memory.mono, memory.boot))),
                    TimerReader { SessionTime.remaining(it, memory.clock()).millis }, false, memory::send, {}, now = { memory.wall })
            }
        } }
        return restoration
    }
    private fun tap(tag: String) {
        val node = compose.onNodeWithTag(tag)
        runCatching { node.performScrollTo() }
        node.assertIsEnabled().performClick()
    }
    private fun counter(value: String) = compose.onNodeWithTag("training-work-timer-value", useUnmergedTree = true).assertTextEquals(value)

    @Test fun unstartedAndResetAreNotFullCountdownsAndKnownFrozenMillisecondsSurviveLockAndRestoration() {
        val memory = Memory()
        val owner = Owner().also { it.registry.currentState = Lifecycle.State.RESUMED }
        val haptics = mutableListOf<HapticFeedbackType>()
        val restoration = show(memory, owner, haptics)
        counter("—")
        compose.onNodeWithTag("training-work-timer").assertContentDescriptionContains("Minuteur non démarré", substring = true)
        assertNull(memory.session.workTimer)
        tap("training-timer-start")
        compose.runOnIdle { memory.advance(14877) }
        tap("training-timer-pause")
        val frozen = memory.session.workTimer
        assertEquals(45123L, SessionTime.remaining(frozen!!, memory.clock()).millis)
        compose.runOnIdle {
            owner.registry.currentState = Lifecycle.State.STARTED
            memory.wall -= 3600000
            memory.mono = 10
            memory.boot = "SYNTHETIC-after-boot"
        }
        restoration.emulateSavedInstanceStateRestore()
        compose.runOnIdle { owner.registry.currentState = Lifecycle.State.RESUMED }
        counter("0:46")
        assertEquals(frozen, memory.session.workTimer)
        compose.onNodeWithTag("training-work-timer-state").assertTextContains("figé", substring = true)
        tap("training-timer-start")
        assertEquals(45123L, SessionTime.remaining(memory.session.workTimer!!, memory.clock()).millis)
        tap("training-timer-reset")
        counter("—")
        assertNull(memory.session.workTimer)
        assertTrue(memory.session.actual.isEmpty())
        assertNull(memory.session.finished)
        assertTrue(haptics.isEmpty())
    }

    @Test fun unknownRunningTimerStaysUnknownThroughSessionPauseRestorationAndExplicitResume() {
        val memory = Memory()
        val owner = Owner().also { it.registry.currentState = Lifecycle.State.RESUMED }
        val haptics = mutableListOf<HapticFeedbackType>()
        val restoration = show(memory, owner, haptics)
        tap("training-timer-start")
        compose.runOnIdle { memory.boot = "SYNTHETIC-reboot"; memory.mono = 10; memory.wall += 7200000 }
        counter("—")
        compose.onNodeWithTag("training-work-timer-state").assertTextContains("réellement effectué", substring = true)
        tap("training-pause")
        compose.onNodeWithTag("training-paused-timer-state").assertTextContains("inconnu", substring = true)
        val paused = memory.session
        restoration.emulateSavedInstanceStateRestore()
        assertEquals(paused, memory.session)
        tap("training-resume")
        counter("—")
        assertNotNull(memory.session.workTimer?.clockIssue)
        assertTrue(memory.session.actual.isEmpty())
        assertEquals(memory.step, memory.session.plan.steps.single())
        assertTrue(haptics.isEmpty())
        tap("training-timer-reset") // Explicit choice clears ONLY this counter, without starting another one.
        counter("—")
        assertNull(memory.session.workTimer)
        assertTrue(memory.session.actual.isEmpty())
        tap("training-timer-start")
        assertEquals(60000L, SessionTime.remaining(memory.session.workTimer!!, memory.clock()).millis)
        assertTrue(memory.session.actual.isEmpty())
    }

    @Test fun correctedRestBecomesUnknownAcrossBootAndOnlyExplicitReadyChangesTheStage() {
        val memory = Memory()
        val result = SetResult("SYNTHETIC-record", memory.step.id, memory.step.exercise, memory.step.block, 1,
            memory.wall, memory.step.load, seconds = 12, rpe = 7.5)
        memory.act(ActionKind.VALIDATE, result)
        val owner = Owner().also { it.registry.currentState = Lifecycle.State.RESUMED }
        val haptics = mutableListOf<HapticFeedbackType>()
        val restoration = show(memory, owner, haptics)
        val timer = memory.session.timer
        compose.runOnIdle {
            memory.advance(1000)
            memory.act(ActionKind.EDIT_RESULT, result.copy(seconds = 13, rpe = 8.0), result.id)
        }
        assertEquals(timer, memory.session.timer)
        val corrected = memory.session.actual.single()
        compose.runOnIdle {
            owner.registry.currentState = Lifecycle.State.STARTED
            memory.boot = "SYNTHETIC-reboot"
            memory.mono = 10
            memory.wall += 7200000
        }
        restoration.emulateSavedInstanceStateRestore()
        compose.runOnIdle { owner.registry.currentState = Lifecycle.State.RESUMED }
        compose.onNodeWithTag("training-rest-timer-value", useUnmergedTree = true).assertTextEquals("—")
        compose.onNodeWithTag("training-rest-state").assertTextContains("Temps inconnu", substring = true)
        assertEquals(Stage.REST, memory.session.stage)
        assertEquals(listOf(corrected), memory.session.actual)
        assertEquals(timer, memory.session.timer)
        assertTrue(haptics.isEmpty())
        tap("training-ready")
        assertEquals(Stage.WORK, memory.session.stage)
        assertNull(memory.session.timer)
        assertNull(memory.session.workTimer)
        assertEquals(listOf(corrected), memory.session.actual)
        counter("—")
        assertNull(memory.session.finished)
        assertTrue(haptics.isEmpty())
    }
}
