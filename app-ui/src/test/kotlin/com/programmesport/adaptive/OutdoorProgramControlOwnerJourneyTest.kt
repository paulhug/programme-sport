package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.outing.OutdoorKind
import java.nio.file.Files
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Actual programme UI/runtime; no provider, service, hardware or GPU execution claim. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=RecordingTestApplication::class)
class OutdoorProgramControlOwnerJourneyTest {
    @get:Rule val compose=createComposeRule()
    @Test fun anOldPauseButtonFromAClosedHostCannotPauseTheStillCurrentOuting()=runBlocking {
        val runtime=ApplicationProvider.getApplicationContext<RecordingTestApplication>().outdoorRecording
        val g=OutdoorGuidanceRuntime(Files.createTempDirectory("programme-owner").toFile())
        runtime.guidance=g
        runtime.start(OutdoorKind.RUN,"Synthetic",null,null,true,true)
        val id=runtime.state.value.metadata!!.id
        val plan=Plan("programme","Course","run",listOf(Step("run","run",Block.MAIN,1,seconds=60,rest=0,
            instruction="Course",purpose="Continuité")))
        g.startProgramPace(plan,id)
        var visible by mutableStateOf(true)
        compose.setContent {MaterialTheme {
            if(visible)OutdoorProgramPace2027(plan,runtime) else androidx.compose.material3.Text("Autre page")
        }}
        val oldClick=compose.onNodeWithTag("outdoor-program-guidance-pause").fetchSemanticsNode().config[SemanticsActions.OnClick].action!!
        compose.runOnIdle {visible=false}
        compose.waitForIdle()
        compose.runOnIdle {oldClick();assertFalse(g.state.value.pausedByUser);assertEquals(id,g.programPace.state.value.recordingId)}
    }
}
