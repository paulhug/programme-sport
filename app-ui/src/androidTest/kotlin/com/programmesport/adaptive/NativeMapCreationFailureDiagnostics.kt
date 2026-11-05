package com.programmesport.adaptive

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.view.SurfaceView
import android.view.TextureView
import android.view.View
import android.view.ViewGroup
import android.view.Window
import org.json.JSONArray
import org.json.JSONObject
import org.maplibre.android.maps.MapView
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

/** Post-observation fixture diagnostics only. No SDK/native-map query, camera, listener or resource replacement. */
internal object NativeMapCreationFailureDiagnostics {
    data class Environment(val interactive: Boolean?, val keyguardLocked: Boolean?, val deviceLocked: Boolean?)
    /** Observe admission context before the host; no SDK/key/cache preparation and no new admission rule. */
    fun environment(context: Context): Environment = Environment(
        runCatching { context.getSystemService(PowerManager::class.java)?.isInteractive }.getOrNull(),
        runCatching { context.getSystemService(KeyguardManager::class.java)?.isKeyguardLocked }.getOrNull(),
        runCatching { context.getSystemService(KeyguardManager::class.java)?.isDeviceLocked }.getOrNull())
    private fun Environment.json() = JSONObject().put("screen_interactive", interactive ?: JSONObject.NULL)
        .put("keyguard_locked", keyguardLocked ?: JSONObject.NULL).put("device_locked", deviceLocked ?: JSONObject.NULL)

    fun capture(context: Context, activity: Activity?, window: Window?, observed: MapView?, firstIdentity: Int?,
        createdAtStart: Int, destroyedAtStart: Int, createdNow: Int, destroyedNow: Int,
        beforeHost: Environment, creationProbe: NativeMapCreationProbe? = null, lifecycle: () -> String?): JSONObject {
        check(Looper.myLooper() != Looper.getMainLooper()) { "TERMINAL_DIAGNOSTIC_MUST_NOT_WAIT_ON_MAIN" }
        val started = SystemClock.elapsedRealtimeNanos()
        val result = JSONObject().put("schema", "cw065-map-creation-failure-v1")
            .put("after_original_failure_only", true).put("not_a_product_fix", true)
            .put("instantaneous_java_stacks_only", true).put("native_frames_not_unwound", true)
            .put("before_host_environment", beforeHost.json()).put("terminal_environment", environment(context).json())
            .put("created_before_host", createdAtStart).put("destroyed_before_host", destroyedAtStart)
            .put("created_at_failure", createdNow).put("destroyed_at_failure", destroyedNow)
            .put("first_discovered_view_identity", firstIdentity ?: JSONObject.NULL)
            .put("last_observed_view_identity", observed?.let(System::identityHashCode) ?: JSONObject.NULL)
        result.put("java_stacks", try {
            val stacks = NativeMapFailureStacks.summarize(Thread.getAllStackTraces(), Looper.getMainLooper().thread)
            JSONObject().put("status", "CAPTURED").put("main_captured", stacks.mainCaptured)
                .put("renderer_threads_observed", stacks.rendererThreadsObserved)
                .put("renderer_threads_truncated", stacks.rendererThreadsTruncated)
                .put("stacks", JSONArray().also { rows -> stacks.stacks.forEach { stack ->
                    rows.put(JSONObject().put("role", stack.role).put("state", stack.state).put("truncated", stack.truncated)
                        .put("frames", JSONArray().also { frames -> stack.frames.forEach { frame ->
                            frames.put(JSONObject().put("class", frame.codeClass).put("method", frame.method)
                                .put("line", frame.line ?: JSONObject.NULL).put("native", frame.native))
                        } }))
                } })
        } catch (_: Exception) { JSONObject().put("status", "UNAVAILABLE") })
        result.put("creation_probe", creationTrace(creationProbe?.snapshot()))
        result.put("main_view_snapshot", mainSnapshot(activity, window, observed, lifecycle))
        return result.put("diagnostic_elapsed_ms", (SystemClock.elapsedRealtimeNanos() - started) / 1_000_000)
            .put("main_wait_limit_ms", 500).put("diagnostic_cost_outside_opening_window", true)
    }

    /** Serialize an already frozen RAM snapshot only after the observation window/terminal failure. */
    fun creationTrace(snapshot:NativeMapCreationSnapshot?):JSONObject {
        if(snapshot==null)return JSONObject().put("status","DISABLED")
        return JSONObject().put("status","CAPTURED").put("opt_in_d20_debug_only",true)
                .put("surface_callbacks_not_interposed",true).put("dropped",snapshot.dropped)
                .put("timestamps_out_of_publication_order",snapshot.timestampsOutOfPublicationOrder)
                .put("buckets",JSONArray().also { rows -> snapshot.buckets.forEach { bucket ->
                    rows.put(JSONObject().put("event",bucket.event.name).put("view_identity",bucket.viewIdentity ?: JSONObject.NULL)
                        .put("count",bucket.count).put("first_sequence",bucket.firstSequence).put("last_sequence",bucket.lastSequence)
                        .put("first_elapsed_realtime_ns",bucket.firstNanos).put("last_elapsed_realtime_ns",bucket.lastNanos)
                        .put("first_on_main",bucket.firstMain).put("last_on_main",bucket.lastMain)
                        .put("first_lifetime_alive",bucket.firstAlive ?: JSONObject.NULL).put("last_lifetime_alive",bucket.lastAlive ?: JSONObject.NULL))
                } })
    }

