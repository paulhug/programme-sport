package com.programmesport.adaptive

import com.programmesport.GeoPoint
import com.programmesport.outing.MeasuredTrace
import java.io.File
import java.lang.management.ManagementFactory
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

/** Actual trace encoder cost, separated from decoding/JNI/GPU/first frame or Galaxy. */
class OutdoorTraceRenderingCostTest {
    @Test fun progressiveTracePreparationPreservesAllPointsAndSourceGaps() {
        val rows=listOf(0,100,1000,10_000,20_000).map { count ->
            val segments=(0 until count).map { i -> GeoPoint(45.0+(i%1000)*.0000001,6.0+(i/1000)*.0001) }.chunked(1000)
            System.gc()
            val before=Runtime.getRuntime().totalMemory()-Runtime.getRuntime().freeMemory()
            var encoded=""
            val samples=(0..2).map {
                val start=System.nanoTime()
                val result=MeasuredTrace.geoJson(segments)
                val elapsed=(System.nanoTime()-start)/1e6
                if(encoded.isNotEmpty())assertEquals(encoded,result)
                encoded=result
                elapsed
            }
            val features=Json.parseToJsonElement(encoded).jsonObject.getValue("features").jsonArray
            assertEquals(segments.size,features.size)
            assertEquals(count,features.sumOf { it.jsonObject.getValue("geometry").jsonObject.getValue("coordinates").jsonArray.size })
            System.gc()
            val retained=Runtime.getRuntime().totalMemory()-Runtime.getRuntime().freeMemory()-before
            buildJsonObject {
                put("points",count);put("segments",segments.size);put("encoded_bytes",encoded.toByteArray().size)
                put("samples_ms",JsonArray(samples.map(::JsonPrimitive)));put("median_ms",samples.sorted()[1])
                put("retained_heap_delta_after_gc_bytes",retained)
            }
        }
        val receipt=buildJsonObject {
            put("source_sha",System.getenv("CODEX_EXECUTED_SHA") ?: "DEVELOPMENT_WORKTREE")
            put("java",System.getProperty("java.runtime.version"));put("os",System.getProperty("os.name"))
            put("processors",Runtime.getRuntime().availableProcessors());put("max_heap_bytes",Runtime.getRuntime().maxMemory())
            put("jvm_arguments",ManagementFactory.getRuntimeMXBean().inputArguments.joinToString(" "))
            put("scope","Synthetic trace encoder only, three samples per size; fixture generation and parsing excluded. Retained heap is noisy, not peak RSS. Production moved this work from Main to Default; these durations are not frame times or a Galaxy comparison.")
            put("rows",JsonArray(rows))
        }
        val folder=File("build/reports/outdoor-reliability").also {it.mkdirs()}
        File(folder,"trace-preparation.json").writeText(Json {prettyPrint=true}.encodeToString(JsonObject.serializer(),receipt)+"\n")
    }
}
