package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34,36],qualifiers="fr-rFR-w411dp-h891dp",application=TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class GoalDraftFormsJourneyTest {
    @get:Rule val compose=createComposeRule()
    private fun field(label:String,value:String)=compose.onNodeWithText(label).performScrollTo().performTextReplacement(value)
    // Form actions share the form's single scroll (Forms.kt): reach them, then require them displayed.
    private fun fixed(text:String)=compose.onNodeWithText(text).also { node -> runCatching { node.performScrollTo() } }.assertIsDisplayed().performClick()

    @Test fun `exercise draft and open discard survive restoration without creating an objective`() {
        val restoration=StateRestorationTester(compose)
        val pack=ContentPack.load()
        var dismissed=0
        var saves=0
        restoration.setContent {MaterialTheme {
            ExerciseGoalForm(null,pack,pack.equipment,{dismissed++}) {saves++}
        }}
        field("Rechercher un exercice", "traction")
        compose.onNodeWithTag("choice-Exercice").performScrollTo().performClick()
        compose.onNodeWithText("Tractions pronation").performClick()
        compose.onNodeWithTag("choice-Performance suivie").performScrollTo().performClick()
        compose.onNodeWithText("Répétitions sur une série").performClick()
        compose.onNodeWithTag("choice-Comment compter la charge").performScrollTo().performClick()
        compose.onNodeWithText("Poids du corps").performClick()
        field("Nom de l’objectif","Tractions contrôlées")
        field("Cible · répétitions","10")
        field("Fenêtre chronométrée · secondes · facultatif","120")
        compose.onNodeWithText("Enregistrer l’objectif").also { runCatching { it.performScrollTo() } }.assertIsDisplayed()
        fixed("Fermer")
        compose.onNodeWithText("Abandonner les saisies ?").assertExists()
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("Abandonner les saisies ?").assertExists()
        fixed("Annuler")
        compose.onNodeWithText("Nom de l’objectif").performScrollTo().assertTextContains("Tractions contrôlées")
        compose.onNodeWithText("Cible · répétitions").performScrollTo().assertTextContains("10")
        compose.onNodeWithText("Fenêtre chronométrée · secondes · facultatif").performScrollTo().assertTextContains("120")
        compose.runOnIdle {assertEquals(0,dismissed);assertEquals(0,saves)}
        fixed("Fermer")
        fixed("Abandonner")
        compose.runOnIdle {assertEquals(1,dismissed);assertEquals(0,saves)}
    }

    @Test fun `running edit preserves canonical metadata and inheritance until explicit save`() {
        val pack=ContentPack.load()
        val protocol=RunningGoals.protocols(pack).single {it.id=="run_42k"}
        val old=Goal("existing-run",protocol.name,"run",protocol.metric,12600.0,"s",1.5,
            GoalDates.parse("25/11/2026"),GoalStatus.PAUSED,1000,2000,lowerIsBetter=true,
            programId="parent-program",inheritProgramPriority=true,inheritProgramDeadline=true)
        var saved:Goal?=null
        var saves=0
        var dismisses=0
        compose.setContent {MaterialTheme {
            RunningGoalForm(old,protocol,{dismisses++}) {saved=it;saves++}
        }}
        field("Temps visé · facultatif","3:20:00")
        fixed("Fermer")
        compose.onNodeWithText("Abandonner les saisies ?").assertExists()
        fixed("Annuler")
        compose.runOnIdle {assertNull(saved);assertEquals(0,dismisses);assertEquals(12600.0,old.target!!,0.0)}
        fixed("Enregistrer l’objectif")
        compose.runOnIdle {
            val goal=requireNotNull(saved)
            assertEquals(1,saves)
            assertEquals(old.copy(target=12000.0,modified=goal.modified),goal)
            assertTrue(goal.inheritProgramPriority)
            assertTrue(goal.inheritProgramDeadline)
        }
    }

    @Test fun `free distance can return change distance restore and save the retained target once`() {
        val restoration=StateRestorationTester(compose)
        val pack=ContentPack.load()
        var saved:Goal?=null
        var saves=0
        var dismisses=0
        restoration.setContent {MaterialTheme {
            CustomRunningGoalForm(pack,{dismisses++}) {saved=it;saves++}
        }}
        field("Distance en kilomètres","7,5")
        fixed("Continuer vers l’objectif")
        field("Nom de l’objectif","Course personnelle")
        field("Temps visé · facultatif","40:00")
        field("Échéance facultative","26/11/2026")
        fixed("Revenir à la distance")
        compose.onNodeWithText("Distance en kilomètres").performScrollTo().assertTextContains("7,5")
        field("Distance en kilomètres","8")
        fixed("Continuer vers l’objectif")
        restoration.emulateSavedInstanceStateRestore()
        compose.onAllNodesWithText("Course libre · 8 km").onFirst().performScrollTo().assertExists()  // title and summary both name it
        compose.onNodeWithText("Nom de l’objectif").performScrollTo().assertTextContains("Course personnelle")
        compose.onNodeWithText("Temps visé · facultatif").performScrollTo().assertTextContains("40:00")
        compose.onNodeWithText("Échéance facultative").performScrollTo().assertTextContains("26/11/2026")
        fixed("Fermer")
        fixed("Annuler")
        compose.runOnIdle {assertNull(saved);assertEquals(0,saves);assertEquals(0,dismisses)}
        fixed("Enregistrer l’objectif")
        compose.runOnIdle {
            val goal=requireNotNull(saved)
            assertEquals(1,saves)
            assertEquals("Course personnelle",goal.name)
            assertEquals("run_custom_8000_seconds",goal.metric)
            assertEquals("s",goal.unit)
            assertEquals(8000.0,RunningGoals.customDistance(goal)!!,0.0)
            assertEquals(2400.0,goal.target!!,0.0)
            assertEquals(GoalDates.parse("26/11/2026"),goal.deadline)
        }
    }

    @Test fun `free distance guard also protects a retained target after distance is cleared`() {
        val pack=ContentPack.load()
        var dismisses=0
        var saves=0
        compose.setContent {MaterialTheme {
            CustomRunningGoalForm(pack,{dismisses++}) {saves++}
        }}
        field("Distance en kilomètres","5")
        fixed("Continuer vers l’objectif")
        field("Temps visé · facultatif","25:00")
        fixed("Revenir à la distance")
        field("Distance en kilomètres","")
        fixed("Fermer")
        compose.onNodeWithText("Abandonner les saisies ?").assertExists()
        fixed("Annuler")
        field("Distance en kilomètres","5")
        fixed("Continuer vers l’objectif")
        compose.onNodeWithText("Temps visé · facultatif").performScrollTo().assertTextContains("25:00")
        compose.runOnIdle {assertEquals(0,dismisses);assertEquals(0,saves)}
    }
}
