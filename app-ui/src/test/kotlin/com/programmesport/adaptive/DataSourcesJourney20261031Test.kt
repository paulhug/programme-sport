package com.programmesport.adaptive

import androidx.compose.ui.test.*
import androidx.lifecycle.ViewModelProvider
import com.programmesport.healtharchive.HealthDataFiles
import java.time.Instant
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.SQLiteMode

/**
 * Parcours des données de bout en bout (D-18, lot « expérience des données et des sources ») :
 * archive absente → action réelle « Connecter une source » → hub des sources → écran Health Connect
 * → retour à l'accueil toujours honnête → données synthétiques reçues → consultation → provenance
 * (« Toutes mes données ») → couverture → retour à l'accueil consulté.
 *
 * Écrans réels de [MainActivity] ; une seule archive synthétique injectée dans le cache du lecteur
 * passif (comme [NavigationRoutesTest]). L'aller-retour par le dock est celui d'une personne qui
 * revient : l'accueil relit alors ce qui existe.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class DataSourcesJourney20261031Test {
    @get:Rule val compose = androidx.compose.ui.test.junit4.v2.createAndroidComposeRule<MainActivity>()

    private fun ready(): AppModel {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        compose.repositoryFixture { vm.repo.reset() }
        compose.waitUntil(15_000) {
            compose.onAllNodesWithTag("nav-today").fetchSemanticsNodes().isNotEmpty() && vm.state.value.loaded
        }
        return vm
    }

    private fun awaitText(marker: String) =
        compose.awaitOrDump("« $marker » affiché", 20_000) {
            compose.onAllNodesWithText(marker, substring = true).fetchSemanticsNodes().isNotEmpty()
        }

    @Test fun `from absent source to consulted data provenance coverage and back`() {
        val cache = HealthDataFiles::class.java.getDeclaredField("instance").apply { isAccessible = true }
        val previous = cache.get(HealthDataFiles)
        val database = HealthFactDatabase()
        try {
            HealthDataFiles.close(); cache.set(HealthDataFiles, null)
            ready()
            // 1. Absence honnête : rien de connecté n'est pas une panne, et l'action proposée est réelle.
            compose.openProductDestination("health")
            awaitText("Aucune donnée Santé pour l'instant")
            compose.awaitOrDump("aucun faux « indisponible » pendant l'absence") {
                compose.onAllNodesWithText("Archive santé indisponible").fetchSemanticsNodes().isEmpty()
            }
            compose.onNodeWithText("Connecter une source").performClick()
            awaitText("Ton historique, relié à ses origines.")
            // 2. La carte Health Connect ouvre son écran d'import ; « Retour » ramène au hub, puis à Santé : rien n'est écrit.
            compose.openSyncAdvanced() // sources live under « Réglages avancés »
            compose.onNodeWithTag("source-health_connect").performScrollTo().performClick()
            awaitText("Autoriser la sélection Health Connect")
            compose.onNodeWithText("Retour").performScrollTo().performClick()
            awaitText("Ton historique, relié à ses origines.")
            compose.onNodeWithText("Retour").performScrollTo().performClick()
            awaitText("Aucune donnée Santé pour l'instant")
            // 3. Des données arrivent : la consultation les montre, données réelles et sources.
            // All observations precede both this import and the home's earlier captured now.
            // Civil times such as today 08:00 would correctly stay hidden during a night run.
            val importedAt = Instant.now()
            val weightAt = importedAt.minusSeconds(2 * 3600L)
            val stepsFrom = importedAt.minusSeconds(90 * 60L)
            val stepsUntil = importedAt.minusSeconds(30 * 60L)
            HealthFactFixture.put(database.data, listOf(
                HealthFactFixture.record("w", a = weightAt, b = weightAt, v = 81, type = "WeightRecord"),
                HealthFactFixture.record("s", a = stepsFrom, b = stepsUntil, v = 6_000, type = "StepsRecord"),
            ))
            cache.set(HealthDataFiles, database.data)
            compose.onNodeWithTag("nav-today").performClick()
            compose.awaitTodayAfterOptionalWelcome() // the optional first-visit welcome precedes Today on an empty journal
            compose.awaitOrDump("retour à Jour") { compose.todaySurfaceNodes().fetchSemanticsNodes().isNotEmpty() }
            compose.openProductDestination("health")
            awaitText("Poids")
            compose.awaitOrDump("l'état vide a disparu avec les données") {
                compose.onAllNodesWithText("Aucune donnée Santé pour l'instant").fetchSemanticsNodes().isEmpty()
            }
            // 4. Provenance : « Toutes mes données » rassemble les épisodes et leurs sources.
            compose.onNodeWithText("Toutes mes données").performScrollTo().performClick()
            awaitText("Tes épisodes multi-sources")
            compose.onNodeWithText("Retour").performScrollTo().performClick()
            awaitText("Poids")
            // 5. Couverture de l'état des lectures, puis retour système à l'accueil consulté.
            compose.openSyncAdvanced(); compose.onNodeWithTag("health-coverage-entry").performScrollTo().performClick()
            awaitText("Le calendrier de tes données")
            compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
            compose.waitForIdle()
            awaitText("Poids")
        } finally {
            cache.set(HealthDataFiles, previous)
            database.close()
        }
    }
}
