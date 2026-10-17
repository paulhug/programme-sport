package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h1200dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SportLab46LoadUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun decimalLoadMustBeEnteredBeforeValidation() {
        val pack = ContentPack.load()
        val step = Step("s", "chest_press", Block.MAIN, 1, reps = 8,
            load = Load(LoadKind.EQUIPMENT_UNKNOWN, equipment = "chest_press_machine"),
            rest = 0, instruction = "Saisir le réalisé.", purpose = "Test")
        val now = 1_800_000_000_000L
        val session = SessionReducer.start("s", Plan("p", "Test", "strength", listOf(step)), now)
        var saved: SetResult? = null
        compose.setContent {
            MaterialTheme {
                TrainingLive2027(
                    LiveSessions.scene(LiveInputs(session, pack.exercises.associateBy { it.id }, ProbeClock(now, 0L, "boot"))),
                    TimerReader { 0L }, busy = false,
                    send = { if (it is TrainingCommand.Validate) saved = it.result }, openExercise = {},
                    inventory = pack.equipment, now = { now },
                )
            }
        }
        compose.onNodeWithTag("training-validate").assertIsNotEnabled()
        compose.onNodeWithTag("training-load-input").performScrollTo().performTextInput("12,5")
        compose.onNodeWithTag("training-validate").assertIsEnabled().performClick()
        compose.runOnIdle {
            assertEquals(12.5, saved!!.load.kg!!, 0.0)
            assertEquals(LoadKind.MACHINE, saved!!.load.kind)
            assertEquals("chest_press_machine", saved!!.load.equipment)
        }
    }
}
