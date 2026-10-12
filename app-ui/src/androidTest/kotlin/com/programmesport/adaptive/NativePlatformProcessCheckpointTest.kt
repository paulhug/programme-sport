package com.programmesport.adaptive

import android.content.Intent
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.programmesport.*
import java.io.File
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** Host interrupts WRITE while Application, Activity, SQLCipher and foreground service are alive. */
@RunWith(AndroidJUnit4::class)
class NativePlatformProcessCheckpointTest {
    @Test fun realApplicationAfterHostForceStop() = runBlocking {
        val args=InstrumentationRegistry.getArguments()
        check(args.getString("nativePlatformFixture")=="true")
        val phase=args.getString("durabilityPhase") ?: error("HOST_PHASE_REQUIRED")
        val app=InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as SportApplication
        check(app.packageName=="com.programmesport.adaptive.debug")
        val marker=File(app.noBackupFilesDir,"native-durability-disposable")
        check(marker.exists() || !app.getDatabasePath(EncryptedDatabase.NAME).exists()) {"EXISTING_USER_DATABASE_REFUSED"}
        marker.writeText("fixture-only")
        if(phase=="write") {
            app.repo.reset()
            val turn=AssistantTurn("platform-process-turn","platform-process-thread",1000,"SYNTHETIC question","SYNTHETIC answer","fixture",
                selectedContext=AssistantContextSelection("period",from=0,until=1000),healthContextUsed=false)
            app.repo.commitAssistantTurn(app.repo.beginAssistantCommit(turn.conversation),turn)
            val clock=AndroidSessionClock(app).now()
            val plan=ContentPack.load().templates.first {it.id=="foundation"}
            val session=SessionReducer.start("platform-process-session",plan,clock.wall,clock)
            app.repo.start(session,Decision("platform-process-decision",clock.wall,plan.id,emptyList()))
            val scenario=ActivityScenario.launch(MainActivity::class.java)
            scenario.onActivity {
                ViewModelProvider(it)[AppModel::class.java].assistantDraft="SYNTHETIC_PRIVATE_MARKER volatile draft"
                assertTrue(app.activeSession.startFromVisibleUi(session.id))
            }
            withTimeout(120000) {while(!app.activeSession.runtime.diagnostics.serviceAlive)delay(100)}
            // Pause/resume is covered independently. This checkpoint kills a live foreground owner.
            withTimeout(120000) {while(!app.activeSession.runtime.diagnostics.serviceAlive || app.activeSession.backgroundState.value!=SessionBackgroundState.RUNNING)delay(100)}
            @Suppress("DEPRECATION")
            val services=app.getSystemService(android.app.ActivityManager::class.java).getRunningServices(20)
            assertTrue(services.single {it.service.className==ActiveSessionService::class.java.name}.foreground)
            val origin=GeoPoint(44.66,6.77)
            val end=RouteMath.destination(origin,400.0,90.0)
            val route=RunningRoute("platform-process-route","SYNTHETIC",origin,listOf(origin,end),400.0,null,null,mode=RunMode.TRAIL,computedAt=1,closed=false,shape=RouteShape.ORDERED)
            val box=OfflineMapGeometry.area(route,250)
            val feature=OfflineMapFeature("synthetic-process-road",OfflineMapLayer.ROADS,"LineString",listOf(listOf(origin,end)),box)
            val offline=OfflineMapFiles.open(app)
            val page=offline.writePage(route.id,OfflineMapLayer.ROADS,OfflineMapPage(listOf(feature)))
            offline.publish(OfflineMapManifest(route=route,bounds=box,marginM=250,pages=listOf(page),layerCounts=OfflineMapLayer.entries.associateWith {if(it==OfflineMapLayer.ROADS)1 else 0},downloadedAt=1,storedBytes=page.bytes.toLong()))
            offline.writePage("platform-process-partial",OfflineMapLayer.ROADS,OfflineMapPage(listOf(feature)))
            File(app.filesDir,"native-platform-checkpoint-ready.json").writeText("{\"pid\":${android.os.Process.myPid()},\"committed_rows\":${app.repo.backup().entries.size}}")
            awaitCancellation() // no scenario.close / repository close / service cleanup before host kill
        }
        check(phase=="read")
        assertFalse(app.activeSession.runtime.diagnostics.serviceAlive)
        @Suppress("DEPRECATION")
        val servicesAfterKill=app.getSystemService(android.app.ActivityManager::class.java).getRunningServices(20)
        assertFalse(servicesAfterKill.any {it.service.className==ActiveSessionService::class.java.name})
        val offline=OfflineMapFiles.open(app)
        val restoredPackage=offline.manifest("platform-process-route")!!
        assertEquals("synthetic-process-road",offline.viewport(restoredPackage,restoredPackage.bounds).features.single().id)
        assertNull(offline.manifest("platform-process-partial"))
        val restoredTurn=app.repo.conversation("platform-process-thread").single()
        assertEquals("platform-process-turn",restoredTurn.id)
        assertEquals(AssistantContextSelection("period",from=0,until=1000),restoredTurn.selectedContext)
        assertEquals(false,restoredTurn.healthContextUsed)
        assertEquals(Stage.WARMUP,app.repo.activeSession()!!.stage) // foundation starts with its real warmup
        assertTrue(app.repo.activeSession()!!.actual.isEmpty()) // no automatic validation
        val scenario=ActivityScenario.launch(MainActivity::class.java)
        try {
            scenario.onActivity {assertEquals("",ViewModelProvider(it)[AppModel::class.java].assistantDraft)}
            val owner=app.activeSession.runtime.attach()
            withTimeout(120000) {while(app.activeSession.runtime.state.value.status!=ActiveSessionStatus.ACTIVE ||
                app.activeSession.runtime.diagnostics.clockOrigin=="unobserved")delay(100)}
            assertEquals("platform-process-session",app.activeSession.runtime.state.value.session!!.id)
            assertEquals("monotonic",app.activeSession.runtime.diagnostics.clockOrigin)
            val duration=app.activeSession.runtime.duration(app.repo.activeSession()!!)
            assertNull(duration.issue);assertNotNull(duration.exactMillis)
            app.activeSession.runtime.detach(owner)
        } finally {
            scenario.close();app.activeSession.runtime.release()
            app.stopService(Intent(app,ActiveSessionService::class.java));app.repo.reset();OfflineMapFiles.purge(app)
        }
    }
}
