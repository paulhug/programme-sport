package com.programmesport.adaptive

import android.content.*
import android.os.Bundle
import android.os.Parcel
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.programmesport.*
import java.io.File
import kotlinx.coroutines.*
import kotlinx.serialization.encodeToString
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith

/** Real Activity/Application/service. Only a fresh disposable debug installation is accepted. */
@RunWith(AndroidJUnit4::class)
class NativePlatformDurabilityTest {
    private lateinit var app: SportApplication
    @Before fun setup() = runBlocking {
        val instrumentation=InstrumentationRegistry.getInstrumentation()
        check(InstrumentationRegistry.getArguments().getString("nativePlatformFixture")=="true") { "EXPLICIT_DISPOSABLE_INSTALL_REQUIRED" }
        app=instrumentation.targetContext.applicationContext as SportApplication
        check(app.packageName=="com.programmesport.adaptive.debug")
        val marker=File(app.noBackupFilesDir,"native-durability-disposable")
        check(marker.exists() || !app.getDatabasePath(EncryptedDatabase.NAME).exists()) { "EXISTING_USER_DATABASE_REFUSED" }
        marker.writeText("fixture-only")
        app.repo.reset()
    }
    @After fun cleanup() = runBlocking {
        if(::app.isInitialized) {
            app.activeSession.runtime.release()
            app.stopService(Intent(app,ActiveSessionService::class.java))
            app.repo.reset(); OfflineMapFiles.purge(app)
        }
    }

    @Test fun realActivityRecreationKeepsCommittedDataAndViewModelDraftOutOfTheBundle() = runBlocking {
        val turn=AssistantTurn("native-ui-turn","native-ui-thread",1000,"SYNTHETIC question","SYNTHETIC answer","fixture",
            selectedContext=AssistantContextSelection("period",from=0,until=1000),healthContextUsed=false)
        app.repo.commitAssistantTurn(app.repo.beginAssistantCommit(turn.conversation),turn)
        val scenario=ActivityScenario.launch(MainActivity::class.java)
        try {
            var old: MainActivity?=null
            scenario.onActivity { activity ->
                old=activity
                val vm=ViewModelProvider(activity)[AppModel::class.java]
                vm.assistantDraft="SYNTHETIC_PRIVATE_MARKER draft"
                val bundle=Bundle()
                InstrumentationRegistry.getInstrumentation().callActivityOnSaveInstanceState(activity,bundle)
                val parcel=Parcel.obtain()
                try {
                    parcel.writeBundle(bundle)
                    assertFalse(String(parcel.marshall(),Charsets.UTF_16LE).contains("SYNTHETIC_PRIVATE_MARKER"))
                } finally { parcel.recycle() }
            }
            scenario.recreate()
            scenario.onActivity { newer ->
                assertNotSame(old,newer)
                assertEquals("SYNTHETIC_PRIVATE_MARKER draft",ViewModelProvider(newer)[AppModel::class.java].assistantDraft)
            }
            assertEquals(listOf(turn),app.repo.conversation(turn.conversation))
            val freshDb=LocalDatabase.open(app)
            try {assertEquals(listOf(turn),Repository(freshDb).conversation(turn.conversation))}
            finally {freshDb.close()}
            // Activity recreation retains ViewModel; the separate force-stop harness tests process loss.
        } finally { scenario.close() }
    }

