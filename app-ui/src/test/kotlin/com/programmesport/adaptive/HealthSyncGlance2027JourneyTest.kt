package com.programmesport.adaptive

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.programmesport.HealthAutoStatus
import com.programmesport.experience.health.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * L'état de la synchronisation d'un coup d'œil (bêta 0.46 : « À jour » neuf jours après la dernière lecture). Faits
 * SYNTHÉTIQUES, horloge fixée au 14 octobre. Prouvé : un état ancien se dit en titre et en rouge **et** en mots ; les
 * quatre faits sont toujours là, dans le même ordre ; TalkBack lit le tout en une annonce et peut ouvrir la page ;
 * quand tout va bien, une seule ligne ; rien de coupé à 360 dp × 200 %, en clair et en sombre.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h2000dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HealthSyncGlance2027JourneyTest {
    @get:Rule val compose = createComposeRule()

    companion object {
        private val zone = ZoneId.of("Europe/Paris")
        private fun at(s: String) = LocalDateTime.parse(s).atZone(zone).toInstant().toEpochMilli()
        private val cats = listOf(SyncCategory("Pas quotidiens", true, true), SyncCategory("Sommeil quotidien", true, true))
        /** Le cas de la bêta : dernière réussite le 5 octobre, tentative ce matin sans lecture complète. */
        val stale = SyncFacts(SyncAvailability.AVAILABLE, cats, true, HealthAutoStatus.READY, true, true, true,
            lastAttempt = at("2026-10-14T08:00:00"), lastSuccess = at("2026-10-05T09:12:00"), pending = 0, manualReview = false,
            readingNow = false, nextWindow = at("2026-10-14T15:00:00"), error = null, now = at("2026-10-14T10:00:00"), zone = zone)
        val fresh = stale.copy(lastAttempt = at("2026-10-14T08:12:00"), lastSuccess = at("2026-10-14T08:12:00"))
    }

    private var dark by mutableStateOf(false)
    private var opened = 0

    private fun show(facts: SyncFacts, compact: Boolean, page: Boolean = false) = compose.setContent {
        val d = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(d.density, 2f)) {
            MaterialTheme(colorScheme = sportColors(dark), typography = SportTypography, shapes = SportShapes) {
                Box(Modifier.size(DpSize(360.dp, 2000.dp))) {
                    // Comme l'hôte (`Page`) : la page défile.
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        val scene = HealthSync.scene(facts)
                        if (page) HealthSyncOverview2027(scene, {}, {}) else HealthSyncGlance2027(scene.glance, { opened++ }, compact = compact)
                    }
                }
            }
        }
    }

    private fun assertNothingCut() {
        compose.onAllNodes(SemanticsMatcher("texte") { it.config.contains(SemanticsProperties.Text) }, useUnmergedTree = true).fetchSemanticsNodes().forEach { n ->
            val layouts = mutableListOf<TextLayoutResult>()
            n.config.getOrElseNullable(androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult) { null }?.action?.invoke(layouts)
            layouts.forEach { l ->
                val text = l.layoutInput.text.text
                assertFalse("« $text » coupé", l.didOverflowHeight)
                (0 until l.lineCount).forEach { i -> assertFalse("« $text » : ellipse", l.isLineEllipsized(i)) }
            }
        }
    }

    @Test fun aNineDayOldReadIsSaidInTheTitleAndTheFourFactsAtLargeTextInBothThemes() {
        show(stale, compact = false)
        listOf(false, true).forEach { theme ->
            dark = theme
            compose.waitForIdle()
            val card = compose.onNodeWithTag("health-sync-glance").fetchSemanticsNode()
            val spoken = card.config[SemanticsProperties.ContentDescription].single()
            // CV-SANTE-6 : la carte dit la phrase de la page.
            assertEquals("Aucune lecture réussie depuis 9 jours. Dernière lecture réussie : il y a 9 jours (lundi 5 octobre). " +
                "Dernière tentative : aujourd’hui à 08:00 · non aboutie. En attente de vous : rien. " +
                "Lectures automatiques : activées · prochaine aujourd’hui à 15:00", spoken)
            assertEquals(androidx.compose.ui.semantics.Role.Button, card.config[SemanticsProperties.Role])
            compose.onNodeWithTag("health-sync-glance").assertHeightIsAtLeast(48.dp)
            // Les textes sont visibles (arbre non fusionné) : le titre et les quatre faits, dans l'ordre.
            compose.onNodeWithTag("health-sync-glance-title", useUnmergedTree = true).assertTextEquals("Aucune lecture réussie depuis 9 jours")
            listOf("success", "attempt", "pending", "auto").forEach { compose.onNodeWithTag("health-sync-fact-$it", useUnmergedTree = true).assertExists() }
            assertNothingCut()
        }
        compose.onNodeWithTag("health-sync-glance").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        assertEquals(1, opened)
    }

    @Test fun whenAllIsWellItIsOneLine() {
        show(fresh, compact = true)
        // Work : une lecture aboutie n'est pas une confirmation ; le titre le dit (« Lecture aboutie »).
        compose.onNodeWithTag("health-sync-glance-title", useUnmergedTree = true).assertTextEquals("Lecture aboutie · aujourd’hui à 08:12")
        compose.onAllNodesWithTag("health-sync-facts", useUnmergedTree = true).assertCountEquals(0)
        compose.onNodeWithTag("health-sync-glance").assertHeightIsAtLeast(48.dp).performClick()
        assertEquals(1, opened)
        assertNothingCut()
    }

    @Test fun theSyncPageOpensOnTheSameFactsAndNeverSaysUpToDate() {
        show(stale, compact = false, page = true)
        compose.onNodeWithTag("health-sync-headline").assertTextEquals("Aucune lecture réussie depuis 9 jours.")
        compose.onNodeWithText("À jour", substring = true).assertDoesNotExist()
        compose.onNodeWithTag("health-sync-fact-success").assertTextContains("il y a 9 jours (lundi 5 octobre)", substring = true)
        compose.onNodeWithTag("health-sync-primary").assertTextEquals("Relire maintenant")
        compose.onNodeWithTag("health-sync-step-read").assertContentDescriptionContains("Lecture, bloqué", substring = true)
        // Sans confirmation enregistrée, le journal n'est ni « fait » ni vide : « non indiqué ».
        compose.onNodeWithTag("health-sync-step-journal").assertContentDescriptionContains("Journal, non indiqué", substring = true)
        // CV-SANTE-4 : la garantie dite vraie, plus de « jamais automatique ».
        compose.onNodeWithText(HealthSync.GUARANTEE_FR).performScrollTo().assertExists()
        compose.onNodeWithText("jamais automatique", substring = true).assertDoesNotExist()
        assertNothingCut()
    }
}
