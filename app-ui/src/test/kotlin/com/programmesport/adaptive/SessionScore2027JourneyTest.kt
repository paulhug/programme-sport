package com.programmesport.adaptive

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.Block
import com.programmesport.experience.training.PreviewBlock
import com.programmesport.experience.training.PreviewStep
import com.programmesport.experience.training.Prescription
import com.programmesport.experience.training.SessionScores
import com.programmesport.experience.training.StepRhythm
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Partition de séance (Entraînement 2027) sur une séance SYNTHÉTIQUE : on la parcourt par série, au
 * doigt à l'horizontale, ou par TalkBack ; chaque instant dit ce qu'on ferait ; l'estimation est dite.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SessionScore2027JourneyTest {
    @get:Rule val compose = createComposeRule()

    private fun step(i: Int, name: String, sets: Int, perSet: String, load: String, rest: Int, work: Double) = PreviewStep(i, "s$i", "e$i", name,
        Prescription("$sets séries × $perSet", perSet, load, null, if (rest > 0) "$rest s entre les séries" else null, null, null, emptyList(),
            (work * sets + rest * (sets - 1) + 60).toInt(), StepRhythm(sets, work, rest, 60, true)), "", "", null, null)

    private val score = SessionScores.of(listOf(
        PreviewBlock(Block.WARMUP, "Échauffement", "≈ 5 min", 0f, .2f, listOf(step(1, "Rameur", 1, "5 min", "Poids du corps", 0, 300.0))),
        PreviewBlock(Block.MAIN, "Travail", "≈ 20 min", .2f, 1f, listOf(
            step(2, "Développé couché", 4, "8 répétitions", "60 kg au total, barre comprise", 120, 28.0),
            step(3, "Rowing haltère", 3, "10 répétitions", "2 × 20 kg (20 kg par main)", 90, 35.0))),
    ))!!

    private fun show() = compose.setContent {
        MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) {
            Column(Modifier.verticalScroll(rememberScrollState())) { SessionScore2027(score) }
        }
    }

    private fun momentText() = compose.onNodeWithTag("session-score-moment").fetchSemanticsNode().config[SemanticsProperties.Text].joinToString(" ")

    @Test fun walkingTheScoreSetBySetSaysWhatYouWouldDo() {
        show()
        assertTrue(momentText(), momentText().startsWith("au début") && momentText().contains("Rameur : installation"))
        compose.onNodeWithTag("session-score-previous").assertIsNotEnabled()
        compose.onNodeWithTag("session-score-next").performClick()
        assertTrue(momentText(), momentText().contains("Rameur · 5 min"))
        compose.onNodeWithTag("session-score-next").performClick()
        assertTrue(momentText(), momentText().contains("Développé couché · série 1 sur 4 : 8 répétitions, 60 kg au total, barre comprise"))
        compose.onNodeWithTag("session-score-next").performClick()
        assertTrue(momentText(), momentText().contains("série 2 sur 4"))
        compose.onNodeWithTag("session-score-share").assertTextContains("d'effort", substring = true)
        compose.onNodeWithText("Durée estimée : 21 min.").assertExists()
    }

    @Test fun aHorizontalDragScrubsAndTalkBackHasTheSameSteps() {
        show()
        // Glisser jusqu'aux trois quarts : on est dans le travail principal, sur une série ou un repos.
        compose.onNodeWithTag("session-score-canvas").performTouchInput {
            down(Offset(left + 2f, centerY)); repeat(12) { k -> moveTo(Offset(left + 2f + (width * 0.75f - 2f) * (k + 1) / 12, centerY)) }; up()
        }
        compose.waitForIdle()
        val m = momentText()
        assertTrue(m, m.contains("Rowing haltère") || m.contains("Repos") || m.contains("Développé couché"))
        val canvas = compose.onNodeWithTag("session-score-canvas")
        canvas.assertContentDescriptionContains("Partition prévue de la séance", substring = true)
        val actions = canvas.fetchSemanticsNode().config[SemanticsActions.CustomActions]
        assertEquals(listOf("Série suivante", "Série précédente", "Exercice suivant"), actions.map { it.label })
        // Toucher le début de la partition, puis « Exercice suivant » : l'installation du développé couché.
        canvas.performTouchInput { click(Offset(left + 1f, centerY)) }
        compose.waitForIdle()
        assertTrue(momentText(), momentText().startsWith("au début"))
        compose.runOnIdle { actions.first { it.label == "Exercice suivant" }.action() }
        compose.waitForIdle()
        assertTrue(momentText(), momentText().contains("Développé couché : installation avant 4 séries"))
    }

    @Test
    @Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h800dp", fontScale = 2f)
    fun largeTextKeepsBothScoreActionsReadableAndTouchable() {
        show()
        for (label in listOf("‹ Série précédente", "Série suivante ›")) {
            val text = compose.onNodeWithText(label, useUnmergedTree = true)
            text.performScrollTo().assertIsDisplayed()
            val layouts = mutableListOf<TextLayoutResult>()
            text.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
            val layout = layouts.single()
            for (word in Regex("[\\p{L}\\p{M}]+").findAll(label)) {
                assertEquals("A word of '$label' is broken at 360 dp / 200%: ${word.value}",
                    layout.getLineForOffset(word.range.first), layout.getLineForOffset(word.range.last))
            }
        }
        compose.onNodeWithTag("session-score-next").performScrollTo().assertIsDisplayed()
            .performTouchInput { click() }
        assertTrue(momentText(), momentText().contains("Rameur · 5 min"))
        compose.onNodeWithTag("session-score-next").performScrollTo().performTouchInput { click() }
        assertTrue(momentText(), momentText().contains("Développé couché · série 1 sur 4"))
        compose.onNodeWithTag("session-score-previous").performScrollTo().assertIsDisplayed()
            .performTouchInput { click() }
        assertTrue(momentText(), momentText().contains("Rameur · 5 min"))
    }
}
