package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.healtharchive.*
import kotlinx.serialization.json.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class HealthClosedDiagnosticJourneyTest {
    @get:Rule val compose=createComposeRule()
    private val privateText="SYNTHETIC_PRIVATE_MESSAGE_73451"
    private fun failed(type:String,stage:HealthImportStage)=HealthImportTask("PRIVATE-$type-73451",buildJsonObject {
        put("channel","health_connect");put("type",type);put("mode","snapshot")
        put("from","2026-01-01T01:23:45Z");put("until","2026-01-02T01:23:45Z");put("token",privateText)
    },result=HealthTaskResult.SOURCE_ERROR,records=73451,requests=73451,responses=73450,
        diagnostic=HealthTaskDiagnostic("PRIVATE-$type-73451",73451,stage=stage,
            fault=HealthImportFault(HealthImportCode.HEALTH_CONNECT_SOURCE_ERROR,stage,HealthFailureReason.SDK_OTHER)))
    @Test fun aClosedPartialHealthConnectImportShowsItsTechnicalCauseWithoutPayloadDatesCountsOrIds() {
        val id="PRIVATE-RUN-73451"
        val healthy=HealthImportTask("PRIVATE-healthy-73451",buildJsonObject {put("channel","health_connect");put("type","WeightRecord")},
            cursor=ArchiveCursor("weight",id,null,page=1,complete=true),result=HealthTaskResult.SUCCESS,records=1)
        val run=HealthImportRun(id,buildJsonObject {put("hcChoice",buildJsonObject {put("private",privateText)})},
            listOf(healthy,failed("DistanceRecord",HealthImportStage.SDK_READ),failed("TotalCaloriesBurnedRecord",HealthImportStage.REQUEST)),
            "2026-01-01T01:23:45Z",status=HealthImportStatus.CONFIRMED,pages=1,records=73451,source=HealthImportSource.HEALTH_CONNECT)
        compose.setContent {MaterialTheme {Page("SYNTHETIC diagnostic","Import fermé") {
            HealthImportDiagnosticPanel(run) {when(it) {"DistanceRecord"->"Distance";"TotalCaloriesBurnedRecord"->"Énergie dépensée";else->it}}
        }}}
        compose.onNodeWithTag("health-import-diagnostic").performScrollTo().performClick()
        compose.onAllNodesWithText("HEALTH_CONNECT_SOURCE_ERROR",substring=true).assertCountEquals(2)
        compose.onAllNodesWithText("SDK_OTHER",substring=true).assertCountEquals(2)
        compose.onNodeWithText("SDK_READ",substring=true).assertExists()
        compose.onNodeWithText("REQUEST",substring=true).assertExists()
        compose.onNodeWithText("Distance",substring=true).assertExists()
        compose.onNodeWithText("Énergie dépensée",substring=true).assertExists()
        compose.onAllNodesWithText(privateText,substring=true).assertCountEquals(0)
        compose.onAllNodesWithText("73451",substring=true).assertCountEquals(0)
        compose.onAllNodesWithText("73450",substring=true).assertCountEquals(0)
        compose.onAllNodesWithText("2026-01-01",substring=true).assertCountEquals(0)
        compose.onAllNodesWithText("lecture Samsung Health",substring=true).assertCountEquals(0)
    }
    @Test fun aZeroPageHealthConnectReadStillHasItsTechnicalFaultAfterTheScreenWasClosed() {
        val run=HealthImportRun("PRIVATE-ZERO-PAGE-73451",buildJsonObject {put("hcChoice",buildJsonObject {})},
            listOf(failed("DistanceRecord",HealthImportStage.REQUEST)),"2026-01-01T01:23:45Z",
            status=HealthImportStatus.REVIEW,pages=0,records=0,source=HealthImportSource.HEALTH_CONNECT)
        compose.setContent {MaterialTheme {Page("SYNTHETIC diagnostic","Import fermé") {
            HealthImportDiagnosticPanel(run) {"Distance"}
        }}}
        compose.onNodeWithTag("health-import-diagnostic").performScrollTo().performClick()
        compose.onNodeWithText("HEALTH_CONNECT_SOURCE_ERROR",substring=true).assertExists()
        compose.onNodeWithText("REQUEST",substring=true).assertExists()
        compose.onNodeWithText("SDK_OTHER",substring=true).assertExists()
        compose.onAllNodesWithText(privateText,substring=true).assertCountEquals(0)
        compose.onAllNodesWithText("73451",substring=true).assertCountEquals(0)
        compose.onAllNodesWithText("2026-01-01",substring=true).assertCountEquals(0)
    }

    @Test fun aPersistedClosedExceptionClassIsVisibleWithoutAnyFreeExceptionText() {
        val task=failed("DistanceRecord",HealthImportStage.SDK_READ).let {original ->
            val diagnostic=requireNotNull(original.diagnostic)
            original.copy(diagnostic=diagnostic.copy(fault=requireNotNull(diagnostic.fault).copy(exceptionClass=HealthExceptionClass.ILLEGAL_ARGUMENT)))
        }
        val run=HealthImportRun("PRIVATE-CLASS-73451",buildJsonObject {put("hcChoice",buildJsonObject {})},listOf(task),
            "2026-01-01T01:23:45Z",status=HealthImportStatus.REVIEW,source=HealthImportSource.HEALTH_CONNECT)
        compose.setContent {MaterialTheme {Page("SYNTHETIC diagnostic","Import fermé") {
            HealthImportDiagnosticContent(run) {"Distance"}
        }}}
        compose.onNodeWithText("java.lang.IllegalArgumentException",substring=true).assertExists()
        compose.onAllNodesWithText(privateText,substring=true).assertCountEquals(0)
        compose.onAllNodesWithText("73451",substring=true).assertCountEquals(0)
        compose.onAllNodesWithText("2026-01-01",substring=true).assertCountEquals(0)
    }

}
