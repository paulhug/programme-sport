package com.programmesport.adaptive

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import java.io.File
import java.time.Instant
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.SQLiteMode

/**
 * Mesures Santé (lot B) : rendus SYNTHÉTIQUES sur l'archive de banc `HealthMixedArchiveFixture` (données fixes, aucune
 * donnée personnelle), lue par les lecteurs réels. Accueil → mesure → point → jour → original → retour. Pas une preuve
 * Galaxy ni GPU.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h800dp", application = TestSportApplication::class)
class HealthMeasuresCaptureTest {
    @get:Rule val compose = createComposeRule()
    private val out = File(System.getProperty("capture.out") ?: "build/screenshots/sante-mesures")
    private val now = Instant.parse("2026-09-30T17:00:00Z")
    private fun capture(name: String) {
        compose.waitForIdle(); out.mkdirs()
        File(out, "$name.png").outputStream().use { compose.onAllNodes(isRoot()).onFirst().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
    private fun waitTag(what: String, tag: String) =
        compose.awaitOrDump(what, 60_000) { compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }

    private fun tour(prefix: String) {
        HealthFactDatabase().use { db ->
            HealthFactFixture.put(db.data, HealthMixedArchiveFixture.initial)
            compose.setContent {
                MaterialTheme(colorScheme = sportColors(androidx.compose.foundation.isSystemInDarkTheme()), typography = SportTypography, shapes = SportShapes) {
                    androidx.compose.material3.Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        Health2027({}, {}, { _, _ -> }, dataOverride = db.data, clock = { now })
                    }
                }
            }
            waitTag("accueil Santé", "health-line-weight")
            capture("$prefix-01-accueil")
            compose.onNodeWithTag("health-line-weight").performScrollTo()
            capture("$prefix-02-cartes")
            compose.onNodeWithTag("health-line-weight").performClick()
            waitTag("poids", "health-find-min")
            // La valeur se lit sans toucher : dernière mesure observée, nommée comme telle, avant le graphe.
            compose.onNodeWithTag("health-readout-summary", useUnmergedTree = true).assertTextContains("Dernière mesure de la période", substring = true)
            compose.onNodeWithTag("health-nature-observed", useUnmergedTree = true).assertExists()
            capture("$prefix-03-mesure")
            compose.onNodeWithTag("health-find-max").performScrollTo().performClick()
            compose.onNodeWithTag("health-readout").performScrollTo()
            capture("$prefix-04-point")
            compose.onNodeWithTag("health-period-YEAR").performScrollTo().performClick()
            waitTag("année", "health-metric-chart")
            compose.onNodeWithTag("health-metric-title").performScrollTo()
            capture("$prefix-05-annee")
            compose.onNodeWithTag("health-back").performScrollTo().performClick()
            waitTag("retour accueil", "health-object-CARDIO")
            // Detailed heart rate is reached through the heart family page (« Voir le cœur »).
            compose.onNodeWithTag("health-family-CARDIO").performScrollTo().performClick()
            // L'accueil nomme aussi la fréquence cardiaque : attendre la page de la famille elle-même, puis sa ligne.
            waitTag("page cœur", "health-family-title")
            compose.awaitOrDump("page cœur") { compose.onAllNodes(hasText("Fréquence cardiaque", substring = true) and hasClickAction()).fetchSemanticsNodes().isNotEmpty() }
            compose.onAllNodes(hasText("Fréquence cardiaque", substring = true) and hasClickAction()).onFirst().performScrollTo().performClick()
            waitTag("fréquence cardiaque", "health-metric-title")
            compose.awaitOrDump("lecture FC", 60_000) { compose.onAllNodesWithTag("health-loading").fetchSemanticsNodes().isEmpty() }
            capture("$prefix-06-fc-jour")
            compose.onNodeWithTag("health-find-min").performScrollTo()
            capture("$prefix-07-fc-suite")
            compose.onNodeWithTag("health-line-steps", useUnmergedTree = true).assertDoesNotExist()
            compose.onNodeWithTag("health-back").performScrollTo().performClick()
            // The heart-rate page returns to the heart family page it was opened from; its own « Santé » back returns home.
            waitTag("retour page cœur", "health-family-title")
            compose.onNodeWithTag("health-family-title").assertTextEquals("Cardio")
            compose.onNodeWithTag("health-back").performScrollTo().performClick()
            // Home summarizes steps in its « Mouvement » card; the detailed line lives on that family page.
            waitTag("carte mouvement", "health-family-ACTIVITY")
            if (compose.onAllNodesWithTag("health-line-steps").fetchSemanticsNodes().isEmpty()) {
                compose.onNodeWithTag("health-family-ACTIVITY").performScrollTo().performClick()
                waitTag("pas", "health-section-steps")
                compose.onAllNodes(hasClickAction() and hasText("Détail") and hasAnyAncestor(hasTestTag("health-section-steps")))
                    .onFirst().performScrollTo().performClick()
            } else compose.onNodeWithTag("health-line-steps").performScrollTo().performClick()
            waitTag("pas par jour", "health-metric-chart")
            compose.awaitOrDump("lecture pas", 60_000) { compose.onAllNodesWithTag("health-loading").fetchSemanticsNodes().isEmpty() }
            // Des jours reçus ne sont jamais dits « sans mesure ».
            compose.onAllNodesWithTag("health-nature-uncovered", useUnmergedTree = true).assertCountEquals(0)
            capture("$prefix-08-pas")
            compose.onNodeWithTag("health-metric-chart").performScrollTo().performTouchInput { click(percentOffset(.8f, .6f)) }
            compose.onNodeWithTag("health-readout").performScrollTo()
            capture("$prefix-09-pas-jour")
        }
    }

    @Test fun light() = tour("clair")
    @Test @Config(qualifiers = "fr-rFR-w360dp-h800dp-night") fun dark() = tour("sombre")
    @Test @Config(fontScale = 2f) fun large() = tour("grand")
}
