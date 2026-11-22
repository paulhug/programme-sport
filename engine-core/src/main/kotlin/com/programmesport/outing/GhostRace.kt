package com.programmesport.outing

import com.programmesport.GeoPoint
import kotlin.math.*

data class GhostSample(val elapsedMs: Long, val point: GeoPoint)

data class GhostReading(
    val deltaSeconds: Long,
    val ghostPoint: GeoPoint,
    val ghostDistanceM: Double,
    val myDistanceM: Double,
    val finished: Boolean,
)

class GhostRace(reference: List<GhostSample>) {
    private val samples: List<GhostSample>
    private val cumulativeM: DoubleArray
    private val totalM: Double
    private val totalTimeMs: Long

    init {
        require(reference.size >= 2) { "La référence fantôme exige au moins 2 échantillons" }
        require(reference.zipWithNext().all { (a, b) -> b.elapsedMs > a.elapsedMs }) {
            "Les elapsedMs de la référence doivent être strictement croissants"
        }
        samples = reference.toList()
        cumulativeM = DoubleArray(samples.size)
        var acc = 0.0
        for (i in samples.indices) {
            if (i > 0) acc += distanceM(samples[i - 1].point, samples[i].point)
            cumulativeM[i] = acc
        }
        totalM = acc
        totalTimeMs = samples.last().elapsedMs
    }

    fun totalDistanceM(): Double = totalM

    fun totalMs(): Long = totalTimeMs

    fun read(myDistanceM: Double, myElapsedMs: Long): GhostReading {
        val ghostDistanceM = distanceAtTime(myElapsedMs)
        val ghostPoint = pointAtDistance(ghostDistanceM)
        val referenceTimeAtMyDistance = timeAtDistance(myDistanceM)
        val deltaSeconds = Math.round((referenceTimeAtMyDistance - myElapsedMs) / 1000.0)
        return GhostReading(deltaSeconds, ghostPoint, ghostDistanceM, myDistanceM, myDistanceM >= totalM)
    }

    private fun distanceAtTime(t: Long): Double {
        if (t <= samples.first().elapsedMs) return cumulativeM.first()
        if (t >= totalTimeMs) return totalM
        for (i in 0 until samples.size - 1) {
            val t1 = samples[i + 1].elapsedMs
            if (t <= t1) {
                val t0 = samples[i].elapsedMs
                val f = (t - t0).toDouble() / (t1 - t0)
                return cumulativeM[i] + (cumulativeM[i + 1] - cumulativeM[i]) * f
            }
        }
        return totalM
    }

    private fun pointAtDistance(d: Double): GeoPoint {
        if (d <= cumulativeM.first()) return samples.first().point
        if (d >= totalM) return samples.last().point
        for (i in 0 until samples.size - 1) {
            val d0 = cumulativeM[i]
            val d1 = cumulativeM[i + 1]
            if (d <= d1 && d1 > d0) {
                val f = (d - d0) / (d1 - d0)
                val p0 = samples[i].point
                val p1 = samples[i + 1].point
                return GeoPoint(p0.lat + (p1.lat - p0.lat) * f, p0.lon + (p1.lon - p0.lon) * f)
            }
        }
        return samples.last().point
    }

    private fun timeAtDistance(d: Double): Double {
        if (d <= cumulativeM.first()) return samples.first().elapsedMs.toDouble()
        if (d >= totalM) return totalTimeMs.toDouble()
        for (i in 0 until samples.size - 1) {
            val d0 = cumulativeM[i]
            val d1 = cumulativeM[i + 1]
            if (d <= d1 && d1 > d0) {
                val f = (d - d0) / (d1 - d0)
                return samples[i].elapsedMs + (samples[i + 1].elapsedMs - samples[i].elapsedMs) * f
            }
        }
        return totalTimeMs.toDouble()
    }

    private fun distanceM(a: GeoPoint, b: GeoPoint): Double {
        val dLat = Math.toRadians(b.lat - a.lat)
        val dLon = Math.toRadians(b.lon - a.lon)
        val h =
            sin(dLat / 2).pow(2) +
                cos(Math.toRadians(a.lat)) * cos(Math.toRadians(b.lat)) * sin(dLon / 2).pow(2)
        return 2 * 6_371_000.0 * asin(sqrt(h.coerceIn(0.0, 1.0)))
    }
}
