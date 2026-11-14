package com.programmesport.adaptive

import androidx.compose.ui.test.*
import androidx.lifecycle.ViewModelProvider
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], qualifiers="fr-rFR-w411dp-h891dp", application=TestSportApplication::class)
class MapHealthNavigationTest {
    @get:Rule val compose = androidx.compose.ui.test.junit4.v2.createAndroidComposeRule<MainActivity>()
    @Test fun mapIsDirectAndProgressRemainsAccessibleFromHealthEvenWithoutArchive() {
        val vm=ViewModelProvider(compose.activity)[AppModel::class.java]
        compose.repositoryFixture { vm.repo.reset() }
        compose.awaitOrDump("navigation prête") { vm.state.value.loaded && compose.onAllNodesWithTag("nav-map").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("nav-map").performClick()
        compose.awaitOrDump("carte en un geste") { compose.onAllNodesWithTag("route-map").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("nav-health").performClick()
        compose.awaitOrDump("Progrès accessible sans attendre Santé") { compose.onAllNodesWithTag("space-tab-progress").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("space-tab-progress").performClick()
        compose.awaitOrDump("écran Progrès complet") { compose.onAllNodesWithText("Lire le chemin parcouru. Choisir la suite.").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("space-tab-health").performClick()
        compose.awaitOrDump("retour à la section Santé") { compose.onAllNodesWithTag("space-tab-health").fetchSemanticsNodes().isNotEmpty() && compose.onAllNodesWithText("Lire le chemin parcouru. Choisir la suite.").fetchSemanticsNodes().isEmpty() }
        compose.onNodeWithTag("nav-map").performClick()
        compose.awaitOrDump("carte depuis Progrès") { compose.onAllNodesWithTag("route-map").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("nav-today").performClick()
        compose.awaitTodayAfterOptionalWelcome() // the optional first-visit welcome precedes Today on an empty journal
        compose.awaitOrDump("retour Aujourd’hui") { compose.todaySurfaceNodes().fetchSemanticsNodes().isNotEmpty() }
    }
}
