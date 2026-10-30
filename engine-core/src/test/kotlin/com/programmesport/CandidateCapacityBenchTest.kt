package com.programmesport

import java.io.File
import java.lang.management.ManagementFactory
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

/** Reproducible synthetic host measurements; no claim about Galaxy, native RAM or UI. */
class CandidateCapacityBenchTest {
    private val f = C3Fixtures
    private val output = File(f.root, "engine-core/build/reports/chemin-c3").also { it.mkdirs() }
    private fun usedHeap() = Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()

    @Test fun progressiveJournalsRemainDeterministicAndBounded() {
        val registry = f.registry()
        val selections = listOf(f.selection(), CapacitySelection("energy.threshold", mapOf("modality" to "run")),
            CapacitySelection("muscle.grip_strength"))
        val context = f.context().copy(maxEvidencePerCapacity = 64)
        f.read(selections = selections, registry = registry, context = context)
        val rows = listOf(0, 1, 100, 1000, 10_000, 20_000).map { count ->
            val activities = (0 until count).map { index ->
                f.activity("synthetic-$index", f.now - (index + 1L) * 2 * 3600000L,
                    sport = listOf("run", "bike", "swim", "walk")[index % 4])
            }
            val journal = f.journal(activities)
            val durations = mutableListOf<Double>()
            System.gc()
            val before = usedHeap()
            val heapPools = ManagementFactory.getMemoryPoolMXBeans().filter { it.type == java.lang.management.MemoryType.HEAP }
            heapPools.forEach { it.resetPeakUsage() }
            val firstStart = System.nanoTime()
            val first = f.read(journal, selections, context, registry)
            durations += (System.nanoTime() - firstStart) / 1e6
            repeat(2) {
                val start = System.nanoTime()
                val repeated = f.read(journal, selections, context, registry)
                durations += (System.nanoTime() - start) / 1e6
                assertEquals(first, repeated)
            }
            System.gc()
            val retainedDelta = usedHeap() - before
            assertTrue(first.states.all { it.evidence.size <= 64 && it.value == null })
            assertFalse(first.writes)
            buildJsonObject {
                put("activities", count); put("samples_ms", JsonArray(durations.map(::JsonPrimitive)))
                put("median_ms", durations.sorted()[1]); put("retained_heap_delta_after_gc_bytes", retainedDelta)
                put("evidence_rows_returned", first.states.sumOf { it.evidence.size })
                put("heap_pool_peaks_bytes", JsonObject(heapPools.associate { it.name to JsonPrimitive(it.peakUsage.used) }))
            }
        }
        val data = buildJsonObject {
            put("executed_sha", System.getenv("CODEX_EXECUTED_SHA") ?: "WORKTREE_DEVELOPMENT")
            put("java", System.getProperty("java.runtime.version")); put("vm", System.getProperty("java.vm.name"))
            put("os", System.getProperty("os.name") + " " + System.getProperty("os.arch"))
            put("processors", Runtime.getRuntime().availableProcessors()); put("max_heap_bytes", Runtime.getRuntime().maxMemory())
            put("jvm_arguments", ManagementFactory.getRuntimeMXBean().inputArguments.joinToString(" "))
            put("conditions", "One warm-up empty read; 3 complete uncached reads per size; generation/registry loading excluded. Retained heap after GC is noisy, not peak RSS. Synthetic 2h spacing, five-year window, 64 detail rows per capacity; excess detail prevents conclusions. No Galaxy claim.")
            put("samples", JsonArray(rows))
        }
        File(output, "performance.json").writeText(Json { prettyPrint = true }.encodeToString(JsonObject.serializer(), data) + "\n")
        println(data)
    }

    @Test fun fiveAmbitionsExportReadingsAndUnresolvedDependencies() {
        val registry = f.registry()
        val journal = f.journal(activities = listOf(f.activity()), tests = listOf(f.test(), f.test("hang", 40.0, protocolId = "hang_max")))
        val rows = f.demos().map { (phrase, selections) ->
            val report = f.read(journal, selections, registry = registry)
            assertFalse(report.runtimeEnabled); assertFalse(report.dispatchEnabled); assertFalse(report.writes)
            assertTrue(report.states.all { it.value == null })
            buildJsonObject {
                put("phrase", phrase)
                put("states", JsonArray(report.states.map { state -> buildJsonObject {
                    put("capacity", state.selection.capacityId); put("facets", JsonObject(state.selection.facets.mapValues { JsonPrimitive(it.value) }))
                    put("scope", state.selection.scopeId); put("nature", state.nature.name); put("value", JsonNull)
                    put("explanation_fr", state.explanationFr)
                    put("absent_reasons", JsonArray(state.absentReasons.map(::JsonPrimitive)))
                    put("limits", JsonArray(state.limits.map(::JsonPrimitive)))
                    put("evidence", JsonArray(state.evidence.map { reading -> buildJsonObject {
                        put("id", reading.evidence.id); put("nature", reading.evidence.nature.name)
                        put("comparison", reading.comparison.name); put("freshness", reading.freshness.name)
                        put("facts", JsonArray(reading.evidence.data.map { d -> buildJsonObject { put("metric", d.metric); put("value", d.value); put("unit", d.unit) } }))
                        put("sources", JsonArray(reading.evidence.sources.map { s -> buildJsonObject { put("id", s.id); put("kind", s.kind); put("at", s.at) } }))
                        put("limits", JsonArray(reading.evidence.limits.map(::JsonPrimitive)))
                    } }))
                } }))
                put("questions", JsonArray(report.questions.map { JsonPrimitive(it.promptFr) }))
                put("deferred_questions", JsonArray(report.deferredQuestions.map { JsonPrimitive(it.whyFr) }))
                put("measurements", JsonArray(report.measurements.map { m -> buildJsonObject {
                    put("protocol", m.protocolId); put("version", m.protocolVersion); put("metric", m.metric); put("unit", m.unit)
                    put("status", m.status.name); put("qualification", m.qualification); put("provenance", m.provenance)
                } }))
                put("unresolved", "Claude: C1 unregistered scopes/facets, M4 approval, validity policy; C2 closed, C4 deferred. No programme or event numbers generated.")
            }
        }
        File(output, "demos.json").writeText(Json { prettyPrint = true }.encodeToString(JsonArray.serializer(), JsonArray(rows)) + "\n")
    }
}
