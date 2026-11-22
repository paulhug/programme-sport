package com.programmesport.adaptive

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w411dp-h891dp",application=TestSportApplication::class)
class AssistantSavedObjectsJourneyTest {
    @get:Rule val compose=createAndroidComposeRule<MainActivity>()
    @Test fun savedProgramReceiptSurvivesRecreationAndOpensSameProgramAsHub() {
        val vm=ViewModelProvider(compose.activity)[AppModel::class.java]
        compose.repositoryFixture { vm.repo.reset() }
        compose.waitUntil(20000) { compose.onAllNodesWithTag("nav-assistant").fetchSemanticsNodes().isNotEmpty() && vm.state.value.loaded && vm.state.value.emptyExceptTodayEditorial }
        val now=System.currentTimeMillis()
        val turn=AssistantTurn("SYNTHETIC-SAVED","SYNTHETIC-SAVED-THREAD",now,"SYNTHETIC programme","Prêt à enregistrer","moteur")
        compose.repositoryFixture {
            vm.repo.put("assistant_turn",turn.id,Codec.json.encodeToString(turn),now)
            vm.repo.confirmAssistant(AssistantProposal(turn.userText,listOf(AssistantIntent.ProgramCreate(
                "SYNTHETIC Ceillac",null,listOf("Endurance en montagne"),emptyList())),emptyList()),vm.pack,turnId=turn.id)
        }
        compose.runOnIdle { vm.openAssistantConversation(turn.conversation) }
        compose.onNodeWithTag("nav-assistant").performClick()
        compose.waitUntil(20000) { compose.onAllNodesWithText("Programme enregistré",substring=true).fetchSemanticsNodes().isNotEmpty() }
        compose.activityRule.scenario.recreate()
        compose.waitUntil(20000) { compose.onAllNodesWithTag("assistant-action-open_program").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("assistant-action-open_program").performClick()
        compose.waitUntil(20000) { compose.onAllNodesWithText("Feuille de route adaptative du programme").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("SYNTHETIC Ceillac").assertExists()
        val id=vm.state.value.goalPrograms.single().id
        compose.openProductDestination("programs")
        compose.onNodeWithText("Voir les préparations et objectifs existants").performScrollTo().assertIsDisplayed().performClick()
        compose.awaitOrDump("le programme réel dans Programmes 2027") {
            compose.onAllNodesWithTag("program-$id").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("program-$id").performScrollTo().performClick()
        compose.onNodeWithText("Feuille de route adaptative du programme").assertExists()
        assertEquals(id,vm.state.value.goalPrograms.single().id)
    }
}
