package com.programmesport.adaptive

import android.os.SystemClock
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import com.programmesport.*
import com.programmesport.outing.*
import com.programmesport.experience.outdoor.OutdoorStages
import java.nio.file.Files
import java.time.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w411dp-h1400dp",application=RecordingTestApplication::class)
class OutdoorStagesJourneyTest {
    @get:Rule val compose=createComposeRule()
    private val dir=Files.createTempDirectory("SYNTHETIC-stages-ui").toFile()
    private val point=GeoPoint(45.0,6.0)
    private val route=RunningRoute("SYNTHETIC-stages","SYNTHETIC étapes",point,(0..20).map {point.copy(lat=45.0+it*.0005)},1110.0,null,null,mode=RunMode.EASY,computedAt=1)
    private val runtime=OutdoorGuidanceRuntime(dir)
    @After fun close() {runtime.close();dir.deleteRecursively()}
    @Test fun addingWhilePausedUsesTheRealPositionInventsNoPauseDurationAndCanBeUndone() {
        runtime.open(route,OutdoorKind.RUN);runtime.pauseGuidance()
        val fix=OutdoorLocationFix(point,5.0,SystemClock.elapsedRealtimeNanos())
        compose.setContent {val view by runtime.state.collectAsState();MaterialTheme {Column(Modifier.verticalScroll(rememberScrollState())) {
            OutdoorStagesHost2027(runtime,view,fix,route,OutdoorKind.RUN,true)
        }}}
        compose.onNodeWithTag("stage-action-AddPauseHere").performScrollTo().performClick()
        assertEquals(1,runtime.roadbook!!.points.size)
        val added=runtime.roadbook!!.points.single()
        assertEquals(point.lat,added.lat,0.0);assertEquals(point.lon,added.lon,0.0)
        assertNull(added.pauseSeconds)
        compose.onNodeWithTag("stages-receipt").performScrollTo().assertTextEquals("Pause ajoutée")
        compose.onNodeWithTag("stages-undo").performScrollTo().performClick()
        assertTrue(runtime.roadbook!!.points.isEmpty())
    }
    @Test fun absenceOfPositionDisablesTheCommandsAndNeverDeclaresAStage() {
        runtime.open(route,OutdoorKind.RUN);runtime.pauseGuidance()
        compose.setContent {val view by runtime.state.collectAsState();MaterialTheme {Column(Modifier.verticalScroll(rememberScrollState())) {
            OutdoorStagesHost2027(runtime,view,null,route,OutdoorKind.RUN,true)
        }}}
        compose.onNodeWithTag("stage-action-AddPauseHere").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithTag("stage-action-AddSupplyHere").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithTag("stage-actions-why").assertTextEquals(OutdoorStages.NO_POSITION_FR)
        assertTrue(runtime.roadbook!!.points.isEmpty())
    }
}
