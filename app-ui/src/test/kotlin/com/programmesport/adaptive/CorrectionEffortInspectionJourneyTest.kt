package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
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
class CorrectionEffortInspectionJourneyTest {
    @get:Rule val compose = createComposeRule()
    private fun tap(tag: String) {
        val node = compose.onNodeWithTag(tag)
        runCatching { node.performScrollTo() }
        node.performScrollTo().assertIsDisplayed().performClick()
    }
    @Test fun inspectingAnotherEffortScaleDoesNotEnableAWriteOrEraseTheHistoricalRir() {
        val pack = ContentPack.load()
        val step = Step("work", "wall_pushup", Block.MAIN, 2, reps = 8, rest = 60, rir = 4, instruction = "", purpose = "")
        val record = SetResult("record", step.id, step.exercise, step.block, 1, 1100, step.load, reps = 7, rir = 3)
        val source = Session("source", Plan("p", "Source", "strength", listOf(step)), 1000, null,
            stage = Stage.ABORTED, actual = listOf(record), finished = 2000)
        val report = TrainingReports.of(source, pack.exercises.associateBy { it.id }, DurationView.Unknown("origine inconnue"), ZoneId.of("Europe/Paris"))
        var writes = 0
        compose.setContent { MaterialTheme {
            TrainingRecap2027(report, {}, {}, correction = { SetDraft.correcting(step, record) },
                saveCorrection = { _, _ -> writes++ })
        } }
        tap("training-correct-record")
        tap("training-correct-effort-mode-rpe")
        compose.onNodeWithTag("training-correct-effort-retained").assertTextContains("RIR 3", substring = true)
        compose.onNodeWithTag("training-correct-save").assertIsNotEnabled()
        assertEquals(0, writes)
        tap("training-correct-rpe-8")
        compose.onNodeWithTag("training-correct-save").assertIsEnabled()
        tap("training-correct-cancel")
        assertEquals(0, writes)
        assertEquals(listOf(record), source.actual)
        assertEquals(3, record.rir); assertNull(record.rpe)
    }
}
