package com.programmesport.adaptive

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.outing.*
import java.time.Instant
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w411dp-h1400dp",application=RecordingTestApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OutdoorJournalUiTest {
    @get:Rule val compose=createComposeRule()
    private val app:RecordingTestApplication get()=ApplicationProvider.getApplicationContext()
    @Test fun confirmationCreatesCanonicalActivityAndReopenedPanelOpensThatSameActivity() {
        val r=app.outdoorRecording
        var now=Instant.ofEpochMilli(1_800_000_000_000L)
        // Use a deterministic runtime, with the same actual encrypted source as the application.
        val deterministic=OutdoorRecordingRuntime(r.store){now}
        runBlocking {
            deterministic.start(OutdoorKind.RUN,"SYNTHETIC actual route",15000.0,"planned",true,true)
            deterministic.accept(45.0,6.0,now,4.0,null)
            now=now.plusSeconds(10);deterministic.accept(45.0001,6.0,now,4.0,null);deterministic.finish()
        }
        var shown by mutableStateOf(true)
        var opened:Activity?=null
        compose.setContent {MaterialTheme {Column(Modifier.verticalScroll(rememberScrollState())) {
            if(shown) OutdoorRecordingPanel(deterministic,null,{},onOpenActivity={opened=it})
        }}}
        compose.onNodeWithTag("recording-journal-add").performScrollTo().performClick()
        compose.onNodeWithTag("recording-journal-confirm").assertExists().performClick()
        // Never block the Robolectric main looper with runBlocking while a UI-owned Room
        // transaction holds the repository mutex: wait for its visible receipt instead.
        compose.waitUntil(20_000) {compose.onAllNodesWithTag("recording-journal-open").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithTag("recording-journal-open").performScrollTo().performClick()
        assertNotNull(opened);assertTrue(opened!!.distanceM!!<100)
        val id=opened!!.id
        compose.runOnIdle {shown=false};compose.waitForIdle();compose.runOnIdle {shown=true};compose.waitForIdle()
        compose.waitUntil(20_000) {compose.onAllNodesWithTag("recording-journal-open").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithTag("recording-journal-open").performScrollTo().performClick()
        assertEquals(id,opened!!.id)
        assertEquals(1,runBlocking {app.repo.current()}.count {it.kind=="activity"})
        val corrected=opened!!.copy(distanceM=80.0,corrected=true)
        runBlocking {app.repo.saveActivity(corrected)}
        compose.waitUntil(20_000) {
            compose.onNodeWithTag("recording-journal-open").performScrollTo().performClick()
            opened?.distanceM==80.0
        }
        runBlocking {app.repo.deleteWorkout(id)}
        compose.waitUntil(20_000) {compose.onAllNodesWithText("Activité retirée du journal sportif. La trace est conservée.").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithTag("recording-journal-add").assertDoesNotExist()
        assertNotNull(r.store.metadata(corrected.sources.first {it.recordId?.startsWith("outdoor:")==true}.recordId!!.removePrefix("outdoor:")))
    }
    @Test fun correctingCanonicalActivityLinksToTheTraceWithoutChangingIt() {
        val source=Source(Origin.MEASURED,OutdoorJournal.SOURCE,"outdoor:synthetic-source",1_800_000_000_000L)
        val a=Activity("outdoor-synthetic-source","run",source.at,"UTC",duration=60,distanceM=100.0,sources=listOf(source))
        var trace:String?=null
        compose.setContent {MaterialTheme {ActivityForm(a,listOf(a),dismiss={},openTrace={trace=it},save={})}}
        compose.onNodeWithText("Consulter la trace source").performScrollTo().performClick()
        assertEquals("synthetic-source",trace)
    }
}
