package com.programmesport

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

/** Diagnostic metadata only. No exception messages, payload, secret or user identifiers. */
class NativeDurabilityEvidence : RunListener() {
    private val tests=JSONArray()
    private var started=0L
    private var status="passed"
    private var category: String?=null
    override fun testStarted(description: Description) { started=SystemClock.elapsedRealtimeNanos();status="passed";category=null }
    override fun testFailure(failure: Failure) {status="failed";category=failure.exception.javaClass.simpleName}
    override fun testAssumptionFailure(failure: Failure) {status="skipped";category="assumption"}
    override fun testFinished(description: Description) {
        tests.put(JSONObject().put("class",description.className).put("test",description.methodName)
            .put("status",status).put("failure_category",category)
            .put("duration_ms",(SystemClock.elapsedRealtimeNanos()-started)/1_000_000.0))
        writeEvidence(false,tests.length(),(0 until tests.length()).count { tests.getJSONObject(it).getString("status")=="failed" })
    }
    override fun testRunFinished(result: Result) {
        writeEvidence(true,result.runCount,result.failureCount,result.ignoreCount)
    }
    private fun writeEvidence(complete: Boolean,count: Int,failures: Int,ignored: Int=0) {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        check(context.packageName=="com.programmesport.datalocal.test")
        val evidence=JSONObject().put("api",Build.VERSION.SDK_INT).put("abi",Build.SUPPORTED_ABIS.first())
            .put("process_pid",android.os.Process.myPid())
            .put("device_model",Build.MODEL).put("hardware",Build.HARDWARE)
            .put("level","Android instrumentation").put("complete",complete).put("run_count",count)
            .put("failure_count",failures).put("ignored_count",ignored).put("tests",tests).put("metrics",NativeDurabilityMetrics.snapshot())
        val file=AtomicFile(File(context.filesDir,if(complete)"native-durability-results.json" else "native-durability-progress.json"))
        val stream=file.startWrite()
        try {stream.write(evidence.toString(2).toByteArray());file.finishWrite(stream)}
        catch(t:Throwable) {file.failWrite(stream);throw t}
    }
}
