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

/** Canonical reducer receipts, real focus UI and Android lifecycle; no timer validates a set. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TrainingCueSourceJourneyTest {
    @get:Rule val compose = createComposeRule()
    private class Owner : LifecycleOwner {
        val registry = LifecycleRegistry.createUnsafe(this)
        override val lifecycle: Lifecycle get() = registry
    }

    @Test fun delayedValidationCueCannotDescribeNewStepAndLockedCueDoesNotReplayOnReturn() {
        val pack = ContentPack.load()
        val clock = BenchmarkClock(1_800_000_000_000L, 1000, "SYNTHETIC-boot")
        val step = Step("SYNTHETIC-guidance-step", "wall_pushup", Block.MAIN, 2, reps = 8, rest = 60,
            instruction = "Consigne synthétique", purpose = "Source des signaux synthétique")
        val initial = SessionReducer.start("SYNTHETIC-guidance", Plan("SYNTHETIC-guidance-plan", "Guidage", "strength", listOf(step)), clock.wall, clock)
        val result = SetResult("SYNTHETIC-result", step.id, step.exercise, step.block, 1, clock.wall, step.load, reps = 7, rpe = 8.0)
        val validated = SessionReducer.apply(initial, Action("validate", initial.id, ActionKind.VALIDATE, clock.wall, clock.mono, clock.boot, result))
        assertEquals(listOf(result), validated.actual)
        val ready = SessionReducer.apply(validated, Action("ready", initial.id, ActionKind.READY, clock.wall + 1, clock.mono + 1, clock.boot))
        val owner = Owner().also { it.registry.currentState = Lifecycle.State.RESUMED }
        var current by mutableStateOf(ready)
        var cue by mutableStateOf<Pair<Long, Cue>?>(null)
        var emittedFrom by mutableStateOf<Session?>(null)
        val pulses = mutableListOf<HapticFeedbackType>()
        val feedback = object : HapticFeedback {
            override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) { pulses += hapticFeedbackType }
        }
        compose.setContent {
            MaterialTheme {
                CompositionLocalProvider(LocalLifecycleOwner provides owner, LocalHapticFeedback provides feedback,
                    LocalSportHaptics provides true, LocalTrainingSource provides current,
                    LocalTrainingSourceCurrent provides { it == current },
                    LocalTrainingGestureCurrent provides { owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) }) {
                    TrainingLive2027(LiveSessions.scene(LiveInputs(current, pack.exercises.associateBy { it.id },
                        ProbeClock(clock.wall, clock.mono, clock.boot))), TimerReader { SessionTime.remaining(it, clock).millis },
                        false, {}, {}, cue = cue, cueSource = emittedFrom)
                }
            }
        }
        compose.runOnIdle {
            emittedFrom = validated
            cue = 1L to requireNotNull(TrainingCues.forAction(ActionKind.VALIDATE, initial, validated) { "Pompes" })
        }
        compose.waitForIdle()
        assertTrue(pulses.isEmpty())
        compose.onNodeWithTag("training-status").assertDoesNotExist()
        val paused = SessionReducer.apply(ready, Action("pause", ready.id, ActionKind.PAUSE, clock.wall + 2, clock.mono + 2, clock.boot))
        compose.runOnIdle {
            current = paused; emittedFrom = paused
            cue = 2L to requireNotNull(TrainingCues.forAction(ActionKind.PAUSE, ready, paused) { "Pompes" })
        }
        compose.waitForIdle()
        assertEquals(1, pulses.size)
        compose.onNodeWithTag("training-status").assertContentDescriptionEquals("Séance en pause.")
        val resumed = SessionReducer.apply(paused, Action("resume", ready.id, ActionKind.RESUME, clock.wall + 3, clock.mono + 3, clock.boot))
        compose.runOnIdle {
            owner.registry.currentState = Lifecycle.State.STARTED
            current = resumed; emittedFrom = resumed
            cue = 3L to requireNotNull(TrainingCues.forAction(ActionKind.RESUME, paused, resumed) { "Pompes" })
        }
        compose.waitForIdle()
        assertEquals(1, pulses.size)
        compose.onNodeWithTag("training-status").assertDoesNotExist()
        compose.runOnIdle { owner.registry.currentState = Lifecycle.State.RESUMED }
        compose.waitForIdle()
        assertEquals(1, pulses.size)
        compose.onNodeWithTag("training-status").assertDoesNotExist()
        compose.runOnIdle {
            cue = 4L to requireNotNull(TrainingCues.forAction(ActionKind.RESUME, paused, resumed) { "Pompes" })
        }
        compose.waitForIdle()
        assertEquals(2, pulses.size)
        compose.onNodeWithTag("training-status").assertContentDescriptionEquals("Reprise de la séance.")
        assertEquals(listOf(result), current.actual)
        assertNull(current.finished)
    }
}
