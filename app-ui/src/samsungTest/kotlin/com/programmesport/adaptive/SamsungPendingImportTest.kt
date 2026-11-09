package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.programmesport.healtharchive.*
import com.programmesport.healtharchive.samsung.*
import java.time.Instant
import kotlinx.coroutines.*
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.*
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*

/** SYNTHETIC sources. Actual Compose/lifecycle and native SQLite transactions, no Samsung IPC. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w360dp-h640dp",application=TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class SamsungPendingImportTest {
    @get:Rule val compose=createComposeRule()
    private lateinit var db:SyntheticHealthDatabase
    private val d get()=db.data
    private val choice get()=EpisodeFixtures.choice()
    private var lifecycle:Lifecycle?=null
    private var failAfterPage=false
    @Volatile private var suspendAfterPage=false
    @Volatile private var waiting=false
    private val cursors=mutableListOf<Long>()
    private fun factory(data:HealthDataStore,transport:SamsungReadTransport)=SamsungDataImport(data,transport) { task,_->
        object:ArchiveGateway {
            override suspend fun canRead(stream:String)=true
            override suspend fun page(cursor:ArchiveCursor):ArchiveBatch {
                synchronized(cursors) { cursors.add(cursor.page) }
                if(cursor.page==1L && failAfterPage)error("SYNTHETIC_INTERRUPTION")
                if(cursor.page==1L && suspendAfterPage) { waiting=true;while(suspendAfterPage)delay(10) }
                return ArchiveBatch(cursor,cursor.copy(page=cursor.page+1,token=if(cursor.page==0L)"SYNTHETIC-NEXT" else null,complete=cursor.page==1L),
                    listOf(EpisodeFixtures.record(cursor.page.toInt())),requestContext=task.spec)
            }
        } to "test"
    }
    @Before fun setup() { SamsungManualImportWork.drainLocalJobsForTests();db=SyntheticHealthDatabase() }
    @After fun cleanup() { SamsungManualImportWork.drainLocalJobsForTests();db.helper.close() }
    private fun waitFor(text:String)=compose.awaitOrDump("The expected import state is visible: $text",20000) {
        compose.onAllNodesWithText(text,substring=true).fetchSemanticsNodes().isNotEmpty()
    }
    private fun idle()=compose.awaitOrDump("The foreground opening operation is finished",20000) {
        compose.onAllNodesWithText("Mettre en pause").fetchSemanticsNodes().isEmpty() &&
            compose.onAllNodesWithText("Ouverture de tes données locales…").fetchSemanticsNodes().isEmpty()
    }
    private fun click(text:String) {
        // An existing paused status is visible before its opening IO releases the button.
        // Wait for the actual enabled action, then avoid a moving layout's stale position.
        compose.awaitOrDump("The import action is enabled: $text",20000) {
            compose.onAllNodes(hasText(text) and isEnabled()).fetchSemanticsNodes().size==1
        }
        compose.onNodeWithText(text).performScrollTo().assertIsEnabled()
            .performSemanticsAction(SemanticsActions.OnClick)
    }
    private fun open(hc:Boolean=false) {
        compose.setContent { MaterialTheme {
            lifecycle=LocalLifecycleOwner.current.lifecycle
            if(hc)HealthConnectDataEntry(dataOverride=d,transportOverride=EmptyHc()) {}
            else SamsungHealthEntry(dataOverride=d,transportOverride=SyntheticSamsungTransport(),importerOverride=::factory) {}
        } }
        waitFor(if(hc)"Samsung et Health Connect partagent" else "Tes données sont organisées");idle()
    }
    private fun beginSamsung()=d.begin(choice.json(),choice.tasks()) // old run48 payload, no explicit source
    private fun page(run:HealthImportRun,done:Boolean):HealthImportRun {
        val task=run.tasks.first();val c=task.cursor ?: ArchiveCursor("test",run.id,null)
        return d.append(run.id,task.id,ArchiveBatch(c,c.copy(page=c.page+1,token=if(done)null else "SYNTHETIC-NEXT",complete=done),
            listOf(EpisodeFixtures.record(c.page.toInt())),requestContext=task.spec))
    }
    private fun background()=compose.runOnIdle { (lifecycle as LifecycleRegistry).apply {
        handleLifecycleEvent(Lifecycle.Event.ON_PAUSE);handleLifecycleEvent(Lifecycle.Event.ON_STOP)
    } }
    private fun foreground()=compose.runOnIdle { (lifecycle as LifecycleRegistry).apply {
        handleLifecycleEvent(Lifecycle.Event.ON_START);handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
    } }
    private class EmptyHc:HealthConnectArchiveTransport {
        override suspend fun allowed(type:String)=true
        override suspend fun reserve(type:String)="SYNTHETIC-HC-TOKEN"
        override suspend fun snapshot(type:String,from:Instant,until:Instant,cursor:ArchiveCursor)=ArchiveBatch(cursor,cursor.copy(page=cursor.page+1,complete=true),emptyList())
        override suspend fun changes(type:String,token:String)=HealthConnectSourceChanges(emptyList(),token,false,false)
    }
    // A previous foreground read may still need Main to release its import gate.
    private fun hc(confirmed:Boolean=false):HealthImportRun=compose.repositoryFixture {
        val importer=HealthConnectDataImport(d,EmptyHc())
        val run=importer.begin(HealthConnectImportChoice("2026-10-01","2026-10-02","UTC",listOf("DistanceRecord")))
        if(confirmed) { importer.collect(run.id);importer.confirm(run.id) } else d.pause(run.id)
        requireNotNull(d.run(run.id))
    }
    @Test fun noPendingRunEnablesReadAndExplainsAvailability() {
        open();click("Importer / choisir la période")
        compose.onNodeWithText("Lire toute la période").performScrollTo().assertIsEnabled()
        compose.onNodeWithText("Aucun import Samsung en attente.",substring=true).assertExists()
    }
    @Test fun oldPausedRunShowsPeriodFamiliesAndResumesExactCursor() {
        val run=page(beginSamsung(),false);d.pause(run.id)
        open();waitFor("Lecture à reprendre")
        compose.onNodeWithText("1 octobre 2026",substring=true).assertExists()
        assertEquals("2026-10-01",run.request.getValue("from").jsonPrimitive.content)
        assertEquals("UTC",run.request.getValue("zone").jsonPrimitive.content)
        assertEquals(1,run.pages);assertEquals(1,run.records)
        click("Reprendre la synchronisation");waitFor("À jour");idle()
        assertEquals(listOf(1L),cursors);assertEquals(2,d.run(run.id)!!.pages)
        compose.onAllNodesWithText("Importer et conserver").assertCountEquals(0)
        assertEquals(HealthImportStatus.CONFIRMED,d.run(run.id)!!.status)
    }
    @Test fun anInterruptedLegacyReadCanBeCancelledWithoutTouchingConfirmedOrForeignImports() {
        val confirmed=page(beginSamsung(),true);d.confirm(confirmed.id,true)
        val foreign=hc();val run=page(beginSamsung(),false)
        val before=d.current(EpisodeFixtures.t,EpisodeFixtures.t.plusSeconds(100)).records
        open();waitFor("Lecture à reprendre");click("Annuler cet import")
        waitFor("Import en attente annulé");idle();click("Importer / choisir la période")
        compose.onNodeWithText("Lire toute la période").performScrollTo().assertIsEnabled()
        assertEquals(HealthImportStatus.CANCELLED,d.run(run.id)!!.status)
        assertEquals(foreign,d.run(foreign.id));assertEquals(before,d.current(EpisodeFixtures.t,EpisodeFixtures.t.plusSeconds(100)).records)
        assertEquals(HealthImportStatus.CONFIRMED,d.run(confirmed.id)!!.status)
    }
    @Test fun oldReviewIsAdoptedWithoutReadingAgainOrAskingForConfirmation() {
        val run=page(beginSamsung(),true)
        open();waitFor("Lecture à reprendre")
        assertEquals(1,d.review(run.id).newRecords)
        compose.onAllNodesWithText("Importer et conserver").assertCountEquals(0)
        background();foreground();idle();click("Reprendre la synchronisation");waitFor("À jour")
        assertTrue(cursors.isEmpty());assertEquals(HealthImportStatus.CONFIRMED,d.run(run.id)!!.status)
    }
    @Test fun backgroundDuringReadKeepsTheDurableImportRunningAndReturnShowsItsResult() {
        val run=beginSamsung();suspendAfterPage=true;open();click("Reprendre la synchronisation")
        compose.waitUntil(20000) { waiting };background()
        assertEquals(HealthImportStatus.READING,d.run(run.id)!!.status)
        assertEquals(1,d.run(run.id)!!.pages)
        suspendAfterPage=false
        compose.waitUntil(20000) { SamsungManualImports.latest(d)?.phase==SamsungManualImportPhase.SUCCEEDED }
        foreground();waitFor("À jour");idle()
        assertEquals(listOf(0L,1L),cursors);assertEquals(2,d.run(run.id)!!.pages)
        assertEquals(HealthImportStatus.CONFIRMED,d.run(run.id)!!.status)
    }
    @Test fun failedReadReloadsExplicitPartialResultAndRetriesOnlyFailedTask() {
        val run=beginSamsung();failAfterPage=true;open();click("Reprendre la synchronisation")
        waitFor("nouvel essai automatique");idle()
        val fault=requireNotNull(d.run(run.id)!!.tasks.single().diagnostic?.fault)
        assertEquals(HealthImportCode.SAMSUNG_SDK_READ_ERROR,fault.code)
        assertEquals(HealthImportStage.SDK_READ,fault.stage)
        compose.onAllNodesWithText("Importer et conserver").assertCountEquals(0)
        assertEquals(1,d.run(run.id)!!.pages)
        click("Arrêter la synchronisation");waitFor("Synchronisation arrêtée")
        failAfterPage=false;click("Reprendre la synchronisation");waitFor("À jour")
        assertEquals(listOf(0L,1L,1L),cursors)
        assertEquals(HealthImportStatus.CONFIRMED,d.run(run.id)!!.status)
    }
    @Test fun confirmedHealthConnectDoesNotDisableNewSamsungImport() {
        val foreign=hc(true);open();click("Importer / choisir la période")
        compose.onNodeWithText("Lire toute la période").performScrollTo().assertIsEnabled().performClick()
        waitFor("À jour");idle();assertEquals(foreign,d.run(foreign.id))
        assertTrue(d.pendingImports(HealthImportSource.SAMSUNG_DIRECT).isEmpty())
        val admitted=d.runs().first {HealthImportIdentity.source(it)==HealthImportSource.SAMSUNG_DIRECT}
        assertEquals(HealthImportStatus.CONFIRMED,admitted.status)
    }
    @Test fun pendingHealthConnectWithFamiliesCannotBeClaimedBySamsung() {
        val foreign=hc()
        val payload=Json.encodeToJsonElement(HealthImportRun.serializer(),foreign).jsonObject.toMutableMap()
        payload["request"]=JsonObject(foreign.request+mapOf("families" to choice.json().getValue("families")))
        db.helper.writableDatabase.execSQL("UPDATE imports SET payload=? WHERE id=?",arrayOf(JsonObject(payload).toString(),foreign.id))
        // The exact run48 predicate would select this HC envelope.
        assertTrue(d.pendingRuns().any { "families" in it.request })
        open();click("Importer / choisir la période")
        compose.onNodeWithText("Lire toute la période").performScrollTo().assertIsEnabled()
        compose.onAllNodesWithText("Annuler cet import en attente").assertCountEquals(0)
        assertTrue(d.pendingImports(HealthImportSource.SAMSUNG_DIRECT).isEmpty())
        assertEquals(foreign.id,d.pendingImports(HealthImportSource.HEALTH_CONNECT).single().id)
    }
    @Test fun pendingSamsungDoesNotDisableHealthConnectAndCannotBeCancelledAsHc() {
        val run=beginSamsung();d.pause(run.id)
        open(hc=true)
        val today=java.time.LocalDate.now()
        click("7 jours")
        compose.waitUntil(20000) {
            compose.onAllNodes(hasText("Importer mes données Santé") and isEnabled()).fetchSemanticsNodes().size==1
        }
        compose.onNodeWithText("Importer mes données Santé").performScrollTo().assertIsEnabled().performClick()
        compose.waitUntil(20000) {
            compose.onAllNodesWithTag("hc-data-status").fetchSemanticsNodes()
            HealthConnectDurableImport.latestManual(d)?.phase==HealthManualImportPhase.SUCCEEDED
        }
        assertTrue(d.pendingImports(HealthImportSource.HEALTH_CONNECT).isEmpty())
        val hcRun=d.runs().first { HealthImportIdentity.source(it)==HealthImportSource.HEALTH_CONNECT }
        val selected=HealthConnectImportChoice.decode(hcRun.request)
        assertEquals(today.minusDays(6).toString(),selected.from)
        assertEquals(today.plusDays(1).toString(),selected.until)
        assertFalse(selected.automatic)
        assertEquals(run.id,d.pendingImports(HealthImportSource.SAMSUNG_DIRECT).single().id)
        assertThrows(IllegalStateException::class.java) { d.cancel(run.id,true,HealthImportSource.HEALTH_CONNECT) }
        assertEquals(HealthImportStatus.PAUSED,d.run(run.id)!!.status)
        assertEquals(HealthImportStatus.CONFIRMED,d.run(hcRun.id)!!.status)
    }
    @Test fun malformedKnownSamsungRunOffersOnlySafeCancellation() {
        val run=beginSamsung()
        val payload=Json.encodeToJsonElement(HealthImportRun.serializer(),run).jsonObject.toMutableMap()
        payload["tasks"]=JsonPrimitive("SYNTHETIC-DAMAGED")
        db.helper.writableDatabase.execSQL("UPDATE imports SET payload=? WHERE id=?",arrayOf(JsonObject(payload).toString(),run.id))
        open();waitFor("Import Samsung à recommencer")
        compose.onAllNodesWithText("Reprendre toutes les pages restantes").assertCountEquals(0)
        click("Annuler cet import");waitFor("Import en attente annulé");idle()
        click("Importer / choisir la période");compose.onNodeWithText("Lire toute la période").performScrollTo().assertIsEnabled()
        assertTrue(d.pendingImports(HealthImportSource.SAMSUNG_DIRECT).isEmpty())
    }
    @Test fun corruptReviewPageStillShowsCancellationAndPreservesConfirmedHc() {
        val foreign=hc(true);val run=page(beginSamsung(),true)
        db.helper.writableDatabase.execSQL("UPDATE pages SET digest='SYNTHETIC-BROKEN' WHERE runId=?",arrayOf(run.id))
        assertThrows("A corrupt page must never yield a publishable preview",Exception::class.java) {d.review(run.id)}
        open();waitFor("Lecture à reprendre")
        compose.onAllNodesWithText("Importer et conserver").assertCountEquals(0)
        click("Annuler cet import");waitFor("Import en attente annulé");idle()
        assertEquals(foreign,d.run(foreign.id))
    }
    @Test fun invalidTaskAndUnreadableForeignMetadataDoNotHideRecovery() {
        val run=d.begin(choice.json(),listOf(HealthImportTask("old",buildJsonObject { put("kind","REMOVED_TYPE") })))
        db.helper.writableDatabase.execSQL("INSERT INTO imports(id,payload,status) VALUES('SYNTHETIC-UNKNOWN','{','PAUSED')")
        open();waitFor("Import Samsung à recommencer")
        compose.onNodeWithText("import(s) à identifier",substring=true).assertExists()
        click("Annuler cet import");waitFor("Import en attente annulé");idle()
        assertEquals(HealthImportStatus.CANCELLED,d.run(run.id)!!.status)
        assertEquals(1,d.pendingImports(HealthImportSource.UNKNOWN).size)
    }
    @Test fun completedPagesInOldPausedRunReachReviewWithoutAnotherSourceCall()=runBlocking {
        val run=page(beginSamsung(),true)
        val paused=run.copy(status=HealthImportStatus.PAUSED)
        db.helper.writableDatabase.execSQL("UPDATE imports SET payload=?,status='PAUSED' WHERE id=?",arrayOf(Json.encodeToString(HealthImportRun.serializer(),paused),run.id))
        val done=factory(d,SyntheticSamsungTransport()).collect(run.id)
        assertEquals(HealthImportStatus.REVIEW,done.status);assertTrue(cursors.isEmpty())
    }
    @Test fun confirmationAndCancellationAreIsolatedAndTerminalRunsNeverPending()=runBlocking {
        val samsung=page(beginSamsung(),true);d.confirm(samsung.id,true)
        val hc=hc(true)
        assertThrows(IllegalStateException::class.java) { d.cancel(samsung.id,true,HealthImportSource.SAMSUNG_DIRECT) }
        assertThrows(IllegalStateException::class.java) { d.cancel(hc.id,true,HealthImportSource.HEALTH_CONNECT) }
        val next=beginSamsung();d.cancel(next.id,true,HealthImportSource.SAMSUNG_DIRECT)
        assertTrue(d.pendingImports(HealthImportSource.SAMSUNG_DIRECT).isEmpty())
        assertTrue(d.pendingImports(HealthImportSource.HEALTH_CONNECT).isEmpty())
    }
    @Test fun secondStartOfSameSourceIsRejectedAtomicallyButOtherSourceIsAllowed()=runBlocking {
        val importer=factory(d,SyntheticSamsungTransport());val first=importer.begin(choice)
        assertThrows(IllegalStateException::class.java) { runBlocking { importer.begin(choice) } }
        hc();assertEquals(first.id,d.pendingImports(HealthImportSource.SAMSUNG_DIRECT).single().id)
    }
    @Test fun foregroundReloadDropsRunThatWasConfirmedWhileScreenWasStopped() {
        val run=page(beginSamsung(),true);open();click("Importer / choisir la période")
        compose.onNodeWithText("Lire toute la période").performScrollTo().assertIsNotEnabled()
        background();d.confirm(run.id,true);foreground()
        waitFor("Aucun import Samsung en attente");idle()
        compose.onNodeWithText("Lire toute la période").performScrollTo().assertIsEnabled()
        compose.onAllNodesWithText("Annuler cet import en attente").assertCountEquals(0)
    }
    @Test fun wrongImporterCannotResumeOrConfirmAnotherChannel()=runBlocking {
        val run=beginSamsung();d.pause(run.id)
        val hcImporter=HealthConnectDataImport(d,EmptyHc())
        assertThrows(IllegalStateException::class.java) { runBlocking { hcImporter.collect(run.id) } }
        assertThrows(IllegalStateException::class.java) { runBlocking { hcImporter.confirm(run.id) } }
        assertEquals(HealthImportStatus.PAUSED,d.run(run.id)!!.status)
        val foreign=hc()
        assertThrows(IllegalStateException::class.java) { runBlocking { factory(d,SyntheticSamsungTransport()).collect(foreign.id) } }
        assertEquals(foreign,d.run(foreign.id))
    }
    @Test fun corruptedStatusCannotAllowCancellationOfConfirmedEmptyImport() {
        val run=beginSamsung();val task=run.tasks.single();val before=ArchiveCursor("test",run.id,null)
        d.append(run.id,task.id,ArchiveBatch(before,before.copy(page=1,complete=true),emptyList(),requestContext=task.spec));d.confirm(run.id,true)
        val pageBefore=d.pendingPage(run.id,0)
        db.helper.writableDatabase.execSQL("UPDATE imports SET status='PAUSED' WHERE id=?",arrayOf(run.id))
        assertThrows(IllegalStateException::class.java) { d.cancel(run.id,true,HealthImportSource.SAMSUNG_DIRECT) }
        assertEquals(pageBefore,d.pendingPage(run.id,0))
    }
}
