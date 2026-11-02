package com.programmesport.chemin.c5

import com.programmesport.*

/** Personal timing only. No capacity link, score, percentile, target speed or training prescription. */
object D37PersonalDescent {
    const val ID = "descent_segment_personal_v1"
    const val VERSION = "d37-personal-descent-v1"
    const val METRIC = "descent_segment_seconds"

    fun supports(protocol: TestProtocol): Boolean = protocol.id == ID && protocol.version == VERSION &&
        protocol.metric == METRIC && protocol.unit == "s" && protocol.guided == null && !protocol.audioRequired

    fun valid(context: ManualProtocolConditions): Boolean = context.protocol == ID &&
        context.segmentId?.let { it.isNotBlank() && it.length <= 200 && it.none { c -> c.code < 32 } } == true &&
        context.segmentDirection in setOf("forward", "reverse") && context.weather == "dry" && context.poles != null &&
        context == ManualProtocolConditions(ID, segmentId = context.segmentId, weather = "dry",
            segmentDirection = context.segmentDirection, poles = context.poles)

    fun benchmarkConditions(context: ManualProtocolConditions): BenchmarkConditions {
        require(valid(context)) { "Déclare le même segment, son sens, le temps sec et les bâtons utilisés." }
        val direction = if (context.segmentDirection == "forward") "aller" else "retour"
        val poles = if (context.poles == true) "oui" else "non"
        return BenchmarkConditions("Repère personnel · segment ${context.segmentId} · sens $direction · temps sec · bâtons : $poles",
            warmupDose = 0, manual = context)
    }

    fun qualified(pack: Pack, result: TestResult, at: Long): Boolean {
        val protocol = pack.tests.singleOrNull { it.id == ID } ?: return false
        val context = result.conditions?.manual ?: return false
        return supports(protocol) && result.protocol == ID && result.version == VERSION && valid(context) &&
            result.value.isFinite() && result.value > 0 && result.seconds == result.value && result.at in 0..at &&
            result.attempt == null && result.context == "standardized" && result.warmupDone && result.respected &&
            result.deviations.isEmpty() && result.conditions!!.warmupDose == 0 && BenchmarkReducer.validResult(result)
    }

    /** Exact typed declarations only. Neither missing fields nor human prose supply a comparison. */
    fun comparable(pack: Pack, left: TestResult, right: TestResult, at: Long): Boolean =
        qualified(pack, left, at) && qualified(pack, right, at) &&
            (left.id != right.id || left == right) && left.conditions!!.manual == right.conditions!!.manual
}
