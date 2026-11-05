package com.programmesport.adaptive

import android.graphics.Bitmap
import android.graphics.RectF
import android.graphics.Rect
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.os.SystemClock
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.Window
import android.view.WindowManager
import android.view.View
import android.view.ViewGroup
import android.view.TextureView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.findViewTreeLifecycleOwner
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import org.json.JSONObject
import org.json.JSONArray
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView

internal data class NativeMapExposureOrigin(
    val elapsedMs: Long,
    val tiles: NativeTileCounts,
    val cache: MapLibreRasterCacheSnapshot,
    val processLoad: MapLoadSnapshot,
    val load: NativeMapLoadWitness.Session,
    val preflight: NativeMapOpeningPreflight,
    val networkRequests:Long,
    val cacheEvents:Map<String,Long>,
)

/** Fixed, map-only synthetic D20 evidence. Never screenshots another app/window, never clears a cache.
 * CW069 classifies only the pinned public opening viewport; all pan/zoom pixels remain for review.
 */
internal class NativeMapDynamicEvidence(
    private val compose: ComposeTestRule,
    private val view: MapView,
    private val map: MapLibreMap,
    private val window: Window,
    scenario: String,
    private val exposure: NativeMapExposureOrigin,
    private val expectedCamera: NativeMapOpeningCamera? = null,
    private val openingLayer: () -> String,
) : AutoCloseable {
    companion object {
        /** Evidence-only setup, before the opening request; never touches SDK/cache/key/camera. */
        fun prepareOpening(scenario:String):NativeMapOpeningPreflight {
            val instrumentation=InstrumentationRegistry.getInstrumentation()
            val args=InstrumentationRegistry.getArguments()
            return NativeMapOpeningPreflight.prepare(instrumentation.targetContext.noBackupFilesDir,
                args.getString("nativeSourceSha").orEmpty(),args.getString("nativeMapDynamicRun").orEmpty(),scenario) {
                requireNativeD20Fixture(realNetwork=true)
                check(args.getString("nativeMapDynamicScenario")=="cw065-v1") {"CW065_EXPLICIT_SCENARIO_REQUIRED"}
                check(args.getString("nativeMapPixelCapture")=="true") {"CW065_EXPLICIT_PIXEL_CAPTURE_REQUIRED"}
            }
        }
        /** Read BEFORE the reader's first MapView, within its opening clock. */
        fun readActualProcessReopen(source:String,run:String):JSONObject {
            requireNativeD20Fixture(realNetwork=true)
            val args=InstrumentationRegistry.getArguments()
            check(source.matches(Regex("[0-9a-f]{40}")) && source==args.getString("nativeSourceSha") &&
                run==args.getString("nativeMapDynamicRun")) {"CW080_BASELINE_REQUEST_IDENTITY_REQUIRED"}
            check(run.matches(Regex("[a-z0-9][a-z0-9-]{7,39}"))) {"CW065_RUN_ID_REQUIRED"}
            val app=InstrumentationRegistry.getInstrumentation().targetContext
            val marker=File(app.noBackupFilesDir,"cw065-v1/$source/$run/reopen-baseline.json")
            check(marker.isFile && marker.length() in 1..16_384) {"CW065_REOPEN_BASELINE_REQUIRED"}
            val value=JSONObject(marker.readText())
            check(value.getString("source_sha")==source && value.getString("run")==run &&
                value.getInt("pid")!=Process.myPid() &&
                Process.getStartElapsedRealtime()>value.getLong("process_start_elapsed_ms") &&
                Process.getStartElapsedRealtime()>=value.getLong("finished_elapsed_ms")) {
                "CW065_ACTUAL_PROCESS_DEATH_REQUIRED_NOT_ACTIVITY_RECREATION"
            }
            return value
        }
        fun cameraJson(camera:NativeMapOpeningCamera)=JSONObject().put("latitude",camera.latitude)
            .put("longitude",camera.longitude).put("zoom",camera.zoom).put("bearing",camera.bearing).put("tilt",camera.tilt)
        fun cameraFromJson(value:JSONObject)=NativeMapOpeningCamera(value.getDouble("latitude"),value.getDouble("longitude"),
            value.getDouble("zoom"),value.getDouble("bearing"),value.getDouble("tilt")).also {check(it.valid()) {"CW080_INVALID_BASELINE_CAMERA"}}

        /** Called immediately before the FIRST MapView composition, never after a cache read. */
        fun beforeFirstView(preflight:NativeMapOpeningPreflight): NativeMapExposureOrigin {
            // Revalidate the full installed identity immediately before the clock starts.
            requireNativeD20Fixture(realNetwork = true)
            val args=InstrumentationRegistry.getArguments()
            preflight.requireUnclaimed(args.getString("nativeSourceSha").orEmpty(),args.getString("nativeMapDynamicRun").orEmpty())
            return NativeMapExposureOrigin(SystemClock.elapsedRealtime(), NativeTileDiagnostics.snapshot(),
                MapLibreRasterCaching.snapshot(), MapLoadCenter.state.value, NativeMapLoadWitness.begin(),preflight,NativeMapNetworkRequests.snapshot(),MapCacheDiagnostics.snapshot())
        }
    }
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val args = InstrumentationRegistry.getArguments()
    private fun onMain(action: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) action() else instrumentation.runOnMainSync { action() }
    }
    private val app = instrumentation.targetContext
    private val source = args.getString("nativeSourceSha").orEmpty()
    private val run = args.getString("nativeMapDynamicRun").orEmpty()
    private val root = File(app.noBackupFilesDir, "cw065-v1/$source/$run")
    val folder = exposure.preflight.claim(this,source,run,scenario)
    private var phase = "setup"
    private val openingObservation get()=phase=="opening" || phase=="hot-return"
    private var networkRequestsAt=0L
    private var cacheEventsAt:Map<String,Long> = emptyMap()
    private var phaseAt = 0L
    private var phasePixels = 0
    private var reported = true
    private var firstCompleteCaptured = false
    private var pixels = 0
    private var pixelBytes = 0L
    private var maxCaptureGapMs = 0L
    private var lastCaptureAt: Long? = null
    private var nextCaptureAt = 0L
    private var capturePulseEntered=0L
    private var captureFrameReturned=0L
    private var captureViewportDispatch=0L
    private var captureViewportEntered=0L
    private var captureViewportReturned=0L
    private var capturePixelRequested=0L
    fun firstCaptureTiming():JSONObject=JSONObject()
        .put("pulse_entered",capturePulseEntered).put("compose_frame_returned_or_skipped",captureFrameReturned)
        .put("viewport_main_dispatch",captureViewportDispatch).put("viewport_main_entered",captureViewportEntered)
        .put("viewport_main_returned",captureViewportReturned).put("pixel_requested",capturePixelRequested)
    private data class PendingPixel(val bitmap: Bitmap, val index: Int, val row: JSONObject)
    private val pendingPixels = mutableListOf<PendingPixel>()
    private var pendingBytes = 0L
    private var openingPixels = NativeRasterOpeningWindow()
    private var confirmedOpeningCamera: NativeMapOpeningCamera? = null
    private var load: NativeMapLoadWitness.Session? = null
    private val sdk = NativeRenderWitness()
    private val querySafety = NativeMapQuerySafety()
    private val rendererMain = Handler(Looper.getMainLooper())
    private val lifecycleOwner = requireNotNull(view.findViewTreeLifecycleOwner())
    private var closed = false
    private var inspectExistingStyleOnFrame = false
    private val lifecycleObserver = LifecycleEventObserver { _, event ->
        if (event != Lifecycle.Event.ON_CREATE && event != Lifecycle.Event.ON_START) querySafety.invalidate()
    }
    private val attachListener = object : View.OnAttachStateChangeListener {
        override fun onViewAttachedToWindow(view: View) { querySafety.invalidate() }
        override fun onViewDetachedFromWindow(view: View) { querySafety.invalidate() }
    }
    private fun rendererSurface(node: View = view): Any? {
        if (node is TextureView) return if (node.isAvailable) node.surfaceTexture else null
        // NativeRouteMap explicitly uses textureMode(true). Other backends are not admitted here.
        if (node is ViewGroup) for (index in 0 until node.childCount) rendererSurface(node.getChildAt(index))?.let { return it }
        return null
    }
    private fun rendererActive() = !closed && !view.isDestroyed && view.isAttachedToWindow &&
        view.isShown && view.hasWindowFocus() && view.windowToken == window.decorView.windowToken &&
        lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
    private fun queryAllowed(): Boolean {
        val surface = rendererSurface()
        querySafety.observeSurface(surface)
        return querySafety.allows(view, surface, rendererActive())
    }
    @Volatile private var epoch = 0L
    private var opening = MapLoadSnapshot()
    private var openingRasterCache: MapLibreRasterCacheSnapshot? = null
    private var exposureConsumed = false
    private var witnessBeginDelayMs = 0L
    private val listenerAttachedAt = SystemClock.elapsedRealtime()
    private val cameraIdle = AtomicLong()
    private var openingIdle = 0L
    private val idleListener = MapLibreMap.OnCameraIdleListener { cameraIdle.incrementAndGet() }
    private val frameListener = MapView.OnDidFinishRenderingFrameListener { complete, _, _ ->
        // SDK callbacks do not promise Android Main. Only the scalar witness is thread independent.
        val onMain = Looper.myLooper() == Looper.getMainLooper()
        if (onMain) querySafety.observeSurface(rendererSurface())
        val generation = querySafety.generation()
        sdk.frame(complete)
        val admitFrame = Runnable {
            // A queued pre-pause/style/detach frame must not admit a replacement renderer.
            val surface = rendererSurface()
            querySafety.observeSurface(surface)
            if (querySafety.generation() == generation) {
                if (rendererActive()) querySafety.frame(view, surface, generation) else querySafety.invalidate()
                if (inspectExistingStyleOnFrame && queryAllowed()) {
                    inspectExistingStyleOnFrame = false
                    if (map.style?.isFullyLoaded == true) sdk.ready(epoch)
                }
            }
        }
        if (onMain) admitFrame.run() else rendererMain.post(admitFrame)
    }
    private val tileListener = MapView.OnTileActionListener { operation, _, _, _, _, _, _ ->
        sdk.tile(NativeTileOperation.valueOf(operation.name))
    }
    private val styleListener = MapView.OnDidFinishLoadingStyleListener { sdk.ready(epoch) }
    private val styleStartingListener = MapView.OnWillStartLoadingMapListener { querySafety.invalidate() }

    /** Native geographic evidence is an additional gate, never a substitute for pixels. */
    private fun vectorGeography(roi:NativeOpeningVectorPixels.ViewRoi):JSONObject {
        if (!queryAllowed()) return JSONObject().put("available",false).put("reason","RENDERER_FRAME_NOT_ADMITTED")
        val began=SystemClock.elapsedRealtimeNanos()
        return try {
            val raw=map.style?.json ?: return JSONObject().put("available",false)
            val layers=JSONObject(raw).getJSONArray("layers")
            val objects=(0 until layers.length()).map {layers.getJSONObject(it)}
            val ids=objects.filter {it.optString("source")=="experience-vector" && it.optString("type")!="background"}
                .map {it.getString("id")}
            if(ids.isEmpty())return JSONObject().put("available",false)
            val background=objects.last {it.optString("type")=="background"}.getJSONObject("paint").getString("background-color")
            val backgroundArgb=requireNotNull(NativeOpeningVectorPixels.opaqueBackground(background))
            val query=roi.queryRoi()
            val features=map.queryRenderedFeatures(RectF(query.left,query.top,query.right,query.bottom),*ids.toTypedArray()).size
            JSONObject().put("available",true).put("source","experience-vector").put("rendered_features",features)
                .put("background",background).put("background_argb",backgroundArgb)
                .put("mapped_pixel_roi_view_rect",JSONObject().put("left",roi.left).put("top",roi.top).put("right",roi.right).put("bottom",roi.bottom))
                .put("query_view_rect",JSONObject().put("left",query.left).put("top",query.top).put("right",query.right).put("bottom",query.bottom))
                .put("native_geographic_query_ns",SystemClock.elapsedRealtimeNanos()-began)
                .put("style_sha256",MessageDigest.getInstance("SHA-256").digest(raw.toByteArray()).joinToString("") {"%02x".format(it)})
        } catch(failure:Exception) {JSONObject().put("available",false).put("failure_class",failure.javaClass.simpleName)}
    }

    /** Read on Main beside PixelCopy's bounds checks; never moves or waits for the camera. */
    private fun openingViewport(visibleBounds:Rect,witnessWidth:Int,witnessHeight:Int,windowX:Int,windowY:Int): JSONObject {
        // Do not enter camera/style/query JNI until this exact live surface has rendered a real frame.
        if (!queryAllowed()) return JSONObject().put("matches_opening_fixture",false)
            .put("vector_geography",JSONObject().put("available",false).put("reason","RENDERER_FRAME_NOT_ADMITTED"))
        val roi=NativeOpeningVectorPixels.viewRoi(visibleBounds.left,visibleBounds.top,visibleBounds.width(),visibleBounds.height(),witnessWidth,witnessHeight)
        val pixelRoi=NativeOpeningVectorPixels.pixelRoi(witnessWidth,witnessHeight)
        val camera = map.cameraPosition
        val target = camera.target
        val layer = openingLayer()
        val matches = expectedCamera?.matches(target?.latitude,target?.longitude,camera.zoom,camera.bearing,camera.tilt,layer==MapLayer.OSM.title)
            ?: NativeOpeningRasterPixels.matchesOpeningViewport(target?.latitude, target?.longitude,
                camera.zoom, camera.bearing, camera.tilt, layer == MapLayer.OSM.title)
        return JSONObject().put("latitude", target?.latitude ?: JSONObject.NULL)
            .put("longitude", target?.longitude ?: JSONObject.NULL).put("zoom", camera.zoom)
            .put("bearing", camera.bearing).put("tilt", camera.tilt).put("layer", layer)
            .put("width_px", view.width).put("height_px", view.height)
            .put("expected_zoom", expectedCamera?.zoom ?: NativeOpeningRasterPixels.OPENING_ZOOM)
            .put("expected_camera",expectedCamera?.let(::cameraJson) ?: JSONObject.NULL)
            .put("matches_opening_fixture", matches).put("vector_geography",vectorGeography(roi))
            .put("capture_left",visibleBounds.left).put("capture_top",visibleBounds.top)
            .put("capture_right",visibleBounds.right).put("capture_bottom",visibleBounds.bottom)
            .put("capture_window_left",windowX+visibleBounds.left).put("capture_window_top",windowY+visibleBounds.top)
            .put("capture_window_right",windowX+visibleBounds.right).put("capture_window_bottom",windowY+visibleBounds.bottom)
            .put("witness_width",witnessWidth).put("witness_height",witnessHeight)
            .put("inspected_pixel_roi",JSONObject().put("left",pixelRoi.left).put("top",pixelRoi.top).put("right",pixelRoi.right).put("bottom",pixelRoi.bottom))
    }

    init {
        check(args.getString("nativeMapDynamicScenario") == "cw065-v1") { "CW065_EXPLICIT_SCENARIO_REQUIRED" }
        check(args.getString("nativeMapPixelCapture") == "true") { "CW065_EXPLICIT_PIXEL_CAPTURE_REQUIRED" }
        check(run.matches(Regex("[a-z0-9][a-z0-9-]{7,39}"))) { "CW065_RUN_ID_REQUIRED" }
        check(scenario.matches(Regex("[a-z0-9-]+")))
        onMain {
            check(view.isShown && view.hasWindowFocus()) { "CW065_PUBLIC_FIXTURE_NOT_FOREGROUND" }
            sdk.attach()
            lifecycleOwner.lifecycle.addObserver(lifecycleObserver)
            view.addOnAttachStateChangeListener(attachListener)
            view.addOnWillStartLoadingMapListener(styleStartingListener)
            view.addOnDidFinishRenderingFrameListener(frameListener)
            view.addOnTileActionListener(tileListener)
            view.addOnDidFinishLoadingStyleListener(styleListener)
            map.addOnCameraIdleListener(idleListener)
        }
    }

    fun begin(name: String, existingStyle: Boolean = true) {
        check(name.matches(Regex("[a-z0-9-]+")))
        val fromExposure = name == "opening" && !exposureConsumed
        if(fromExposure)exposure.preflight.begin(this)
        else requireNativeD20Fixture(realNetwork=true)
        if (!fromExposure) load?.close()
        phase = name
        networkRequestsAt=if(fromExposure)exposure.networkRequests else NativeMapNetworkRequests.snapshot()
        cacheEventsAt=if(fromExposure)exposure.cacheEvents else MapCacheDiagnostics.snapshot()
        phaseAt = if (fromExposure) exposure.elapsedMs else SystemClock.elapsedRealtime()
        check(phaseAt <= SystemClock.elapsedRealtime()) { "CW068_EXPOSURE_ORIGIN_IN_FUTURE" }
        phasePixels = 0
        check(pendingPixels.isEmpty()) { "CW068_PREVIOUS_PIXEL_PHASE_NOT_FLUSHED" }
        pendingBytes = 0
        lastCaptureAt = null
        maxCaptureGapMs = 0
        openingPixels = NativeRasterOpeningWindow()
        confirmedOpeningCamera = null
        reported = false
        firstCompleteCaptured = false
        capturePulseEntered=0L;captureFrameReturned=0L;captureViewportDispatch=0L
        captureViewportEntered=0L;captureViewportReturned=0L;capturePixelRequested=0L
        opening = if (fromExposure) exposure.processLoad else MapLoadCenter.state.value
        openingRasterCache = if (fromExposure) exposure.cache else MapLibreRasterCaching.snapshot()
        openingIdle = cameraIdle.get()
        load = if (fromExposure) exposure.load else NativeMapLoadWitness.begin()
        sdk.begin(if (fromExposure) exposure.tiles else NativeTileDiagnostics.snapshot())
        witnessBeginDelayMs = SystemClock.elapsedRealtime() - phaseAt
        if (fromExposure) exposureConsumed = true
        sdk.requested(++epoch)
        onMain {
            inspectExistingStyleOnFrame = existingStyle
            if (existingStyle && queryAllowed()) {
                inspectExistingStyleOnFrame = false
                if (map.style?.isFullyLoaded == true) sdk.ready(epoch)
            }
        }
        nextCaptureAt = phaseAt
    }

    fun snapshot(): NativeRenderSnapshot = requireNotNull(sdk.snapshot(SystemClock.elapsedRealtimeNanos(), NativeTileDiagnostics.snapshot()))
    fun cameraSettledSincePhase(): Boolean = cameraIdle.get() > openingIdle
    fun phaseElapsedMs(): Long = SystemClock.elapsedRealtime() - phaseAt

    /** Called by the native test's real-time frame pump. Actual timestamps and missed cadence remain visible. */
    fun pulse(advanceComposeFrame:Boolean=true) {
        val firstTiming=openingObservation && capturePulseEntered==0L
        if(firstTiming)capturePulseEntered=SystemClock.elapsedRealtime()
        // A discovered, laid-out MapView can already have real pixels. Do not postpone
        // its first witness behind another synthetic Compose frame/recomposition.
        if(advanceComposeFrame)compose.mainClock.advanceTimeByFrame()
        if(firstTiming)captureFrameReturned=SystemClock.elapsedRealtime()
        val now = SystemClock.elapsedRealtime()
        // SDK completion may trigger an extra observation, but never certifies a raster.
        val firstComplete = !firstCompleteCaptured && snapshot().firstFullFrameMs != null
        if (now < nextCaptureAt && !firstComplete) return
        if (firstComplete) firstCompleteCaptured = true
        val interval = if (openingObservation) { if (now - phaseAt < 1_000) 50L else 250L } else 500L
        nextCaptureAt = now + interval
        val bounds = Rect()
        val width = 160
        var height = 0
        var viewportBefore: JSONObject? = null
        if(firstTiming)captureViewportDispatch=SystemClock.elapsedRealtime()
        instrumentation.runOnMainSync {
            if(firstTiming)captureViewportEntered=SystemClock.elapsedRealtime()
            check(view.isShown && view.hasWindowFocus() && view.windowToken == window.decorView.windowToken &&
                (window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE) == 0 && view.getLocalVisibleRect(bounds)) {
                "CW065_PUBLIC_MAP_LOST_FOREGROUND"
            }
            height = (bounds.height().toDouble() * width / bounds.width()).toInt().coerceIn(64,512)
            val origin = IntArray(2).also(view::getLocationInWindow)
            if (openingObservation) viewportBefore = openingViewport(Rect(bounds),width,height,origin[0],origin[1])
            bounds.offset(origin[0], origin[1])
        }
        if(firstTiming)captureViewportReturned=SystemClock.elapsedRealtime()
        check(pixels < 320 && pixelBytes < 192L * 1024 * 1024) { "CW065_PIXEL_BUDGET_EXHAUSTED" }
        // Still the actual foreground window's MapView rectangle, scaled by PixelCopy to a
        // small explicit witness. No full-resolution PNG encoding or disk I/O occurs in the
        // timed phase: the old 1080x2265 capture/compression inflated gaps beyond one second.
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val completed = CountDownLatch(1)
        var retained = false
        try {
            val status = AtomicInteger(-1)
            val callbackAt = AtomicLong()
            var viewportAfter: JSONObject? = null
            val requestedAt = SystemClock.elapsedRealtime()
            if(firstTiming)capturePixelRequested=requestedAt
            PixelCopy.request(window, bounds, bitmap, { result ->
                callbackAt.set(SystemClock.elapsedRealtime()); status.set(result); completed.countDown()
            }, Handler(Looper.getMainLooper()))
            check(completed.await(5, TimeUnit.SECONDS) && status.get() == PixelCopy.SUCCESS) {
                "CW065_WINDOW_PIXELS_UNAVAILABLE_DO_NOT_BYPASS_WINDOW_SECURITY:${status.get()}"
            }
            instrumentation.runOnMainSync {
                check(view.isShown && view.hasWindowFocus() && view.windowToken == window.decorView.windowToken &&
                    (window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE) == 0) { "CW065_PUBLIC_MAP_LOST_FOREGROUND" }
                if (openingObservation) {
                    val afterBounds=Rect()
                    check(view.getLocalVisibleRect(afterBounds)) {"CW078_MAP_ROI_NO_LONGER_VISIBLE"}
                    val afterHeight=(afterBounds.height().toDouble()*width/afterBounds.width()).toInt().coerceIn(64,512)
                    val afterOrigin=IntArray(2).also(view::getLocationInWindow)
                    viewportAfter = openingViewport(afterBounds,width,afterHeight,afterOrigin[0],afterOrigin[1])
                }
            }
            val beforeViewport=viewportBefore
            val afterViewport=viewportAfter
            val beforeGeography=beforeViewport?.optJSONObject("vector_geography")
            val afterGeography=afterViewport?.optJSONObject("vector_geography")
            val geographicMatch=beforeGeography?.optBoolean("available")==true && afterGeography?.optBoolean("available")==true &&
                beforeGeography.optInt("rendered_features")>0 && afterGeography.optInt("rendered_features")>0 &&
                beforeGeography.getString("style_sha256")==afterGeography.getString("style_sha256") &&
                beforeGeography.getInt("background_argb")==afterGeography.getInt("background_argb")
            val sample = if(openingObservation && beforeGeography?.optBoolean("available")==true)
                NativeOpeningVectorPixels.inspect(width,height,beforeGeography.getInt("background_argb"),bitmap::getPixel) else null
            val fixtureMatches = if(beforeViewport!=null && afterViewport!=null)
                beforeViewport.getBoolean("matches_opening_fixture") && afterViewport.getBoolean("matches_opening_fixture") &&
                beforeViewport.getInt("width_px")==afterViewport.getInt("width_px") &&
                beforeViewport.getInt("height_px")==afterViewport.getInt("height_px") &&
                listOf("capture_left","capture_top","capture_right","capture_bottom","capture_window_left","capture_window_top",
                    "capture_window_right","capture_window_bottom","witness_width","witness_height")
                    .all {beforeViewport.getInt(it)==afterViewport.getInt(it)} &&
                listOf("latitude","longitude","zoom","bearing","tilt").all {beforeViewport.getDouble(it)==afterViewport.getDouble(it)} && geographicMatch
                else false
            if(sample!=null) {
                openingPixels.observeVector(requestedAt-phaseAt,callbackAt.get()-phaseAt,sample,fixtureMatches)
                if(sample.visible && fixtureMatches && afterViewport!=null)confirmedOpeningCamera=cameraFromJson(afterViewport)
            } else if(openingObservation)openingPixels.observeVector(requestedAt-phaseAt,callbackAt.get()-phaseAt,
                NativeOpeningVectorPixels.Sample(0,0,0,false),false)
            lastCaptureAt?.let { maxCaptureGapMs = maxOf(maxCaptureGapMs, requestedAt - it) }
            lastCaptureAt = requestedAt
            val row = JSONObject().put("phase", phase).put("at_elapsed_ms", requestedAt)
                .put("phase_elapsed_ms", requestedAt - phaseAt).put("capture_finished_elapsed_ms", callbackAt.get())
                .put("trigger", if (firstComplete) "first_complete_sdk_callback_extra_sample" else "periodic_real_clock")
                .put("capture_interval_target_ms", interval).put("file_index", pixels)
                .put("source_width_px", bounds.width()).put("source_height_px", bounds.height())
                .put("witness_width_px", width).put("witness_height_px", height)
                .put("sdk_complete_callbacks", snapshot().fullFrames)
                .put("active_transport_requests", GuardedMapResources.activeRequests)
                .put("pixel_classifier", if (openingObservation) if(expectedCamera!=null)NativeMapOpeningCamera.PIXEL_FIXTURE else NativeOpeningVectorPixels.FIXTURE else "visual_review_only")
            if(openingObservation)row.put("calibrated_basemap_visible",sample?.visible==true && fixtureMatches)
                .put("calibrated_raster_visible",sample?.visible==true && fixtureMatches) // Legacy receipt key, vector profile declared above.
                .put("pixel_criterion_satisfied",sample?.visible==true)
                .put("opening_viewport_before_pixelcopy",viewportBefore)
                .put("opening_viewport_after_pixelcopy",viewportAfter)
                .put("opening_fixture_matches",fixtureMatches).put("geographic_witness_matches",geographicMatch)
                .put("sampled_roi_pixels",sample?.sampledPixels ?: 0)
                .put("opaque_roi_pixels",sample?.opaquePixels ?: 0)
                .put("non_background_roi_pixels",sample?.nonBackgroundPixels ?: 0)
                .put("at_least_two_roi_colors",sample?.atLeastTwoColors ?: false)
            pendingBytes += bitmap.allocationByteCount
            check(pendingBytes <= 32L * 1024 * 1024 && pendingPixels.size < 128) { "CW068_PIXEL_MEMORY_BUDGET_EXHAUSTED" }
            pendingPixels += PendingPixel(bitmap, pixels, row)
            retained = true
            pixels++; phasePixels++
        } finally {
            // A timed-out asynchronous native copy may still own this buffer. Do not recycle
            // it under that operation; a failure stops this bounded test and the buffer is GC-owned.
            if (!retained && completed.count == 0L) bitmap.recycle()
        }
    }

    private fun flushPixels() {
        val batch = pendingPixels.toList()
        pendingPixels.clear(); pendingBytes = 0
        try {
            for (pixel in batch) {
                val file = File(folder, String.format(java.util.Locale.ROOT, "%04d-%s.png", pixel.index, phase))
                file.outputStream().use { check(pixel.bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
                pixelBytes += file.length()
                check(pixelBytes <= 192L * 1024 * 1024) { "CW065_PIXEL_BUDGET_EXHAUSTED" }
                File(folder, "pixels.ndjson").appendText(pixel.row.toString() + "\n")
            }
        } finally { batch.forEach { if (!it.bitmap.isRecycled) it.bitmap.recycle() } }
    }

    fun report(extra: JSONObject = JSONObject()): JSONObject {
        val s = snapshot()
        // Close first: the published phase sample is immutable and collection is inactive
        // between phases. A late row cannot silently alter an already-reported observation.
        val witness = requireNotNull(load)
        witness.close()
        val observations = witness.snapshot()
        val last = MapLoadCenter.state.value
        val cacheBefore = requireNotNull(openingRasterCache)
        val cacheAfter = MapLibreRasterCaching.snapshot()
        val networkRequestsAfter=NativeMapNetworkRequests.snapshot()
        val networkCounterValid=networkRequestsAt>=0 && networkRequestsAfter>=networkRequestsAt &&
            networkRequestsAt!=Long.MAX_VALUE && networkRequestsAfter!=Long.MAX_VALUE
        val observedMs = phaseElapsedMs()
        val flushAt = SystemClock.elapsedRealtime()
        flushPixels()
        val flushMs = SystemClock.elapsedRealtime() - flushAt
        val result = JSONObject().put("schema", "cw065-v1").put("source_sha", source).put("phase", phase)
            .put("artifact_directory", "no_backup/cw065-v1/$source/$run/${folder.name}")
            .put("device_model", Build.MODEL).put("android_api", Build.VERSION.SDK_INT)
            .put("emulator_hardware_hint", Build.HARDWARE in setOf("ranchu", "goldfish"))
            .put("density_dpi", app.resources.displayMetrics.densityDpi)
            .put("font_scale", app.resources.configuration.fontScale)
            .put("map_width_px", view.width).put("map_height_px", view.height)
            .put("duration_ms", observedMs).put("deferred_png_flush_ms", flushMs)
            .put("duration_kind", if (openingObservation) "fixed_observation_window_not_load_time" else "gestures_and_settle_not_isolated_load_time")
            .put("sdk_complete_callbacks", s.fullFrames).put("sdk_callbacks", s.frames)
            .put("sdk_style_ready_observed",s.styleReady).put("sdk_style_ready_ms",s.styleReadyMs ?: JSONObject.NULL)
            .put("pixel_timing_origin", if (phase=="hot-return") "before_resume_of_same_live_activity_and_map_view" else if (openingObservation) if(expectedCamera!=null) "before_existing_key_lookup_encrypted_camera_read_and_first_map_view_no_warmup" else "immediately_before_first_map_view_composition_no_warmup" else "phase_begin")
            .put("sdk_witness_begin_after_pixel_origin_ms", witnessBeginDelayMs)
            .put("sdk_listener_attached_after_pixel_origin_ms", (listenerAttachedAt - phaseAt).coerceAtLeast(0))
            .put("sdk_events_before_listener_attachment", "not_observed")
            .put("sdk_callback_times_relative_to", "witness_begin_not_pixel_origin")
            .put("camera_idle_callbacks", cameraIdle.get() - openingIdle)
            .put("first_complete_sdk_callback_ms", s.firstFullFrameMs ?: JSONObject.NULL)
            .put("first_sdk_tile_loaded_ms", s.firstTileLoadedMs ?: JSONObject.NULL)
            .put("sdk_http_requests_started",if(networkCounterValid)networkRequestsAfter-networkRequestsAt else JSONObject.NULL)
            .put("sdk_http_request_counter_valid",networkCounterValid)
            .put("sdk_http_request_counter_scope","sdk_http_execute_attempts_including_possible_sdk_cache_hits")
            .put("sdk_load_failures", s.failures).put("http_200", s.tiles.ok).put("http_304", s.tiles.revalidated)
            .put("http_429", s.tiles.throttled).put("http_503", s.tiles.unavailable)
            .put("transport_failed", s.tiles.failed).put("transport_bytes", s.tiles.bytes)
            // Configuration is reported only when the real SDK success callback applied it.
            // Private content-disk/session hits are neither SDK cache hits nor real HTTPs.
            .put("sdk_ambient_cache_target_bytes", MapLibreRasterCaching.CACHE_BYTES)
            .put("sdk_ambient_cache_configured_bytes", cacheAfter.sdkConfiguredBytes)
            .put("sdk_ambient_cache_configuration_failed", cacheAfter.sdkConfigurationFailed)
            .put("content_disk_cache_hits", if (cacheAfter.contentDiskHits >= cacheBefore.contentDiskHits && cacheAfter.contentDiskHits != Long.MAX_VALUE)
                cacheAfter.contentDiskHits - cacheBefore.contentDiskHits else JSONObject.NULL)
            .put("session_memory_cache_hits", if (cacheAfter.sessionMemoryHits >= cacheBefore.sessionMemoryHits && cacheAfter.sessionMemoryHits != Long.MAX_VALUE)
                cacheAfter.sessionMemoryHits - cacheBefore.sessionMemoryHits else JSONObject.NULL)
            .put("raster_cache_counter_reset", cacheAfter.contentDiskHits < cacheBefore.contentDiskHits ||
                cacheAfter.sessionMemoryHits < cacheBefore.sessionMemoryHits)
            .put("raster_cache_counters_saturated", cacheAfter.contentDiskHits == Long.MAX_VALUE || cacheAfter.sessionMemoryHits == Long.MAX_VALUE)
            .put("cache_counter_scope", "sdk_configuration_callback_and_private_content_caches_not_http_or_pixel_availability")
            .put("accepted_timing_rows", observations.count).put("queue_ms_sum", observations.queueMs)
            .put("network_ms_sum", observations.networkMs).put("queue_ms_max", observations.maxQueueMs)
            .put("network_ms_max", observations.maxNetworkMs).put("cancelled_timing_rows", observations.cancelled)
            .put("session_memory_timing_rows", observations.memory).put("invalid_timing_rows", observations.invalid)
            .put("timing_saturated", observations.saturated)
            .put("process_requested_delta", if (last.retries == opening.retries) last.requested - opening.requested else JSONObject.NULL)
            .put("attempt_changed", last.retries != opening.retries)
            .put("pixel_files_this_phase", phasePixels).put("capture_interval_target_ms", if (openingObservation) 50 else 500)
            .put("opening_after_first_second_capture_interval_target_ms", 250)
            .put("pixel_encoding_deferred_until_phase_closed", true)
            .put("additional_first_complete_callback_pixel_sample", true)
            .put("pixel_source", "android_window_pixelcopy_map_rect_scaled_160px_wide_not_sdk_snapshot")
            .put("largest_actual_capture_gap_ms", maxCaptureGapMs).put("pixel_review", "closed_opening_fixture_only_other_phases_require_visual_review")
            .put("display_gpu_fps", "not_measured").put("position_source", "fixed_public_synthetic_no_android_location_provider")
        if (openingObservation) result
            .put("pixel_classifier",if(expectedCamera!=null)NativeMapOpeningCamera.PIXEL_FIXTURE else NativeOpeningVectorPixels.FIXTURE)
            .put("renderer_background_source", "actual_native_style_before_and_after_pixelcopy")
            .put("vector_pixel_rule", "opaque_roi_differs_from_effective_background_and_is_nonuniform")
            .put("vector_geography_rule", "rendered_experience_vector_features_inside_exact_pixel_roi_before_and_after_unchanged_style")
            .put("legacy_raster_field_names_preserved", true)
            .put("opening_viewport_requirement",if(expectedCamera==null) "OSM latitude45 longitude6 zoom${NativeOpeningRasterPixels.OPENING_ZOOM} bearing0 tilt0; unchanged dimensions across PixelCopy"
                else "exact_recorded_last_camera_center_zoom_bearing_tilt_with_unchanged_pixel_roi_and_dimensions")
            .put("expected_opening_camera",expectedCamera?.let(::cameraJson) ?: JSONObject.NULL)
            .put("last_confirmed_opening_camera",confirmedOpeningCamera?.let(::cameraJson) ?: JSONObject.NULL)
            .put("opening_viewport_check", "actual_camera_and_layer_before_and_after_pixelcopy_no_wait_or_camera_mutation")
            .put("pixel_observation_window_target_ms", NativeOpeningRasterPixels.WINDOW_MS)
            .put("pixel_observation_window_complete", openingPixels.complete(observedMs))
            .put("first_capture_elapsed_realtime_ms",firstCaptureTiming())
            .put("first_pixel_request_after_view_exposure_ms", openingPixels.firstRequestMs ?: JSONObject.NULL)
            .put("first_visible_basemap_pixel_request_ms", openingPixels.firstVisibleRequestMs ?: JSONObject.NULL)
            .put("first_visible_basemap_pixel_callback_ms", openingPixels.firstVisibleCallbackMs ?: JSONObject.NULL)
            .put("basemap_visible_before_1000ms", openingPixels.visibleBeforeOneSecond())
            .put("basemap_visible_pixel_samples", openingPixels.visibleSamples)
            .put("first_visible_raster_pixel_request_ms", openingPixels.firstVisibleRequestMs ?: JSONObject.NULL)
            .put("first_visible_raster_pixel_callback_ms", openingPixels.firstVisibleCallbackMs ?: JSONObject.NULL)
            .put("last_unconfirmed_raster_pixel_request_ms", openingPixels.lastUnconfirmedRequestMs ?: JSONObject.NULL)
            .put("raster_visible_before_1000ms", openingPixels.visibleBeforeOneSecond())
            .put("seen_zone_visible_before_300ms", openingPixels.seenZoneBeforeThreeHundredMs())
            .put("raster_visible_pixel_samples", openingPixels.visibleSamples)
        s.tileEvents.forEach { (operation, count) -> result.put("sdk_tile_${operation.name}", count) }
        runCatching {
            val network = app.getSystemService(ConnectivityManager::class.java)
            val capability = network.getNetworkCapabilities(network.activeNetwork)
            result.put("network_validated", capability?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true)
                .put("network_wifi", capability?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true)
                .put("network_cellular", capability?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true)
                .put("network_vpn", capability?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true)
                .put("network_metered", network.isActiveNetworkMetered)
        }.onFailure { result.put("network_context_unavailable", true) }
        // Additional diagnostics start only after the fixed observation and its immutable
        // pixel/timing sample have closed. They never replace any acceptance field above.
        if(openingObservation && observedMs>=NativeOpeningRasterPixels.WINDOW_MS) {
            val diagnostic=try {NativeMapCacheDiagnostics.afterWindow(app,view,map,cacheEventsAt,phase)}
                catch(_:Exception) {JSONObject().put("schema","d50-post-window-cache-v1").put("status","DIAGNOSTIC_UNAVAILABLE")}
            result.put("post_window_cache_diagnostic",NativeMapCacheDiagnostics.save(folder,"$phase-cache-observation.json",diagnostic))
        }
        extra.keys().forEach { key -> result.put(key, extra.get(key)) }
        File(folder, "metrics.ndjson").appendText(result.toString() + "\n")
        instrumentation.sendStatus(0, Bundle().apply { putString("cw065", result.toString()) })
        reported = true
        return result
    }

    fun confirmedCamera():NativeMapOpeningCamera=requireNotNull(confirmedOpeningCamera) {"CW080_CONFIRMED_CAMERA_REQUIRED"}

    fun saveBaseline(observation: JSONObject,cameraContext:String,camera:NativeMapOpeningCamera) {
        check(cameraContext=="d20-cw080:$source:$run") {"CW080_CAMERA_CONTEXT_MISMATCH"}
        check(camera.exactNumbers(confirmedCamera())) {"CW080_BASELINE_MUST_USE_CONFIRMED_CAMERA"}
        // A cold opening may miss 1s yet still establish a genuinely seen zone.
        // A completed all-neutral window cannot establish a cache-reopen baseline.
        check(observation.getBoolean("pixel_observation_window_complete") &&
            observation.getInt("basemap_visible_pixel_samples") > 0) { "CW078_REOPEN_BASELINE_VISIBLE_GEOGRAPHY_REQUIRED" }
        val marker = File(root, "reopen-baseline.json")
        check(!marker.exists()) { "CW065_REOPEN_BASELINE_ALREADY_EXISTS" }
        val value = JSONObject().put("source_sha", source).put("run", run)
            .put("pid", Process.myPid()).put("process_start_elapsed_ms", Process.getStartElapsedRealtime())
            .put("finished_elapsed_ms", SystemClock.elapsedRealtime()).put("observation", observation)
            .put("camera_contract",NativeMapOpeningCamera.CONTRACT).put("camera_context",cameraContext)
            .put("last_camera",cameraJson(camera))
        check(root.isDirectory)
        marker.writeText(value.toString())
    }

    fun requireActualProcessReopen(): JSONObject {
        val value=readActualProcessReopen(source,run)
        return value.getJSONObject("observation")
    }

    override fun close() {
        try {
            if (!reported && phaseAt > 0) report(JSONObject().put("terminal_after_incomplete_phase", true))
        } finally {
            pendingPixels.forEach { if (!it.bitmap.isRecycled) it.bitmap.recycle() }
            pendingPixels.clear()
            load?.close(); load = null
            exposure.load.close()
            instrumentation.runOnMainSync {
                closed = true; querySafety.invalidate()
                lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
                view.removeOnAttachStateChangeListener(attachListener)
                view.removeOnWillStartLoadingMapListener(styleStartingListener)
                view.removeOnDidFinishRenderingFrameListener(frameListener)
                view.removeOnTileActionListener(tileListener)
                view.removeOnDidFinishLoadingStyleListener(styleListener)
                map.removeOnCameraIdleListener(idleListener)
                sdk.end(); sdk.detach()
            }
        }
    }
}
