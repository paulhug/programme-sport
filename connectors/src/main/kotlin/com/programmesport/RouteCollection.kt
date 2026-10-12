package com.programmesport

import kotlin.math.abs
import kotlin.math.roundToLong

/** Keep distinct measured paths. A shared corridor is not enough to erase an alternative. */
object RouteCollection {
    fun samePath(a: RunningRoute, b: RunningRoute): Boolean {
        if (
            a.travel != b.travel ||
                a.mode != b.mode ||
                a.closed != b.closed ||
                a.points.size != b.points.size ||
                a.segments.map { it.size } != b.segments.map { it.size }
        )
            return false
        fun equal(p: GeoPoint, q: GeoPoint) =
            (p.lat * 100000).roundToLong() == (q.lat * 100000).roundToLong() &&
                (p.lon * 100000).roundToLong() == (q.lon * 100000).roundToLong()
        return a.points.indices.all { equal(a.points[it], b.points[it]) } ||
            a.points.indices.all { equal(a.points[it], b.points[b.points.lastIndex - it]) }
    }

    fun merge(
        previous: List<RunningRoute>,
        incoming: List<RunningRoute>,
        request: RouteRequest,
    ): List<RunningRoute> {
        val result = previous.toMutableList()
        for (route in incoming) {
            val index = result.indexOfFirst { it.id == route.id || samePath(it, route) }
            if (index >= 0) {
                val retained = result[index]
                result[index] = route.copy(id = retained.id, name = retained.name)
            } else {
                result +=
                    route.copy(
                        name =
                            if (request.venue == null && request.shape==RouteShape.GENERATED_LOOP) "Boucle ${result.size + 1}" else route.name
                    )
            }
        }
        val target = RouteItinerary.target(request) ?: 0.0
        return when (request.mode) {
            RunMode.HILLS ->
                result.sortedWith(
                    compareBy<RunningRoute> { it.ascentM == null }
                        .thenByDescending { it.ascentM ?: 0.0 }
                        .thenBy { abs(it.distanceM - target) }
                )
            RunMode.TRAIL ->
                result.sortedWith(
                    compareByDescending<RunningRoute> { it.trailShare ?: -1.0 }
                        .thenBy { abs(it.distanceM - target) }
                )
            else -> result.sortedBy { abs(it.distanceM - target) }
        }
    }
}

enum class RouteAttemptStatus {
    WAITING,
    RUNNING,
    FOUND,
    DUPLICATE,
    REJECTED,
    INTERRUPTED,
    NOT_TRIED,
}

data class RouteAttempt(val index: Int, val status: RouteAttemptStatus, val detail: String? = null)
