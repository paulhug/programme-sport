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
import org.json.JSONObject
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView

/** Fixed, map-only synthetic D20 evidence. Never screenshots another app/window, never clears a cache.
 * Pixel files are witnesses for subsequent visual review, not an invented blank-tile classifier.
 */
internal class NativeMapDynamicEvidence(
    private val compose: ComposeTestRule,
    private val view: MapView,
    private val map: MapLibreMap,
    private val window: Window,
    scenario: String,
) : AutoCloseable {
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
    private var load: NativeMapLoadWitness.Session? = null
    private val sdk = NativeRenderWitness()
    @Volatile private var epoch = 0L
    private var opening = MapLoadSnapshot()
    private val cameraIdle = AtomicLong()
    private var openingIdle = 0L
    private val idleListener = MapLibreMap.OnCameraIdleListener { cameraIdle.incrementAndGet() }
    private val frameListener = MapView.OnDidFinishRenderingFrameListener { complete, _, _ -> sdk.frame(complete) }
    private val tileListener = MapView.OnTileActionListener { operation, _, _, _, _, _, _ ->
        sdk.tile(NativeTileOperation.valueOf(operation.name))
    }
    private val styleListener = MapView.OnDidFinishLoadingStyleListener { sdk.ready(epoch) }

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
        load?.close()
        phase = name
        phaseAt = SystemClock.elapsedRealtime()
        phasePixels = 0
        reported = false
        firstCompleteCaptured = false
        opening = MapLoadCenter.state.value
        openingIdle = cameraIdle.get()
        load = NativeMapLoadWitness.begin()
        sdk.begin(NativeTileDiagnostics.snapshot())
        sdk.requested(++epoch)
        if (existingStyle) instrumentation.runOnMainSync {
            if (map.style?.isFullyLoaded == true) sdk.ready(epoch)
        }
        nextCaptureAt = phaseAt
    }

    fun snapshot(): NativeRenderSnapshot = requireNotNull(sdk.snapshot(SystemClock.elapsedRealtimeNanos(), NativeTileDiagnostics.snapshot()))
    fun cameraSettledSincePhase(): Boolean = cameraIdle.get() > openingIdle

    /** Called by the native test's real-time frame pump. Actual timestamps and missed cadence remain visible. */
    fun pulse() {
        compose.mainClock.advanceTimeByFrame()
        val now = SystemClock.elapsedRealtime()
        // One additional real-window sample at the first complete SDK callback can resolve
        // the 300ms reopening target; a 500ms periodic sample alone cannot certify it.
        val firstComplete = !firstCompleteCaptured && snapshot().firstFullFrameMs != null
        if (now < nextCaptureAt && !firstComplete) return
        if (firstComplete) firstCompleteCaptured = true
        nextCaptureAt = now + 500
        val bounds = Rect()
        instrumentation.runOnMainSync {
            check(view.isShown && view.hasWindowFocus() && view.windowToken == window.decorView.windowToken &&
                (window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE) == 0 && view.getLocalVisibleRect(bounds)) {
                "CW065_PUBLIC_MAP_LOST_FOREGROUND"
            }
            val origin = IntArray(2).also(view::getLocationInWindow)
            bounds.offset(origin[0], origin[1])
        }
        check(pixels < 320 && pixelBytes < 192L * 1024 * 1024) { "CW065_PIXEL_BUDGET_EXHAUSTED" }
        // Copy the actual D20 Android window's composed MapView rectangle. Unlike a full-display
        // screenshot, a foreground race can never copy another application's pixels.
        val bitmap = Bitmap.createBitmap(bounds.width(), bounds.height(), Bitmap.Config.ARGB_8888)
        val completed = CountDownLatch(1)
        try {
            val status = AtomicInteger(-1)
            PixelCopy.request(window, bounds, bitmap, { result -> status.set(result); completed.countDown() }, Handler(Looper.getMainLooper()))
            check(completed.await(5, TimeUnit.SECONDS) && status.get() == PixelCopy.SUCCESS) {
                "CW065_WINDOW_PIXELS_UNAVAILABLE_DO_NOT_BYPASS_WINDOW_SECURITY:${status.get()}"
            }
            instrumentation.runOnMainSync {
                check(view.isShown && view.hasWindowFocus() && view.windowToken == window.decorView.windowToken &&
                    (window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE) == 0) { "CW065_PUBLIC_MAP_LOST_FOREGROUND" }
            }
            val file = File(folder, String.format(java.util.Locale.ROOT, "%04d-%s.png", pixels, phase))
            file.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
            pixelBytes += file.length()
            check(pixelBytes <= 192L * 1024 * 1024) { "CW065_PIXEL_BUDGET_EXHAUSTED" }
        } finally {
            // A timed-out asynchronous native copy may still own this buffer. Do not recycle
            // it under that operation; a failure stops this bounded test and the buffer is GC-owned.
            if (completed.count == 0L) bitmap.recycle()
        }
        lastCaptureAt?.let { maxCaptureGapMs = maxOf(maxCaptureGapMs, now - it) }
        lastCaptureAt = now
        pixels++; phasePixels++
        val line = JSONObject().put("phase", phase).put("at_elapsed_ms", now)
            .put("phase_elapsed_ms", now - phaseAt).put("capture_finished_elapsed_ms", SystemClock.elapsedRealtime())
            .put("trigger", if (firstComplete) "first_complete_sdk_callback_extra_sample" else "periodic_500ms")
            .put("file_index", pixels - 1).put("sdk_complete_callbacks", snapshot().fullFrames)
            .put("active_transport_requests", GuardedMapResources.activeRequests)
        File(folder, "pixels.ndjson").appendText(line.toString() + "\n")
    }

    fun report(extra: JSONObject = JSONObject()): JSONObject {
        val s = snapshot()
        // Close first: the published phase sample is immutable and collection is inactive
        // between phases. A late row cannot silently alter an already-reported observation.
        val witness = requireNotNull(load)
        witness.close()
        val observations = witness.snapshot()
        val last = MapLoadCenter.state.value
        val result = JSONObject().put("schema", "cw065-v1").put("source_sha", source).put("phase", phase)
            .put("artifact_directory", "no_backup/cw065-v1/$source/$run/${folder.name}")
            .put("device_model", Build.MODEL).put("android_api", Build.VERSION.SDK_INT)
            .put("emulator_hardware_hint", Build.HARDWARE in setOf("ranchu", "goldfish"))
            .put("density_dpi", app.resources.displayMetrics.densityDpi)
            .put("font_scale", app.resources.configuration.fontScale)
            .put("map_width_px", view.width).put("map_height_px", view.height)
            .put("duration_ms", SystemClock.elapsedRealtime() - phaseAt)
            .put("sdk_complete_callbacks", s.fullFrames).put("sdk_callbacks", s.frames)
            .put("camera_idle_callbacks", cameraIdle.get() - openingIdle)
            .put("first_complete_sdk_callback_ms", s.firstFullFrameMs ?: JSONObject.NULL)
            .put("first_sdk_tile_loaded_ms", s.firstTileLoadedMs ?: JSONObject.NULL)
            .put("sdk_load_failures", s.failures).put("http_200", s.tiles.ok).put("http_304", s.tiles.revalidated)
            .put("http_429", s.tiles.throttled).put("http_503", s.tiles.unavailable)
            .put("transport_failed", s.tiles.failed).put("transport_bytes", s.tiles.bytes)
            .put("accepted_timing_rows", observations.count).put("queue_ms_sum", observations.queueMs)
            .put("network_ms_sum", observations.networkMs).put("queue_ms_max", observations.maxQueueMs)
            .put("network_ms_max", observations.maxNetworkMs).put("cancelled_timing_rows", observations.cancelled)
            .put("session_memory_timing_rows", observations.memory).put("invalid_timing_rows", observations.invalid)
            .put("timing_saturated", observations.saturated)
            .put("process_requested_delta", if (last.retries == opening.retries) last.requested - opening.requested else JSONObject.NULL)
            .put("attempt_changed", last.retries != opening.retries)
            .put("pixel_files_this_phase", phasePixels).put("capture_interval_target_ms", 500)
            .put("additional_first_complete_callback_pixel_sample", true)
            .put("pixel_source", "android_window_pixelcopy_map_rect_not_sdk_snapshot")
            .put("largest_actual_capture_gap_ms", maxCaptureGapMs).put("pixel_review", "required_not_automatically_classified")
            .put("display_gpu_fps", "not_measured").put("position_source", "fixed_public_synthetic_no_android_location_provider")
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
            load?.close(); load = null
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
