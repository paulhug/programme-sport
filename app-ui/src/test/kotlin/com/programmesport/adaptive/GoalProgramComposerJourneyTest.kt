package com.programmesport.adaptive

import android.graphics.Bitmap
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.*
import java.io.File
import kotlinx.serialization.encodeToString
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
class GoalProgramComposerJourneyTest {
    @get:Rule val compose=createComposeRule()
    private fun click(text:String) {
        val node = compose.onAllNodesWithText(text).onLast()
        if (text in setOf("Ajouter au brouillon", "Mettre à jour le brouillon", "Créer le programme et ses objectifs"))
            node.performScrollTo().assertIsDisplayed().assertIsEnabled().performClick()
        else node.performScrollTo().assertIsEnabled().performClick()
    }
    private fun field(label:String,value:String)=compose.onNodeWithText(label).performScrollTo().performTextReplacement(value)
    @Test fun `multiple free objectives keep order draft and fixed save through restoration`() {
        val restoration=StateRestorationTester(compose)
        var saved:Pair<GoalProgram,List<Goal>>?=null
        restoration.setContent {MaterialTheme {
            GoalProgramComposer(Snapshot(emptyList(),true),ContentPack.load(),{}) {program,goals,expected ->
                assertTrue(expected.values.all {it==null});saved=program to goals
            }
        }}
        field("Titre du programme","Préparation personnelle")
        for(name in listOf("Tractions","Grip","Mobilité")) {
            click("Sport ou compétence libre")
            field("Sport, activité ou compétence",name)
            compose.onNodeWithText("Ajouter au brouillon").performScrollTo().assertIsDisplayed().performClick()
        }
        assertNull(saved)
        compose.onNodeWithContentDescription("Monter · Grip").performScrollTo().performClick()
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("1. Grip").performScrollTo().assertExists()
        compose.onNodeWithText("3. Mobilité").performScrollTo().assertExists()
        compose.onNodeWithText("Créer le programme et ses objectifs").performScrollTo().assertIsDisplayed()
        val dialog=org.robolectric.shadows.ShadowDialog.getLatestDialog()
        val bitmap=compose.runOnIdle {
            val view=dialog.window!!.decorView
            Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888).also {view.draw(android.graphics.Canvas(it))}
        }
        val output=File("build/screenshots/mega-program-composer-api${android.os.Build.VERSION.SDK_INT}.png")
        output.parentFile!!.mkdirs();output.outputStream().use {bitmap.compress(Bitmap.CompressFormat.PNG,100,it)}
        compose.onNodeWithText("Créer le programme et ses objectifs").performClick()
        compose.runOnIdle {
            val result=requireNotNull(saved)
            assertEquals(listOf("Grip","Tractions","Mobilité"),result.second.map {it.name})
            assertEquals(result.second.map {it.id},result.first.goalOrder)
            assertTrue(result.second.all {it.programId==result.first.id && it.target==null && it.inheritProgramPriority})
        }
    }

    @Test fun `description only draft survives restoration and requires explicit discard`() {
        val restoration=StateRestorationTester(compose)
        var dismissed=false
        var saves=0
        restoration.setContent {MaterialTheme {
            GoalProgramComposer(Snapshot(emptyList(),true),ContentPack.load(),{dismissed=true}) {_,_,_ -> saves++}
        }}
        val description="Retrouver mon aisance\nSans perdre mes repères"
        field("Description facultative",description)
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("Description facultative").performScrollTo().assertTextContains(description)
        compose.onNodeWithText("Fermer").performClick()
        compose.onNodeWithText("Abandonner le brouillon ?").assertExists()
        assertFalse(dismissed)
        assertEquals(0,saves)
        compose.onNodeWithText("Annuler").performClick()
        compose.onNodeWithText("Description facultative").performScrollTo().assertTextContains(description)
        compose.onNodeWithText("Fermer").performClick()
        compose.onNodeWithText("Abandonner").performClick()
        compose.runOnIdle {assertTrue(dismissed);assertEquals(0,saves)}
    }

    @Test fun `priority exception keeps the effective inherited date until one final save`() {
        var saved:Pair<GoalProgram,List<Goal>>?=null
        var saves=0
        compose.setContent {MaterialTheme {
            GoalProgramComposer(Snapshot(emptyList(),true),ContentPack.load(),{}) {program,goals,_ ->
                saves++;saved=program to goals
            }
        }}
        field("Titre du programme","Aisance et contrôle")
        field("Échéance commune facultative","01/12/2026")
        click("Sport ou compétence libre")
        field("Sport, activité ou compétence","Traction maîtrisée")
        click("Ajouter au brouillon")
        click("Sélectionner tous les objectifs")
        click("Exceptions pour 1 objectif(s)")
        compose.onNodeWithTag("choice-Priorité").performScrollTo().performClick()
        compose.onNode(hasText("HAUTE") and hasClickAction()).performScrollTo().performClick()
        click("Appliquer à 1 objectif(s)")
        compose.onNodeWithText("Priorité : HAUTE · individuelle").performScrollTo().assertExists()
        compose.onNodeWithText("Échéance : 01/12/2026 · commune").performScrollTo().assertExists()
        assertNull(saved)
        compose.onNodeWithText("Créer le programme et ses objectifs").performScrollTo().assertIsDisplayed().performClick()
        compose.runOnIdle {
            val (program,goals)=requireNotNull(saved)
            val goal=goals.single()
            assertEquals(1,saves)
            assertFalse(goal.inheritProgramPriority)
            assertTrue(goal.inheritProgramDeadline)
            assertNull(goal.deadline)
            val resolved=GoalPrograms.resolve(program,goal)
            assertEquals(1.5,resolved.priority,0.0)
            assertEquals(GoalDates.parse("01/12/2026"),resolved.deadline)
        }
    }

    @Test fun `existing goals remain searchable after pagination and carry the exact attachment baseline`() {
        val originals=(1..22).map { index -> Goal("goal-$index","Objectif %02d".format(index),null,
            "custom_progress",25.0,"répétitions",1.0,null,GoalStatus.ACTIVE,1000,1000) }
        val state=Snapshot(originals.map { goal -> Entry("event-${goal.id}",goal.id,"goal",1000,1000,"UTC",
            Codec.json.encodeToString(goal)) },true)
        var saved:Pair<GoalProgram,List<Goal>>?=null
        var expected:Map<String,Goal?>?=null
        compose.setContent {MaterialTheme {
            GoalProgramComposer(state,ContentPack.load(),{}) {program,goals,baseline -> saved=program to goals;expected=baseline}
        }}
        field("Titre du programme","Rassembler mes repères")
        compose.onNodeWithText("Rattacher · Objectif 22").assertDoesNotExist()
        click("Voir les objectifs suivants · 2 restants")
        compose.onNodeWithText("Rattacher · Objectif 22").performScrollTo().assertExists()
        field("Rechercher un objectif à rattacher","Objectif 22")
        click("Rattacher · Objectif 22")
        compose.onNodeWithText("Avant le rattachement").performScrollTo().assertExists()
        assertNull(saved)
        assertEquals(22,state.goals.size)
        assertTrue(state.goals.all {it.programId==null})
        compose.onNodeWithText("Créer le programme et ses objectifs").performScrollTo().assertIsDisplayed().performClick()
        compose.runOnIdle {
            val (program,goals)=requireNotNull(saved)
            assertEquals(listOf("goal-22"),program.goalOrder)
            assertEquals(originals.last(),expected?.get("goal-22"))
            assertEquals(originals.last().copy(programId=program.id,modified=goals.single().modified),goals.single())
        }
    }
}
