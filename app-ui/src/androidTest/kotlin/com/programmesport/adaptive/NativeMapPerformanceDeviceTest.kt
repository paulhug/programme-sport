package com.programmesport.adaptive

import android.graphics.Bitmap
import android.graphics.Color
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.programmesport.GeoPoint
import com.programmesport.MapTileResponse
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.maplibre.android.MapLibre
import org.maplibre.android.ModuleProvider
import org.maplibre.android.http.HttpRequest
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView

/** D20 disposable install only. Real renderer/gestures; synthetic guarded raster, NO network.
 * SDK complete frames/tile-load events do not prove visible ground or display/GPU FPS.
 * Launch on the D20 clone with:
 * adb -s SERIAL shell am instrument -w -r -e nativePlatformFixture true \
 *   -e class com.programmesport.adaptive.NativeMapPerformanceDeviceTest \
 *   com.programmesport.adaptive.debug.test/androidx.test.runner.AndroidJUnitRunner
 */
@RunWith(AndroidJUnit4::class)
class NativeMapPerformanceDeviceTest {
    @get:Rule val compose=createEmptyComposeRule()

    @Before fun requireDisposableFixture() {
        check(InstrumentationRegistry.getArguments().getString("nativePlatformFixture")=="true")
        val app=InstrumentationRegistry.getInstrumentation().targetContext
        if (app.packageName == D20FixturePolicy.APP) requireNativeD20Fixture()
        else {
        check(app.packageName=="com.programmesport.adaptive.debug")
        val marker=File(app.noBackupFilesDir,"native-durability-disposable")
        check(marker.isFile && marker.readText()=="fixture-only") {"DISPOSABLE_D20_CLONE_REQUIRED"}
        }
    }

