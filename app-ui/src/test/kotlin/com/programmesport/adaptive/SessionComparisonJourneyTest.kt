package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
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
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h800dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SessionComparisonJourneyTest {
    @get:Rule val compose = createComposeRule()
    private val step = Step("work", "pushup", Block.MAIN, 3, reps = 8, rest = 60,
        instruction = "Consigne synthétique", purpose = "Comparaison")
    private val warm = step.copy(id = "warm", block = Block.WARMUP, sets = 1, reps = 5)
    private val plan = Plan("plan", "Séance synthétique", "strength", listOf(warm, step))
    private val exercise = Exercise("pushup", "Pompes", "Pompes", emptyList(), "strength", emptySet(),
        emptyMap(), emptyMap(), emptySet(), Technique("", "", "", "", "", "", ""))
    private val exercises = mapOf(exercise.id to exercise)
    private val record = SetResult("record", step.id, step.exercise, step.block, 1, 1_100, step.load, reps = 6, rpe = 9.0)
    private val session = SessionReducer.start("session", plan, 1_000).copy(
        actual = listOf(record), finished = 2_000, stage = Stage.ABORTED,
        corrections = listOf(SessionCorrection("edit", ActionKind.EDIT_RESULT.name, 1_500, record.id)))
    private val report = TrainingReports.of(session, exercises, DurationView.Unknown("sans mesure"), ZoneId.of("Europe/Paris"))

    private fun show(scale: Float = 1f, ask: ((SessionComparisonRow) -> Unit)? = null) = compose.setContent {
        val density = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(density.density, scale),
            LocalTrainingSource provides session, LocalTrainingSourceCurrent provides { it == session }) {
            MaterialTheme(colorScheme = sportColors(true), typography = SportTypography, shapes = SportShapes) {
                TrainingRecap2027(report, {}, {},
                    correction = { SetDraft.correcting(step, record) },
                    comparison = sessionComparison(session, report, 2_000), askComparison = ask,
                    nextUnavailableFr = "La suite n’a pas pu être calculée. Retrouve ton programme depuis Jour.")
            }
        }
    }

    @Test fun comparisonCanBeReadAndReturnsToTheExactCorrectableSource() {
        show()
        compose.onNodeWithTag("session-comparison-details-work").performScrollTo().performClick()
        compose.onAllNodes(hasAnyAncestor(hasTestTag("session-comparison-row-work")) and hasText("RPE déclarés : 9/10."),
            useUnmergedTree = true).assertCountEquals(1)
        compose.onNodeWithTag("session-comparison-source-work").performScrollTo().performClick()
        compose.onNodeWithTag("training-recap-line-work").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("training-correct-record").performScrollTo().assertIsDisplayed().performClick()
        compose.onNodeWithTag("training-correction").assertExists()
        assertEquals(listOf(record), session.actual)
        compose.onNodeWithTag("training-correct-reps-plus").performScrollTo().performClick()
        assertEquals(listOf(record), session.actual)
    }

    @Test fun contextualPreparationCarriesTheExerciseWithoutTurningTheDoseIntoABudget() {
        var requested: SessionComparisonRow? = null
        show(ask = { requested = it })
        compose.onNodeWithTag("session-comparison-ask-work").performScrollTo().performClick()
        val row = requireNotNull(requested)
        assertEquals(step.id, row.stepId)
        assertEquals(listOf(record.id), row.sourceResultIds)
        assertTrue(row.askPrompt.startsWith("À partir de cette séance, prépare une prochaine séance"))
        assertTrue(row.askPrompt.contains("Pompes"))
        assertFalse(row.askPrompt.contains("minutes"))
        assertFalse(row.askPrompt.contains("9/10"))
        assertEquals(listOf(record), session.actual)
    }

    @Test fun completeUnitsAndActionsRemainReadableAtTwoHundredPercent() {
        show(scale = 2f, ask = {})
        compose.onNodeWithTag("session-comparison-details-work").performScrollTo().performClick()
        val texts = compose.onAllNodes(hasAnyAncestor(hasTestTag("session-comparison-row-work")) and
            SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult), useUnmergedTree = true)
        val nodes = texts.fetchSemanticsNodes()
        assertTrue(nodes.isNotEmpty())
        nodes.forEach { node ->
            val layouts = mutableListOf<TextLayoutResult>()
            node.config[SemanticsActions.GetTextLayoutResult].action!!.invoke(layouts)
            assertTrue(layouts.isNotEmpty())
            layouts.forEach { assertFullRenderedText("Texte complet à 360 dp / 200 %", it) }
        }
        compose.onNodeWithTag("session-comparison-ask-work").performScrollTo().assertIsDisplayed().assertIsEnabled()
        assertEquals(listOf(record), session.actual)
    }
}
