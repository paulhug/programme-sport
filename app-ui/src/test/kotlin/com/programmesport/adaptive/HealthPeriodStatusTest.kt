package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.healtharchive.*
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class HealthPeriodStatusTest {
    @get:Rule val compose=createComposeRule()
    private val task=HealthImportTask("fixture",buildJsonObject {put("type","StepsRecord");put("from","2023-01-01");put("until","2023-01-29")})
    private val run=HealthImportRun("fixture-run",buildJsonObject {},listOf(task),"2026-10-25T12:00:00Z")
    @Test fun onlyConfirmedCompletePagesAreLoadedAndStaleReadingIsResumable() {
        assertEquals("Manquant · à reprendre",healthPeriodState(run,task,false))
        assertEquals("En cours",healthPeriodState(run.copy(diagnostic=HealthTaskDiagnostic(task.id,1)),task,true))
        val complete=task.copy(cursor=ArchiveCursor("fixture",run.id,null,complete=true))
        assertEquals("Lu · confirmation attendue",healthPeriodState(run.copy(status=HealthImportStatus.REVIEW),complete,false))
        assertEquals("Chargé",healthPeriodState(run.copy(status=HealthImportStatus.CONFIRMED),complete,false))
        assertEquals("Erreur",healthPeriodState(run,task.copy(result=HealthTaskResult.SOURCE_ERROR),false))
    }
    @Test fun periodScreenExplainsForegroundLimitAndResumesTheOriginalImport() {
        var resumed: String?=null
        compose.setContent {MaterialTheme {HealthPeriodStatus(emptyList(),run.copy(status=HealthImportStatus.PAUSED),false,{resumed=it})}}
        compose.onNodeWithTag("health-period-status-open").performClick()
        compose.onNodeWithText("Restez sur cet écran",substring=true).assertExists()
        compose.onNodeWithText("Manquant · à reprendre").assertExists()
        compose.onNodeWithTag("health-period-resume").performClick()
        assertEquals(run.id,resumed)
    }
}
