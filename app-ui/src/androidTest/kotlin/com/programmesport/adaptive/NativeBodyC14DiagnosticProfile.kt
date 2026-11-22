package com.programmesport.adaptive

import android.os.Build
import android.os.Debug
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.system.Os
import android.view.FrameMetrics
import android.view.Window
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import org.json.JSONArray
import org.json.JSONObject

/** Explicit diagnostic collector only. ART samples managed threads; FrameMetrics are durations, not C++ stacks. */
internal class NativeBodyC14DiagnosticProfile(private val folder: File) : AutoCloseable {
    companion object {
        const val TRACE_BUFFER_BYTES = 4 * 1024 * 1024
        const val MAX_TRACE_BYTES = 16L * 1024 * 1024
        const val SAMPLE_INTERVAL_US = 2_000
        const val STAGE_CAP_MS = 30_000L
        const val FRAME_CAP = 256
    }
    private class Stage(val name: String, val trace: File) {
        val ownsTrace = AtomicBoolean(false)
        var startRequested = false
        var started = false
        var ownershipProven = false
        val stopped = CountDownLatch(1)
        @Volatile var deadlineStopped = false
        @Volatile var stopFailure: String? = null
        var deadline: ScheduledFuture<*>? = null
        var oracleStart = 0L; var oracleEnd = 0L
        var nanoStart = 0L; var nanoEnd = 0L
    }
    private data class Frame(val intended: Long, val total: Long, val layout: Long, val draw: Long,
        val sync: Long, val commands: Long, val swap: Long, val gpu: Long)
    private val stages = linkedMapOf<String, Stage>() // Runner-owned; at most scene + region.
    private val frames = ArrayList<Frame>()
    private val gate = Any()
    private var platformDrops = 0L
    private var capacityDrops = 0L
    private var frozen = false
    private val frameThread = HandlerThread("D20-C14-frames").apply { start() }
    private val deadlines = Executors.newSingleThreadScheduledExecutor { task ->
        Thread(task, "D20-C14-profile-limit").apply { isDaemon = true }
    }
    private val main = Handler(Looper.getMainLooper())
    private var registeredWindow: Window? = null // Main-owned.
    private var registeredOwner: LifecycleOwner? = null
    private var detached = false
    private var threadStopped = false
    private val listener = Window.OnFrameMetricsAvailableListener { _, metrics, dropped ->
        // FrameMetrics may be reused after this callback: copy bounded scalar values now.
        val frame = Frame(metrics.getMetric(FrameMetrics.INTENDED_VSYNC_TIMESTAMP), metrics.getMetric(FrameMetrics.TOTAL_DURATION),
            metrics.getMetric(FrameMetrics.LAYOUT_MEASURE_DURATION), metrics.getMetric(FrameMetrics.DRAW_DURATION),
            metrics.getMetric(FrameMetrics.SYNC_DURATION), metrics.getMetric(FrameMetrics.COMMAND_ISSUE_DURATION),
            metrics.getMetric(FrameMetrics.SWAP_BUFFERS_DURATION), if (Build.VERSION.SDK_INT >= 31) metrics.getMetric(FrameMetrics.GPU_DURATION) else -1)
        synchronized(gate) {
            if (!frozen) {
                platformDrops += dropped.toLong()
                if (frames.size < FRAME_CAP) frames += frame else capacityDrops++
            }
        }
    }
    private val destroyObserver = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_DESTROY) detach() }
    fun attach(window: Window, owner: LifecycleOwner) {
        check(Looper.myLooper() == Looper.getMainLooper() && registeredWindow == null)
        window.addOnFrameMetricsAvailableListener(listener, Handler(frameThread.looper))
        registeredWindow = window; registeredOwner = owner
        owner.lifecycle.addObserver(destroyObserver)
    }
    private fun detach() {
        check(Looper.myLooper() == Looper.getMainLooper())
        registeredWindow?.removeOnFrameMetricsAvailableListener(listener)
        registeredWindow = null
        registeredOwner?.lifecycle?.removeObserver(destroyObserver)
        registeredOwner = null; detached = true
    }
    private fun traceDescriptorOpen(trace: File): Boolean = File("/proc/self/fd").listFiles()?.any { descriptor ->
        try {
            val target = Os.readlink(descriptor.absolutePath)
            target.startsWith("/") && File(target).canonicalPath == trace.canonicalPath
        } catch (_: Exception) { false }
    } == true
    fun start(name: String) {
        check(name in setOf("scene", "region") && stages.size < 2 && name !in stages)
        val stage = Stage(name, File(folder, "$name.trace"))
        check(!stage.trace.exists()) { "C14_PROFILE_TRACE_MUST_BE_FRESH" }
        stages[name] = stage
        // ART can ignore a start when another trace is active without throwing. A return is not ownership.
        // No code in this collector opens this fresh file: an fd to it after start is ART's acceptance proof.
        val descriptors = requireNotNull(File("/proc/self/fd").listFiles()) { "C14_PROFILE_PROC_FD_UNREADABLE" }
        check(descriptors.any { descriptor -> try { Os.readlink(descriptor.absolutePath); true } catch (_: Exception) { false } }) {
            "C14_PROFILE_FD_LINKS_UNREADABLE"
        }
        val expected = stage.trace.canonicalPath
        stage.startRequested = true
        Debug.startMethodTracingSampling(expected, TRACE_BUFFER_BYTES, SAMPLE_INTERVAL_US)
        stage.ownershipProven = traceDescriptorOpen(stage.trace)
        check(stage.ownershipProven) { "C14_PROFILE_ART_OWNERSHIP_UNPROVEN_NO_STOP_AUTHORITY" }
        stage.started = true
        stage.ownsTrace.set(true)
        stage.deadline = deadlines.schedule(Runnable {
            stage.deadlineStopped = true
            stop(stage)
        }, STAGE_CAP_MS, TimeUnit.MILLISECONDS)
    }
    private fun stop(stage: Stage) {
        if (stage.ownsTrace.compareAndSet(true, false)) {
            try {
                check(traceDescriptorOpen(stage.trace)) { "C14_PROFILE_ART_OWNERSHIP_LOST_NO_STOP_AUTHORITY" }
                Debug.stopMethodTracing()
            }
            catch (failure: Exception) { stage.stopFailure = failure.javaClass.name }
            finally { stage.stopped.countDown() }
        }
    }
    fun finish(name: String, oracleStart: Long, oracleEnd: Long, nanoStart: Long, nanoEnd: Long) {
        val stage = requireNotNull(stages[name])
        stage.oracleStart = oracleStart; stage.oracleEnd = oracleEnd
        stage.nanoStart = nanoStart; stage.nanoEnd = nanoEnd
        stop(stage)
        stage.deadline?.cancel(false)
        check(stage.stopped.await(5, TimeUnit.SECONDS)) { "C14_PROFILE_STOP_TIMEOUT" }
        check(stage.stopFailure == null && !stage.deadlineStopped) { "C14_PROFILE_INCOMPLETE_SAMPLING" }
        check(stage.trace.isFile && stage.trace.length() in 1..MAX_TRACE_BYTES) { "C14_PROFILE_TRACE_SIZE_INVALID" }
    }
    override fun close() {
        try {
            for (stage in stages.values) {
                stop(stage); stage.deadline?.cancel(false)
                if (stage.started) check(stage.stopped.await(5, TimeUnit.SECONDS)) { "C14_PROFILE_STOP_TIMEOUT" }
            }
        } finally {
            try {
                val removed = CountDownLatch(1)
                val remove = Runnable { try { detach() } finally { removed.countDown() } }
                if (Looper.myLooper() == Looper.getMainLooper()) remove.run() else main.post(remove)
                check(removed.await(2, TimeUnit.SECONDS)) { "C14_PROFILE_LISTENER_REMOVAL_TIMEOUT" }
            } finally {
                deadlines.shutdownNow()
                frameThread.quitSafely()
                frameThread.join(2_000)
                threadStopped = !frameThread.isAlive
                synchronized(gate) { frozen = true }
                check(threadStopped && detached) { "C14_PROFILE_FRAME_CLEANUP_INCOMPLETE" }
                check(stages.values.all { !it.startRequested || (it.ownershipProven && it.stopped.count == 0L && it.stopFailure == null) }) {
                    "C14_PROFILE_SAMPLING_CLEANUP_INCOMPLETE"
                }
            }
        }
    }
    private fun metric(value: Long): Any = if (value >= 0) value else JSONObject.NULL
    fun receipt(): JSONObject = synchronized(gate) {
        val windows = JSONArray()
        for (stage in stages.values) windows.put(JSONObject().put("stage", stage.name)
            .put("oracleStartElapsedRealtimeNs", stage.oracleStart).put("oracleEndElapsedRealtimeNs", stage.oracleEnd)
            .put("frameWindowStartSystemNanoTime", stage.nanoStart).put("frameWindowEndSystemNanoTime", stage.nanoEnd)
            .put("traceFile", stage.trace.name).put("traceBytes", stage.trace.takeIf { it.isFile }?.length() ?: JSONObject.NULL)
            .put("traceCompleteness", "inspect_ART_header_for_overflow_not_automatically_certified")
            .put("samplingCleanupKnown", !stage.startRequested || (stage.ownershipProven && stage.stopped.count == 0L && stage.stopFailure == null))
            .put("ownershipProof", if (stage.ownershipProven) "ART_open_fd_to_our_fresh_trace_file" else "unproven_no_stop_authority")
            .put("watchdogStopped", stage.deadlineStopped).put("samplingStopFailure", stage.stopFailure ?: JSONObject.NULL))
        val rows = JSONArray()
        for (frame in frames) rows.put(JSONObject().put("intendedVsyncSystemNanoTime", metric(frame.intended))
            .put("totalNs", metric(frame.total)).put("layoutMeasureNs", metric(frame.layout)).put("drawNs", metric(frame.draw))
            .put("syncNs", metric(frame.sync)).put("commandIssueNs", metric(frame.commands)).put("swapBuffersNs", metric(frame.swap))
            .put("gpuNs", metric(frame.gpu)))
        JSONObject().put("managedSampling", "ART_process_Java_threads_including_Main_not_Cpp_RenderThread")
            .put("profilingPrecondition", "exclusive_process_profiler_no_concurrent_external_start_or_stop_global_ART_API_is_not_atomic")
            .put("renderingMeasurements", "Window_FrameMetrics_durations_not_thread_CPU_time_or_native_stacks")
            .put("frameWindowScope", "activity_only_excludes_region_ModalBottomSheet_dialog")
            .put("sampleIntervalUs", SAMPLE_INTERVAL_US).put("traceBufferBytes", TRACE_BUFFER_BYTES).put("maxTraceBytes", MAX_TRACE_BYTES)
            .put("samplingStageCapMs", STAGE_CAP_MS).put("frameCap", FRAME_CAP).put("windows", windows).put("frames", rows)
            .put("frameClock", "INTENDED_VSYNC_TIMESTAMP_System.nanoTime_domain_distinct_from_elapsedRealtimeNanos_oracle")
            .put("frameAssociation", "raw_frames_and_separate_windows_no_cross_clock_comparison_or_causal_attribution")
            .put("platformDroppedReports", platformDrops).put("capacityDroppedReports", capacityDrops)
            .put("listenerDetached", detached).put("frameHandlerStopped", threadStopped).put("frameSnapshotFrozen", frozen)
            .put("frameSamplesComplete", detached && threadStopped && frames.isNotEmpty() && platformDrops == 0L && capacityDrops == 0L)
    }
}
