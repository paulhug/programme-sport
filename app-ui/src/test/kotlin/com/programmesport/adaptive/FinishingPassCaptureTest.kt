package com.programmesport.adaptive

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import java.io.File
import org.junit.Assert.assertTrue
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Rendus SYNTHÉTIQUES de la dernière passe (P1-8, P1-5, P1-3) dans l'application réelle, journal vide (Robolectric).
 * Vérifie aussi ce qui doit rester vrai : TalkBack entend tous les muscles, la fiche d'un test porte ses deux actions.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h800dp", application = TestSportApplication::class)
class FinishingPassCaptureTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private val out = File(System.getProperty("capture.out") ?: "build/screenshots/finition")
    // Cached after the first read on Main: repository fixtures call vm() off Main, where the Activity is unreachable.
    private var vmCached: AppModel? = null
    private fun vm(): AppModel = vmCached ?: ViewModelProvider(compose.activity)[AppModel::class.java].also { vmCached = it }
    private fun capture(name: String) {
        compose.waitForIdle(); out.mkdirs()
        File(out, "$name.png").outputStream().use { compose.onAllNodes(isRoot()).onFirst().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun tour(prefix: String) {
        val model = vm()
        compose.repositoryFixture { model.repo.reset() }
        compose.awaitOrDump("journal", 20_000) { vm().state.value.loaded }
        compose.openProductDestination("programs")
        compose.onNodeWithText("Voir les préparations et objectifs existants").performScrollTo().assertIsDisplayed().performClick()
        compose.awaitOrDump("catalogue", 20_000) { compose.onAllNodesWithTag("program-catalog-open-pullup_max").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("program-catalog-open-pullup_max").performScrollTo()
        capture("$prefix-03-programmes-tests")
        compose.openCatalogEntry("pullup_max")
        // La fiche porte les deux choix volontaires (aucun objectif ne suit ce test dans un journal vide).
        compose.onNodeWithTag("program-aim-pullup_max").performScrollTo().assertExists()
        capture("$prefix-04-programmes-fiche")
        // Sous-onglet de l'espace Entraîner : le retour système ferme le hub (plus de bouton « Retour »).
        compose.runOnIdle {compose.activity.onBackPressedDispatcher.onBackPressed()}
        compose.awaitOrDump("entraînement", 20_000) { compose.onAllNodesWithText("OUTILS").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("OUTILS").performScrollTo()
        capture("$prefix-05-entrainement-acces")
        compose.onNodeWithText("Douleurs et restrictions").performScrollTo()
        capture("$prefix-06-entrainement-familles")
    }

    /** Le bloc « Fait travailler » rendu seul, sur le fond du haut d'Aujourd'hui : l'anatomie n'est pas chargée par l'hôte de test. */
    @Test fun muscles() = musclesTour("clair")
    @Test @Config(qualifiers = "fr-rFR-w360dp-h800dp-night") fun musclesDark() = musclesTour("sombre")
    @Test @Config(fontScale = 2f) fun musclesLarge() = musclesTour("grand")

    private fun musclesTour(prefix: String) {
        val focus = com.programmesport.experience.today.MuscleFocus(
            listOf("Quadriceps", "Grand fessier", "Mollets", "Ischio-jambiers", "Grand dorsal"),
            listOf("Abdominaux", "Lombaires", "Deltoïdes"), emptyList(), 4, 5, "Figure : muscles sollicités par la séance (banc)")
        compose.activityRule.scenario.onActivity { it.setContent { androidx.compose.material3.MaterialTheme(colorScheme = sportColors(
            (it.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES),
            typography = SportTypography, shapes = SportShapes) {
            androidx.compose.material3.Surface {
                val d = dawn()
                androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxWidthBackground(d.colors).padding(20.dp)) { MuscleFocusRow(focus, null, d) }
            }
        } } }
        compose.waitForIdle()
        val spoken = compose.onNodeWithTag("today-muscles").fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.ContentDescription].joinToString()
        assertTrue("TalkBack entend la liste entière : $spoken", spoken.contains("Ischio-jambiers") && spoken.contains("Deltoïdes"))
        compose.onNodeWithTag("today-muscles-more-primary", useUnmergedTree = true).assertDoesNotExist()
        capture("$prefix-01-aujourdhui-muscles")
        compose.onNodeWithTag("today-muscles-toggle").assertTextEquals("+5 muscles").performClick()
        compose.onNodeWithTag("today-muscles-more-primary", useUnmergedTree = true).assertExists()
        compose.onNodeWithTag("today-muscles-secondary", useUnmergedTree = true).assertExists()
        capture("$prefix-02-aujourdhui-muscles-deplies")
    }

    @Test fun light() = tour("clair")
    @Test @Config(qualifiers = "fr-rFR-w360dp-h800dp-night") fun dark() = tour("sombre")
    @Test @Config(fontScale = 2f) fun large() = tour("grand")
}

private fun androidx.compose.ui.Modifier.fillMaxWidthBackground(colors: List<androidx.compose.ui.graphics.Color>) =
    fillMaxWidth().background(Brush.verticalGradient(colors))

