package com.programmesport.outing

import com.programmesport.GeoPoint
import kotlin.math.*

object GhostSplits {
    fun kmSplits(samples: List<GhostSample>): List<Long> {
        if (samples.size < 2) return emptyList()
        val cumulativeM = DoubleArray(samples.size)
        var acc = 0.0
        for (i in 1 until samples.size) {
            acc += distanceM(samples[i - 1].point, samples[i].point)
            cumulativeM[i] = acc
        }
        val totalM = cumulativeM.last()
        val kmCount = Math.round(totalM / 1000.0).toInt()
        if (kmCount < 1) return emptyList()
        val splits = ArrayList<Long>(kmCount)
        var previousCrossingMs = crossingMs(samples, cumulativeM, totalM, 0.0)
        for (km in 1..kmCount) {
            val crossingMs = crossingMs(samples, cumulativeM, totalM, km * 1000.0)
            splits.add(Math.round(crossingMs - previousCrossingMs))
            previousCrossingMs = crossingMs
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
