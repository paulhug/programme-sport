package com.programmesport.adaptive

import android.content.*
import androidx.activity.compose.setContent
import androidx.compose.runtime.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import android.os.Bundle
import android.os.Parcel
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.programmesport.*
import com.programmesport.adaptive.bench.*
import java.io.File
import kotlinx.coroutines.*
import kotlinx.serialization.encodeToString
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith

/** Real Activity/Application/service. Only a fresh disposable debug installation is accepted. */
@RunWith(AndroidJUnit4::class)
class NativePlatformDurabilityTest {
    private var fixtureMethod: String? = null
    @get:Rule(order = 0) val fixtureSelection = org.junit.rules.TestRule { base, description ->
        fixtureMethod = description.methodName
        base
    }
    private val composeClock=androidx.compose.ui.test.junit4.createEmptyComposeRule()
    @get:Rule val mapLaunchClock=org.junit.rules.TestRule { base,description ->
        if(description.methodName in setOf("nativeMapMovesBetweenPlannerAndOutingWithoutRecreationOrCameraLoss",
            "nativeRasterRequestsDoNotBlockCameraAndResumeAfterConsentCancellation",
            "nativeMapRendersLatestInjectedAndroidFixAfterInterruptedCameraAndLifecycle"))
            composeClock.apply(base,description) else base
    }
    private lateinit var app: SportApplication
    private val fixtureAdmission = NativeFixtureAdmission()
    @Before fun setup() = runBlocking {
        val instrumentation=InstrumentationRegistry.getInstrumentation()
        app=instrumentation.targetContext.applicationContext as SportApplication
        fixtureAdmission.verify {
            check(InstrumentationRegistry.getArguments().getString("nativePlatformFixture")=="true") { "EXPLICIT_DISPOSABLE_INSTALL_REQUIRED" }
            if (app.packageName == D20FixturePolicy.APP) {
                check(D20FixtureScenarios.kind(NativePlatformDurabilityTest::class.java.name,
                    fixtureMethod.orEmpty(), InstrumentationRegistry.getArguments().getString("nativeD20DataFixture") == "true")
                    == D20FixtureScenarios.Kind.BACKUP) { "D20_PLATFORM_SCENARIO_NOT_ADMITTED" }
                requireNativeD20Fixture()
            } else {
                requireExistingNativeDebugFixture(app.packageName,
                    android.os.Build.HARDWARE in setOf("ranchu", "goldfish"),
                    app.getSystemService(android.os.UserManager::class.java).isSystemUser,
                    File(app.noBackupFilesDir,"native-durability-disposable"))
            }
        }
        NativePlatformEvidence.phase(NativePlatformEvidence.Phase.FIXTURE_RESET_REQUESTED)
        app.repo.reset()
        NativePlatformEvidence.phase(NativePlatformEvidence.Phase.FIXTURE_READY)
    }
    @After fun cleanup() = runBlocking {
        if(fixtureAdmission.admitted && ::app.isInitialized) {
            app.activeSession.runtime.release()
            app.stopService(Intent(app,ActiveSessionService::class.java))
            app.repo.reset(); OfflineMapFiles.purge(app)
        }
    }

    @Test fun isolatedInferenceServiceReportsMissingWeightsAndRebindsAfterRealProcessDeath()=runBlocking {
        check(!assistantModelInstalled(app,assistantSelectedCard(app))) {"MODEL_FIXTURE_MUST_BE_EMPTY"}
        val integrity=File(app.cacheDir,"SYNTHETIC_NATIVE_MODEL_INTEGRITY").apply {mkdirs()}
        try {
            val bytes="SYNTHETIC non-model payload".toByteArray()
            val digest=AssistantGateway.digest(bytes)
            val target=File(integrity,"$digest.bin").apply {writeBytes(ByteArray(bytes.size))}
            val source=File(integrity,"candidate.part").apply {writeBytes(bytes)}
            val receipt=File(integrity,"candidate.receipt").apply {writeText("$digest:${bytes.size}:${target.lastModified()}")}
            assertFalse(verifyModelWithReceipt(target,bytes.size.toLong(),digest,receipt))
            adoptModelPayload(target,source,bytes.size.toLong(),digest,receipt)
            assertArrayEquals(bytes,target.readBytes())
            assertFalse(source.exists())
            receipt.delete() // durable payload, missing receipt after interruption
            assertTrue(verifyModelWithReceipt(target,bytes.size.toLong(),digest,receipt))
            assertEquals(verifiedModelReceipt(digest,bytes.size.toLong(),target),receipt.readText())
            val currentReceipt=receipt.readText()
            receipt.writeText("${"a".repeat(64)}:${bytes.size}:0:sha256-v2")
            val newerIdentity=receipt.readText()
            assertFalse(verifyModelWithReceipt(target,bytes.size.toLong(),digest,receipt))
            assertEquals(newerIdentity,receipt.readText())
            receipt.writeText(currentReceipt)
        } finally {integrity.deleteRecursively()}
        val lost=java.util.concurrent.atomic.AtomicBoolean(false)
        val client=RemoteInferenceClient(app,bindTimeoutMs=60_000) { if(it==AssistantFallbackReason.ENGINE_PROCESS_LOST)lost.set(true) }
        suspend fun absent() {
            val failure=runCatching {withTimeout(90_000) {
                client.prepare(ChatConversation("SYNTHETIC_NATIVE_IPC","",emptyList(),0),InferenceBudgets.PRUDENT,"cpu",32,
                    InferenceModelIdentity(assistantSelectedCard(app).id,"SYNTHETIC_ABSENT_FILE"))
            }}.exceptionOrNull()
            assertEquals(AssistantFallbackReason.MODEL_NOT_INSTALLED,(failure as? LocalInferenceUnavailable)?.reason)
        }
        fun process()=app.getSystemService(android.app.ActivityManager::class.java).runningAppProcesses
            .firstOrNull {it.processName==app.packageName+":inference"}?.pid
        try {
            absent()
            val first=checkNotNull(process()) {"SEPARATE_PROCESS_REQUIRED"}
            assertNotEquals(android.os.Process.myPid(),first)
            android.os.Process.killProcess(first) // disposable debug UID only; never the UI process
            withTimeout(90_000) {while(!lost.get())delay(100)}
            absent()
            val second=checkNotNull(process())
            assertNotEquals(first,second)
            assertNotEquals(android.os.Process.myPid(),second)
        } finally {client.release()}
        // No weights, Engine.initialize or inference claimed by this IPC/death test.
    }