    @Test fun productionOfflineFactoryReopensReadyPackagesAndNeverPromotesAPartialDownload() {
        val origin=GeoPoint(44.66,6.77)
        val end=RouteMath.destination(origin,400.0,90.0)
        val route=RunningRoute("native-route","SYNTHETIC route",origin,listOf(origin,end),400.0,null,null,mode=RunMode.TRAIL,computedAt=1,closed=false,shape=RouteShape.ORDERED)
        val bounds=OfflineMapGeometry.area(route,250)
        val feature=OfflineMapFeature("synthetic-road",OfflineMapLayer.ROADS,"LineString",listOf(listOf(origin,end)),MapBounds(minOf(origin.lon,end.lon),minOf(origin.lat,end.lat)-.00001,maxOf(origin.lon,end.lon),maxOf(origin.lat,end.lat)+.00001),name="SYNTHETIC_PRIVATE_MARKER")
        val store=OfflineMapFiles.open(app)
        val ref=store.writePage(route.id,OfflineMapLayer.ROADS,OfflineMapPage(listOf(feature)))
        assertNull(OfflineMapFiles.open(app).manifest(route.id))
        val manifest=OfflineMapManifest(route=route,bounds=bounds,marginM=250,pages=listOf(ref),layerCounts=OfflineMapLayer.entries.associateWith {if(it==OfflineMapLayer.ROADS)1 else 0},downloadedAt=1,storedBytes=ref.bytes.toLong())
        store.publish(manifest)
        store.writePage(route.id,OfflineMapLayer.ROADS,OfflineMapPage(listOf(feature.copy(id="uncommitted"))))
        val restored=OfflineMapFiles.open(app)
        assertEquals(manifest,restored.manifest(route.id))
        restored.discardUncommitted(route.id)
        val projected=restored.viewport(manifest,bounds).features.single()
        assertEquals(feature.id,projected.id)
        assertEquals(feature.name,projected.name)
        assertEquals(feature.paths,projected.paths)
        assertEquals(feature.layer,projected.layer)
        // A viewport derives tight geometry bounds; the encrypted page retains its source box.
        assertEquals(OfflineMapGeometry.clip(feature,bounds)!!.bounds,projected.bounds)
        File(app.noBackupFilesDir,"outdoor-offline-v1").walkTopDown().filter {it.isFile}.forEach {
            assertFalse(String(it.readBytes(),Charsets.ISO_8859_1).contains("SYNTHETIC_PRIVATE_MARKER"))
        }
        restored.delete(route.id);assertNull(OfflineMapFiles.open(app).manifest(route.id))
    }

    @Test fun realForegroundServiceRejectsOldNotificationAndStopsAfterDurableFinish() = runBlocking {
        val clock=AndroidSessionClock(app).now()
        val plan=ContentPack.load().templates.first {it.id=="foundation"}
        val s=SessionReducer.start("native-service-session",plan,clock.wall,clock)
        app.repo.start(s,Decision("native-service-decision",s.started,plan.id,emptyList()))
        val scenario=ActivityScenario.launch(MainActivity::class.java)
        val rt=app.activeSession.runtime
        try {
            scenario.onActivity { assertTrue(app.activeSession.startFromVisibleUi(s.id)) }
            withTimeout(120000) {while(!rt.diagnostics.serviceAlive || app.activeSession.backgroundState.value!=SessionBackgroundState.RUNNING)delay(50)}
            @Suppress("DEPRECATION")
            val services=app.getSystemService(android.app.ActivityManager::class.java).getRunningServices(20)
            assertTrue(services.single {it.service.className==ActiveSessionService::class.java.name}.foreground)
            android.util.Log.i("NativeDurability","platform_phase=service_alive")
            assertEquals(RuntimeCommandStatus.APPLIED,rt.command(rt.action(app.repo.activeSession()!!,ActionKind.PAUSE)))
            withTimeout(120000) {while(rt.diagnostics.serviceAlive)delay(50)}
            val paused=app.repo.activeSession()!!
            val old=ActiveSessionNotification.build(app,paused,AndroidSessionClock(app).now())
            // An obsolete PAUSE while already paused is the established NO_CHANGE contract.
            // A RESUME from an earlier pause is actionable and must be rejected as STALE.
            assertEquals(RuntimeCommandStatus.APPLIED,rt.command(rt.action(paused,ActionKind.RESUME)))
            assertEquals(RuntimeCommandStatus.APPLIED,rt.command(rt.action(app.repo.activeSession()!!,ActionKind.PAUSE)))
            val before=app.repo.backup().entries
            val staleBefore=rt.diagnostics.snapshot()["command_stale"]?.toLong() ?: 0L
            android.util.Log.i("NativeDurability","platform_phase=old_notification_sent")
            old.actions.single().actionIntent.send()
            withTimeout(120000) {while((rt.diagnostics.snapshot()["command_stale"]?.toLong() ?: 0L)<=staleBefore)delay(50)}
            android.util.Log.i("NativeDurability","platform_phase=old_notification_rejected")
            assertEquals(before,app.repo.backup().entries)
            assertEquals(Stage.PAUSED,app.repo.activeSession()!!.stage)
            assertEquals(RuntimeCommandStatus.APPLIED,rt.command(rt.action(app.repo.activeSession()!!,ActionKind.ABORT)))
            withTimeout(120000) {while(rt.diagnostics.serviceAlive)delay(50)}
            @Suppress("DEPRECATION")
            val after=app.getSystemService(android.app.ActivityManager::class.java).getRunningServices(20)
            assertFalse(after.any {it.service.className==ActiveSessionService::class.java.name})
            android.util.Log.i("NativeDurability","platform_phase=service_stopped")
            assertNull(app.repo.activeSession())
            assertEquals(1,app.repo.backup().entries.count {it.kind=="activity"})
        } finally {scenario.close()}
    }

