package com.programmesport.adaptive

import android.content.*
import androidx.activity.compose.setContent
import androidx.compose.runtime.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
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

    /** Must run on the disposable debug UID. This exercises JNI/Keystore and the actual
     * projection reader; a host pass or compilation does not count as this result. */
    @Test fun nativeCipherHealthSummaryPagesDenseYearsAndDrillsToOriginal()=runBlocking {
        val data=com.programmesport.healtharchive.HealthDataFiles.open(app)
        check(data.bounds()==null) {"NONEMPTY_HEALTH_FIXTURE_REFUSED"}
        try {
        val spec=SamsungImportChoice("2026-10-01","2026-10-02","UTC",listOf("RECORD:HEART_RATE")).tasks().single().spec
        val task=com.programmesport.healtharchive.HealthImportTask("synthetic-summary",spec)
        var run=data.begin(kotlinx.serialization.json.JsonObject(emptyMap()),listOf(task))
        val start=java.time.Instant.parse("2014-01-01T00:00:00Z")
        for(page in 0 until 81) {
            val records=(page*250 until minOf((page+1)*250,20160)).map {id->
                com.programmesport.healtharchive.RawHealthRecord(com.programmesport.healtharchive.RecordKey("samsung_direct","HeartRateType","SYNTHETIC-$id"),
                    com.programmesport.healtharchive.MeasureTime(start.plusSeconds(id.toLong()).toString()),
                    com.programmesport.healtharchive.Provenance("test.synthetic",sdkVersion="SYNTHETIC"),"2026-10-01T00:00:00Z",
                    kotlinx.serialization.json.buildJsonObject {put("HEART_RATE",kotlinx.serialization.json.buildJsonObject {
                        put("value",kotlinx.serialization.json.JsonPrimitive(100));put("unit",kotlinx.serialization.json.JsonPrimitive("bpm"))})})
            }
            val before=run.tasks.single().cursor ?: com.programmesport.healtharchive.ArchiveCursor("synthetic-summary",run.id,null)
            val end=page==80
            run=data.append(run.id,"synthetic-summary",com.programmesport.healtharchive.ArchiveBatch(before,
                before.copy(page=before.page+1,token=if(end)null else "SYNTHETIC-${page+1}",complete=end),records,requestContext=spec))
        }
        data.confirm(run.id,true)
        val range=com.programmesport.healtharchive.HealthMetricRange(start,java.time.Instant.parse("2026-10-02T00:00:00Z"))
        val began=android.os.SystemClock.elapsedRealtimeNanos()
        val result=readHealthSummary(data,range,java.time.ZoneId.of("UTC"),HealthSummaryResolution.YEAR)
        val duration=(android.os.SystemClock.elapsedRealtimeNanos()-began)/1_000_000
        assertFalse(result.limited);assertEquals(20160L,result.recordsScanned)
        assertEquals(20160L,result.buckets.single().count)
        val original=data.source(result.buckets.single().latest.revision)!!
        assertEquals(start.plusSeconds(20159),java.time.Instant.parse(original.raw.time.start))
        val metrics=org.json.JSONObject().put("level","native Android SQLCipher/Keystore fixture").put("records",result.recordsScanned)
            .put("buckets",result.buckets.size).put("duration_ms",duration).put("pss_kb",InferenceProcessProbes.memoryInfo()?.totalPss ?: org.json.JSONObject.NULL)
        java.io.File(app.filesDir,"native-health-summary-metrics.json").writeText(metrics.toString(2)) // synthetic costs only
        } finally {data.clear(true)} // only records created after the empty disposable-store check
    }

    @Test fun all201ExerciseSheetsLoadFromTheInstalledApplicationResources() {
        val full = com.programmesport.visual.guide.Guides.IDS.toSet()
        val essential = com.programmesport.experience.pedagogy.EssentialGuides
        assertEquals(196, essential.IDS.size)
        assertEquals(ContentPack.load().exercises.map { it.id }.toSet(), full + essential.IDS)
        assertEquals(5, full.size)
        assertTrue(full.intersect(essential.IDS.toSet()).isEmpty())
        essential.IDS.forEach { assertEquals(it, essential.of(it)!!.exerciseId) }
        full.forEach { assertNotNull(com.programmesport.visual.guide.Guides.of(it)) }
    }

    @Test fun nativeMapMovesBetweenPlannerAndOutingWithoutRecreationOrCameraLoss() = runBlocking {
        val scenario = ActivityScenario.launch(MainActivity::class.java)
        val created = NativeMapDiagnostics.created.get()
        val destroyed = NativeMapDiagnostics.destroyed.get()
        var outing by mutableStateOf(false)
        val appliedOuting = java.util.concurrent.atomic.AtomicBoolean(false)
        val origin = GeoPoint(45.0, 6.0, 1000.0)
        val route = RunningRoute("native-map-fixture", "SYNTHETIC native map", origin,
            listOf(origin, origin.copy(lat=45.01, elevation=1020.0)), 1110.0, null, null,
            mode=RunMode.TRAIL, computedAt=1, imported=true, closed=false)
        val scene = com.programmesport.experience.outdoor.OutdoorOuting.scene(
            com.programmesport.experience.outdoor.OutdoorInputs(route))
        var original: org.maplibre.android.maps.MapView? = null
        val map = java.util.concurrent.atomic.AtomicReference<org.maplibre.android.maps.MapLibreMap>()
        fun find(view: android.view.View): org.maplibre.android.maps.MapView? {
            if (view is org.maplibre.android.maps.MapView) return view
            if (view is android.view.ViewGroup) for (i in 0 until view.childCount) find(view.getChildAt(i))?.let { return it }
            return null
        }
        fun await(condition: () -> Boolean) {
            val end = android.os.SystemClock.elapsedRealtime() + 120_000
            while (!condition()) {
                check(android.os.SystemClock.elapsedRealtime() < end) { "NATIVE_MAP_TIMEOUT" }
                Thread.sleep(100)
            }
        }
        try {
            scenario.onActivity { activity ->
                check(nativeMapSupported(activity)) { "NATIVE_MAP_REQUIRED_NO_FALLBACK" }
                activity.setContent {
                    MaterialTheme {
                        val retained = rememberRetainedOutdoorMap { modifier, compact ->
                            NativeRouteMap(origin, route, null, false, modifier=modifier, compact=compact)
                        }
                        if (outing) OutdoorOuting2027(scene, { outing=false }, { outing=false }) { retained(it, true) }
                        else Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) { retained(Modifier.fillMaxWidth(), false) }
                        SideEffect { appliedOuting.set(outing) }
                    }
                }
            }
            await {
                scenario.onActivity { a ->
                    find(a.window.decorView)?.let { v -> original=v;v.getMapAsync { map.set(it) } }
                }
                map.get() != null
            }
            // Wait for the actual local style; a cold JNI start has no fixed duration.
            val styleReady=java.util.concurrent.atomic.AtomicBoolean(false)
            scenario.onActivity { map.get().getStyle { styleReady.set(true) } }
            await { styleReady.get() }
            InstrumentationRegistry.getInstrumentation().waitForIdleSync()
            scenario.onActivity { map.get().moveCamera(org.maplibre.android.camera.CameraUpdateFactory.newLatLngZoom(
                org.maplibre.android.geometry.LatLng(45.2, 6.2), 12.25)) }
            repeat(6) { n ->
                scenario.onActivity { outing = n % 2 == 0 }
                await {
                    var matched=false
                    scenario.onActivity { a -> matched=find(a.window.decorView) === original &&
                        kotlin.math.abs(map.get().cameraPosition.zoom-12.25)<1e-6 }
                    matched && appliedOuting.get() == (n % 2 == 0)
                }
                // Ensure a layout has been processed, rather than inspecting the old frame.
                InstrumentationRegistry.getInstrumentation().waitForIdleSync()
                Thread.sleep(300)
                scenario.onActivity { a ->
                    assertSame(original, find(a.window.decorView))
                    assertEquals(12.25, map.get().cameraPosition.zoom, 1e-6)
                    assertEquals(45.2, map.get().cameraPosition.target!!.latitude, 1e-6)
                    assertEquals(6.2, map.get().cameraPosition.target!!.longitude, 1e-6)
                }
                assertEquals(created+1, NativeMapDiagnostics.created.get())
                assertEquals(destroyed, NativeMapDiagnostics.destroyed.get())
                assertFalse(GuardedMapResources.online.get())
            }
        } finally { scenario.close() }
        assertEquals(destroyed+1, NativeMapDiagnostics.destroyed.get())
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
