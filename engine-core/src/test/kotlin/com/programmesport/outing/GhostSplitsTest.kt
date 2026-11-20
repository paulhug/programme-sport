package com.programmesport.outing

import com.programmesport.GeoPoint
import kotlin.math.abs
import org.junit.Assert.*
import org.junit.Test

class GhostSplitsTest {
    private fun straightLine(meters: Double, totalMs: Long, sampleCount: Int = 31): List<GhostSample> =
        (0 until sampleCount).map { i ->
            val f = i.toDouble() / (sampleCount - 1)
            GhostSample(
                elapsedMs = Math.round(totalMs * f),
                point = GeoPoint(45.0 + meters / 111195.0 * f, 6.0),
            )
        }

    @Test fun `three kilometres at constant speed give three 300 second splits`() {
        val splits = GhostSplits.kmSplits(straightLine(3000.0, 900_000))
        assertEquals(3, splits.size)
        for (split in splits) assertTrue(abs(split - 300_000L) <= 1_000L)
    }

    @Test fun `two and a half kilometres give two splits`() {
        val splits = GhostSplits.kmSplits(straightLine(2500.0, 750_000))
        assertEquals(2, splits.size)
    }

    @Test fun `a single sample gives no split`() {
        assertTrue(GhostSplits.kmSplits(listOf(GhostSample(0, GeoPoint(45.0, 6.0)))).isEmpty())
    }
}
