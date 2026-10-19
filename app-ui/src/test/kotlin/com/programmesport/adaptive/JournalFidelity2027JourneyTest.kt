package com.programmesport.adaptive

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.programmesport.experience.journal.ActivityOutcome
import com.programmesport.experience.today.Trajectory
import com.programmesport.experience.training.RecentItem
import com.programmesport.experience.training.TrainingHero
import com.programmesport.experience.training.TrainingHomeScene
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Fidélité du journal, côté écran : « Dernières séances » distingue réalisée, partiellement réalisée et abandonnée,
 * en mots (jamais la couleur seule), à 360 dp × police 200 %, en clair et en sombre ; TalkBack lit l'état ; rien n'est
 * coupé, pas même le nom de la séance.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h2000dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class JournalFidelity2027JourneyTest {
    @get:Rule val compose = createComposeRule()

    companion object {
        val scene = TrainingHomeScene(null, TrainingHero.Empty("Choisissez un objectif ou prenez des repères.", "Choisir mes objectifs"),
            emptyList(), null, listOf(
                RecentItem("s1", "Aujourd'hui", "Haut du corps — force et gainage", ActivityOutcome.PARTIAL.titleFr, "5 séries faites sur 14", false, ActivityOutcome.PARTIAL),
                RecentItem("s2", "Hier", "Course facile", ActivityOutcome.COMPLETED.titleFr, "3 séries faites sur 3", true, ActivityOutcome.COMPLETED),
                RecentItem("s3", "Lundi 11 janvier", "Jambes", ActivityOutcome.ABANDONED.titleFr, "aucune série faite sur 12", false, ActivityOutcome.ABANDONED)),
            ActivityOutcome.countFr(listOf(ActivityOutcome.PARTIAL, ActivityOutcome.COMPLETED, ActivityOutcome.ABANDONED), "cette semaine", "séance guidée", "séances guidées"))
    }

    private var dark by mutableStateOf(false)

    private fun show() = compose.setContent {
        val d = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(d.density, 2f)) {
            MaterialTheme(colorScheme = sportColors(dark), typography = SportTypography, shapes = SportShapes) {
                Box(Modifier.size(DpSize(360.dp, 2000.dp))) {
                    TrainingHome2027(scene, {}, {}, {}, {}, {}, {}, {}, {})
                }
            }
        }
    }

    @Test fun recentSessionsSayRealisedPartialAndAbandonedInWordsAtLargeTextInBothThemes() {
        show()
        listOf(false, true).forEach { theme ->
            dark = theme
            compose.waitForIdle()
            compose.onNodeWithTag("training-home-week").assertTextEquals("1 séance guidée réalisée cette semaine · 1 partielle")
            mapOf("s1" to "Partiellement réalisée · 5 séries faites sur 14", "s2" to "Réalisée · 3 séries faites sur 3",
                "s3" to "Abandonnée · aucune série faite sur 12").forEach { (id, said) ->
                // TalkBack : la ligne fusionnée lit le nom et l'état, pas une pastille muette.
                val row = compose.onNodeWithTag("training-home-recent-$id").fetchSemanticsNode()
                val text = row.config.getOrElseNullable(SemanticsProperties.Text) { null }?.joinToString(" ") ?: ""
                assertTrue("$id : « $text »", text.contains(said))
            }
            // Rien n'est coupé, pas même le nom de la séance (à 200 %, il passe à la ligne).
            compose.onAllNodes(hasText("", substring = true) and hasAnyAncestor(hasTestTag("training-home-recent-s1")), useUnmergedTree = true)
                .fetchSemanticsNodes().forEach { n ->
                    val layout = mutableListOf<TextLayoutResult>()
                    n.config[SemanticsActions.GetTextLayoutResult].action!!.invoke(layout)
                    assertFalse(n.config[SemanticsProperties.Text].joinToString(), layout.first().hasVisualOverflow)
                }
        }
    }
}
