package com.programmesport.adaptive

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * CL-12 (revue R10–R12) : une ligne de liste du kit ne cache jamais un fait derrière « … ». Textes repris des rendus
 * assemblés : le pays qui distingue deux homonymes, ce qui reste vrai après un échec. 360 × 640 dp, police 200 %.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h640dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DesignSystemJourneyTest {
    @get:Rule val compose = createComposeRule()

    private val facts = listOf(
        "commune · Haute-Savoie, France · Même nom ailleurs",
        "commune · Nouvelle-Écosse, Canada · Même nom ailleurs",
        "Préparation interrompue : l’ancien fond, s’il existe, est conservé · 12 Mo",
    )

    @Test fun aListRowNeverHidesItsFactsAtLargeText() {
        show()
        facts.forEachIndexed { i, f ->
            val node = compose.onNode(hasText(f) and hasAnyAncestor(hasTestTag("row-$i")), useUnmergedTree = true).assertExists().fetchSemanticsNode()
            val layout = mutableListOf<TextLayoutResult>()
            node.config[SemanticsActions.GetTextLayoutResult].action!!.invoke(layout)
            assertFalse("« $f » ne doit pas finir par « … »", layout.first().hasVisualOverflow)
        }
    }

    /**
     * CL-13 (revue passage 3) : quand une ligne grandit, l'icône et le chevron restent à hauteur du titre et de la
     * première ligne du sous-titre, au lieu de glisser au milieu d'un paragraphe de quatre ou cinq lignes.
     */
    @Test fun theIconAndChevronStayBesideTheTitleWhenARowGrows() {
        show()
        facts.indices.forEach { i ->
            fun bounds(m: SemanticsMatcher) = compose.onNode(m and hasAnyAncestor(hasTestTag("row-$i")), useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            val sub = compose.onNode(hasText(facts[i]) and hasAnyAncestor(hasTestTag("row-$i")), useUnmergedTree = true).fetchSemanticsNode()
            val layout = mutableListOf<TextLayoutResult>()
            sub.config[SemanticsActions.GetTextLayoutResult].action!!.invoke(layout)
            assertTrue("le sous-titre $i est long à 200 %", layout.first().lineCount >= 3)
            val title = bounds(hasText(if (i < 2) "Annecy" else "Vercors"))
            val firstSubtitleLine = sub.boundsInRoot.top + layout.first().getLineBottom(0)
            listOf("list-row-lead", "list-row-chevron").forEach { tag ->
                val y = bounds(hasTestTag(tag)).center.y
                assertTrue("$tag de la ligne $i à hauteur du titre : $y hors de [${title.top}, $firstSubtitleLine]", y >= title.top && y <= firstSubtitleLine + 1f)
            }
        }
    }

    private fun show() {
        compose.setContent {
            val d = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(d.density, 2f)) {
                MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) {
                    // Un écran défile : la hauteur ne contraint pas une ligne, seule la largeur (360 dp) est testée.
                    Box(Modifier.size(DpSize(360.dp, 640.dp))) {
                        Column(Modifier.verticalScroll(rememberScrollState())) {
                            facts.forEachIndexed { i, f -> ListRow("·", if (i < 2) "Annecy" else "Vercors", f, Modifier.testTag("row-$i"), SportIcons.Routes) {} }
                        }
                    }
                }
            }
        }
    }
}