    @Test fun openingThenRealPanAndPinchWithPendingSyntheticTiles() = runBlocking {
        val instrumentation=InstrumentationRegistry.getInstrumentation()
        val app=instrumentation.targetContext
        instrumentation.runOnMainSync {check(nativeMapSupported(app))}
        val standard=MapLibre.getModuleProvider()
        val png=Bitmap.createBitmap(256,256,Bitmap.Config.ARGB_8888).let {bitmap->
            try {
                bitmap.eraseColor(Color.rgb(70,140,100))
                ByteArrayOutputStream().use {bitmap.compress(Bitmap.CompressFormat.PNG,100,it);it.toByteArray()}
            } finally {bitmap.recycle()}
        }
        val hold=AtomicBoolean(false)
        val release=CompletableDeferred<Unit>()
        val pending=AtomicInteger()
        val gestures=AtomicInteger()
        val probe=OutdoorPositionProbe()
        val map=AtomicReference<MapLibreMap>()
        var scene:NativeMapScene?=null
        // Same injection seam as NativeOutdoorReliabilityTest, not a second tile transport.
        instrumentation.runOnMainSync {
            MapLibre.setModuleProvider(object:ModuleProvider by standard {
                override fun createHttpRequest():HttpRequest=GuardedTileRequest(fetch={_,_,_->
                    pending.incrementAndGet()
                    try {
                        if(hold.get())release.await()
                        delay(100)
                        MapTileResponse(200,png,cacheControl="no-store")
                    } finally {pending.decrementAndGet()}
                })
            })
        }
        fun sample()=requireNotNull(probe.renderer.snapshot(SystemClock.elapsedRealtimeNanos(),NativeTileDiagnostics.snapshot()))
        fun await(condition:()->Boolean) {
            val deadline=SystemClock.elapsedRealtime()+60_000
            while(!condition()) {
                check(SystemClock.elapsedRealtime()<deadline) {"SYNTHETIC_MAP_MEASUREMENT_TIMEOUT"}
                compose.mainClock.advanceTimeByFrame()
                Thread.sleep(16)
            }
        }
        fun report(key:String,result:NativeRenderSnapshot) {
            val metrics=JSONObject().put("provider","synthetic_guarded_raster_png_no_network")
                .put("observed_ms",result.observedMs ?: JSONObject.NULL)
                .put("style_ready_ms",result.styleReadyMs ?: JSONObject.NULL)
                .put("first_post_style_frame_ms",result.firstFrameMs ?: JSONObject.NULL)
                .put("first_complete_sdk_frame_ms",result.firstFullFrameMs ?: JSONObject.NULL)
                .put("style_to_complete_sdk_frame_ms",result.styleToFirstFullFrameMs ?: JSONObject.NULL)
                .put("first_sdk_tile_loaded_ms",result.firstTileLoadedMs ?: JSONObject.NULL)
                .put("first_visible_tile_pixels_ms","non_mesure").put("display_gpu_fps","non_mesure")
                .put("sdk_frame_callbacks",result.frames).put("sdk_complete_callbacks",result.fullFrames)
                .put("load_failures",result.failures)
                .put("callback_interval_count",result.intervals.count)
                .put("callback_interval_total_ns",result.intervals.totalNanos)
                .put("callback_interval_min_ns",result.intervals.minNanos ?: JSONObject.NULL)
                .put("callback_interval_max_ns",result.intervals.maxNanos ?: JSONObject.NULL)
                .put("callback_interval_saturated",result.intervals.saturated)
                .put("synthetic_transport_200",result.tiles.ok).put("synthetic_transport_bytes",result.tiles.bytes)
                .put("synthetic_transport_failures",result.tiles.failed)
            result.tileEvents.forEach {(operation,count)->metrics.put("sdk_tile_${operation.name}",count)}
            instrumentation.sendStatus(0,Bundle().apply {putString(key,metrics.toString())})
        }
        probe.renderer.begin(NativeTileDiagnostics.snapshot())
        try {
            val active=NativeMapScene(compose).also {scene=it}
            active.onActivity {activity->activity.setContent {MaterialTheme {
                MapLibreRouteRenderer(GeoPoint(45.0,6.0),14.0,listOf(MapLayer.IGN),true,
                    null,emptyList(),false,null,null,false,null,null,null,
                    {_,_->},{},null,{},Modifier.fillMaxSize(),positionProbe=probe,
                    onUserGesture={gestures.incrementAndGet()})
            }}}
            await {
                active.onActivity {activity->findMap(activity.window.decorView)?.getMapAsync {map.set(it)}}
                map.get()!=null && sample().firstFullFrameMs!=null && sample().firstTileLoadedMs!=null
            }
            val opening=sample()
            assertNotNull(opening.styleReadyMs)
            assertTrue(opening.tiles.ok>0);assertTrue(opening.tiles.bytes>0)
            report("native_map_opening",opening)
            hold.set(true)
            val nativeInput=AtomicReference<NativeMapTestTouchInput>()
            active.onActivity { activity ->
                nativeInput.set(NativeMapTestTouchInput(requireNotNull(findMap(activity.window.decorView)),compose))
            }
            val input=nativeInput.get()
            var panChanged=false
            val panStart=AtomicReference<org.maplibre.android.camera.CameraPosition>()
            active.onActivity {panStart.set(map.get().cameraPosition)}
            input.down(input.width*.85f,input.height*.5f)
            try {
                probe.renderer.begin(NativeTileDiagnostics.snapshot())
                repeat(16) {
                    Thread.sleep(32) // Real time: give native rendering work a chance during finger-down.
                    input.moveBy(-input.width/24f,0f)
                }
                assertTrue("No native render callbacks during pan",sample().frames>0)
                await {pending.get()>0}
                val pan=sample()
                assertTrue(gestures.get()>0)
                active.onActivity {panChanged=panStart.get().target!=map.get().cameraPosition.target}
                assertTrue("Pan did not move the native camera",panChanged)
                report("native_map_pan_finger_down",pan)
            } finally {input.releaseAll()}

            var zoomStart=0.0
            active.onActivity {zoomStart=map.get().cameraPosition.zoom}
            input.down(input.width*.42f,input.height*.5f,0)
            input.down(input.width*.58f,input.height*.5f,1)
            try {
                probe.renderer.begin(NativeTileDiagnostics.snapshot())
                repeat(16) {step->
                    Thread.sleep(32)
                    val spread=input.width*(.08f+(step+1)*.012f)
                    input.moveTo(input.width*.5f-spread,input.height*.5f,0)
                    input.moveTo(input.width*.5f+spread,input.height*.5f,1)
                }
                val zoom=sample()
                assertTrue("No native render callbacks during pinch",zoom.frames>0)
                assertTrue(pending.get()>0)
                active.onActivity {assertTrue(kotlin.math.abs(map.get().cameraPosition.zoom-zoomStart)>.1)}
                report("native_map_zoom_fingers_down",zoom)
            } finally {input.releaseAll()}
            release.complete(Unit)
            await {sample().fullFrames>0 && pending.get()==0}
            assertEquals(0L,sample().failures)
        } finally {
            release.complete(Unit)
            try {scene?.close()} finally {
                probe.renderer.end()
                instrumentation.runOnMainSync {MapLibre.setModuleProvider(standard)}
            }
        }
        assertNull(probe.renderer.snapshot(SystemClock.elapsedRealtimeNanos(),NativeTileDiagnostics.snapshot()))
    }

