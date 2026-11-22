package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.test.*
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

/** Correction keeps the timer identity; the lifecycle observer must still retire its CURRENT observation. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CorrectionTimerLifecycleJourneyTest {
    @get:Rule val compose = createComposeRule()
    private class Owner : LifecycleOwner {
        val registry = LifecycleRegistry.createUnsafe(this)
        override val lifecycle: Lifecycle get() = registry
    }
    private class Memory {
        val pack = ContentPack.load()
        var wall by mutableLongStateOf(1800000000000)
        var mono by mutableLongStateOf(1000)
        val step = Step("work", "wall_pushup", Block.MAIN, 2, reps = 8, rest = 60, instruction = "", purpose = "")
        val actual = SetResult("actual", step.id, step.exercise, step.block, 1, wall, step.load, reps = 7, rpe = 7.0)
        var session by mutableStateOf(SessionReducer.apply(SessionReducer.start("source", Plan("plan", "Source", "strength", listOf(step)), wall, clock()),
            Action("validate", "source", ActionKind.VALIDATE, wall, mono, "boot", actual)))
        fun clock() = BenchmarkClock(wall, mono, "boot")
        fun advance(millis: Long) { wall += millis; mono += millis }
        fun send(command: TrainingCommand) {
            check(expectedTrainingSource(command) == session)
            val kind = (command as TrainingCommand.Act).kind
            session = SessionReducer.apply(session, Action("action-${session.actions.size}", session.id, kind, wall, mono, "boot", target = command.target))
        }
    }
    private fun tap(tag: String) {
        val node = compose.onNodeWithTag(tag)
        runCatching { node.performScrollTo() }
        node.performClick()
    }

    @Test fun correctionThenPauseAndReturnInOneUiBatchDoesNotReplayTheExpiredRestButANewFutureRestSignalsOnce() {
        val memory = Memory()
        val owner = Owner().also { it.registry.currentState = Lifecycle.State.RESUMED }
        val haptics = mutableListOf<HapticFeedbackType>()
        val feedback = object : HapticFeedback {
            override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) { haptics += hapticFeedbackType }
        }
        compose.setContent { MaterialTheme {
            CompositionLocalProvider(LocalLifecycleOwner provides owner, LocalHapticFeedback provides feedback,
                LocalSportHaptics provides true, LocalTrainingSource provides memory.session,
                LocalTrainingSourceCurrent provides { it == memory.session }) {
                TrainingLive2027(LiveSessions.scene(LiveInputs(memory.session, memory.pack.exercises.associateBy { it.id },
                    ProbeClock(memory.wall, memory.mono, "boot"))), TimerReader { SessionTime.remaining(it, memory.clock()).millis },
                    false, memory::send, {}, now = { memory.wall })
            }
        } }
        val timer = memory.session.timer
        compose.runOnIdle {
            memory.advance(1)
            memory.session = SessionReducer.apply(memory.session, Action("correct", memory.session.id, ActionKind.EDIT_RESULT,
                memory.wall, memory.mono, "boot", memory.actual.copy(rpe = 8.0), memory.actual.id))
        }
        compose.waitForIdle() // The current source has its own observed positive countdown.
        assertEquals(timer, memory.session.timer)
        val corrected = memory.session.actual.single()
        compose.runOnIdle {
            // No intermediate Compose frame: ON_PAUSE must invalidate the latest source's observation synchronously.
            owner.registry.currentState = Lifecycle.State.STARTED
            memory.advance(60000)
            owner.registry.currentState = Lifecycle.State.RESUMED
        }
        compose.waitForIdle()
        assertTrue(haptics.none { it == HapticFeedbackType.LongPress })
        assertEquals(listOf(corrected), memory.session.actual)
        assertEquals(Stage.REST, memory.session.stage)
        tap("training-extend")
        assertEquals(30000L, SessionTime.remaining(memory.session.timer!!, memory.clock()).millis)
        compose.runOnIdle { memory.advance(30000) }
        compose.waitForIdle()
        assertEquals(1, haptics.count { it == HapticFeedbackType.LongPress })
        assertEquals(listOf(corrected), memory.session.actual)
        assertNull(memory.session.finished)
        assertEquals(Stage.REST, memory.session.stage)
    }
}
