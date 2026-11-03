package com.programmesport.adaptive

import android.graphics.Bitmap
import android.graphics.Color
import android.os.SystemClock
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.programmesport.GeoPoint
import com.programmesport.MapTileResponse
import com.programmesport.OutdoorLocationFix
import com.programmesport.OutdoorLocationState
import com.programmesport.OutdoorLocationStatus
import com.programmesport.OutdoorLocationPermission
import com.programmesport.RouteMath
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.*
import org.junit.Before
import org.junit.After
import org.junit.Test
import org.junit.Rule
import org.junit.runner.RunWith
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.json.JSONObject

/** Actual renderer/JNI and lifecycle, synthetic raster only. Never a satellite/Galaxy claim. */
@RunWith(AndroidJUnit4::class)
class NativeOutdoorReliabilityTest {
    @get:Rule val compose = createEmptyComposeRule()
    private lateinit var app: SportApplication
    private val fixtureAdmission = NativeFixtureAdmission()
    @Before fun setup() = runBlocking {
        val args = InstrumentationRegistry.getArguments()
        check(args.getString("nativePlatformFixture") == "true")
        app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as SportApplication
        fixtureAdmission.verify {
            check(android.os.Build.HARDWARE in setOf("ranchu", "goldfish"))
            requireExistingNativeDebugFixture(app.packageName, emulator = true,
                app.getSystemService(android.os.UserManager::class.java).isSystemUser,
                File(app.noBackupFilesDir, "native-durability-disposable"))
        }
        app.repo.reset()
        NativePlatformEvidence.phase(NativePlatformEvidence.Phase.FIXTURE_READY)
    }
    @After fun cleanup() = runBlocking { if(fixtureAdmission.admitted && ::app.isInitialized)app.repo.reset() }
    private fun find(view: android.view.View): MapView? {
        if (view is MapView) return view
        if (view is android.view.ViewGroup) for (i in 0 until view.childCount) find(view.getChildAt(i))?.let { return it }
        return null
    }
    private fun await(condition: () -> Boolean) {
        val until = SystemClock.elapsedRealtime() + 90_000
        while (!condition()) {
            check(SystemClock.elapsedRealtime() < until) { "OUTDOOR_SYNTHETIC_RENDER_TIMEOUT" }
            compose.mainClock.advanceTimeByFrame()
            Thread.sleep(50)
        }
    }
    private fun image(color: Int) = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888).let { bitmap ->
        try { bitmap.eraseColor(color); ByteArrayOutputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it); it.toByteArray() } }
        finally { bitmap.recycle() }
    }
    @Test fun noStoreRasterActuallyChangesPixelsAfterConsentAndLifecycleRetry() = runBlocking {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        NativePlatformEvidence.phase(NativePlatformEvidence.Phase.MAP_LAUNCH_REQUESTED)
        instrumentation.runOnMainSync { check(nativeMapSupported(app)) }
        val standard = org.maplibre.android.MapLibre.getModuleProvider()
        val red = image(Color.RED); val blue = image(Color.BLUE)
        val calls = AtomicInteger(); val version = AtomicInteger()
        val renderedOnline = AtomicReference<Boolean>()
        val firstRelease = CompletableDeferred<Unit>()
        org.maplibre.android.MapLibre.setModuleProvider(object : org.maplibre.android.ModuleProvider by standard {
            override fun createHttpRequest(): org.maplibre.android.http.HttpRequest = GuardedTileRequest(fetch = { _, _, _ ->
                calls.incrementAndGet()
                if (version.get() == 0) firstRelease.await()
                MapTileResponse(200, if (version.get() == 0) red else blue, cacheControl = "no-store")
            })
        })
        val scenario = NativeMapScene(compose)
        NativePlatformEvidence.phase(NativePlatformEvidence.Phase.MAP_ACTIVITY_READY)
        val map = AtomicReference<MapLibreMap>()
        val snapshot = AtomicReference<Bitmap>()
        val snapshotPending = AtomicBoolean()
        val probe=OutdoorPositionProbe().also {it.renderer.begin(NativeTileDiagnostics.snapshot())}
        fun frameWitness()=requireNotNull(probe.renderer.snapshot(SystemClock.elapsedRealtimeNanos(),NativeTileDiagnostics.snapshot()))
        var observed: MapView? = null
        var online by mutableStateOf(true)
        var showMap by mutableStateOf(true)
        val started = SystemClock.elapsedRealtime()
        fun visible(wanted: Int): Boolean {
            var seen = false
            snapshot.getAndSet(null)?.let { bitmap ->
                try {
                    for (y in 0 until bitmap.height step 16) for (x in 0 until bitmap.width step 16) {
                        val pixel = bitmap.getPixel(x, y)
                        if (wanted == Color.RED && Color.red(pixel) > 180 && Color.blue(pixel) < 100 ||
                            wanted == Color.BLUE && Color.blue(pixel) > 180 && Color.red(pixel) < 100 ||
                            wanted == Color.rgb(240,238,229) && kotlin.math.abs(Color.red(pixel)-240)<=5 &&
                                kotlin.math.abs(Color.green(pixel)-238)<=5 && kotlin.math.abs(Color.blue(pixel)-229)<=5) seen = true
                    }
                } finally { bitmap.recycle() }
            }
            if (!seen && snapshotPending.compareAndSet(false,true)) scenario.onActivity {
                val current=map.get()
                if(current==null)snapshotPending.set(false) else current.snapshot {
                    snapshot.getAndSet(it)?.recycle();snapshotPending.set(false)
                }
            }
            return seen
        }
        try {
            scenario.onActivity { activity -> activity.setContent { MaterialTheme {
                SideEffect { renderedOnline.set(online) }
                if(showMap) MapLibreRouteRenderer(GeoPoint(45.0, 6.0), 14.0, listOf(MapLayer.IGN), online,
                    null, emptyList(), false, null, null, false, null, null, null,
                    { _, _ -> }, {}, null, {}, Modifier.fillMaxSize(),positionProbe=probe)
            } } }
            await {
                scenario.onActivity { activity -> find(activity.window.decorView)?.let { view ->
                    if (observed !== view) {
                        observed = view
                        view.getMapAsync { map.set(it) }
                    }
                } }
                map.get() != null && frameWitness().frames > 0
            }
            val firstFrameMs = SystemClock.elapsedRealtime() - started
            NativePlatformEvidence.phase(NativePlatformEvidence.Phase.MAP_FIRST_FRAME)
            await { visible(Color.rgb(240,238,229)) }
            val neutralPixelsMs = SystemClock.elapsedRealtime() - started
            firstRelease.complete(Unit)
            await { visible(Color.RED) }
            val redPixelsMs = SystemClock.elapsedRealtime() - started
            NativePlatformEvidence.phase(NativePlatformEvidence.Phase.RASTER_PIXELS_VISIBLE)
            scenario.moveToState(Lifecycle.State.CREATED)
            await { GuardedMapResources.activeRequests == 0 && !GuardedMapResources.online.get() }
            NativePlatformEvidence.phase(NativePlatformEvidence.Phase.RASTER_NETWORK_REVOKED)
            val before = calls.get()
            version.set(1)
            scenario.onActivity { online = false }
            scenario.moveToState(Lifecycle.State.RESUMED)
            // Compose can conflate false/true writes across a stopped Activity. Observe
            // the actual off composition before asking it to reconnect.
            await { renderedOnline.get() == false }
            // HTTP no-store forbids reusing a stored representation on a new request;
            // it does not require discarding pixels still owned by an active source.
            // Reopen the real view so this exercises session-cache reuse, not that
            // legitimate SDK source lifetime. The URLs still identify the same tiles.
            scenario.onActivity { showMap=false }
            await {
                var absent=false
                scenario.onActivity { absent=find(it.window.decorView)==null }
                absent
            }
            map.set(null);observed=null;snapshot.getAndSet(null)?.recycle();snapshotPending.set(false)
            val framesBeforeReopen=frameWitness().frames
            val resumed = SystemClock.elapsedRealtime()
            scenario.onActivity { online = true;showMap=true }
            await { renderedOnline.get() == true }
            await {
                scenario.onActivity { a ->find(a.window.decorView)?.let {view->
                    if(observed!==view) {
                        observed=view
                        view.getMapAsync {map.set(it)}
                    }
                }}
                map.get()!=null && frameWitness().frames>framesBeforeReopen
            }
            NativePlatformEvidence.phase(NativePlatformEvidence.Phase.RASTER_NETWORK_REENABLED)
            // Exercise the same explicit retry command as the fund status surface.
            // Keeping already rendered pixels on a simple resume is not a new fetch.
            scenario.onActivity { MapLoadCenter.retry() }
            await { calls.get() > before }
            NativePlatformEvidence.phase(NativePlatformEvidence.Phase.RASTER_REQUEST_RESUMED)
            await { visible(Color.BLUE) }
            val proof = JSONObject().put("synthetic_only", true).put("first_frame_ms", firstFrameMs)
                .put("first_neutral_pixels_ms", neutralPixelsMs)
                .put("first_red_pixels_ms", redPixelsMs).put("blue_pixels_after_retry_ms", SystemClock.elapsedRealtime() - resumed)
                .put("network_calls", calls.get()).put("complete_frames", frameWitness().fullFrames)
                .put("pss_kib", android.os.Debug.MemoryInfo().also { android.os.Debug.getMemoryInfo(it) }.totalPss)
            File(app.filesDir, "native-outdoor-reliability-metrics.json").writeText(proof.toString())
        } finally {
            firstRelease.complete(Unit)
            try {scenario.close()} finally {
                snapshot.getAndSet(null)?.recycle(); GuardedMapResources.revokeAll()
                org.maplibre.android.MapLibre.setModuleProvider(standard);probe.renderer.end()
            }
        }
    }

    @Test fun aFreeNativeCameraKeepsItsTargetWhileTheActualRenderedMarkerUpdates() {
        val instrumentation=InstrumentationRegistry.getInstrumentation()
        NativePlatformEvidence.phase(NativePlatformEvidence.Phase.MAP_LAUNCH_REQUESTED)
        instrumentation.runOnMainSync {check(nativeMapSupported(app))}
        val scenario=NativeMapScene(compose)
        NativePlatformEvidence.phase(NativePlatformEvidence.Phase.MAP_ACTIVITY_READY)
        val point=GeoPoint(45.0,6.0)
        val freeTarget=point.copy(lon=6.0007)
        val moved=point.copy(lat=45.0001)
        val map=AtomicReference<MapLibreMap>()
        val frames=AtomicInteger()
        val firstSnapshot=AtomicBoolean()
        val snapshotRequested=AtomicBoolean()
        var observed:MapView?=null
        val controls=OutdoorMapControls()
        var enabled by mutableStateOf(true)
        fun fix(p:GeoPoint)=OutdoorLocationState(OutdoorLocationStatus.ACTIVE,OutdoorLocationPermission.PRECISE,
            OutdoorLocationFix(p,4.0,SystemClock.elapsedRealtimeNanos(),"SYNTHETIC_STATE"))
        var position by mutableStateOf(fix(point))
        fun marker(p:GeoPoint):Boolean {
            var matches=false
            scenario.onActivity {
                val m=map.get() ?: return@onActivity
                val style=m.style ?: return@onActivity
                if(style.getLayer("live-position-dot")==null || style.getSource("live-position")==null)return@onActivity
                val pixel=m.projection.toScreenLocation(org.maplibre.android.geometry.LatLng(p.lat,p.lon))
                matches=m.queryRenderedFeatures(pixel,"live-position-dot").any { feature ->
                    val geometry=feature.geometry() as? org.maplibre.geojson.Point
                    geometry!=null && RouteMath.distance(p,GeoPoint(geometry.latitude(),geometry.longitude()))<=.25
                }
            }
            return matches
        }
        fun targetMatches(p:GeoPoint):Boolean {
            var matches=false
            scenario.onActivity {map.get()?.cameraPosition?.target?.let {matches=RouteMath.distance(p,GeoPoint(it.latitude,it.longitude))<1}}
            return matches
        }
        try {
            scenario.onActivity {activity->activity.setContent {MaterialTheme {
                NativeRouteMap(point,null,null,false,location=position,locationEnabled=enabled,
                    modifier=Modifier.fillMaxSize(),compact=true,bare=true,controls=controls)
            }}}
            await {
                scenario.onActivity {a->find(a.window.decorView)?.let {view->
                    if(view!==observed) {observed=view;view.addOnDidFinishRenderingFrameListener {_,_,_->frames.incrementAndGet()};view.getMapAsync {map.set(it)}}
                }}
                map.get()!=null && controls.following
            }
            // Map readiness precedes native rendering. Require an actual completed
            // snapshot before querying FeatureIndex, including on a cold SDK start.
            await {
                scenario.onActivity {
                    val current=map.get() ?: return@onActivity
                    if(current.style?.getLayer("live-position-dot")!=null && snapshotRequested.compareAndSet(false,true))
                        current.snapshot { bitmap ->bitmap.recycle();firstSnapshot.set(true) }
                }
                firstSnapshot.get()
            }
            await {marker(point) && targetMatches(point)}
            NativePlatformEvidence.phase(NativePlatformEvidence.Phase.MAP_FIRST_POSITION)
            scenario.onActivity {controls.locate()}
            await {!controls.following}
            scenario.onActivity {map.get().moveCamera(org.maplibre.android.camera.CameraUpdateFactory.newLatLng(
                org.maplibre.android.geometry.LatLng(freeTarget.lat,freeTarget.lon)))}
            await {targetMatches(freeTarget)}
            val submitted=SystemClock.elapsedRealtime()
            scenario.onActivity {position=fix(moved)}
            await {marker(moved)}
            NativePlatformEvidence.phase(NativePlatformEvidence.Phase.MAP_UPDATED_POSITION)
            val markerMs=SystemClock.elapsedRealtime()-submitted
            assertTrue(targetMatches(freeTarget))
            scenario.onActivity {enabled=false}
            await {!controls.following && !marker(moved)}
            scenario.onActivity {enabled=true}
            await {marker(moved)}
            assertFalse("Reactivation must not restore disabled following",controls.following)
            assertTrue(targetMatches(freeTarget))
            val before=frames.get()
            scenario.moveToState(Lifecycle.State.CREATED)
            val resumeAt=SystemClock.elapsedRealtime()
            scenario.moveToState(Lifecycle.State.RESUMED)
            await {frames.get()>before && marker(moved)}
            assertFalse(controls.following)
            assertTrue(targetMatches(freeTarget))
            File(app.filesDir,"native-outdoor-camera-metrics.json").writeText(JSONObject()
                .put("synthetic_only",true).put("state_to_queried_marker_ms",markerMs)
                .put("resume_to_queried_marker_ms",SystemClock.elapsedRealtime()-resumeAt)
                .put("frames",frames.get()).put("camera_stayed_free",true).toString())
        } finally {scenario.close()}
    }
}
