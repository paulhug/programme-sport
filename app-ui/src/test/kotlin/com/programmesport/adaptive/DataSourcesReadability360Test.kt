package com.programmesport.adaptive

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.programmesport.HealthAutoStatus
import com.programmesport.experience.health.*
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Lisibilité ciblée (D-18, lot « expérience des données et des sources ») : les textes convertis au
 * tutoiement les plus longs de la carte de synchronisation tiennent et se lisent à 360 dp, en texte
 * à 200 %, en clair et en sombre. Aucune capture générale : la vérification porte sur les phrases
 * réellement modifiées, affichées telles que la personne les verra.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h740dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
class DataSourcesReadability360Test {
    @get:Rule val compose = createComposeRule()
    private val zone = ZoneId.of("Europe/Paris")
    private fun at(s: String) = LocalDateTime.parse(s).atZone(zone).toInstant().toEpochMilli()
    private val cats = listOf(SyncCategory("Pas quotidiens", true, true), SyncCategory("Sommeil quotidien", true, true))
    private fun facts(status: HealthAutoStatus, pending: Int = 0, enabled: Boolean = true) = SyncFacts(SyncAvailability.AVAILABLE, cats, enabled, status,
        true, true, true, at("2026-10-10T23:04:00"), at("2026-10-10T23:04:00"), pending, false, false, at("2026-10-11T15:00:00"), null, at("2026-10-11T10:00:00"), zone, null)

    @Test fun convertedSyncTextsStayReadableAt360dpLargeTextLightAndDark() {
        val scene = HealthSync.scene(facts(HealthAutoStatus.NEEDS_REVIEW, pending = 12))
        var dark by mutableStateOf(false)
        compose.setContent {
            MaterialTheme(colorScheme = sportColors(dark), typography = SportTypography, shapes = SportShapes) {
                // Texte à 200 % : la densité de lecture double, la mise en page 360 dp ne change pas.
                CompositionLocalProvider(LocalDensity provides Density(1f, 2f)) {
                    Box(Modifier.requiredSize(360.dp, 740.dp)) {
                        Column(Modifier.verticalScroll(rememberScrollState())) {
                            HealthSyncOverview2027(scene, {}, {})
                        }
                    }
                }
            }
        }
        for (shade in listOf(false, true)) {
            compose.runOnIdle { dark = shade }
            compose.awaitOrDump("titre de la carte (sombre=$shade)") {
                compose.onAllNodesWithTag("health-sync-glance-title", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithTag("health-sync-glance-title", useUnmergedTree = true)
                .assertTextEquals(scene.glance.result?.cardLines?.first() ?: scene.glance.titleFr)
            if (compose.onAllNodesWithText("Ta confirmation", substring = true).fetchSemanticsNodes().isEmpty()) compose.openSyncReadDetails()
            compose.awaitOrDump("étape confirmation visible (sombre=$shade)") {
                compose.onAllNodesWithText("Ta confirmation", substring = true).fetchSemanticsNodes().isNotEmpty()
            }
            // La garantie, la plus longue phrase convertie, reste entière et visible (sous « Comment c’est calculé »).
            if (compose.onAllNodesWithText("Rien n’entre dans ton journal sans ton accord", substring = true).fetchSemanticsNodes().isEmpty())
                compose.onNodeWithTag("health-sync-technical").performScrollTo().performClick()
            compose.awaitOrDump("garantie visible (sombre=$shade)") {
                compose.onAllNodesWithText("Rien n’entre dans ton journal sans ton accord", substring = true).fetchSemanticsNodes().isNotEmpty()
            }
            // L'arrêt « Déconnecter » expose les conséquences réelles, converties elles aussi.
            if (compose.onAllNodesWithTag("health-sync-stop-disconnect").fetchSemanticsNodes().isEmpty())
                compose.onNodeWithTag("health-sync-stop-open").performScrollTo().performClick()
            compose.awaitOrDump("arrêt Déconnecter proposé (sombre=$shade)") {
                compose.onAllNodesWithTag("health-sync-stop-disconnect").fetchSemanticsNodes().isNotEmpty()
            }
            // Le changement de thème conserve l'état ouvert : ne pas re-cliquer une puce déjà ouverte.
            val consequence = compose.onAllNodesWithText("abandonné : il n’était pas encore dans ton journal", substring = true)
            if (consequence.fetchSemanticsNodes().isEmpty())
                compose.onNodeWithTag("health-sync-stop-disconnect").performScrollTo().performClick()
            compose.awaitOrDump("conséquence de l'arrêt visible (sombre=$shade)") {
                compose.onAllNodesWithText("abandonné : il n’était pas encore dans ton journal", substring = true)
                    .fetchSemanticsNodes().isNotEmpty()
            }
        }
    }
}
