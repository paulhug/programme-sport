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

/** Vrai réducteur, cycle Android et restauration Compose ; aucune série ne vient d'une minuterie. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TrainingTimerVisibilityJourneyTest {
    @get:Rule val compose = createComposeRule()
    private class Owner : LifecycleOwner {
        val registry = LifecycleRegistry.createUnsafe(this)
        override val lifecycle: Lifecycle get() = registry
    }
    private class Memory {
        var wall by mutableLongStateOf(1_800_000_000_000L)
        var mono by mutableLongStateOf(1_000L)
        val step = Step("SYNTHETIC-timed", "front_plank", Block.CORE, 2, seconds = 60, rest = 60,
            instruction = "Consigne synthétique", purpose = "Horloge synthétique")
        val exercise = Exercise("front_plank", "Planche", "Planche", emptyList(), "hold", emptySet(),
            emptyMap(), emptyMap(), emptySet(), Technique("", "", "", "", "", "", ""))
        var session by mutableStateOf(SessionReducer.start("SYNTHETIC-clock", Plan("SYNTHETIC-clock-plan",
            "Horloges synthétiques", "strength", listOf(step)), wall, clock()).copy(stage = Stage.WORK))
        private var sequence = 0
        fun clock() = BenchmarkClock(wall, mono, "SYNTHETIC-boot")
        fun advance(millis: Long) { wall += millis; mono += millis }
        fun send(command: TrainingCommand) {
            check(expectedTrainingSource(command) == session)
            val action = when (command) {
                is TrainingCommand.Act -> Action("SYNTHETIC-action-${++sequence}", session.id, command.kind,
                    wall, mono, clock().boot, target = command.target)
                is TrainingCommand.Validate -> Action("SYNTHETIC-action-${++sequence}", session.id, ActionKind.VALIDATE,
                    wall, mono, clock().boot, command.result)
                else -> error("Commande inattendue")
            }
            session = SessionReducer.apply(session, action)
        }
    }
    private fun tap(tag: String) {
        val node = compose.onNodeWithTag(tag)
        runCatching { node.performScrollTo() }
        node.performScrollTo().assertIsDisplayed().performClick()
    }

    @Test fun lockExpiryIsSilentAndVisibleExpirySignalsOnceWhilePauseAndExtensionKeepExactMilliseconds() {
        val memory = Memory()
        val owner = Owner().also { it.registry.currentState = Lifecycle.State.RESUMED }
        val haptics = mutableListOf<HapticFeedbackType>()
        val feedback = object : HapticFeedback {
            override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) { haptics += hapticFeedbackType }
        }
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            MaterialTheme(colorScheme = sportColors(true), typography = SportTypography, shapes = SportShapes) {
                CompositionLocalProvider(LocalLifecycleOwner provides owner, LocalHapticFeedback provides feedback,
                    LocalSportHaptics provides true, LocalTrainingSource provides memory.session,
                    LocalTrainingSourceCurrent provides { it == memory.session }) {
                    TrainingLive2027(LiveSessions.scene(LiveInputs(memory.session, mapOf(memory.exercise.id to memory.exercise),
                        ProbeClock(memory.wall, memory.mono, memory.clock().boot))),
                        TimerReader { SessionTime.remaining(it, memory.clock()).millis }, false, memory::send, {},
                        newId = { "SYNTHETIC-set-${memory.session.actual.size + 1}" }, now = { memory.wall })
                }
            }
        }
        tap("training-timer-start")
        compose.runOnIdle { owner.registry.currentState = Lifecycle.State.STARTED }
        // Le mur recule d'une heure : le temps restant suit uniquement l'horloge monotone.
        compose.runOnIdle { memory.wall -= 3_600_000L; memory.advance(10_000) }
        compose.onNodeWithTag("training-work-timer-value", useUnmergedTree = true).assertTextEquals("0:50")
        compose.runOnIdle { memory.advance(50_000) }
        assertTrue(haptics.isEmpty())
        assertTrue(memory.session.actual.isEmpty())
        restoration.emulateSavedInstanceStateRestore()
        compose.runOnIdle { owner.registry.currentState = Lifecycle.State.RESUMED }
        compose.waitForIdle()
        assertTrue(haptics.isEmpty()) // Le signal manqué derrière le verrouillage n'est pas rejoué.
        assertEquals(Stage.WORK, memory.session.stage)

        tap("training-timer-reset")
        tap("training-timer-start")
        compose.runOnIdle { memory.advance(60_000) }
        compose.waitForIdle()
        assertEquals(listOf(HapticFeedbackType.LongPress), haptics)
        restoration.emulateSavedInstanceStateRestore()
        compose.waitForIdle()
        assertEquals(1, haptics.size)
        assertTrue(memory.session.actual.isEmpty())
        tap("training-validate")
        val recorded = memory.session.actual.single()
        assertEquals(Stage.REST, memory.session.stage)
        compose.runOnIdle { memory.advance(15_500) }
        assertEquals(44_500L, SessionTime.remaining(memory.session.timer!!, memory.clock()).millis)
        tap("training-extend")
        assertEquals(74_500L, SessionTime.remaining(memory.session.timer!!, memory.clock()).millis)
        tap("training-pause")
        compose.runOnIdle { memory.advance(30_000) }
        restoration.emulateSavedInstanceStateRestore()
        tap("training-resume")
        assertEquals(74_500L, SessionTime.remaining(memory.session.timer!!, memory.clock()).millis)
        compose.runOnIdle { memory.advance(74_500) }
        compose.waitForIdle()
        assertEquals(2, haptics.size)
        compose.onNodeWithTag("training-rest-state").assertTextContains("Repos prévu terminé", substring = true)
        assertEquals(Stage.REST, memory.session.stage)
        assertEquals(listOf(recorded), memory.session.actual)
        tap("training-ready")
        compose.waitForIdle()
        assertEquals(Stage.WORK, memory.session.stage)
        assertEquals(listOf(recorded), memory.session.actual)
        assertEquals(2, haptics.size)
        assertNull(memory.session.workTimer)
    }
}
