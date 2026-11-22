package com.programmesport.outing

import com.programmesport.GeoPoint
import kotlin.math.*

data class KmSplit(val distanceM: Double, val durationMs: Long)

object GhostSplits {
    fun kmSplits(samples: List<GhostSample>): List<KmSplit> {
        if (samples.size < 2) return emptyList()
        val cumulativeM = DoubleArray(samples.size)
        var acc = 0.0
        for (i in 1 until samples.size) {
            acc += distanceM(samples[i - 1].point, samples[i].point)
            cumulativeM[i] = acc
        }
        val totalM = cumulativeM.last()
        if (totalM <= 0.0) return emptyList()
        val completeKm = (totalM / 1000.0).toInt()
        val splits = mutableListOf<KmSplit>()
        var previousCrossingMs = crossingMs(samples, cumulativeM, totalM, 0.0)
        var previousBoundaryM = 0.0
        for (km in 1..completeKm) {
            val boundaryM = km * 1000.0
            val crossingMs = crossingMs(samples, cumulativeM, totalM, boundaryM)
            splits.add(KmSplit(boundaryM - previousBoundaryM, Math.round(crossingMs - previousCrossingMs)))
            previousCrossingMs = crossingMs
            previousBoundaryM = boundaryM
        }
        val remainderM = totalM - previousBoundaryM
        if (remainderM > 0.0) {
            val crossingMs = crossingMs(samples, cumulativeM, totalM, totalM)
            splits.add(KmSplit(remainderM, Math.round(crossingMs - previousCrossingMs)))
        }
        return splits
    }

    private fun crossingMs(samples: List<GhostSample>, cumulativeM: DoubleArray, totalM: Double, distanceM: Double): Double {
        if (distanceM <= 0.0) return samples.first().elapsedMs.toDouble()
        if (distanceM >= totalM) return samples.last().elapsedMs.toDouble()
        for (i in 0 until samples.size - 1) {
            val d0 = cumulativeM[i]
            val d1 = cumulativeM[i + 1]
            if (distanceM <= d1 && d1 > d0) {
                val f = (distanceM - d0) / (d1 - d0)
                return samples[i].elapsedMs + (samples[i + 1].elapsedMs - samples[i].elapsedMs) * f
            }
        }
        return samples.last().elapsedMs.toDouble()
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