    @Test fun embeddedLiteRtJniIsCallableWithoutAWeightOrAnInferenceClaim() {
        com.google.ai.edge.litertlm.Engine.setNativeMinLogSeverity(com.google.ai.edge.litertlm.LogSeverity.ERROR)
    }

    @Test fun nativeRasterRequestsDoNotBlockCameraAndResumeAfterConsentCancellation()=runBlocking {
        InstrumentationRegistry.getInstrumentation().runOnMainSync {check(nativeMapSupported(app))}
        val standard=org.maplibre.android.MapLibre.getModuleProvider()
        val held=CompletableDeferred<Unit>()
        val requested=java.util.concurrent.atomic.AtomicInteger()
        val siblingRequested=java.util.concurrent.atomic.AtomicInteger()
        val png=android.graphics.Bitmap.createBitmap(256,256,android.graphics.Bitmap.Config.ARGB_8888).let {bitmap->
            try {bitmap.eraseColor(android.graphics.Color.RED);java.io.ByteArrayOutputStream().use {out->bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,out);out.toByteArray()}}
            finally {bitmap.recycle()}
        }
        org.maplibre.android.MapLibre.setModuleProvider(object:org.maplibre.android.ModuleProvider by standard {
            override fun createHttpRequest():org.maplibre.android.http.HttpRequest=GuardedTileRequest(fetch={url,_,_->
                if(url.startsWith("https://tile.openstreetmap.org/"))siblingRequested.incrementAndGet()
                requested.incrementAndGet();held.await()
                MapTileResponse(200,png,etag="SYNTHETIC",cacheControl="max-age=3600")
            })
        })
        val scenario=NativeMapScene(composeClock)
        val map=java.util.concurrent.atomic.AtomicReference<org.maplibre.android.maps.MapLibreMap>()
        var center by mutableStateOf(GeoPoint(45.0,6.0))
        var cameraRequest by mutableLongStateOf(0L)
        var online by mutableStateOf(true)
        var sibling by mutableStateOf(false)
        fun find(view:android.view.View):org.maplibre.android.maps.MapView? {
            if(view is org.maplibre.android.maps.MapView)return view
            if(view is android.view.ViewGroup)for(i in 0 until view.childCount)find(view.getChildAt(i))?.let {return it}
            return null
        }
        fun await(condition:()->Boolean) {
            val end=android.os.SystemClock.elapsedRealtime()+120_000
            while(!condition()) {check(android.os.SystemClock.elapsedRealtime()<end) {"NATIVE_RASTER_TIMEOUT"};composeClock.mainClock.advanceTimeByFrame();Thread.sleep(100)}
        }
        try {
            scenario.onActivity {activity->activity.setContent {MaterialTheme {
                Box(Modifier.fillMaxSize()) {
                    key("active-raster") {MapLibreRouteRenderer(center,14.0,listOf(MapLayer.IGN),online,null,emptyList(),false,
                        null,null,false,null,null,null,{_,_->},{},null,{},Modifier.fillMaxSize(),cameraRequest=cameraRequest)}
                    if(sibling)key("retiring-raster") {
                        // IGN can legitimately occupy all six held permits. Use the separate
                        // OSM budget to witness an executing sibling request before disposing it.
                        MapLibreRouteRenderer(center,14.0,listOf(MapLayer.OSM),true,null,emptyList(),false,
                            null,null,false,null,null,null,{_,_->},{},null,{},Modifier.size(96.dp))
                    }
                }
            }}}
            await {scenario.onActivity {a->find(a.window.decorView)?.getMapAsync {map.set(it)}};map.get()!=null && requested.get()>0}
            NativePlatformEvidence.phase(NativePlatformEvidence.Phase.RASTER_FIRST_REQUEST)
            val created=NativeMapDiagnostics.created.get()
            val destroyed=NativeMapDiagnostics.destroyed.get()
            scenario.onActivity {sibling=true}
            await {NativeMapDiagnostics.created.get()>created && GuardedMapResources.activeViews==2 && siblingRequested.get()>0}
            scenario.onActivity {sibling=false}
            await {NativeMapDiagnostics.destroyed.get()>destroyed && GuardedMapResources.activeViews==1}
            assertTrue("Active view retains its own consent",GuardedMapResources.online.get())
            assertTrue("Active view keeps its pending raster resources",GuardedMapResources.activeRequests>0)
            val moved=GeoPoint(45.01,6.01)
            scenario.onActivity {center=moved}
            await {
                var matched=false
                scenario.onActivity {map.get().cameraPosition.target?.let {matched=RouteMath.distance(moved,GeoPoint(it.latitude,it.longitude))<1}}
                matched
            }
            NativePlatformEvidence.phase(NativePlatformEvidence.Phase.RASTER_CAMERA_MOVED)
            // The UI target stays identical while the native camera is moved away.
            // An explicit recenter must interrupt that animation without a new GPS fix.
            scenario.onActivity {map.get().easeCamera(org.maplibre.android.camera.CameraUpdateFactory.newLatLng(
                org.maplibre.android.geometry.LatLng(45.03,6.03)),3_000)}
            await {
                var away=false
                scenario.onActivity {map.get().cameraPosition.target?.let {away=RouteMath.distance(moved,GeoPoint(it.latitude,it.longitude))>100}}
                away
            }
            scenario.onActivity {cameraRequest++}
            await {
                var recentered=false
                scenario.onActivity {map.get().cameraPosition.target?.let {recentered=RouteMath.distance(moved,GeoPoint(it.latitude,it.longitude))<1}}
                recentered
            }
            assertFalse(held.isCompleted) // camera advanced while actual SDK resource requests were held
            scenario.moveToState(androidx.lifecycle.Lifecycle.State.CREATED)
            await {GuardedMapResources.activeRequests==0 && !GuardedMapResources.online.get()}
            val beforeResume=requested.get()
            scenario.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED)
            await {requested.get()>beforeResume && GuardedMapResources.activeViews==1}
            scenario.onActivity {online=false}
            await {GuardedMapResources.activeRequests==0 && !GuardedMapResources.online.get()}
            NativePlatformEvidence.phase(NativePlatformEvidence.Phase.RASTER_NETWORK_REVOKED)
            held.complete(Unit)
            val before=requested.get()
            scenario.onActivity {online=true}
            NativePlatformEvidence.phase(NativePlatformEvidence.Phase.RASTER_NETWORK_REENABLED)
            await {requested.get()>before}
            NativePlatformEvidence.phase(NativePlatformEvidence.Phase.RASTER_REQUEST_RESUMED)
            val snapshot=java.util.concurrent.atomic.AtomicReference<android.graphics.Bitmap>()
            var pixelsVisible=false
            await {
                snapshot.getAndSet(null)?.let {bitmap->
                    try {
                        for(y in 0 until bitmap.height step 16)for(x in 0 until bitmap.width step 16) {
                            val pixel=bitmap.getPixel(x,y)
                            if(android.graphics.Color.red(pixel)>180 && android.graphics.Color.green(pixel)<120 && android.graphics.Color.blue(pixel)<120)pixelsVisible=true
                        }
                    } finally {bitmap.recycle()}
                }
                if(!pixelsVisible)scenario.onActivity {map.get().snapshot {snapshot.set(it)}}
                pixelsVisible
            }
            NativePlatformEvidence.phase(NativePlatformEvidence.Phase.RASTER_PIXELS_VISIBLE)
        } finally {
            scenario.close();GuardedMapResources.revokeAll()
            org.maplibre.android.MapLibre.setModuleProvider(standard)
        }
        // Synthetic responses through production GuardedTileRequest and real SDK/JNI rendering.
        // No IGN server, real network, cache-hit rate or GPU performance claim.
    }

    // SDK 13.6.1 FeatureIndex/convertGeometry returns integer tile geometry (extent 8192),
    // not the original GeoJSON doubles. At this fixture's zoom >=14 the quantization is
    // below 25 cm. Still require an actual rendered hit at the exact projected fix pixel.
    private fun queriedMarkerMatches(expected:GeoPoint,geometry:org.maplibre.geojson.Point?) =
        geometry!=null && RouteMath.distance(expected,GeoPoint(geometry.latitude(),geometry.longitude()))<=0.25

    @Test fun nativeQueriedMarkerRejectsAnotherFixButAllowsSdkTileQuantization() {
        val point=GeoPoint(45.0,6.0)
        fun tiled(zoom:Int):org.maplibre.geojson.Point {
            val size=8192.0*Math.pow(2.0,zoom.toDouble())
            val x=kotlin.math.floor((point.lon+180.0)/360.0*size+0.5)
            val y=kotlin.math.floor((1.0-kotlin.math.asinh(kotlin.math.tan(Math.toRadians(point.lat)))/Math.PI)/2.0*size+0.5)
            return org.maplibre.geojson.Point.fromLngLat(x*360.0/size-180.0,
                Math.toDegrees(kotlin.math.atan(kotlin.math.sinh(Math.PI*(1.0-2.0*y/size)))))
        }
        val rounded=tiled(14)
        assertFalse(kotlin.math.abs(rounded.latitude()-point.lat)<1e-7 && kotlin.math.abs(rounded.longitude()-point.lon)<1e-7)
        for(zoom in 14..18)assertTrue(queriedMarkerMatches(point,tiled(zoom)))
        assertFalse(queriedMarkerMatches(point,null))
        // 33 cm is already too far, although it is well inside the synthetic GPS accuracy
        // and can fall inside the same six-pixel circle. A nearby wrong fix must fail too.
        assertFalse(queriedMarkerMatches(point,org.maplibre.geojson.Point.fromLngLat(point.lon,point.lat+0.000003)))
        assertFalse(queriedMarkerMatches(point,org.maplibre.geojson.Point.fromLngLat(point.lon,point.lat+0.001)))
    }

    @Test fun nativeMapRendersLatestInjectedAndroidFixAfterInterruptedCameraAndLifecycle()=runBlocking {
        check(android.os.Build.HARDWARE in setOf("ranchu","goldfish")) {"INJECTED_LOCATION_REQUIRES_DISPOSABLE_EMULATOR"}
        val automation=InstrumentationRegistry.getInstrumentation().uiAutomation
        fun shell(command:String) {
            android.os.ParcelFileDescriptor.AutoCloseInputStream(automation.executeShellCommand(command)).use {it.readBytes()}
        }
        automation.grantRuntimePermission(app.packageName,android.Manifest.permission.ACCESS_COARSE_LOCATION)
        automation.grantRuntimePermission(app.packageName,android.Manifest.permission.ACCESS_FINE_LOCATION)
        shell("appops set ${app.packageName} android:mock_location allow")
        val manager=app.getSystemService(android.location.LocationManager::class.java)
        val wasEnabled=manager.isLocationEnabled
        if(!wasEnabled)shell("cmd location set-location-enabled true")
        // The production controller uses fused/current plus continuous GPS/network.
        // All available test providers share the same synthetic observation: an unrelated
        // fused sample must not compete with the GPS observation this fixture inspects.
        val testProviders=listOf(android.location.LocationManager.FUSED_PROVIDER,
            android.location.LocationManager.GPS_PROVIDER,android.location.LocationManager.NETWORK_PROVIDER)
        @Suppress("DEPRECATION")
        for(provider in testProviders) {
            manager.addTestProvider(provider,false,false,false,false,false,false,false,
                android.location.Criteria.POWER_LOW,android.location.Criteria.ACCURACY_FINE)
            manager.setTestProviderEnabled(provider,true)
        }
        val controller=OutdoorLocationController(app)
        fun inject(p:GeoPoint) {
            testProviders.forEach { provider ->
                manager.setTestProviderLocation(provider,android.location.Location(provider).apply {
                    latitude=p.lat;longitude=p.lon;accuracy=4f;time=System.currentTimeMillis();elapsedRealtimeNanos=android.os.SystemClock.elapsedRealtimeNanos()
                })
            }
        }
        val scenario=NativeMapScene(composeClock)
        val point=GeoPoint(45.0,6.0)
        val route=RunningRoute("native-position-fixture","SYNTHETIC",point,listOf(point,point.copy(lat=45.001)),100.0,null,null,
            mode=RunMode.TRAIL,computedAt=1,closed=false,waypoints=listOf(RouteWaypoint("synthetic-stop","SYNTHETIC stop",point)))
        val map=java.util.concurrent.atomic.AtomicReference<org.maplibre.android.maps.MapLibreMap>()
        val renderedFrames=java.util.concurrent.atomic.AtomicInteger()
        var observedView:org.maplibre.android.maps.MapView?=null
        fun find(view:android.view.View):org.maplibre.android.maps.MapView? {
            if(view is org.maplibre.android.maps.MapView)return view
            if(view is android.view.ViewGroup)for(i in 0 until view.childCount)find(view.getChildAt(i))?.let {return it}
            return null
        }
        fun await(condition:()->Boolean) {
            val end=android.os.SystemClock.elapsedRealtime()+120_000
            while(!condition()) {check(android.os.SystemClock.elapsedRealtime()<end) {"NATIVE_POSITION_TIMEOUT"};composeClock.mainClock.advanceTimeByFrame();Thread.sleep(100)}
        }
        var previousMarkerPrecision:String?=null
        fun at(p:GeoPoint):Boolean {
            var matches=false
            var markerPrecision:String?=null
            scenario.onActivity {
                val m=map.get() ?: return@onActivity
                val target=m.cameraPosition.target ?: return@onActivity
                val pixel=m.projection.toScreenLocation(org.maplibre.android.geometry.LatLng(p.lat,p.lon))
                val back=m.projection.fromScreenLocation(pixel)
                val queried=m.queryRenderedFeatures(pixel,"live-position-dot")
                val marker=queried.any {queriedMarkerMatches(p,it.geometry() as? org.maplibre.geojson.Point)}
                val exact=queried.any {feature ->
                    val geometry=feature.geometry() as? org.maplibre.geojson.Point
                    geometry!=null && kotlin.math.abs(geometry.latitude()-p.lat)<1e-7 && kotlin.math.abs(geometry.longitude()-p.lon)<1e-7
                }
                val preciseZoom=m.cameraPosition.zoom>=14.0
                markerPrecision=listOf(queried.isNotEmpty(),exact,marker).joinToString("") {if(it) "1" else "0"}
                matches=preciseZoom && kotlin.math.abs(target.latitude-p.lat)<1e-7 && kotlin.math.abs(target.longitude-p.lon)<1e-7 &&
                    RouteMath.distance(p,GeoPoint(back.latitude,back.longitude))<1 && marker
            }
            markerPrecision?.let {flags->if(flags!=previousMarkerPrecision) {
                previousMarkerPrecision=flags
                InstrumentationRegistry.getInstrumentation().sendStatus(0,Bundle().apply {putString("native_marker_precision",flags)})
            }}
            return matches
        }
        try {
            scenario.onActivity {activity ->
                check(nativeMapSupported(activity)) {"NATIVE_MAP_NO_FALLBACK"}
                controller.setSession(true,true)
                activity.setContent {
                    val state by controller.state.collectAsState()
                    MaterialTheme {NativeRouteMap(point,route,null,false,
                        location=state,locationEnabled=true,modifier=Modifier.fillMaxSize(),compact=true)}
                }
                inject(point)
            }
            await {
                scenario.onActivity {a->find(a.window.decorView)?.let {view->
                    if(view!==observedView) {
                        observedView=view
                        view.addOnDidFinishRenderingFrameListener {_,_,_->renderedFrames.incrementAndGet()}
                        view.getMapAsync {map.set(it)}
                    }
                }}
                map.get()!=null && renderedFrames.get()>0
            }
            NativePlatformEvidence.phase(NativePlatformEvidence.Phase.MAP_FIRST_FRAME)
            // Publish a fresh sample after renderer startup, through LocationManager.
            delay(2_500)
            scenario.onActivity {inject(point)}
            await {controller.state.value.fix?.point==point}
            NativePlatformEvidence.phase(NativePlatformEvidence.Phase.MAP_FIRST_FIX)
            await {at(point)}
            NativePlatformEvidence.phase(NativePlatformEvidence.Phase.MAP_FIRST_POSITION)
            scenario.onActivity {map.get().easeCamera(org.maplibre.android.camera.CameraUpdateFactory.newLatLng(
                org.maplibre.android.geometry.LatLng(45.02,6.02)),3_000)}
            repeat(5) {i->scenario.onActivity {inject(point.copy(lat=45.0+(i+1)*.001))};delay(50)}
            val latest=point.copy(lat=45.005)
            // Android filters continuous deliveries at the production request's 2 s cadence.
            // A burst's final sample is not guaranteed to be delivered. Publish a new current
            // sample after that interval; never bypass the real controller or fake its clock.
            delay(2_500)
            scenario.onActivity {inject(latest)}
            await {controller.state.value.fix?.point==latest}
            NativePlatformEvidence.phase(NativePlatformEvidence.Phase.MAP_UPDATED_FIX)
            await {at(latest)}
            NativePlatformEvidence.phase(NativePlatformEvidence.Phase.MAP_UPDATED_POSITION)
            scenario.moveToState(androidx.lifecycle.Lifecycle.State.CREATED)
            scenario.onActivity {controller.setSession(true,false);assertNull(controller.state.value.fix)}
            val resumed=point.copy(lat=45.006)
            val beforeResume=renderedFrames.get()
            scenario.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED)
            scenario.onActivity {controller.setSession(true,true)}
            await {renderedFrames.get()>beforeResume}
            NativePlatformEvidence.phase(NativePlatformEvidence.Phase.MAP_RESUME_FRAME)
            delay(2_500)
            scenario.onActivity {inject(resumed)}
            await {controller.state.value.fix?.point==resumed}
            NativePlatformEvidence.phase(NativePlatformEvidence.Phase.MAP_RESUMED_FIX)
            await {at(resumed)}
            NativePlatformEvidence.phase(NativePlatformEvidence.Phase.MAP_RESUMED_POSITION)
            scenario.onActivity {assertNotNull(map.get().style!!.getImage("local-label-0"))}
            val rendered=java.util.concurrent.atomic.AtomicReference<android.graphics.Bitmap>()
            scenario.onActivity {map.get().snapshot {rendered.set(it)}}
            await {rendered.get()!=null}
            val bitmap=rendered.get()
            try {
                val colours=mutableSetOf<Int>()
                for(y in 0 until bitmap.height step 8)for(x in 0 until bitmap.width step 8)colours+=bitmap.getPixel(x,y)
                assertTrue("Actual native snapshot must contain rendered features",colours.size>1)
            } finally {bitmap.recycle()}
            assertFalse(GuardedMapResources.online.get())
        } finally {
            scenario.onActivity {controller.close();assertNull(controller.state.value.fix)}
            scenario.close()
            testProviders.forEach { provider -> runCatching { manager.removeTestProvider(provider) } }
            shell("appops set ${app.packageName} android:mock_location deny")
            if(!wasEnabled)shell("cmd location set-location-enabled false")
        }
        // Consistent injected Android test-provider observations → real controller → native renderer.
        // This does not measure a satellite fix, source accuracy, Galaxy or OEM behaviour.
    }

    /** Must run on the disposable debug UID. This exercises JNI/Keystore and the actual
     * projection reader; a host pass or compilation does not count as this result. */
    @Test fun nativeCipherHealthSummaryPagesDenseYearsAndDrillsToOriginal()=runBlocking {
        val journalFile=android.util.AtomicFile(File(app.filesDir,"native-health-phases.json"))
        val phases=FixturePhases(android.os.SystemClock::elapsedRealtimeNanos) { snapshot ->
            val stream=journalFile.startWrite()
            try {stream.write(Codec.json.encodeToString(snapshot).toByteArray());journalFile.finishWrite(stream)}
            catch(t:Throwable) {journalFile.failWrite(stream);throw t}
        }
        phases.span(FixturePhase.SQLCIPHER_LIBRARY) {System.loadLibrary("sqlcipher")}
        // First opening includes Keystore/envelope, authentication, configuration and schema.
        // Those sub-costs remain coupled; this fixture does not guess their individual durations.
        val data=phases.span(FixturePhase.OPEN_KEY_AUTH_SCHEMA) {com.programmesport.healtharchive.HealthDataFiles.open(app)}
        check(data.bounds()==null) {"NONEMPTY_HEALTH_FIXTURE_REFUSED"}
        try {
        // This tests the encrypted archive, independently of the optional Samsung SDK variant.
        val spec=kotlinx.serialization.json.buildJsonObject {put("legacyArchive",kotlinx.serialization.json.JsonPrimitive("SYNTHETIC indexed summary"))}
        val task=com.programmesport.healtharchive.HealthImportTask("synthetic-summary",spec)
        var run=phases.span(FixturePhase.BEGIN_IMPORT) {data.begin(kotlinx.serialization.json.JsonObject(emptyMap()),listOf(task))}
        val start=java.time.Instant.parse("2014-01-01T00:00:00Z")
        for(page in 0 until 81) {
            val records=phases.span(FixturePhase.BUILD_SYNTHETIC_PAGE) {(page*250 until minOf((page+1)*250,20161)).map {id->
                val weight=id==20160
                val at=if(id<10080)start.plusSeconds(id.toLong()) else java.time.Instant.parse("2026-10-01T00:00:00Z").plusSeconds((id-10080).toLong())
                com.programmesport.healtharchive.RawHealthRecord(com.programmesport.healtharchive.RecordKey("samsung_direct",if(weight)"BodyCompositionType" else "HeartRateType","SYNTHETIC-$id"),
                    com.programmesport.healtharchive.MeasureTime(at.toString()),
                    com.programmesport.healtharchive.Provenance("test.synthetic",sdkVersion="SYNTHETIC"),"2026-10-01T00:00:00Z",
                    kotlinx.serialization.json.buildJsonObject {put(if(weight)"WEIGHT" else "HEART_RATE",kotlinx.serialization.json.buildJsonObject {
                        put("value",kotlinx.serialization.json.JsonPrimitive(if(weight)78 else 100));put("unit",kotlinx.serialization.json.JsonPrimitive(if(weight)"kg" else "bpm"))})})
            }
            }
            val before=run.tasks.single().cursor ?: com.programmesport.healtharchive.ArchiveCursor("synthetic-summary",run.id,null)
            val end=page==80
            run=phases.span(FixturePhase.INGEST_PAGE) {data.append(run.id,"synthetic-summary",com.programmesport.healtharchive.ArchiveBatch(before,
                before.copy(page=before.page+1,token=if(end)null else "SYNTHETIC-${page+1}",complete=end),records,requestContext=spec))}
        }
        phases.span(FixturePhase.CONFIRM_IMPORT) {data.confirm(run.id,true)}
        phases.span(FixturePhase.PREPARE_INDEX) {data.prepareDashboardIndex()}
        while(phases.span(FixturePhase.INDEX_PAGE) {data.indexBrowsePage(start,java.time.Instant.parse("2026-10-02T00:00:00Z"))}) {yield()}
        val range=com.programmesport.healtharchive.HealthMetricRange(start,java.time.Instant.parse("2026-10-02T00:00:00Z"))
        val began=android.os.SystemClock.elapsedRealtimeNanos()
        val result=phases.span(FixturePhase.READ_AND_AGGREGATE) {readHealthSummary(data,range,java.time.ZoneId.of("UTC"),HealthSummaryResolution.YEAR)}
        val duration=(android.os.SystemClock.elapsedRealtimeNanos()-began)/1_000_000
        assertFalse(result.limited);assertEquals(20161L,result.recordsScanned)
        assertEquals(20161L,result.buckets.sumOf {it.count})
        assertEquals(setOf("Cardio","Corps"),result.buckets.map {it.family}.toSet())
        assertEquals(setOf(2014,2026),result.buckets.map {it.from.year}.toSet())
        val latest=result.buckets.filter {it.series.metric=="heart_rate"}.maxByOrNull {it.latest.at}!!.latest
        val original=phases.span(FixturePhase.ORIGINAL_READ) {data.source(latest.revision)!!}
        assertEquals(java.time.Instant.parse("2026-10-01T00:00:00Z").plusSeconds(10079),java.time.Instant.parse(original.raw.time.start))
        com.programmesport.healtharchive.HealthDataFiles.close()
        val reopened=phases.span(FixturePhase.REOPEN_KEY_AUTH) {com.programmesport.healtharchive.HealthDataFiles.open(app)}
        val uncachedBegan=android.os.SystemClock.elapsedRealtimeNanos()
        val uncached=phases.span(FixturePhase.WARM_READ_AND_AGGREGATE) {readHealthSummary(reopened,range,java.time.ZoneId.of("UTC"),HealthSummaryResolution.YEAR)}
        val uncachedMs=(android.os.SystemClock.elapsedRealtimeNanos()-uncachedBegan)/1_000_000
        assertEquals(result,uncached)
        val cacheBegan=android.os.SystemClock.elapsedRealtimeNanos()
        phases.span(FixturePhase.VALIDATED_CACHE) {assertSame(uncached,readHealthSummary(reopened,range,java.time.ZoneId.of("UTC"),HealthSummaryResolution.YEAR))}
        val cacheMs=(android.os.SystemClock.elapsedRealtimeNanos()-cacheBegan)/1_000_000
        var corrected=false
        val raced=phases.span(FixturePhase.CONCURRENT_CORRECTION) {readHealthSummary(reopened,range,java.time.ZoneId.of("UTC"),HealthSummaryResolution.MONTH) {
            if(!corrected) {corrected=true;reopened.correct(com.programmesport.healtharchive.HealthCorrection.exclude(com.programmesport.healtharchive.HealthEpisodes.points(original).single()))}
        }
        }
        assertTrue(raced.limited);assertTrue(raced.buckets.isEmpty())
        assertEquals(original.raw,reopened.source(latest.revision)!!.raw)
        val correctedSummary=phases.span(FixturePhase.CORRECTED_READ) {readHealthSummary(reopened,range,java.time.ZoneId.of("UTC"),HealthSummaryResolution.YEAR)}
        assertFalse(correctedSummary.limited);assertEquals(20160L,correctedSummary.buckets.sumOf {it.count})
        val metrics=org.json.JSONObject().put("level","native Android SQLCipher/Keystore fixture").put("records",result.recordsScanned)
            .put("buckets",result.buckets.size).put("indexed_read_and_summary_ms",duration)
            .put("warm_index_uncached_ms",uncachedMs).put("warm_validated_cache_ms",cacheMs)
            .put("pss_kb_not_peak",InferenceProcessProbes.memoryInfo()?.totalPss ?: org.json.JSONObject.NULL)
        java.io.File(app.filesDir,"native-health-summary-metrics.json").writeText(metrics.toString(2)) // synthetic costs only
        } finally {phases.span(FixturePhase.CLEANUP) {com.programmesport.healtharchive.HealthDataFiles.open(app).clear(true)}} // empty disposable-store check above
        phases.finish() // Never complete after a failed assertion, interruption or cleanup.
    }

    // Nom conservé pour les sélecteurs de recette ; couverture actuelle : 203 exercices.
    @Test fun aquaticLearningAndOutdoorDocumentsRestoreOnAndroidWithoutDuplicatingFacts() = runBlocking {
        val lesson = AquaticLesson("SYNTHETIC_AQUATIC", AquaticSkill.FLOATING, 1000, "Appui au bord", teacherPlanned = true)
        app.repo.saveAquaticLesson(lesson, null)
        assertTrue(Snapshot(app.repo.current(), true).activities.isEmpty())
        val source = Source(Origin.MANUAL, "Fixture piscine", at = 2000)
        val swim = Activity("SYNTHETIC_SWIM", "swim", 2000, "UTC", duration = 600, sources = listOf(source))
        app.repo.saveActivity(swim)
        val revision = app.repo.current().single { it.kind == AquaticLearning.KIND }.id
        val observed = lesson.copy(activityId = swim.id, observations = listOf(
            AquaticObservation(AquaticSkill.FLOATING, AquaticEvidence.TEACHER_OBSERVED, 3000, "Avec appui", "Enseignant fixture")))
        app.repo.saveAquaticLesson(observed, revision)
        assertTrue(runCatching { app.repo.saveAquaticLesson(lesson, revision) }.isFailure)
        val archive = Journal.inspect(Codec.json.encodeToString(app.repo.backup()))
        app.repo.reset(); app.repo.restore(archive); app.repo.restore(archive)
        val restored = Snapshot(app.repo.current(), true)
        assertEquals(observed, restored.values<AquaticLesson>(AquaticLearning.KIND).single())
        assertEquals(1, restored.activities.size)
        assertEquals(source, restored.activities.single().sources.single())
        val root = File(app.noBackupFilesDir, "native-convergence-outdoor-fixture")
        val otherRoot = File(app.noBackupFilesDir, "native-convergence-outdoor-restored")
        check(root.deleteRecursively() && otherRoot.deleteRecursively())
        try {
            val disk = EncryptedOutingPersistence(root)
            val store = com.programmesport.experience.outdoor.OutdoorUniverseStore(disk)
            val exp = (com.programmesport.experience.outdoor.Expedition2027.create("SYNTHETIC_EXPEDITION",
                com.programmesport.experience.outdoor.ExpeditionKind.TREK, 2, 4000) as com.programmesport.experience.outdoor.ExpeditionResult.Ok).expedition
            store.saveExpedition(exp)
            val photo = java.io.ByteArrayOutputStream().use { out ->
                val bitmap = android.graphics.Bitmap.createBitmap(2, 2, android.graphics.Bitmap.Config.ARGB_8888)
                try { check(bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out)); out.toByteArray() }
                finally { bitmap.recycle() }
            }
            store.savePhoto("fixturephoto", photo)
            val reopened = com.programmesport.experience.outdoor.OutdoorUniverseStore(EncryptedOutingPersistence(root))
            assertEquals(exp, reopened.index().expeditions.single())
            assertArrayEquals(photo, reopened.photo("fixturephoto"))
            val bytes = reopened.exportEncrypted("synthetic-native-password".toCharArray())
            val destination = com.programmesport.experience.outdoor.OutdoorUniverseStore(EncryptedOutingPersistence(otherRoot))
            try {
                assertEquals(2, destination.restoreEncrypted(bytes, "synthetic-native-password".toCharArray()).added)
                assertEquals(2, destination.restoreEncrypted(bytes, "synthetic-native-password".toCharArray()).unchanged)
                assertEquals(exp, destination.index().expeditions.single())
                assertArrayEquals(photo, destination.photo("fixturephoto"))
            } finally { bytes.fill(0); photo.fill(0) }
        } finally { check(root.deleteRecursively() && otherRoot.deleteRecursively()) }
    }

    @Test fun all201ExerciseSheetsLoadFromTheInstalledApplicationResources() {
        val full = com.programmesport.visual.guide.Guides.IDS.toSet()
        val essential = com.programmesport.experience.pedagogy.EssentialGuides
        assertEquals(191, essential.IDS.size)
        val catalogueOnly = setOf("swim_freestyle")
        assertEquals(ContentPack.load().exercises.map { it.id }.toSet(), full + essential.IDS + catalogueOnly)
        assertTrue(catalogueOnly.intersect(full + essential.IDS).isEmpty())
        catalogueOnly.forEach { id ->
            val exercise = ContentPack.load().exercises.single { it.id == id }
            val sheet = com.programmesport.experience.pedagogy.ExerciseSheets.of(exercise, null, false)
            assertEquals(com.programmesport.experience.pedagogy.PedagogyTier.CATALOGUE, sheet.tier)
            assertTrue(sheet.setup.isNotEmpty() && sheet.execution.isNotEmpty() && sheet.stopFr.isNotBlank())
        }
        assertEquals(11, full.size)
        assertTrue(full.intersect(essential.IDS.toSet()).isEmpty())
        essential.IDS.forEach { assertEquals(it, essential.of(it)!!.exerciseId) }
        full.forEach { assertNotNull(com.programmesport.visual.guide.Guides.of(it)) }
    }

    @Test fun nativeCipherFineHistoryReopensInAFreshProcessExactly() {
        NativeFineHistoryFixture.reopenInNewProcess(app)
    }

    @Test fun nativeCipherMillionFinePointsRevisitAndReopenExactly() {
        NativeFineHistoryFixture.run(app)
    }

    @Test fun nativeMapMovesBetweenPlannerAndOutingWithoutRecreationOrCameraLoss() = runBlocking {
        NativePlatformEvidence.phase(NativePlatformEvidence.Phase.MAP_LAUNCH_REQUESTED)
        val scenario = ActivityScenario.launch(MainActivity::class.java)
        NativePlatformEvidence.phase(NativePlatformEvidence.Phase.MAP_ACTIVITY_READY)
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
                        val retained = rememberRetainedOutdoorMap { modifier, compact, _ ->
                            NativeRouteMap(origin, route, null, false, modifier=modifier, compact=compact)
                        }
                        if (outing) OutdoorOuting2027(scene, { outing=false }, { outing=false }) { retained(it, true, PaddingValues(0.dp)) }
                        else Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) { retained(Modifier.fillMaxWidth(), false, PaddingValues(0.dp)) }
                        SideEffect { appliedOuting.set(outing) }
                    }
                }
            }
            NativePlatformEvidence.phase(NativePlatformEvidence.Phase.MAP_CONTENT_READY)
            composeClock.waitForIdle()
            await {
                scenario.onActivity { a ->
                    find(a.window.decorView)?.let { v -> original=v;v.getMapAsync { map.set(it) } }
                }
                map.get() != null
            }
            NativePlatformEvidence.phase(NativePlatformEvidence.Phase.MAP_OBJECT_READY)
            // Wait for the actual local style; a cold JNI start has no fixed duration.
            val styleReady=java.util.concurrent.atomic.AtomicBoolean(false)
            scenario.onActivity { map.get().getStyle { styleReady.set(true) } }
            await { styleReady.get() }
            NativePlatformEvidence.phase(NativePlatformEvidence.Phase.MAP_STYLE_READY)
            InstrumentationRegistry.getInstrumentation().waitForIdleSync()
            NativePlatformEvidence.phase(NativePlatformEvidence.Phase.MAP_IDLE_READY)
            scenario.onActivity { map.get().moveCamera(org.maplibre.android.camera.CameraUpdateFactory.newLatLngZoom(
                org.maplibre.android.geometry.LatLng(45.2, 6.2), 12.25)) }
            NativePlatformEvidence.phase(NativePlatformEvidence.Phase.MAP_CAMERA_MOVED)
            repeat(6) { n ->
                scenario.onActivity { outing = n % 2 == 0 }
                composeClock.waitForIdle()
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
            NativePlatformEvidence.phase(NativePlatformEvidence.Phase.MAP_TRANSFERS_CHECKED)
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
        NativePlatformEvidence.phase(NativePlatformEvidence.Phase.SERVICE_START_REQUESTED)
        val scenario=ActivityScenario.launch(MainActivity::class.java)
        val rt=app.activeSession.runtime
        try {
            withTimeout(120000) {while(!rt.diagnostics.serviceAlive || app.activeSession.backgroundState.value!=SessionBackgroundState.RUNNING)delay(50)}
            NativePlatformEvidence.phase(NativePlatformEvidence.Phase.SERVICE_START_RUNNING)
            val created=rt.diagnostics.snapshot()["service_created"]
            NativePlatformEvidence.phase(NativePlatformEvidence.Phase.SERVICE_REPEAT_START_REQUESTED)
            scenario.onActivity { assertTrue(app.activeSession.startFromVisibleUi(s.id)) }
            withTimeout(30000) {while(!rt.diagnostics.serviceAlive || app.activeSession.backgroundState.value!=SessionBackgroundState.RUNNING)delay(50)}
            NativePlatformEvidence.phase(NativePlatformEvidence.Phase.SERVICE_REPEAT_START_RUNNING)
            assertEquals(created,rt.diagnostics.snapshot()["service_created"])
            @Suppress("DEPRECATION")
            val services=app.getSystemService(android.app.ActivityManager::class.java).getRunningServices(20)
            assertTrue(services.single {it.service.className==ActiveSessionService::class.java.name}.foreground)
            android.util.Log.i("NativeDurability","platform_phase=service_alive")
            NativePlatformEvidence.phase(NativePlatformEvidence.Phase.SERVICE_PAUSE_REQUESTED)
            assertEquals(RuntimeCommandStatus.APPLIED,rt.command(rt.action(app.repo.activeSession()!!,ActionKind.PAUSE)))
            withTimeout(120000) {while(rt.diagnostics.serviceAlive)delay(50)}
            NativePlatformEvidence.phase(NativePlatformEvidence.Phase.SERVICE_PAUSED)
            val paused=app.repo.activeSession()!!
            val old=ActiveSessionNotification.build(app,paused,AndroidSessionClock(app).now())
            // An obsolete PAUSE while already paused is the established NO_CHANGE contract.
            // A RESUME from an earlier pause is actionable and must be rejected as STALE.
            assertEquals(RuntimeCommandStatus.APPLIED,rt.command(rt.action(paused,ActionKind.RESUME)))
            assertEquals(RuntimeCommandStatus.APPLIED,rt.command(rt.action(app.repo.activeSession()!!,ActionKind.PAUSE)))
            val before=app.repo.backup().entries
            val staleBefore=rt.diagnostics.snapshot()["command_stale"]?.toLong() ?: 0L
            android.util.Log.i("NativeDurability","platform_phase=old_notification_sent")
            NativePlatformEvidence.phase(NativePlatformEvidence.Phase.SERVICE_STALE_NOTIFICATION_SENT)
            old.actions.single().actionIntent.send()
            withTimeout(120000) {while((rt.diagnostics.snapshot()["command_stale"]?.toLong() ?: 0L)<=staleBefore)delay(50)}
            NativePlatformEvidence.phase(NativePlatformEvidence.Phase.SERVICE_STALE_NOTIFICATION_REJECTED)
            android.util.Log.i("NativeDurability","platform_phase=old_notification_rejected")
            assertEquals(before,app.repo.backup().entries)
            assertEquals(Stage.PAUSED,app.repo.activeSession()!!.stage)
            NativePlatformEvidence.phase(NativePlatformEvidence.Phase.SERVICE_ABORT_REQUESTED)
            assertEquals(RuntimeCommandStatus.APPLIED,rt.command(rt.action(app.repo.activeSession()!!,ActionKind.ABORT)))
            withTimeout(120000) {while(rt.diagnostics.serviceAlive)delay(50)}
            NativePlatformEvidence.phase(NativePlatformEvidence.Phase.SERVICE_STOPPED)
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

