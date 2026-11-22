package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import com.programmesport.healtharchive.*
import java.time.Instant
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Canonical local receipts and actual source entry; no SDK read, export, clipboard or model. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w411dp-h1000dp",application=TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HealthDiagnosticAccessJourneyTest {
    @get:Rule val compose=createComposeRule()
    private val secret="SYNTHETIC_PRIVATE_NOTE_TOKEN_PASSWORD_PATH_73451"
    private val fault=HealthImportFault(HealthImportCode.HEALTH_CONNECT_SOURCE_ERROR,HealthImportStage.SDK_READ,
        HealthFailureReason.SDK_DATABASE,HealthTaskResult.SOURCE_ERROR,sdkCode=73451,exceptionClass=HealthExceptionClass.HEALTH_CONNECT)
    private fun emptyRun(id:String)=HealthImportRun(id,buildJsonObject {put("hcChoice",buildJsonObject {put("private",secret)})},
        emptyList(),"2026-01-01T01:23:45Z",status=HealthImportStatus.CONFIRMED,source=HealthImportSource.HEALTH_CONNECT)

    @Test fun closedZeroPageReceiptsAreReachableFromTheRealEntryWithoutStartingAnotherRead() {
        val db=SyntheticHealthDatabase();var calls=0
        val transport=object:HealthConnectArchiveTransport {
            override suspend fun allowed(type:String):Boolean {calls++;error(secret)}
            override suspend fun reserve(type:String):String {calls++;error(secret)}
            override suspend fun snapshot(type:String,from:Instant,until:Instant,cursor:ArchiveCursor):ArchiveBatch {calls++;error(secret)}
            override suspend fun changes(type:String,token:String):HealthConnectSourceChanges {calls++;error(secret)}
        }
        try {
            runBlocking {
                for(type in listOf("DistanceRecord","StepsRecord")) {
                    val importer=HealthConnectDataImport(db.data,transport)
                    val run=importer.begin(HealthConnectImportChoice("2026-01-01","2026-01-02","UTC",listOf(type)),deferReservation=true)
                    db.data.failTask(run.id,HealthTaskDiagnostic(run.tasks.first().id,1,HealthImportStage.SDK_READ,fault=fault))
                    db.data.cancel(run.id,true,HealthImportSource.HEALTH_CONNECT)
                }
            }
            val before=db.data.runs();assertTrue(before.all {it.pages==0 && it.status==HealthImportStatus.CANCELLED})
            db.reopen()
            assertEquals("Both canonical closed receipts retain readable diagnostic metadata", 2,
                currentHealthDiagnosticRuns(db.data.runs(),null,null,emptyMap()).size)
            compose.setContent {MaterialTheme {HealthConnectDataEntry(dataOverride=db.data,transportOverride=transport) {}}}
            compose.awaitOrDump("Closed receipts expose technical diagnostics even with zero archive pages",20_000) {
                compose.onAllNodesWithTag("hc-closed-technical-diagnostics").fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithTag("hc-closed-technical-diagnostics").performScrollTo().performClick()
            compose.onAllNodesWithText("Code : HEALTH_CONNECT_SOURCE_ERROR").assertCountEquals(2)
            compose.onAllNodesWithText("Raison : SDK_DATABASE").assertCountEquals(2)
            compose.onAllNodesWithText("Exception : android.health.connect.HealthConnectException").assertCountEquals(2)
            compose.onAllNodesWithText(secret,substring=true).assertCountEquals(0)
            compose.onAllNodesWithText("73451",substring=true).assertCountEquals(0)
            assertEquals(0,calls);assertEquals(before,db.data.runs());assertNull(db.data.setting("hc_auto_choice"))
        } finally {db.helper.close()}
    }

    @Test fun aDailyOnlyCauseIsBoundToItsCanonicalRunAndDisappearsForAnotherRun() {
        val original=emptyRun("SYNTHETIC-old-run")
        var shown by mutableStateOf(original)
        compose.setContent {MaterialTheme {Page("Diagnostic","Fixture synthétique") {
            HealthClosedImportDiagnostics(listOf(shown),original.id,mapOf("StepsRecord" to fault),true) {"Pas"}
        }}}
        compose.onNodeWithText("Lecture : Totaux journaliers").assertExists()
        compose.onNodeWithText("Code : HEALTH_CONNECT_SOURCE_ERROR").assertExists()
        compose.runOnIdle {shown=emptyRun("SYNTHETIC-new-run")}
        compose.onAllNodesWithText("Code : HEALTH_CONNECT_SOURCE_ERROR").assertCountEquals(0)
        compose.onAllNodesWithTag("hc-closed-technical-diagnostics").assertCountEquals(0)
    }

    @Test fun aResumedTaskLabelsTheRetainedFaultAsPreviousUntilANewResponseClearsIt() {
        val task=HealthImportTask(secret,buildJsonObject {put("channel","health_connect");put("type","StepsRecord")},
            result=HealthTaskResult.PENDING,diagnostic=HealthTaskDiagnostic(secret,1,HealthImportStage.SDK_READ,fault=fault))
        var shown by mutableStateOf(emptyRun("SYNTHETIC-retry").copy(tasks=listOf(task),status=HealthImportStatus.READING))
        compose.setContent {MaterialTheme {Page("Diagnostic","Fixture synthétique") {HealthImportDiagnosticContent(shown) {"Pas"}}}}
        compose.onNodeWithText("Cause conservée d’un essai précédent").assertExists()
        compose.onNodeWithText("Code : HEALTH_CONNECT_SOURCE_ERROR").assertExists()
        compose.runOnIdle {shown=shown.copy(tasks=listOf(task.copy(result=HealthTaskResult.SUCCESS,
            diagnostic=task.diagnostic!!.copy(fault=null))))}
        compose.onAllNodesWithText("Cause conservée d’un essai précédent").assertCountEquals(0)
        compose.onAllNodesWithText("Code : HEALTH_CONNECT_SOURCE_ERROR").assertCountEquals(0)
        compose.onNodeWithText("Aucune cause technique conservée pour cet import.").assertExists()
    }

    @Test fun samsungDiagnosticsExposeTheSameClosedStageCodeReasonAndClassWithoutTaskPayload() {
        val samsungFault=fault.copy(code=HealthImportCode.SAMSUNG_SDK_READ_ERROR,reason=HealthFailureReason.SDK_CONNECTION,
            exceptionClass=HealthExceptionClass.IO)
        val task=HealthImportTask(secret,buildJsonObject {put("kind","RECORD:SLEEP");put("token",secret)},
            result=HealthTaskResult.SOURCE_ERROR,diagnostic=HealthTaskDiagnostic(secret,1,HealthImportStage.SDK_READ,fault=samsungFault))
        val run=emptyRun("SYNTHETIC-Samsung").copy(request=buildJsonObject {},source=HealthImportSource.SAMSUNG_DIRECT,tasks=listOf(task))
        compose.setContent {MaterialTheme {Page("Diagnostic","Fixture synthétique") {HealthImportDiagnosticContent(run) {"Sommeil"}}}}
        compose.onNodeWithText("Code : SAMSUNG_SDK_READ_ERROR").assertExists()
        compose.onNodeWithText("Étape : SDK_READ").assertExists()
        compose.onNodeWithText("Raison : SDK_CONNECTION").assertExists()
        compose.onNodeWithText("Exception : java.io.IOException").assertExists()
        compose.onAllNodesWithText(secret,substring=true).assertCountEquals(0)
        compose.onAllNodesWithText("73451",substring=true).assertCountEquals(0)
    }
}
