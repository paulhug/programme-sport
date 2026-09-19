package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34,36],qualifiers="fr-rFR-w411dp-h891dp",application=TestSportApplication::class)
class KnowledgeJourneyTest {
    @get:Rule val compose=createComposeRule()
    @Test fun `document search exposes evidence and limits without changing a prescription`() {
        compose.setContent {MaterialTheme {KnowledgeScreen({})}}
        compose.onNodeWithText("Rechercher dans les connaissances").performScrollTo().performTextReplacement("échec")
        compose.onNodeWithText("L’échec n’est pas une preuve de meilleure séance").performScrollTo().assertExists()
        compose.onNodeWithText("Lire la fiche et ses sources").performScrollTo().performClick()
        compose.onNodeWithText("Currier et al., ACSM / Medicine & Science in Sports & Exercise").performScrollTo().assertExists()
        compose.onNodeWithText("Ne fournit ni diagnostic ni prescription individuelle ; ne valide pas les coefficients de cette application.").performScrollTo().assertExists()
        compose.onNodeWithText("Consulter la référence").performScrollTo().assertExists()
    }
}
