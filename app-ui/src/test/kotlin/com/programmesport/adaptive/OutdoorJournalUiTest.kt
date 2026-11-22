package com.programmesport.adaptive

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.text.TextLayoutResult
import java.io.File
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
@Config(sdk=[34],qualifiers="fr-rFR-w360dp-h1000dp",fontScale=2f,application=RecordingTestApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OutdoorJournalUiTest {
    @get:Rule val compose=createComposeRule()
    private val app:RecordingTestApplication get()=ApplicationProvider.getApplicationContext()
    private fun capture(name:String,dialog:Boolean=false) {
        val folder=System.getProperty("outdoor.capture.dir") ?: return
        val bitmap=(if(dialog)compose.onNode(isDialog()) else compose.onRoot()).captureToImage().asAndroidBitmap()
        File(folder).mkdirs();File(folder,"$name.png").outputStream().use {bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)}
    }
    private fun atMostTwoLines(text:String) {
        val results=mutableListOf<TextLayoutResult>()
        compose.onNodeWithText(text).performSemanticsAction(SemanticsActions.GetTextLayoutResult) {it(results)}
        val layout=results.single()
        assertTrue("Readable text at 200%: text=$text, lines=${layout.lineCount}, overflow=${layout.hasVisualOverflow}, widthOverflow=${layout.didOverflowWidth}, heightOverflow=${layout.didOverflowHeight}, size=${layout.size}, constraints=${layout.layoutInput.constraints}",layout.lineCount<=2 && !layout.hasVisualOverflow)
    }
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
        compose.waitUntil(20_000) {compose.onAllNodesWithTag("recording-journal-add").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithText("Sortie trop courte pour être mesurée").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("10 s").assertExists()
        compose.onNodeWithTag("recording-trace-delete").assertExists()
        compose.onNodeWithTag("recording-journal-add").performScrollTo()
        atMostTwoLines("Garder quand même")
        capture("01-apres-sortie-non-ajoutee-360dp-200")
        compose.onNodeWithTag("recording-journal-add").performScrollTo().performClick()
        compose.waitForIdle()
        compose.waitUntil(20_000) {compose.onAllNodesWithTag("recording-journal-confirm").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithTag("recording-journal-confirm").assertExists().performClick()
        // Never block the Robolectric main looper with runBlocking while a UI-owned Room
        // transaction holds the repository mutex: wait for its visible receipt instead.
        compose.waitUntil(20_000) {compose.onAllNodesWithTag("recording-journal-open").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithTag("recording-journal-open").performScrollTo().performClick()
        atMostTwoLines("Ajoutée au journal sportif · Voir l’activité")
        capture("02-recu-ajoutee-360dp-200")
        assertNotNull(opened);assertFalse(ActivityFacts.outdoorNeedsReview(opened!!))
        compose.onNodeWithText("À relire").assertDoesNotExist()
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
        compose.waitUntil(20_000) {compose.onAllNodesWithText("Retirée du journal.").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithTag("recording-journal-receipt").performScrollTo()
        atMostTwoLines("Retirée du journal.")
        capture("03-recu-retiree-360dp-200")
        compose.onNodeWithTag("recording-journal-add").assertDoesNotExist()
        assertNotNull(r.store.metadata(corrected.sources.first {it.recordId?.startsWith("outdoor:")==true}.recordId!!.removePrefix("outdoor:")))
        // Switching to another finished source must not retain the previous receipt or GPS commands.
        runBlocking {
            now=now.plusSeconds(60)
            deterministic.start(OutdoorKind.RUN,"Autre sortie de démonstration",null,null,true,true)
            deterministic.accept(45.0,6.0,now,4.0,null);now=now.plusSeconds(10)
            deterministic.accept(45.0001,6.0,now,4.0,null);deterministic.finish()
        }
        compose.waitUntil(20_000) {compose.onAllNodesWithTag("recording-journal-add").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithTag("recording-journal-open").assertDoesNotExist()
        compose.onNodeWithTag("recording-trace-backup").assertDoesNotExist()
    }
    @Test fun finishedSummariesUseTheMinuteBoundaryAndKnownDistanceWithoutAddingAnActivity() {
        var now=Instant.parse("2026-10-19T12:00:00Z")
        val runtime=OutdoorRecordingRuntime(app.outdoorRecording.store){now}
        suspend fun record(seconds:Int,moves:Boolean) {
            runtime.start(OutdoorKind.WALK,"SYNTHETIC résumé",null,null,true,true)
            val start=now
            runtime.accept(45.0,6.0,now,4.0,null)
            for(second in 10..seconds step 10) {
                now=start.plusSeconds(second.toLong())
                runtime.accept(45.0+(if(moves)second*0.00001 else 0.0),6.0,now,4.0,null)
            }
            now=start.plusSeconds(seconds.toLong());runtime.finish()
        }
        compose.repositoryFixture {record(41,true)}
        compose.setContent {MaterialTheme {Column(Modifier.verticalScroll(rememberScrollState())) {OutdoorRecordingPanel(runtime,null,{})}}}
        compose.awaitOrDump("short outing summary") {compose.onAllNodesWithText("Garder quand même").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithText("Sortie trop courte pour être mesurée").assertExists()
        compose.onNodeWithTag("recording-duration").assertTextEquals("41 s")
        assertTrue(compose.repositoryFixture {app.repo.current()}.none {it.kind=="activity"})
        compose.repositoryFixture {now=now.plusSeconds(60);record(60,true)}
        compose.awaitOrDump("exactly one minute with measured distance is a normal outing") {compose.onAllNodesWithText("Garder dans mon journal").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithTag("recording-phase").assertTextContains("Marche ·",substring=true)
        compose.onNodeWithText("Sortie trop courte pour être mesurée").assertDoesNotExist()
        assertNotNull(outingRecordingInput(runtime.state.value,null,runtime.elapsedNow()).measuredM)
        assertTrue(compose.repositoryFixture {app.repo.current()}.none {it.kind=="activity"})
        compose.repositoryFixture {now=now.plusSeconds(60);record(61,false)}
        compose.awaitOrDump("unmeasurable distance stays short after a minute") {compose.onAllNodesWithText("Garder quand même").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithText("Sortie trop courte pour être mesurée").assertExists()
        compose.onNodeWithTag("recording-duration").assertTextEquals("1 min 1 s")
        assertNull(outingRecordingInput(runtime.state.value,null,runtime.elapsedNow()).measuredM)
        assertTrue(compose.repositoryFixture {app.repo.current()}.none {it.kind=="activity"})
    }

    @Test fun nearbyHealthActivityHasReadableSourceAndAnExplicitSeparateChoice() {
        var now=Instant.ofEpochMilli(1_800_000_000_000L)
        val runtime=OutdoorRecordingRuntime(app.outdoorRecording.store){now}
        runBlocking {
            runtime.start(OutdoorKind.RUN,"Sortie de démonstration",15000.0,"planned",true,true)
            runtime.accept(45.0,6.0,now,4.0,null);now=now.plusSeconds(10)
            runtime.accept(45.0001,6.0,now,4.0,null);runtime.finish()
            app.repo.saveActivity(Activity("health-candidate","run",1_800_000_000_000L,"UTC",duration=10,distanceM=11.1,
                sources=listOf(Source(Origin.MEASURED,"Samsung Health Connect","synthetic-health",now.toEpochMilli(),SourceDataDomain.HEALTH))))
        }
        compose.setContent {
            MaterialTheme {Column(Modifier.verticalScroll(rememberScrollState())) {OutdoorRecordingPanel(runtime,null,{})}}
        }
        compose.waitUntil(20_000) {compose.onAllNodesWithTag("recording-journal-add").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithTag("recording-journal-add").performScrollTo().performClick()
        compose.waitForIdle()
        compose.waitUntil(20_000) {compose.onAllNodesWithTag("recording-journal-confirm").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithTag("recording-candidate-card").performScrollTo()
        compose.onNodeWithText("Une activité proche existe déjà").assertExists()
        compose.onNodeWithText("Samsung Santé via Health Connect").assertExists()
        compose.onNodeWithText("Ajouter comme sortie distincte").performScrollTo().assertIsDisplayed()
        val layouts=mutableListOf<TextLayoutResult>()
        compose.onNodeWithTag("recording-candidate").performSemanticsAction(SemanticsActions.GetTextLayoutResult) {it(layouts)}
        assertTrue(layouts.single().lineCount<=2 && !layouts.single().hasVisualOverflow)
        capture("04-rapprochement-sante-360dp-200",true)
        compose.onNodeWithText("Annuler").performClick()
        assertEquals(1,runBlocking {app.repo.current()}.count {it.kind=="activity"})
    }
    @Test fun interruptedSourceIsConsultableWithAnExplicitReviewBadge() {
        var now=Instant.ofEpochMilli(1_800_000_000_000L)
        val runtime=OutdoorRecordingRuntime(app.outdoorRecording.store){now}
        runBlocking {
            runtime.start(OutdoorKind.RUN,"Sortie interrompue de démonstration",null,null,true,true)
            runtime.accept(45.0,6.0,now,4.0,null);now=now.plusSeconds(10)
            runtime.accept(45.0001,6.0,now,4.0,null);runtime.interrupt("Interruption de démonstration");runtime.finish()
            val p=runtime.publication(runtime.state.value.metadata!!.id)
            assertFalse(p.qualified);app.repo.confirmOutdoor(p)
        }
        compose.setContent {MaterialTheme {Column(Modifier.verticalScroll(rememberScrollState())) {OutdoorRecordingPanel(runtime,null,{})}}}
        compose.waitUntil(20_000) {compose.onAllNodesWithTag("recording-journal-open").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithText("À relire").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(OutdoorPresentation.REVIEW).performScrollTo().assertIsDisplayed()
        capture("05-recu-a-relire-360dp-200")
    }
    @Test fun deletedSourceDoesNotOfferABrokenTraceLinkAndRemovalNeedsConfirmation() {
        val source=Source(Origin.MEASURED,OutdoorJournal.SOURCE,"outdoor:synthetic-deleted",1_800_000_000_000L)
        val a=Activity("outdoor-synthetic-deleted","run",source.at,"UTC",duration=60,distanceM=100.0,sources=listOf(source))
        var removed=false
        compose.setContent {MaterialTheme {ActivityForm(a,listOf(a),dismiss={},openTrace={},traceAvailable=false,remove={removed=true},save={})}}
        compose.onNodeWithText("trace indisponible sur cet appareil").assertExists()
        compose.onNodeWithText("Voir la trace").assertDoesNotExist()
        compose.onNodeWithText("La trace GPS reste sur l’appareil.").assertDoesNotExist()
        compose.onNodeWithTag("activity-outdoor-remove").performScrollTo().performClick()
        assertFalse(removed)
        compose.onNodeWithText("Retirer",useUnmergedTree=true).performClick()
        assertTrue(removed)
    }
    @Test fun correctingCanonicalActivityLinksToTheTraceWithoutChangingIt() {
        val source=Source(Origin.MEASURED,OutdoorJournal.SOURCE,"outdoor:synthetic-source",1_800_000_000_000L)
        val a=Activity("outdoor-synthetic-source","run",source.at,"UTC",duration=60,distanceM=100.0,sources=listOf(source))
        var trace:String?=null
        compose.setContent {MaterialTheme {ActivityForm(a,listOf(a),dismiss={},openTrace={trace=it},traceAvailable=true,save={})}}
        compose.onNodeWithText("Voir la trace").performScrollTo().performClick()
        assertEquals("synthetic-source",trace)
    }
}
