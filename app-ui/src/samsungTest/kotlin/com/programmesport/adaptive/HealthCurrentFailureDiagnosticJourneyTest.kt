package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import com.programmesport.healtharchive.*
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Real durable ticket/SQLite and Entry. No Health Connect client, permission grant or retry. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w411dp-h1000dp",application=TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HealthCurrentFailureDiagnosticJourneyTest {
    @get:Rule val compose=createComposeRule()
    private val secret="SYNTHETIC_PRIVATE_PROVIDER_CURSOR_90311"
    private class NoReadTransport:HealthConnectArchiveTransport {
        val calls=AtomicInteger()
        private fun unexpected():Nothing {calls.incrementAndGet();error("No provider read expected")}
        override suspend fun allowed(type:String):Boolean=unexpected()
        override suspend fun reserve(type:String):String=unexpected()
        override suspend fun snapshot(type:String,from:Instant,until:Instant,cursor:ArchiveCursor):ArchiveBatch=unexpected()
        override suspend fun changes(type:String,token:String):HealthConnectSourceChanges=unexpected()
    }
    private fun await(label:String,ready:()->Boolean)=compose.awaitOrDump(label,90_000,ready)
    private fun click(text:String) {
        await(text) {compose.onAllNodes(hasText(text) and isEnabled()).fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithText(text).performScrollTo().performClick()
    }
    private fun openDiagnostic() {
        await("Current failed ticket has an openable diagnostic without a run") {
            compose.onAllNodesWithTag("hc-current-failure-diagnostic").fetchSemanticsNodes().isNotEmpty()
        }
        if(compose.onAllNodesWithTag("hc-current-failure-diagnostic-content").fetchSemanticsNodes().isNotEmpty())
            compose.onNodeWithTag("hc-current-failure-diagnostic").performScrollTo().performClick()
        compose.onNodeWithTag("hc-current-failure-diagnostic").performScrollTo().performClick()
        compose.onNodeWithTag("hc-current-failure-diagnostic-content").assertExists()
        compose.onAllNodesWithText(secret,substring=true).assertCountEquals(0)
    }
    private fun exerciseBeforeRunFailure(denied:Boolean) {
        val db=SyntheticHealthDatabase();val transport=NoReadTransport()
        var visible by mutableStateOf(true)
        try {
            val work=mutableListOf<Pair<String,Int>>()
            val today=LocalDate.now();val zone=ZoneId.systemDefault()
            val choice=HealthConnectImportChoice(today.plusDays(1).minusYears(1).toString(),
                today.plusDays(1).toString(),zone.id,listOf("StepsRecord","DistanceRecord","ActiveCaloriesBurnedRecord"))
            runBlocking {
                val machine=HealthConnectDurableImport(db.data,transport,
                    {if(denied)HealthManualAccess.DENIED else throw IllegalStateException(secret)},
                    {token,step,_->work+=token to step})
                machine.startManual(choice)
                val (token,step)=work.single();machine.execute(token,step)
            }
            val saved=requireNotNull(HealthConnectDurableImport.latestManual(db.data))
            assertEquals(HealthManualImportPhase.FAILED,saved.phase);assertNull(saved.runId)
            assertEquals(if(denied)null else "X:java.lang.IllegalStateException",saved.faultCode)
            val ticket=db.data.setting(HealthConnectDurableImport.SETTING)
            compose.setContent {MaterialTheme {
                if(visible)HealthConnectDataEntry(db.data,transport) {visible=false}
                else TextButton(onClick={visible=true}) {Text("Sources et diagnostic")}
            }}
            openDiagnostic()
            if(denied)compose.onNodeWithText("Aucun détail technique n’a été conservé",substring=true).assertExists()
            else compose.onNodeWithText("Exception : java.lang.IllegalStateException").assertExists()
            // A fresh quarter is a choice, never a relabeling/retry of the old year's failure.
            click("3 mois")
            compose.onNodeWithText("Le bilan conservé concerne une autre sélection.",substring=true).assertExists()
            click("Retour")
            compose.onNodeWithText("Sources et diagnostic").assertIsDisplayed().performClick()
            openDiagnostic()
            assertEquals(saved,HealthConnectDurableImport.latestManual(db.data))
            assertEquals(ticket,db.data.setting(HealthConnectDurableImport.SETTING))
            assertEquals(1,work.size);assertEquals(0,transport.calls.get())
            assertTrue(db.data.healthConnectDailyTotals(today.minusYears(1),today.plusDays(1),zone).isEmpty())
        } finally {
            compose.runOnIdle {visible=false};compose.waitForIdle();db.helper.close()
        }
    }
    @Test fun providerFailureBeforeRunStaysDiagnosableAfterQuarterChoiceAndSourcesReturn() {
        exerciseBeforeRunFailure(denied=false)
    }
    @Test fun deniedBeforeRunStaysDiagnosableWithoutInventedPermissionOrCompleteFamilyRows() {
        exerciseBeforeRunFailure(denied=true)
    }
    @Test fun onlyCanonicalClosedFailureCodesCanBecomeTechnicalRows() {
        assertEquals(listOf("X:java.lang.IllegalStateException"),
            healthManualFailureCodes("X:java.lang.IllegalStateException").map {it.code()})
        assertEquals(listOf("T:SDK_RESPONSE/ASSOCIATION_MISMATCH","R:MISSING_PERMISSION"),
            healthManualFailureCodes("T:SDK_RESPONSE/ASSOCIATION_MISMATCH R:MISSING_PERMISSION").map {it.code()})
        listOf(secret,"X:$secret","X:java.lang.IllegalStateException/$secret/UNKNOWN",
            "T:SDK_RESPONSE/$secret","R:SUCCESS","X:java.lang.IllegalStateException $secret",
            "R:MISSING_PERMISSION R:MISSING_PERMISSION R:MISSING_PERMISSION").forEach {
            assertTrue("Unrecognized text must never be rendered as a code",healthManualFailureCodes(it).isEmpty())
        }
    }
    @Test fun unrecognizedLegacyFailureStillOpensAnHonestPrivateDiagnostic() {
        val state=HealthManualImportState(HealthManualImportPhase.FAILED,setOf("StepsRecord"),null,faultCode=secret)
        compose.setContent {MaterialTheme {Page("Diagnostic","Bilan local") {
            HealthCurrentImportDiagnostic(state,null) {"Pas"}
        }}}
        openDiagnostic()
        compose.onNodeWithText("Aucun détail technique n’a été conservé",substring=true).assertExists()
        compose.onAllNodesWithText("Résultat :",substring=true).assertCountEquals(0)
        compose.onAllNodesWithText("Exception :",substring=true).assertCountEquals(0)
    }
}
