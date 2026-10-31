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
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Lisibilité ciblée (D-18, lot « sept univers ») : à 360 dp et texte à 200 %, en clair puis en
 * sombre, les phrases converties les plus longues de deux univers (natation : consigne de
 * sécurité ; objectifs : état vide et compositeur) tiennent et restent affichées.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
class SevenUniversesReadability360Test {
    @get:Rule val compose = createComposeRule()

    private fun emptyState(): Pair<AppModel, Snapshot> {
        val vm = AppModel(ApplicationProvider.getApplicationContext())
        val state = runBlocking { vm.repo.reset(); Snapshot(vm.repo.current(), true) }
        return vm to state
    }

    private fun awaitShown(marker: String) =
        compose.awaitOrDump("« $marker » affiché", 20_000) {
            compose.onAllNodesWithText(marker, substring = true).fetchSemanticsNodes().isNotEmpty()
        }

    @Test fun objectifsEmptyAndComposerStayReadableAt360LargeTextLightThenDark() {
        val (vm, state) = emptyState()
        var dark by mutableStateOf(false)
        compose.setContent {
            MaterialTheme(colorScheme = sportColors(dark), typography = SportTypography, shapes = SportShapes) {
                // Texte à 200 % : la densité de lecture double, la mise en page reste à 360 dp.
                CompositionLocalProvider(LocalDensity provides Density(1f, 2f)) {
                    Box(Modifier.requiredSize(360.dp, 740.dp)) {
                        GoalProgramsScreen(vm, state, {})
                    }
                }
            }
        }
        for (shade in listOf(false, true)) {
            compose.runOnIdle { dark = shade }
            awaitShown("Ton premier ensemble d’objectifs")
            compose.onNodeWithText("Les objectifs déjà enregistrés restent disponibles", substring = true)
                .performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("Créer un programme").performScrollTo().performClick()
            awaitShown("Crée un objectif ou rattache un objectif existant")
            compose.onNodeWithText("Définis le cap, rassemble tes objectifs puis vérifie leurs valeurs", substring = true)
                .performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("Fermer").performClick()
        }
    }

    @Test fun natationLongestTextsStayReadableAt360LargeTextLightThenDark() {
        val (vm, state) = emptyState()
        var dark by mutableStateOf(false)
        compose.setContent {
            MaterialTheme(colorScheme = sportColors(dark), typography = SportTypography, shapes = SportShapes) {
                CompositionLocalProvider(LocalDensity provides Density(1f, 2f)) {
                    Box(Modifier.requiredSize(360.dp, 740.dp)) {
                        Column(Modifier.verticalScroll(rememberScrollState())) {
                            AquaticLearningScreen(vm, state) {}
                        }
                    }
                }
            }
        }
        for (shade in listOf(false, true)) {
            compose.runOnIdle { dark = shade }
            awaitShown("Tu sais te déplacer seul dans l’eau et souhaites gagner en aisance")
            awaitShown("Pas d’apnée prolongée ou chronométrée")
            awaitShown("préviens le personnel")
        }
    }
}
