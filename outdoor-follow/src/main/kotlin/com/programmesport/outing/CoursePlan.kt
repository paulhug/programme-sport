package com.programmesport.outing

import com.programmesport.GeoPoint
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** Activité extérieure. Le moteur ne déduit pas le sport d'une allure. */
enum class OutdoorKind { RUN, WALK, HIKE, TRAIL, BIKE, MTB, LONG_DISTANCE }

enum class StageRole { LINK, LOOP, OUT_AND_BACK }

/**
 * Tronçon dont la géométrie est fournie (trace, GPX, routeur).
 * Une répétition n'est pas une deuxième copie silencieuse : [repeats] est explicite.
 * Aucune ligne droite n'est inventée entre deux lieux sans chemin.
 */
data class Stage(
    val id: String,
    val role: StageRole,
    val geometry: List<GeoPoint>,
    val repeats: Int = 1,
) {
    init {
        require(id.isNotBlank())
        require(repeats >= 1) { "répétition invalide" }
        require(geometry.all { it.valid() }) { "point invalide" }
    }
}

data class StageMeasure(
    val baseM: Double?,
    val countedM: Double?,
    val ascentM: Double?,
    val descentM: Double?,
    val elevationPartial: Boolean,
)

data class CoursePlan(
    val id: String,
    val name: String,
    val kind: OutdoorKind,
    val stages: List<Stage>,
) {
    init {
        require(id.isNotBlank())
    }

    val measures: List<StageMeasure> = stages.map { measure(it) }
    val pathAbsent: Boolean = measures.any { it.baseM == null }
    val distanceM: Double? = if (pathAbsent) null else measures.sumOf { it.countedM!! }
    val ascentM: Double? = if (measures.all { it.ascentM == null }) null else measures.sumOf { it.ascentM ?: 0.0 }
    val descentM: Double? = if (measures.all { it.descentM == null }) null else measures.sumOf { it.descentM ?: 0.0 }
    val elevationPartial: Boolean = measures.any { it.elevationPartial }

    fun addStage(stage: Stage): CoursePlan = copy(stages = stages + stage)
    fun removeStage(stageId: String): CoursePlan = copy(stages = stages.filterNot { it.id == stageId })
    fun replacePoint(stageId: String, index: Int, point: GeoPoint): CoursePlan = edit(stageId) { stage ->
        val next = stage.geometry.toMutableList()
        next[index] = point
        stage.copy(geometry = next)
    }

    fun removePoint(stageId: String, index: Int): CoursePlan = edit(stageId) { stage ->
        stage.copy(geometry = stage.geometry.filterIndexed { i, _ -> i != index })
    }

    fun insertPoint(stageId: String, index: Int, point: GeoPoint): CoursePlan = edit(stageId) { stage ->
        val next = stage.geometry.toMutableList()
        next.add(index, point)
        stage.copy(geometry = next)
    }

    private fun edit(stageId: String, block: (Stage) -> Stage): CoursePlan {
        val at = stages.indexOfFirst { it.id == stageId }
        require(at >= 0) { "tronçon absent" }
        val next = stages.toMutableList()
        next[at] = block(stages[at])
        return copy(stages = next)
    }

    companion object {
        fun measure(stage: Stage): StageMeasure {
            if (stage.geometry.size < 2) return StageMeasure(null, null, null, null, false)
            var base = 0.0
            var up = 0.0
            var down = 0.0
            var known = 0
            var missing = 0
            for (i in 0 until stage.geometry.lastIndex) {
                val a = stage.geometry[i]
                val b = stage.geometry[i + 1]
                base += metres(a, b)
                val ea = a.elevation
                val eb = b.elevation
                if (ea == null || eb == null) missing += 1
                else {
                    val d = eb - ea
                    if (d > 0) up += d else down -= d
                    known += 1
                }
            }
            val factor = if (stage.role == StageRole.OUT_AND_BACK) stage.repeats * 2 else stage.repeats
            val ascent = when {
                known == 0 -> null
                stage.role == StageRole.OUT_AND_BACK -> (up + down) * stage.repeats
                else -> up * stage.repeats
            }
            val descent = when {
                known == 0 -> null
                stage.role == StageRole.OUT_AND_BACK -> (up + down) * stage.repeats
                else -> down * stage.repeats
            }
            return StageMeasure(base, base * factor, ascent, descent, missing > 0)
        }

        /** Haversine avec écart de longitude ramené à ±180°. Les longitudes restent celles reçues. */
        fun metres(a: GeoPoint, b: GeoPoint): Double {
            val earth = 6_371_008.8
            val dLat = Math.toRadians(b.lat - a.lat)
            var dLon = b.lon - a.lon
            if (dLon > 180) dLon -= 360
            if (dLon < -180) dLon += 360
            val radLon = Math.toRadians(dLon)
            val h = sin(dLat / 2) * sin(dLat / 2) +
                cos(Math.toRadians(a.lat)) * cos(Math.toRadians(b.lat)) * sin(radLon / 2) * sin(radLon / 2)
            return 2 * earth * asin(sqrt(h.coerceIn(0.0, 1.0)))
        }
    }
}

internal fun nearly(a: Double, b: Double, tol: Double = 1e-6) = abs(a - b) <= tol
