package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w411dp-h891dp",application=TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SamsungHealthScreenTest {
    @get:Rule val compose=createComposeRule()
    @Test fun readPermissionAndArchiveActionsAreReachableWithoutContactingSamsung() {
        compose.setContent { MaterialTheme { SamsungHealthDiagnosticEntry {} } }
        compose.onNodeWithText("Samsung Health").assertExists()
        compose.onNodeWithText("Autoriser cette famille").performScrollTo().assertIsEnabled()
        compose.onNodeWithText("Lire une page").performScrollTo().assertIsEnabled()
        compose.onNodeWithText("Archives confirmées (0)").performScrollTo().assertExists()
    }
    @Test fun defaultGpsRequiresExplicitChoiceAndCatalogContainsEnergyScore() {
        compose.setContent { MaterialTheme { SamsungHealthDiagnosticEntry {} } }
        compose.onNode(isToggleable() and hasAnySibling(hasText("Inclure la localisation GPS (autorisation distincte)"))).performScrollTo().assertIsOff()
        compose.onNodeWithText("Catégorie : Séances sportives").performScrollTo().performClick()
        compose.onNodeWithText("Score d’énergie").performScrollTo().performClick()
        compose.onNodeWithText("Catégorie : Score d’énergie").assertExists()
        compose.onAllNodes(isToggleable() and hasAnySibling(hasText("Inclure la localisation GPS (autorisation distincte)"))).assertCountEquals(0)
    }
}