    /** Actual OSM requests through the production guarded transport. Never runs by default.
     * No injected position, fake response, cache reset, provider tuning or production permission.
     */
    @Test fun openingThenRealPanAndPinchWithOptInOsmNetwork() = runBlocking {
        org.junit.Assume.assumeTrue("REAL_OSM_NETWORK_OPT_IN_REQUIRED",
            InstrumentationRegistry.getArguments().getString("nativeMapRealOsmNetwork")=="true")
        val instrumentation=InstrumentationRegistry.getInstrumentation()
        val app=instrumentation.targetContext
        if (app.packageName == D20FixturePolicy.APP) requireNativeD20Fixture(realNetwork=true)
        else {
        val emulator=android.os.Build.HARDWARE in setOf("ranchu","goldfish")
        val disposablePhysical=InstrumentationRegistry.getArguments()
            .getString("nativeMapDisposablePhysicalProfile")=="true" &&
            !app.getSystemService(android.os.UserManager::class.java).isSystemUser
        check(emulator || disposablePhysical) {"DISPOSABLE_EMULATOR_OR_EXPLICIT_SECONDARY_ANDROID_PROFILE_REQUIRED"}
        }
        instrumentation.runOnMainSync {check(nativeMapSupported(app))}
        val standard=MapLibre.getModuleProvider()
        // Explicit production request, with its default real MapTileHttp fetch. No fetch injection.
        instrumentation.runOnMainSync {
            MapLibre.setModuleProvider(object:ModuleProvider by standard {
                override fun createHttpRequest():HttpRequest=GuardedTileRequest()
            })
        }
        val probe=OutdoorPositionProbe()
        val map=AtomicReference<MapLibreMap>()
        val gestures=AtomicInteger()
        var scene:NativeMapScene?=null
        var phase="opening"
        fun sample()=requireNotNull(probe.renderer.snapshot(SystemClock.elapsedRealtimeNanos(),NativeTileDiagnostics.snapshot()))
        fun report(key:String) {
            val result=sample()
            val load=MapLoadCenter.state.value
            // The existing diagnostic keeps only the latest eight rows. These are bounded
            // process samples, NOT exhaustive/per-phase queue or network latency statistics.
            val rows=load.observations.filter {it.provider==TileProvider.OSM}
            val metrics=JSONObject().put("provider","real_osm_production_guarded_transport")
                .put("phase",phase).put("cache_state","existing_session_unchanged")
                .put("location_following",false).put("observed_ms",result.observedMs ?: JSONObject.NULL)
                .put("style_ready_ms",result.styleReadyMs ?: JSONObject.NULL)
                .put("first_post_style_frame_ms",result.firstFrameMs ?: JSONObject.NULL)
                .put("first_complete_sdk_frame_ms",result.firstFullFrameMs ?: JSONObject.NULL)
                .put("style_to_complete_sdk_frame_ms",result.styleToFirstFullFrameMs ?: JSONObject.NULL)
                .put("first_sdk_tile_loaded_ms",result.firstTileLoadedMs ?: JSONObject.NULL)
                .put("first_visible_tile_pixels_ms","non_mesure").put("display_gpu_fps","non_mesure")
                .put("sdk_frame_callbacks",result.frames).put("sdk_complete_callbacks",result.fullFrames)
                .put("load_failures",result.failures)
                .put("callback_interval_count",result.intervals.count)
                .put("callback_interval_total_ns",result.intervals.totalNanos)
                .put("callback_interval_min_ns",result.intervals.minNanos ?: JSONObject.NULL)
                .put("callback_interval_max_ns",result.intervals.maxNanos ?: JSONObject.NULL)
                .put("callback_interval_saturated",result.intervals.saturated)
                .put("transport_200",result.tiles.ok).put("transport_304",result.tiles.revalidated)
                .put("transport_429",result.tiles.throttled).put("transport_503",result.tiles.unavailable)
                .put("transport_bytes",result.tiles.bytes).put("transport_failures",result.tiles.failed)
                .put("process_requested",load.requested).put("process_completed",load.completed)
                .put("last_max8_osm_sample_count",rows.size)
                .put("last_max8_osm_queue_ms_sum",rows.sumOf {it.queueMs})
                .put("last_max8_osm_network_ms_sum",rows.sumOf {it.networkMs})
                .put("last_max8_osm_memory_count",rows.count {it.memory})
                .put("last_max8_osm_cancelled_count",rows.count {it.cancelled})
            result.tileEvents.forEach {(operation,count)->metrics.put("sdk_tile_${operation.name}",count)}
            instrumentation.sendStatus(0,Bundle().apply {putString(key,metrics.toString())})
        }
        fun await(condition:()->Boolean) {
            val deadline=SystemClock.elapsedRealtime()+60_000
            while(!condition()) {
                check(SystemClock.elapsedRealtime()<deadline) {"REAL_OSM_MAP_OBSERVATION_TIMEOUT"}
                compose.mainClock.advanceTimeByFrame()
                Thread.sleep(16)
            }
        }
        probe.renderer.begin(NativeTileDiagnostics.snapshot())
        try {
            val active=NativeMapScene(compose).also {scene=it}
            active.onActivity {activity->activity.setContent {MaterialTheme {
                MapLibreRouteRenderer(GeoPoint(45.0,6.0),14.0,listOf(MapLayer.OSM),true,
                    null,emptyList(),false,null,null,false,null,null,null,
                    {_,_->},{},null,{},Modifier.fillMaxSize(),positionProbe=probe,
                    onUserGesture={gestures.incrementAndGet()})
            }}}
            await {
                active.onActivity {activity->findMap(activity.window.decorView)?.getMapAsync {map.set(it)}}
                map.get()!=null && sample().firstFullFrameMs!=null && sample().firstTileLoadedMs!=null
            }
            report("native_map_real_osm_opening")
            assertNotNull(sample().styleReadyMs)
            // A fully session-cached run is not accepted as an actual network observation.
            assertTrue("No real HTTP200 observed; use a fresh process, do not clear production caches",
                sample().tiles.ok>0 && sample().tiles.bytes>0)
            val nativeInput=AtomicReference<NativeMapTestTouchInput>()
            active.onActivity { activity ->
                nativeInput.set(NativeMapTestTouchInput(requireNotNull(findMap(activity.window.decorView)),compose))
            }
            val input=nativeInput.get()
            val panStart=AtomicReference<org.maplibre.android.camera.CameraPosition>()
            active.onActivity {panStart.set(map.get().cameraPosition)}
            phase="pan_finger_down"
            input.down(input.width*.85f,input.height*.5f)
            try {
                probe.renderer.begin(NativeTileDiagnostics.snapshot())
                repeat(16) {
                    Thread.sleep(32)
                    input.moveBy(-input.width/24f,0f)
                }
                report("native_map_real_osm_pan_finger_down")
                assertTrue("No native render callbacks during pan",sample().frames>0)
                assertTrue(gestures.get()>0)
                active.onActivity {assertTrue("Pan did not move the native camera",
                    panStart.get().target!=map.get().cameraPosition.target)}
            } finally {input.releaseAll()}
            var zoomStart=0.0
            active.onActivity {zoomStart=map.get().cameraPosition.zoom}
            phase="zoom_fingers_down"
            input.down(input.width*.42f,input.height*.5f,0)
            input.down(input.width*.58f,input.height*.5f,1)
            try {
                probe.renderer.begin(NativeTileDiagnostics.snapshot())
                repeat(16) {step->
                    Thread.sleep(32)
                    val spread=input.width*(.08f+(step+1)*.012f)
                    input.moveTo(input.width*.5f-spread,input.height*.5f,0)
                    input.moveTo(input.width*.5f+spread,input.height*.5f,1)
                }
                report("native_map_real_osm_zoom_fingers_down")
                assertTrue("No native render callbacks during pinch",sample().frames>0)
                active.onActivity {assertTrue(kotlin.math.abs(map.get().cameraPosition.zoom-zoomStart)>.1)}
            } finally {input.releaseAll()}
            phase="settled"
            await {sample().fullFrames>0 && GuardedMapResources.activeRequests==0}
            report("native_map_real_osm_settled")
            assertEquals(0L,sample().failures)
        } finally {
            try {report("native_map_real_osm_terminal_observation")} finally {
                try {scene?.close()} finally {
                    probe.renderer.end()
                    instrumentation.runOnMainSync {MapLibre.setModuleProvider(standard)}
                }
            }
        }
        assertNull(probe.renderer.snapshot(SystemClock.elapsedRealtimeNanos(),NativeTileDiagnostics.snapshot()))
    }

    private fun findMap(view:View):MapView? {
        if(view is MapView)return view
        if(view is ViewGroup)for(index in 0 until view.childCount)findMap(view.getChildAt(index))?.let {return it}
        return null
    }
}