    private fun mainSnapshot(activity: Activity?, window: Window?, observed: MapView?, lifecycle: () -> String?): JSONObject {
        val handler = Handler(Looper.getMainLooper())
        val active = AtomicBoolean(true)
        val latch = CountDownLatch(1)
        val value = AtomicReference<JSONObject>()
        val action = Runnable {
            if (!active.get()) return@Runnable
            val snapshot = try {
                val root = window?.decorView ?: activity?.window?.decorView
                val maps = JSONArray(); val surfaces = JSONArray()
                val pending = java.util.ArrayDeque<View>()
                root?.let(pending::add)
                var visited = 0
                var observedInTree = false
                var omittedChildren = false
                var mapCount = 0
                var surfaceCount = 0
                while (pending.isNotEmpty() && visited < 512 && active.get()) {
                    val view = pending.removeFirst(); visited++
                    if (view === observed) observedInTree = true
                    fun viewState(kind: String) = JSONObject().put("kind", kind).put("identity", System.identityHashCode(view))
                        .put("attached", view.isAttachedToWindow).put("shown", view.isShown)
                        .put("width", view.width).put("height", view.height).put("hardware_accelerated", view.isHardwareAccelerated)
                    when (view) {
                        is MapView -> { mapCount++; if (maps.length() < 8) maps.put(viewState("MAP_VIEW")) }
                        is TextureView -> { surfaceCount++; if (surfaces.length() < 16) surfaces.put(viewState("TEXTURE_VIEW")
                            .put("texture_available", view.isAvailable).put("surface_texture_present", view.surfaceTexture != null)
                            .put("surface_valid", JSONObject.NULL).put("surface_valid_reason", "NO_OWNED_SURFACE_API_NO_SURFACE_CREATED")) }
                        is SurfaceView -> { surfaceCount++; if (surfaces.length() < 16) surfaces.put(viewState("SURFACE_VIEW")
                            .put("surface_valid", runCatching { view.holder.surface.isValid }.getOrNull() ?: JSONObject.NULL)) }
                    }
                    if (view is ViewGroup) for (index in 0 until view.childCount) {
                        if (pending.size >= 512) { omittedChildren = true; break }
                        pending.addLast(view.getChildAt(index))
                    }
                }
                JSONObject().put("status", "CAPTURED").put("lifecycle", lifecycle() ?: JSONObject.NULL)
                    .put("activity_present", activity != null).put("activity_destroyed", activity?.isDestroyed ?: JSONObject.NULL)
                    .put("activity_finishing", activity?.isFinishing ?: JSONObject.NULL)
                    .put("activity_changing_configuration", activity?.isChangingConfigurations ?: JSONObject.NULL)
                    .put("window_present", root != null).put("window_has_focus", root?.hasWindowFocus() ?: JSONObject.NULL)
                    .put("window_visibility", root?.windowVisibility ?: JSONObject.NULL)
                    .put("observed_view_in_current_tree", if (observed == null) JSONObject.NULL else if (observedInTree) true
                        else if (pending.isNotEmpty() || omittedChildren) JSONObject.NULL else false)
                    .put("tree_nodes_observed", visited).put("tree_truncated", pending.isNotEmpty() || omittedChildren)
                    .put("map_views_observed", mapCount).put("map_views_truncated", mapCount > maps.length())
                    .put("surface_views_observed", surfaceCount).put("surface_views_truncated", surfaceCount > surfaces.length())
                    .put("map_views", maps).put("surface_views", surfaces)
            } catch (_: Exception) { JSONObject().put("status", "MAIN_READ_UNAVAILABLE") }
            if (active.get()) value.set(snapshot)
            latch.countDown()
        }
        return try {
            if (!handler.post(action)) JSONObject().put("status", "MAIN_POST_REFUSED")
            else if (!latch.await(500, TimeUnit.MILLISECONDS)) JSONObject().put("status", "MAIN_TIMEOUT")
            else value.get() ?: JSONObject().put("status", "MAIN_UNAVAILABLE")
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt(); JSONObject().put("status", "INTERRUPTED")
        } finally {
            active.set(false); handler.removeCallbacks(action)
        }
    }

    fun save(context: Context, source: String, run: String, scenario: String, report: JSONObject): JSONObject = try {
        require(source.matches(Regex("[0-9a-f]{40}")) && run.matches(Regex("[a-z0-9][a-z0-9-]{7,39}")) &&
            scenario.matches(Regex("[a-z0-9-]{1,64}")))
        report.put("source_sha", source).put("run", run).put("scenario", scenario)
            .put("recorded_at_utc", java.time.Instant.now().toString())
        val bytes = report.toString(2).toByteArray(Charsets.UTF_8)
        require(bytes.size <= 128 * 1024)
        val relative = "cw065-setup-failure-v1/$source/$run/$scenario-${SystemClock.elapsedRealtimeNanos()}.json"
        val file = File(context.noBackupFilesDir, relative)
        check(file.parentFile!!.mkdirs() || file.parentFile!!.isDirectory)
        check(file.createNewFile())
        file.outputStream().use { it.write(bytes) }
        JSONObject().put("status", "SAVED").put("relative_path", relative).put("bytes", bytes.size)
            .put("sha256", MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) })
    } catch (_: Exception) { JSONObject().put("status", "ARTIFACT_UNAVAILABLE") }
}
