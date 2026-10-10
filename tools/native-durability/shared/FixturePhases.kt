package com.programmesport.adaptive.bench

import kotlinx.serialization.Serializable

/** Fixture only. No names, source IDs, values, dates, paths or exception messages can enter it. */
enum class FixturePhase {
    SQLCIPHER_LIBRARY, OPEN_KEY_AUTH_SCHEMA, BEGIN_IMPORT, BUILD_SYNTHETIC_PAGE,
    INGEST_PAGE, CONFIRM_IMPORT, PREPARE_INDEX, INDEX_PAGE, READ_AND_AGGREGATE,
    ORIGINAL_READ, REOPEN_KEY_AUTH, WARM_READ_AND_AGGREGATE, VALIDATED_CACHE,
    CONCURRENT_CORRECTION, CORRECTED_READ, CLEANUP
}
@Serializable data class PhaseCost(val phase: FixturePhase, val ordinal: Int, val status: String,
    val startedMs: Long, val durationMs: Long? = null)
@Serializable data class PhaseSnapshot(val schema: Int = 1, val synthetic: Boolean = true,
    val complete: Boolean, val elapsedMs: Long, val phases: List<PhaseCost>)

class FixturePhases(private val nanoTime: () -> Long, private val write: (PhaseSnapshot) -> Unit) {
    private val origin = nanoTime()
    private val costs = mutableListOf<PhaseCost>()
    private var complete = false
    private fun elapsed() = ((nanoTime() - origin) / 1_000_000).coerceAtLeast(0)
    @Synchronized private fun publish() = write(PhaseSnapshot(complete = complete, elapsedMs = elapsed(), phases = costs.toList()))
    @Synchronized fun enter(phase: FixturePhase): Int {
        check(!complete)
        val index = costs.size
        costs += PhaseCost(phase, costs.count { it.phase == phase }, "running", elapsed())
        publish() // Persist BEFORE the operation, so a killed process identifies its unfinished phase.
        return index
    }
    @Synchronized fun leave(index: Int, success: Boolean) {
        val old = costs[index]
        check(!complete && old.status == "running")
        costs[index] = old.copy(status = if(success) "passed" else "failed", durationMs = elapsed() - old.startedMs)
        publish()
    }
    suspend fun <T> span(phase: FixturePhase, block: suspend () -> T): T {
        val index = enter(phase)
        var failure: Throwable? = null
        try { return block() }
        catch(t: Throwable) { failure = t; throw t }
        finally {
            if(failure == null) leave(index, true)
            else try { leave(index, false) } catch(recording: Throwable) { failure.addSuppressed(recording) }
        }
    }
    @Synchronized fun finish() {
        check(!complete && costs.isNotEmpty() && costs.all { it.status == "passed" })
        complete = true
        publish()
    }
}
