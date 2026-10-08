package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34,36],qualifiers="fr-rFR-w411dp-h891dp",application=TestSportApplication::class)
class AssistantReviewJourneyTest {
    @get:Rule val compose=createComposeRule()

    @Test fun dateOnlyActivityKeepsItsUnknownHourAndFactsUntilConfirmation() {
        val sourceDate=java.time.LocalDate.of(2026,10,7)
            .atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        val proposed=AssistantIntent.CompletedActivity("run",null,null,at=sourceDate,dateOnly=true)
        val proposal=AssistantProposal("J’ai couru le 7 octobre",listOf(proposed),emptyList())
        var confirmed:AssistantProposal?=null
        compose.setContent {MaterialTheme {AssistantReviewDialog(proposal,emptyList(),{}) {confirmed=it}}}
        compose.onNodeWithText("7 oct. 2026 · heure inconnue").performScrollTo().assertIsDisplayed()
        compose.onAllNodesWithText("00:00",substring=true).assertCountEquals(0)
        compose.onNodeWithText("non précisée").assertExists()
        compose.onNodeWithText("non précisé").assertExists()
        assertNull(confirmed)
        compose.onNodeWithText("Tout enregistrer").performScrollTo()
            .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick) {it()}
        compose.runOnIdle {assertEquals(proposed,confirmed!!.intents.single())}
    }

    @Test fun unknownIntensityAndIndependentAlertAreVisibleBeforeConfirmation() {
        val proposal=AssistantProposal("Douleur genou",listOf(AssistantIntent.PainReport("genou","droite",null)),emptyList())
        var confirmed:AssistantProposal?=null
        compose.setContent {MaterialTheme {AssistantReviewDialog(proposal,emptyList(),{}) {confirmed=it}}}
        // La revue ne résume plus l'intention en une phrase : elle énumère champ par champ ce
        // qui a été extrait (ExtractedFacts), et dit explicitement ce qui manque au lieu de
        // laisser un blanc. Ce test vérifie donc la même propriété — une intensité absente
        // reste visible avant confirmation — dans les termes que l'écran emploie réellement.
        compose.onNodeWithText("Intensité").assertExists()
        compose.onNodeWithText("non précisée").assertExists()
        assertNull(confirmed)
        // Le libellé de la puce a été réécrit en 0.36 pour énumérer ce qui constitue un signal
        // d'alerte, au lieu de renvoyer à « cette douleur ». Le test citait encore l'ancien.
        compose.onNodeWithText("Signal d’alerte :",substring=true).performScrollTo()
            .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick) {it()}
        compose.onNodeWithText("Interrompez l’effort",substring=true).performScrollTo().assertExists()
        assertNull(confirmed)
        compose.onNodeWithText("Tout enregistrer").performScrollTo()
            .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick) {it()}
        compose.runOnIdle {
            val pain=confirmed!!.intents.single() as AssistantIntent.PainReport
            assertTrue(pain.redFlag)
            assertNull(pain.intensity)
        }
    }
}
