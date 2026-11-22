package com.programmesport.adaptive

import android.os.Build
import android.os.SystemClock
import android.util.AtomicFile
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import org.json.JSONArray
import org.json.JSONObject
import org.junit.runner.Description
import org.junit.runner.Result
import org.junit.runner.notification.Failure
import org.junit.runner.notification.RunListener

/** Metadata only; deliberately omits exception messages and all repository content. */
class NativePlatformEvidence : RunListener() {
    enum class Phase {
        FIXTURE_RESET_REQUESTED, FIXTURE_READY,
        ACTIVITY_LAUNCH_REQUESTED, ACTIVITY_READY, NOTIFICATION_CLEARED, ACTIVITY_CLOSED,
        MAP_LAUNCH_REQUESTED, MAP_ACTIVITY_READY, MAP_CONTENT_READY, MAP_OBJECT_READY, MAP_STYLE_READY, MAP_IDLE_READY, MAP_CAMERA_MOVED, MAP_TRANSFERS_CHECKED,
        SERVICE_START_REQUESTED, SERVICE_START_RUNNING,
        SERVICE_REPEAT_START_REQUESTED, SERVICE_REPEAT_START_RUNNING,
        SERVICE_PAUSE_REQUESTED, SERVICE_PAUSED,
        SERVICE_STALE_NOTIFICATION_SENT, SERVICE_STALE_NOTIFICATION_REJECTED,
        SERVICE_ABORT_REQUESTED, SERVICE_STOPPED,
        RASTER_FIRST_REQUEST, RASTER_CAMERA_MOVED, RASTER_NETWORK_REVOKED,
        RASTER_NETWORK_REENABLED, RASTER_REQUEST_RESUMED, RASTER_PIXELS_VISIBLE,
        MAP_FIRST_FRAME, MAP_FIRST_FIX, MAP_FIRST_POSITION,
        MAP_UPDATED_FIX, MAP_UPDATED_POSITION, MAP_RESUME_FRAME, MAP_RESUMED_FIX, MAP_RESUMED_POSITION,
    }
    companion object {
        @Volatile private var active: NativePlatformEvidence? = null
        internal fun phase(value: Phase) { active?.markPhase(value) }
    }
    private val cases=JSONArray()
    private var start=0L
    private var status="passed"
    private var category: String?=null
    private var current: Description?=null
    private var lastPhase: Phase?=null
    private var sampler: Thread?=null
    private var threadSamples=JSONArray()
    @Synchronized override fun testStarted(description: Description) {
        start=SystemClock.elapsedRealtimeNanos();status="passed";category=null
        current=description;lastPhase=null;active=this;threadSamples=JSONArray();writeProgress()
        val epoch=start
        sampler=Thread({
            try {
                for(delay in listOf(30_000L,60_000L,90_000L)) {
                    Thread.sleep(delay)
                    sampleThreads(epoch)
                }
            } catch(_:InterruptedException) { /* A completed case needs no more samples. */ }
            catch(_:Exception) { /* Diagnostic failure must not crash the fixture process. */ }
        },"native-fixture-sampler").apply { isDaemon=true;start() }
    }
    @Synchronized override fun testFailure(failure: Failure) {
        status="failed";category=failure.exception.javaClass.simpleName
        // A rule's teardown can mask the original body failure. Preserve code
        // identities from that outer exception too, without its message or values.
        runCatching {
            val frames=JSONArray()
            failure.exception.stackTrace.filter { frame ->
                (frame.className.startsWith("com.programmesport.") || frame.className.startsWith("androidx.") ||
                    frame.className.startsWith("android.app.") || frame.className.startsWith("android.view.") ||
                    frame.className.startsWith("org.junit.")) &&
                    frame.fileName?.matches(Regex("[A-Za-z0-9_]+\\.(kt|java)"))==true && frame.lineNumber>0
            }.take(20).forEach { frame -> frames.put(JSONObject().put("method",frame.className+"."+frame.methodName)
                .put("file",frame.fileName).put("line",frame.lineNumber)) }
            InstrumentationRegistry.getInstrumentation().sendStatus(0,android.os.Bundle().apply {putString("native_failure_frames",frames.toString())})
        }
        writeProgress()
    }
    @Synchronized override fun testAssumptionFailure(failure: Failure) {status="skipped";category="assumption";writeProgress()}
    @Synchronized private fun markPhase(value: Phase) {
        if(current==null)return
        lastPhase=value;writeProgress()
    }
    private fun writeProgress() = writeEvidence(false,cases.length(),(0 until cases.length()).count {cases.getJSONObject(it).getString("status")=="failed"})
    @Synchronized override fun testFinished(description: Description) {
        sampler?.interrupt();sampler=null
        cases.put(JSONObject().put("class",description.className).put("test",description.methodName)
            .put("status",status).put("failure_category",category)
            .put("last_phase",lastPhase?.name)
            .put("duration_ms",(SystemClock.elapsedRealtimeNanos()-start)/1_000_000.0))
        current=null;writeProgress()
    }
    @Synchronized override fun testRunFinished(result: Result) {
        sampler?.interrupt();sampler=null
        current=null;if(active===this)active=null
        writeEvidence(true,result.runCount,result.failureCount,result.ignoreCount)
    }
    /** Stack identities only: never thread names, messages, arguments or repository content. */
    @Synchronized private fun sampleThreads(epoch: Long) {
        val description=current ?: return
        if(start!=epoch)return
        val threads=JSONArray()
        Thread.getAllStackTraces().forEach { (thread,stack) ->
            val role=when {
                thread===android.os.Looper.getMainLooper().thread -> "MAIN"
                stack.any { it.className.startsWith("org.junit.") || it.className.startsWith("androidx.test.runner.") ||
                    it.className.startsWith("com.programmesport.adaptive.NativeMapScene") } -> "TEST_RUNNER"
                else -> return@forEach
            }
            val frames=JSONArray()
            stack.take(40).forEach { frame ->
                val method=frame.className+"."+frame.methodName
                if(method.matches(Regex("[A-Za-z0-9_.$]+"))) frames.put(JSONObject()
                    .put("method",method).put("line",frame.lineNumber))
            }
            threads.put(JSONObject().put("role",role).put("state",thread.state.name).put("frames",frames))
        }
        threadSamples.put(JSONObject().put("test",description.methodName).put("last_phase",lastPhase?.name)
            .put("elapsed_ms",(SystemClock.elapsedRealtimeNanos()-start)/1_000_000).put("threads",threads))
        val app=metadataApplication()
        val file=AtomicFile(File(app.filesDir,"native-platform-thread-samples.json"))
        val stream=file.startWrite()
        try {stream.write(JSONObject().put("samples",threadSamples).toString(2).toByteArray());file.finishWrite(stream)}
        catch(t:Throwable) {file.failWrite(stream);throw t}
    }
    private fun metadataApplication(): android.content.Context {
        val app=InstrumentationRegistry.getInstrumentation().targetContext.applicationContext
        val args=InstrumentationRegistry.getArguments()
        val selected=args.getString("class").orEmpty().split('#')
        val policy=NativeFiveContinuityPolicy
        if(args.getString(policy.OPT_IN)!=null || selected.firstOrNull()==policy.SUITE || current?.className==policy.SUITE) {
            check(app is SportApplication && app.packageName==D20FixturePolicy.APP) {
                "D20_FIVE_CONTINUITY_LISTENER_TARGET_REQUIRED" }
            check(selected.size==2) { "D20_FIVE_CONTINUITY_LISTENER_EXACT_SELECTION_REQUIRED" }
            checkNotNull(policy.admit(selected[0],selected[1],args.getString("durabilityPhase"),
                args.getString(policy.OPT_IN)=="true",args.getString(policy.RUN_ARGUMENT).orEmpty())) {
                "D20_FIVE_CONTINUITY_LISTENER_ADMISSION_REFUSED" }
            current?.let { description -> check(description.className==selected[0] && description.methodName==selected[1]) }
            requireNativeD20Fixture()
            return app
        }
        if(app.packageName==D20FixturePolicy.APP) {
            // Metadata is also a fixture write. Admit the actual installed app/test pair
            // before testStarted can create a progress file; this opens no data/reset scenario.
            check(app is SportApplication)
            requireNativeD20Fixture()
        } else {
            check(app is SportApplication && app.packageName=="com.programmesport.adaptive.debug")
        }
        return app
    }
    private fun writeEvidence(complete: Boolean,count: Int,failures: Int,ignored: Int=0) {
        val app=metadataApplication()
        val proof=JSONObject().put("level","Android instrumentation").put("api",Build.VERSION.SDK_INT)
            .put("abi",Build.SUPPORTED_ABIS.first()).put("process_pid",android.os.Process.myPid())
            .put("device_model",Build.MODEL).put("hardware",Build.HARDWARE)
            .put("complete",complete).put("run_count",count).put("failure_count",failures).put("ignored_count",ignored).put("tests",cases)
        current?.let { description ->
            proof.put("active_case",JSONObject().put("class",description.className).put("test",description.methodName)
                .put("status",if(status=="passed")"running" else status).put("failure_category",category)
                .put("last_phase",lastPhase?.name)
                .put("duration_ms",(SystemClock.elapsedRealtimeNanos()-start)/1_000_000.0))
        }
        val file=AtomicFile(File(app.filesDir,if(complete)"native-platform-results.json" else "native-platform-progress.json"))
        val stream=file.startWrite()
        try {stream.write(proof.toString(2).toByteArray());file.finishWrite(stream)}
        catch(t:Throwable) {file.failWrite(stream);throw t}
    }
}
