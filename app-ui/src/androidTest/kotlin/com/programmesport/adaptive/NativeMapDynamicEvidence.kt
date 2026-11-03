package com.programmesport.adaptive

import android.graphics.Bitmap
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
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.abs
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
    private val openingLayer: () -> String,
) : AutoCloseable {
    companion object {
        /** Called immediately before the FIRST MapView composition, never after a cache read. */
        fun beforeFirstView(): NativeMapExposureOrigin {
            requireNativeD20Fixture(realNetwork = true)
            return NativeMapExposureOrigin(SystemClock.elapsedRealtime(), NativeTileDiagnostics.snapshot(),
                MapLibreRasterCaching.snapshot(), MapLoadCenter.state.value, NativeMapLoadWitness.begin())
        }
    }
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val args = InstrumentationRegistry.getArguments()
    private val app = instrumentation.targetContext
    private val source = args.getString("nativeSourceSha").orEmpty()
    private val run = args.getString("nativeMapDynamicRun").orEmpty()
    private val root = File(app.noBackupFilesDir, "cw065-v1/$source/$run")
    val folder = File(root, scenario)
    private var phase = "setup"
    private var phaseAt = 0L
    private var phasePixels = 0
    private var reported = true
    private var firstCompleteCaptured = false
    private var pixels = 0
    private var pixelBytes = 0L
    private var maxCaptureGapMs = 0L
    private var lastCaptureAt: Long? = null
    private var nextCaptureAt = 0L
    private data class PendingPixel(val bitmap: Bitmap, val index: Int, val row: JSONObject)
    private val pendingPixels = mutableListOf<PendingPixel>()
    private var pendingBytes = 0L
    private var openingPixels = NativeRasterOpeningWindow()
    private var load: NativeMapLoadWitness.Session? = null
    private val sdk = NativeRenderWitness()
    @Volatile private var epoch = 0L
    private var opening = MapLoadSnapshot()
    private var openingRasterCache: MapLibreRasterCacheSnapshot? = null
    private var exposureConsumed = false
    private var witnessBeginDelayMs = 0L
    private val listenerAttachedAt = SystemClock.elapsedRealtime()
    private val cameraIdle = AtomicLong()
    private var openingIdle = 0L
    private val idleListener = MapLibreMap.OnCameraIdleListener { cameraIdle.incrementAndGet() }
    private val frameListener = MapView.OnDidFinishRenderingFrameListener { complete, _, _ -> sdk.frame(complete) }
    private val tileListener = MapView.OnTileActionListener { operation, _, _, _, _, _, _ ->
        sdk.tile(NativeTileOperation.valueOf(operation.name))
    }
    private val styleListener = MapView.OnDidFinishLoadingStyleListener { sdk.ready(epoch) }

    /** Read on Main beside PixelCopy's bounds checks; never moves or waits for the camera. */
    private fun openingViewport(): JSONObject {
        val camera = map.cameraPosition
        val target = camera.target
        val layer = openingLayer()
        val matches = target != null && abs(target.latitude - 45.0) < 0.00001 &&
            abs(target.longitude - 6.0) < 0.00001 && abs(camera.zoom - 14.0) < 0.01 &&
            minOf(abs(camera.bearing), abs(camera.bearing - 360.0)) < 0.01 &&
            abs(camera.tilt) < 0.01 && layer == MapLayer.OSM.title
        return JSONObject().put("latitude", target?.latitude ?: JSONObject.NULL)
            .put("longitude", target?.longitude ?: JSONObject.NULL).put("zoom", camera.zoom)
            .put("bearing", camera.bearing).put("tilt", camera.tilt).put("layer", layer)
            .put("width_px", view.width).put("height_px", view.height)
            .put("matches_opening_fixture", matches)
    }

    init {
        requireNativeD20Fixture(realNetwork = true)
        check(args.getString("nativeMapDynamicScenario") == "cw065-v1") { "CW065_EXPLICIT_SCENARIO_REQUIRED" }
        check(args.getString("nativeMapPixelCapture") == "true") { "CW065_EXPLICIT_PIXEL_CAPTURE_REQUIRED" }
        check(run.matches(Regex("[a-z0-9][a-z0-9-]{7,39}"))) { "CW065_RUN_ID_REQUIRED" }
        check(scenario.matches(Regex("[a-z0-9-]+")))
        check(!folder.exists() && folder.mkdirs()) { "CW065_EVIDENCE_ALREADY_EXISTS_OR_UNAVAILABLE" }
        check(app.noBackupFilesDir.usableSpace >= 256L * 1024 * 1024) { "CW065_EVIDENCE_FREE_SPACE_REQUIRED" }
        instrumentation.runOnMainSync {
            check(view.isShown && view.hasWindowFocus()) { "CW065_PUBLIC_FIXTURE_NOT_FOREGROUND" }
            sdk.attach()
            view.addOnDidFinishRenderingFrameListener(frameListener)
            view.addOnTileActionListener(tileListener)
            view.addOnDidFinishLoadingStyleListener(styleListener)
            map.addOnCameraIdleListener(idleListener)
        }
    }

    fun begin(name: String, existingStyle: Boolean = true) {
        requireNativeD20Fixture(realNetwork = true)
        check(name.matches(Regex("[a-z0-9-]+")))
        val fromExposure = name == "opening" && !exposureConsumed
        if (!fromExposure) load?.close()
        phase = name
        phaseAt = if (fromExposure) exposure.elapsedMs else SystemClock.elapsedRealtime()
        check(phaseAt <= SystemClock.elapsedRealtime()) { "CW068_EXPOSURE_ORIGIN_IN_FUTURE" }
        phasePixels = 0
        check(pendingPixels.isEmpty()) { "CW068_PREVIOUS_PIXEL_PHASE_NOT_FLUSHED" }
        pendingBytes = 0
        lastCaptureAt = null
        maxCaptureGapMs = 0
        openingPixels = NativeRasterOpeningWindow()
        reported = false
        firstCompleteCaptured = false
        opening = if (fromExposure) exposure.processLoad else MapLoadCenter.state.value
        openingRasterCache = if (fromExposure) exposure.cache else MapLibreRasterCaching.snapshot()
        openingIdle = cameraIdle.get()
        load = if (fromExposure) exposure.load else NativeMapLoadWitness.begin()
        sdk.begin(if (fromExposure) exposure.tiles else NativeTileDiagnostics.snapshot())
        witnessBeginDelayMs = SystemClock.elapsedRealtime() - phaseAt
        if (fromExposure) exposureConsumed = true
        sdk.requested(++epoch)
        if (existingStyle) instrumentation.runOnMainSync {
            if (map.style?.isFullyLoaded == true) sdk.ready(epoch)
        }
        nextCaptureAt = phaseAt
    }

    fun snapshot(): NativeRenderSnapshot = requireNotNull(sdk.snapshot(SystemClock.elapsedRealtimeNanos(), NativeTileDiagnostics.snapshot()))
    fun cameraSettledSincePhase(): Boolean = cameraIdle.get() > openingIdle
    fun phaseElapsedMs(): Long = SystemClock.elapsedRealtime() - phaseAt

    /** Called by the native test's real-time frame pump. Actual timestamps and missed cadence remain visible. */
    fun pulse() {
        compose.mainClock.advanceTimeByFrame()
        val now = SystemClock.elapsedRealtime()
        // SDK completion may trigger an extra observation, but never certifies a raster.
        val firstComplete = !firstCompleteCaptured && snapshot().firstFullFrameMs != null
        if (now < nextCaptureAt && !firstComplete) return
        if (firstComplete) firstCompleteCaptured = true
        val interval = if (phase == "opening") { if (now - phaseAt < 1_000) 50L else 250L } else 500L
        nextCaptureAt = now + interval
        val bounds = Rect()
        var viewportBefore: JSONObject? = null
        instrumentation.runOnMainSync {
            check(view.isShown && view.hasWindowFocus() && view.windowToken == window.decorView.windowToken &&
                (window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE) == 0 && view.getLocalVisibleRect(bounds)) {
                "CW065_PUBLIC_MAP_LOST_FOREGROUND"
            }
            val origin = IntArray(2).also(view::getLocationInWindow)
            bounds.offset(origin[0], origin[1])
            if (phase == "opening") viewportBefore = openingViewport()
        }
        check(pixels < 320 && pixelBytes < 192L * 1024 * 1024) { "CW065_PIXEL_BUDGET_EXHAUSTED" }
        // Still the actual foreground window's MapView rectangle, scaled by PixelCopy to a
        // small explicit witness. No full-resolution PNG encoding or disk I/O occurs in the
        // timed phase: the old 1080x2265 capture/compression inflated gaps beyond one second.
        val width = 160
        val height = (bounds.height().toDouble() * width / bounds.width()).toInt().coerceIn(64, 512)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val completed = CountDownLatch(1)
        var retained = false
        try {
            val status = AtomicInteger(-1)
            val callbackAt = AtomicLong()
            var viewportAfter: JSONObject? = null
            val requestedAt = SystemClock.elapsedRealtime()
            PixelCopy.request(window, bounds, bitmap, { result ->
                callbackAt.set(SystemClock.elapsedRealtime()); status.set(result); completed.countDown()
            }, Handler(Looper.getMainLooper()))
            check(completed.await(5, TimeUnit.SECONDS) && status.get() == PixelCopy.SUCCESS) {
                "CW065_WINDOW_PIXELS_UNAVAILABLE_DO_NOT_BYPASS_WINDOW_SECURITY:${status.get()}"
            }
            instrumentation.runOnMainSync {
                check(view.isShown && view.hasWindowFocus() && view.windowToken == window.decorView.windowToken &&
                    (window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE) == 0) { "CW065_PUBLIC_MAP_LOST_FOREGROUND" }
                if (phase == "opening") viewportAfter = openingViewport()
            }
            val sample = if (phase == "opening") NativeOpeningRasterPixels.inspect(width, height, bitmap::getPixel) else null
            val fixtureMatches = viewportBefore?.getBoolean("matches_opening_fixture") == true &&
                viewportAfter?.getBoolean("matches_opening_fixture") == true &&
                viewportBefore.getInt("width_px") == viewportAfter.getInt("width_px") &&
                viewportBefore.getInt("height_px") == viewportAfter.getInt("height_px")
            if (sample != null) openingPixels.observe(requestedAt - phaseAt, callbackAt.get() - phaseAt, sample, fixtureMatches)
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
                .put("pixel_classifier", if (sample != null) NativeOpeningRasterPixels.FIXTURE else "visual_review_only")
            if (sample != null) row.put("calibrated_raster_visible", sample.visible && fixtureMatches)
                .put("pixel_criterion_satisfied", sample.visible)
                .put("opening_viewport_before_pixelcopy", viewportBefore)
                .put("opening_viewport_after_pixelcopy", viewportAfter)
                .put("opening_fixture_matches", fixtureMatches)
                .put("non_neutral_samples_by_quadrant", JSONArray(sample.nonNeutralByQuadrant))
                .put("neutral_samples_by_quadrant", JSONArray(sample.neutralByQuadrant))
                .put("pixel_count_by_quadrant", JSONArray(sample.pixelCountByQuadrant))
                .put("opaque_samples_by_quadrant", JSONArray(sample.opaqueByQuadrant))
                .put("rgb_variance", sample.rgbVariance)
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
            .put("duration_kind", if (phase == "opening") "fixed_observation_window_not_load_time" else "gestures_and_settle_not_isolated_load_time")
            .put("sdk_complete_callbacks", s.fullFrames).put("sdk_callbacks", s.frames)
            .put("pixel_timing_origin", if (phase == "opening") "immediately_before_first_map_view_composition_no_warmup" else "phase_begin")
            .put("sdk_witness_begin_after_pixel_origin_ms", witnessBeginDelayMs)
            .put("sdk_listener_attached_after_pixel_origin_ms", (listenerAttachedAt - phaseAt).coerceAtLeast(0))
            .put("sdk_events_before_listener_attachment", "not_observed")
            .put("sdk_callback_times_relative_to", "witness_begin_not_pixel_origin")
            .put("camera_idle_callbacks", cameraIdle.get() - openingIdle)
            .put("first_complete_sdk_callback_ms", s.firstFullFrameMs ?: JSONObject.NULL)
            .put("first_sdk_tile_loaded_ms", s.firstTileLoadedMs ?: JSONObject.NULL)
            .put("sdk_load_failures", s.failures).put("http_200", s.tiles.ok).put("http_304", s.tiles.revalidated)
            .put("http_429", s.tiles.throttled).put("http_503", s.tiles.unavailable)
            .put("transport_failed", s.tiles.failed).put("transport_bytes", s.tiles.bytes)
            // Configuration is reported only when the real SDK success callback applied it.
            // Private content-disk/session hits are neither SDK cache hits nor real HTTPs.
            .put("sdk_ambient_cache_target_bytes", 200L * 1024 * 1024)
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
            .put("pixel_files_this_phase", phasePixels).put("capture_interval_target_ms", if (phase == "opening") 50 else 500)
            .put("opening_after_first_second_capture_interval_target_ms", 250)
            .put("pixel_encoding_deferred_until_phase_closed", true)
            .put("additional_first_complete_callback_pixel_sample", true)
            .put("pixel_source", "android_window_pixelcopy_map_rect_scaled_160px_wide_not_sdk_snapshot")
            .put("largest_actual_capture_gap_ms", maxCaptureGapMs).put("pixel_review", "closed_opening_fixture_only_other_phases_require_visual_review")
            .put("display_gpu_fps", "not_measured").put("position_source", "fixed_public_synthetic_no_android_location_provider")
        if (phase == "opening") result
            .put("pixel_classifier", NativeOpeningRasterPixels.FIXTURE)
            .put("renderer_background_rgb", "F0EEE5")
            .put("renderer_background_channel_tolerance", NativeOpeningRasterPixels.BACKGROUND_TOLERANCE)
            .put("minimum_non_neutral_percent_per_quadrant", NativeOpeningRasterPixels.MIN_NON_NEUTRAL_PERCENT)
            .put("minimum_rgb_variance", NativeOpeningRasterPixels.MIN_RGB_VARIANCE)
            .put("opening_viewport_requirement", "OSM latitude45 longitude6 zoom14 bearing0 tilt0; unchanged dimensions across PixelCopy")
            .put("opening_viewport_check", "actual_camera_and_layer_before_and_after_pixelcopy_no_wait_or_camera_mutation")
            .put("pixel_observation_window_target_ms", NativeOpeningRasterPixels.WINDOW_MS)
            .put("pixel_observation_window_complete", openingPixels.complete(observedMs))
            .put("first_pixel_request_after_view_exposure_ms", openingPixels.firstRequestMs ?: JSONObject.NULL)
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
        extra.keys().forEach { key -> result.put(key, extra.get(key)) }
        File(folder, "metrics.ndjson").appendText(result.toString() + "\n")
        instrumentation.sendStatus(0, Bundle().apply { putString("cw065", result.toString()) })
        reported = true
        return result
    }

    fun saveBaseline(observation: JSONObject) {
        val marker = File(root, "reopen-baseline.json")
        check(!marker.exists()) { "CW065_REOPEN_BASELINE_ALREADY_EXISTS" }
        val value = JSONObject().put("source_sha", source).put("run", run)
            .put("pid", Process.myPid()).put("process_start_elapsed_ms", Process.getStartElapsedRealtime())
            .put("finished_elapsed_ms", SystemClock.elapsedRealtime()).put("observation", observation)
        check(root.isDirectory)
        marker.writeText(value.toString())
    }

    fun requireActualProcessReopen(): JSONObject {
        val marker = File(root, "reopen-baseline.json")
        check(marker.isFile && marker.length() in 1..16_384) { "CW065_REOPEN_BASELINE_REQUIRED" }
        val value = JSONObject(marker.readText())
        check(value.getString("source_sha") == source && value.getString("run") == run &&
            value.getInt("pid") != Process.myPid() &&
            Process.getStartElapsedRealtime() > value.getLong("process_start_elapsed_ms") &&
            Process.getStartElapsedRealtime() >= value.getLong("finished_elapsed_ms")) {
            "CW065_ACTUAL_PROCESS_DEATH_REQUIRED_NOT_ACTIVITY_RECREATION"
        }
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
                view.removeOnDidFinishRenderingFrameListener(frameListener)
                view.removeOnTileActionListener(tileListener)
                view.removeOnDidFinishLoadingStyleListener(styleListener)
                map.removeOnCameraIdleListener(idleListener)
                sdk.end(); sdk.detach()
            }
        }
    }
}
