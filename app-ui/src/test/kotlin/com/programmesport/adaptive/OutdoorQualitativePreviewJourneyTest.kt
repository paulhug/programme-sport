package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import com.programmesport.*
import com.programmesport.outing.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.nio.file.Files

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class OutdoorQualitativePreviewJourneyTest {
    @get:Rule val compose=createComposeRule()
    @Test fun previewShowsTheSourceInstructionWithoutInventingAnEasyPaceOrStartingTheOuting() {
        val instruction="Accélérer progressivement avec une foulée contrôlée"
        val plan=Plan("source","Prescription qualitative","run",listOf(Step("run","run",Block.MAIN,1,
            seconds=60,rest=0,instruction=instruction,purpose="Accélération",hard=true)))
        val guidance=OutdoorGuidanceRuntime(Files.createTempDirectory("qualitative-preview").toFile())
        val journal=object:OutingPersistence {
            override fun append(id:String,line:String) {error("Preview cannot write an outing")}
            override fun lines(id:String)=emptyList<String>()
            override fun ids()=emptyList<String>()
            override fun delete(id:String)=false
        }
        val runtime=OutdoorRecordingRuntime(OutingStore(journal)).also {it.guidance=guidance}
        compose.setContent {MaterialTheme {OutdoorProgramPace2027(plan,runtime)}}
        compose.onNodeWithText("Voir les allures de chaque bloc").performClick()
        compose.onNodeWithText(instruction,substring=true).assertExists()
        compose.onNodeWithText("Allure chiffrée non précisée",substring=true).assertExists()
        compose.onNodeWithText("À ton aisance",substring=true).assertDoesNotExist()
        compose.onNodeWithTag("outdoor-program-pace-start").assertIsNotEnabled()
        compose.runOnIdle {
            assertNull(runtime.state.value.metadata)
            assertNull(guidance.programPace.state.value.planId)
            assertTrue(journal.ids().isEmpty())
        }
    }
}
