package com.programmesport.adaptive

import android.graphics.Bitmap
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.*
import java.io.File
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
    private fun click(text:String)=compose.onAllNodesWithText(text).onLast().performScrollTo().performClick()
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
            compose.onNodeWithText("Ajouter au brouillon").assertIsDisplayed().performClick()
        }
        assertNull(saved)
        compose.onNodeWithContentDescription("Monter · Grip").performScrollTo().performClick()
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("1. Grip").performScrollTo().assertExists()
        compose.onNodeWithText("3. Mobilité").performScrollTo().assertExists()
        compose.onNodeWithText("Créer le programme et ses objectifs").assertIsDisplayed()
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
}
