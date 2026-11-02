package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.programmesport.*
import com.programmesport.experience.ambition.*
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h720dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AmbitionPathFeed2027Test {
    @get:Rule val compose = createComposeRule()
    private var opened: String? = null
    private fun readable(text: String) {
        val results = mutableListOf<TextLayoutResult>()
        compose.onNodeWithText(text).fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action!!.invoke(results)
        assertEquals(2f, results.single().layoutInput.density.fontScale, .001f)
        assertFalse("Texte tronqué à 360 dp/200 % : $text", results.single().hasVisualOverflow)
    }

    @Test fun briefAndUnavailableStateRemainReadableAt360And200PercentAndOpenTheRealGoalId() {
        val scene = AmbitionPathFeedScene(notices = listOf(AmbitionPathNoticeScene("canonical-goal", "SYNTHETIC · mon ambition de course",
            "proposal", "head", true, "Par sécurité, les séances concernées sont suspendues tant que la douleur est là.", emptyList())),
            unavailable = listOf(AmbitionPathFeedError("unreadable-goal", "Je ne peux pas relire ce chemin pour l'instant."),
                AmbitionPathFeedError("internal-goal", "Source manquante : état interne conservé.", visibleInFeed = false)))
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
                MaterialTheme {
                    Column(Modifier.size(360.dp, 720.dp).verticalScroll(rememberScrollState())) {
                        AmbitionPathDay2027(scene, { opened = it })
                    }
                }
            }
        }
        compose.onNodeWithTag("path-notice-canonical-goal-open").performScrollTo().assertIsDisplayed().performClick()
        assertEquals("canonical-goal", opened)
        readable(scene.notices.single().messageFr)
        compose.onNodeWithTag("path-unavailable-unreadable-goal-open").performScrollTo().assertIsDisplayed().performClick()
        assertEquals("unreadable-goal", opened)
        compose.onNodeWithText("Je ne peux pas relire ce chemin pour l'instant.").assertExists()
        readable(scene.unavailable.first().messageFr)
        compose.onNodeWithTag("path-unavailable-internal-goal").assertDoesNotExist()
        assertEquals("L’état interne n’est pas supprimé.", 2, scene.unavailable.size)
    }

    @Test fun chronologicalDecisionRowsRemainDistinctFromPerformanceAtLargeTextAndOnlyNavigate() {
        val at = 1_800_000_000_000L
        val decision = HeldPathDecision("decision", "proposal", PathDecision.ADOPT, at, "facts", "a".repeat(64), "SYNTHETIC · validé")
        val events = AmbitionPathFeedScenes.decisions("canonical-goal", "SYNTHETIC · mon ambition", listOf(
            AmbitionPathDecisionFact("canonical-event", at, decision)), ZoneId.of("UTC"))
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
                MaterialTheme(darkColorScheme()) {
                    Column(Modifier.size(360.dp, 720.dp).verticalScroll(rememberScrollState())) {
                        AmbitionPathDecisions2027(events, { opened = it })
                    }
                }
            }
        }
        compose.onNodeWithText(events.single().detailFr).performScrollTo().assertIsDisplayed()
        readable(events.single().detailFr)
        compose.onNodeWithTag("path-event-decision-open").performScrollTo().assertIsDisplayed().performClick()
        assertEquals("canonical-goal", opened)
        compose.onNodeWithText("Valider").assertDoesNotExist()
        assertEquals("canonical-event", events.single().eventRevision)
    }
}
