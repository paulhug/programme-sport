package com.programmesport.chemin.c5

import com.programmesport.*

/** Optional personal timing and reported feeling. Never a level, dose or proof of carry endurance. */
object D38PersonalLoadedWalk {
    const val ID = "loaded_walk_personal_v1"
    const val VERSION = "d38-personal-loaded-walk-v1"
    const val METRIC = "loaded_walk_seconds"

    fun supports(protocol: TestProtocol): Boolean = protocol.id == ID && protocol.version == VERSION &&
        protocol.metric == METRIC && protocol.unit == "s" && protocol.guided == null && !protocol.audioRequired

    fun valid(c: ManualProtocolConditions): Boolean = c.protocol == ID &&
        c.segmentId?.let { it.isNotBlank() && it.length <= 200 && it.none { char -> char.code < 32 } } == true &&
        c.carriedKg?.let { it.isFinite() && it > 0 } == true &&
        c == ManualProtocolConditions(ID, segmentId = c.segmentId, carriedKg = c.carriedKg)

    fun benchmarkConditions(c: ManualProtocolConditions): BenchmarkConditions {
        require(valid(c)) { "Déclare l’itinéraire précis et la charge réellement portée." }
        return BenchmarkConditions("Repère personnel · itinéraire ${c.segmentId} · sac ${c.carriedKg} kg",
            warmupDose = 0, manual = c)
    }

    fun qualified(pack: Pack, result: TestResult, at: Long): Boolean {
        val protocol = pack.tests.singleOrNull { it.id == ID } ?: return false
        val c = result.conditions?.manual ?: return false
        return supports(protocol) && result.protocol == ID && result.version == VERSION && valid(c) &&
            result.value.isFinite() && result.value > 0 && result.seconds == result.value && result.at in 0..at &&
            result.rpe?.let { it.isFinite() && it in 0.0..10.0 } == true &&
            result.attempt == null && result.context == "standardized" && result.warmupDone && result.respected &&
            result.deviations.isEmpty() && result.conditions!!.warmupDose == 0 && BenchmarkReducer.validResult(result)
    }

    /** Feeling remains an observation: it neither changes matching nor derives training. */
    fun comparable(pack: Pack, left: TestResult, right: TestResult, at: Long): Boolean =
        qualified(pack, left, at) && qualified(pack, right, at) &&
            (left.id != right.id || left == right) && left.conditions!!.manual == right.conditions!!.manual
}