    @Test fun nativeRepositoryRebuildPreservesHealthConsentAndTheModelEnvelopeBoundary() = runBlocking {
        val now=System.currentTimeMillis(); val pack=ContentPack.load()
        val source=Source(Origin.IMPORTED,"renamed-provider", "native-health",now,SourceDataDomain.HEALTH)
        val observation=Observation("native-health","sleep",7.125,"SYNTHETIC_HEALTH_UNIT",now-1000,"UTC",source)
        app.repo.put("observation",observation.id,Codec.json.encodeToString(observation))
        var sent: ChatConversation?=null;var message=""
        val backend=object: LocalChatBackend {
            override val modelId="synthetic-capture-no-model"
            override suspend fun chat(conversation: ChatConversation,text: String,onChunk:(String)->Unit):ChatReply {
                sent=conversation;message=text;return ChatReply("SYNTHETIC ordinary answer")
            }
        }
        for(allow in listOf(false,true)) {
            app.repo.put("settings","preferences",Codec.json.encodeToString(Settings(assistantHealthAccess=allow)))
            val state=Snapshot(app.repo.current(),true)
            val prewarm=assistantConversation(app.repo,state,pack,"native-envelope-$allow",now)
            assertEquals(allow,prewarm.preface.contains("SYNTHETIC_HEALTH_UNIT"))
            interpretAssistant(app.repo,state,pack,backend,"Explique les étoiles, texte volontaire 424242","native-envelope-$allow")
            assertEquals(allow,sent!!.preface.contains("SYNTHETIC_HEALTH_UNIT"))
            assertTrue(message.contains("424242"))
            if(!allow)assertFalse(message.contains("SYNTHETIC_HEALTH_UNIT"))
        }
        // Native storage + capture backend; no claim of a real model execution (P46-05).
    }

    @Test fun sensitiveClipboardMetadataIsSetByTheRealAndroidAdapter() = runBlocking<Unit> {
        val scenario=ActivityScenario.launch(MainActivity::class.java)
        try {
            var focused=false
            withTimeout(120000) {
                while(!focused) {scenario.onActivity {focused=it.hasWindowFocus()};if(!focused)delay(100)}
            }
            scenario.onActivity { activity ->
                SensitiveClipboard.copy(activity,"fixture","SYNTHETIC clipboard")
                val clipboard=activity.getSystemService(ClipboardManager::class.java)
                assertTrue(clipboard.primaryClipDescription!!.extras!!.getBoolean(ClipDescription.EXTRA_IS_SENSITIVE))
                clipboard.clearPrimaryClip()
            }
        } finally {scenario.close()}
    }
}
