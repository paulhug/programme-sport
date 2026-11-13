package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.*
import com.programmesport.experience.copilot.SelfNode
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
class TrainingRecapReadJourneyTest {
    @get:Rule val compose = createComposeRule()
    private val step = Step("work", "wall_pushup", Block.MAIN, 2, reps = 8, rest = 60,
        load = Load(LoadKind.PAIR, 12.125, "pair"), instruction = "", purpose = "", perSide = true)
    private val actual = SetResult("actual", step.id, step.exercise, step.block, 1, 1200, step.load, reps = 7, rpe = 7.5, perSide = true)
    private fun source() = Session("source", Plan("plan", "Source", "strength", listOf(step)), 1000, null,
        stage = Stage.ABORTED, actual = listOf(actual), finished = 2000)
    private fun tap(tag: String) {
        val node = compose.onNodeWithTag(tag)
        runCatching { node.performScrollTo() }
        node.performClick()
    }
    private fun customAsk(tag: String): () -> Boolean = compose.onNodeWithTag(tag).fetchSemanticsNode()
        .config[SemanticsProperties.CustomActions].first { it.label.startsWith("Demander") }.action

    @Test fun staleGenericAndAccessibilityQuestionsRefuseCorrectionAndRemovalButFreshGesturesWork() {
        var rendered by mutableStateOf(source())
        var canonical: Session? by mutableStateOf(rendered)
        var asks = 0
        val nodes = mutableListOf<SelfNode>()
        compose.setContent { MaterialTheme {
            val frame = rendered
            val report = TrainingReports.of(frame, emptyMap(), DurationView.Unknown("origine inconnue"), ZoneId.of("Europe/Paris"))
            CompositionLocalProvider(LocalTrainingSource provides frame, LocalTrainingSourceCurrent provides { it == canonical }, LocalAsk provides { nodes.add(it) }) {
                TrainingRecap2027(report, {}, {}, ask = { asks++ })
            }
        } }
        val oldAsk = requireNotNull(compose.onNodeWithTag("training-recap-ask").fetchSemanticsNode().config[SemanticsActions.OnClick].action)
        val oldAccessibility = customAsk("training-recap-set-reading-actual")
        compose.runOnIdle {
            rendered = rendered.copy(actual = listOf(actual.copy(load = actual.load.copy(kg = 10.0625), rpe = null, rir = 3)))
            canonical = rendered
        }
        compose.runOnIdle { oldAsk(); oldAccessibility() }
        assertEquals(0, asks); assertTrue(nodes.isEmpty())
        tap("training-recap-ask")
        assertEquals(1, asks)
        compose.onNodeWithTag("training-recap-set-reading-actual").performScrollTo().performTouchInput { longClick() }
        assertEquals(listOf(SelfNode.SetRecord(rendered.id, actual.id)), nodes)
        val currentAccessibility = customAsk("training-recap-set-reading-actual")
        compose.runOnIdle { canonical = null }
        tap("training-recap-ask")
        compose.runOnIdle { currentAccessibility() }
        assertEquals(1, asks); assertEquals(1, nodes.size)
        assertEquals(10.0625, rendered.actual.single().load.kg!!, 0.0)
        compose.onNodeWithTag("training-recap-read-stale").assertExists()
    }

    @Test fun changingTheReadSourceKeepsAnUnsavedCorrectionDraftAndAsksOnlyAboutTheCanonicalSet() {
        var canonical by mutableStateOf(source())
        val nodes = mutableListOf<SelfNode>()
        var writes = 0
        compose.setContent { MaterialTheme {
            val frame = canonical
            val report = TrainingReports.of(frame, emptyMap(), DurationView.Unknown("origine inconnue"), ZoneId.of("Europe/Paris"))
            CompositionLocalProvider(LocalTrainingSource provides frame, LocalTrainingSourceCurrent provides { it == canonical }, LocalAsk provides { nodes.add(it) }) {
                TrainingRecap2027(report, {}, {}, correction = { resultId -> frame.actual.find { it.id == resultId }?.let { SetDraft.correcting(step, it) } },
                    saveCorrection = { _, _ -> writes++ })
            }
        } }
        tap("training-correct-actual")
        compose.onNodeWithTag("training-correct-load-input").performScrollTo().performTextReplacement("11,0625")
        compose.runOnIdle { canonical = canonical.copy(actual = listOf(actual.copy(load = actual.load.copy(kg = 9.0625)))) }
        compose.onNodeWithTag("training-correct-load-input").performScrollTo().assertTextContains("11,0625")
        compose.onNodeWithTag("training-correction-conflict").assertExists()
        assertEquals(0, writes)
        compose.onNodeWithTag("training-recap-set-reading-actual").performScrollTo().performTouchInput { longClick() }
        assertEquals(listOf(SelfNode.SetRecord(canonical.id, actual.id)), nodes)
        assertEquals(9.0625, canonical.actual.single().load.kg!!, 0.0)
        assertEquals(12.125, actual.load.kg!!, 0.0)
    }
}
