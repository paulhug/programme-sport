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

/** Current canonical receipt remains diagnosable even if workspace/list refresh was retired. SDK CI. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class HealthCurrentDiagnosticJourneyTest {
    @get:Rule val compose=createComposeRule()
    private val marker="SYNTHETIC_PRIVATE_TOKEN_67231"
    private fun run(id:String="SYNTHETIC-current-run",fault:HealthImportFault?=null)=HealthImportRun(id,
        buildJsonObject {putJsonObject("hcChoice") {put("private",marker)}},listOf(HealthImportTask("SYNTHETIC-task",buildJsonObject {
            put("channel","health_connect");put("type","DistanceRecord");put("mode","snapshot");put("token",marker)
            put("from","2026-01-01T01:23:45Z");put("until","2026-01-02T01:23:45Z")
        },result=if(fault==null)HealthTaskResult.SUCCESS else HealthTaskResult.SOURCE_ERROR,
            diagnostic=fault?.let {HealthTaskDiagnostic("SYNTHETIC-task",1,it.stage,fault=it)})),
        "2026-01-01T01:23:45Z",status=HealthImportStatus.REVIEW,source=HealthImportSource.HEALTH_CONNECT)
    private fun fault()=HealthImportFault(HealthImportCode.HEALTH_CONNECT_SOURCE_ERROR,HealthImportStage.SDK_RESPONSE,
        HealthFailureReason.ASSOCIATION_MISMATCH,exceptionClass=HealthExceptionClass.ILLEGAL_ARGUMENT)

    @Test fun currentDailyFaultRemainsVisibleWithAnEmptyHistoricalListAndNoPrivatePayload() {
        val current=run().copy(status=HealthImportStatus.CONFIRMED);val daily=mapOf("DistanceRecord" to fault())
        compose.setContent {MaterialTheme {Page("SYNTHETIC diagnostic","Lecture interrompue") {
            HealthClosedImportDiagnostics(emptyList(),current.id,daily,false,currentRun=current) {"Distance"}
        }}}
        compose.onNodeWithTag("hc-closed-technical-diagnostics").performScrollTo().performClick()
        compose.onNodeWithText("ASSOCIATION_MISMATCH",substring=true).assertExists()
        compose.onNodeWithText("SDK_RESPONSE",substring=true).assertExists()
        compose.onNodeWithText("java.lang.IllegalArgumentException",substring=true).assertExists()
        compose.onNodeWithText("enregistrements confirmés · totaux journaliers incomplets",substring=true).assertExists()
        compose.onAllNodesWithText(marker,substring=true).assertCountEquals(0)
        compose.onAllNodesWithText("67231",substring=true).assertCountEquals(0)
        compose.onAllNodesWithText("2026-01-01",substring=true).assertCountEquals(0)
    }
    @Test fun oldCurrentRunCannotReceiveTheNewTicketsDailyFaults() {
        assertTrue(currentHealthDiagnosticRuns(emptyList(),run("old"),"new",mapOf("DistanceRecord" to fault())).isEmpty())
    }
    @Test fun canonicalCurrentRunSupersedesStaleFaultsOfTheSameRunInTheHistoricalList() {
        val old=run(fault=fault());val current=run()
        assertTrue(currentHealthDiagnosticRuns(listOf(old),current,current.id,emptyMap()).isEmpty())
    }
    @Test fun canonicalCurrentRunAppearsOnceAndKeepsTheHistoricalOtherRun() {
        val current=run(fault=fault());val other=run("SYNTHETIC-other",fault())
        val result=currentHealthDiagnosticRuns(listOf(current,other),current,current.id,emptyMap())
        assertEquals(listOf(current,other),result);assertEquals(2,result.map {it.id}.distinct().size)
    }
    @Test fun oneYearReceiptIsNotTheResultOfANewThreeMonthOrFamilySelection() {
        val year=HealthConnectImportChoice("2025-11-14","2026-11-14","UTC",listOf("StepsRecord","DistanceRecord"))
        val saved=HealthManualImportState(HealthManualImportPhase.SUCCEEDED,emptySet(),null,choice=year)
        assertTrue(healthManualHasDifferentSelection(saved,year.copy(from="2026-08-14")))
        assertTrue(healthManualHasDifferentSelection(saved,year.copy(types=listOf("WeightRecord"))))
        assertFalse(healthManualHasDifferentSelection(saved,year.copy(types=year.types.reversed())))
        assertFalse(healthManualHasDifferentSelection(saved,year))
    }

}
