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

    @Test fun `three kilometres at constant speed give three equal splits`() {
        val splits = GhostSplits.kmSplits(straightLine(3000.0, 900_000))
        assertEquals(3, splits.size)
        for (split in splits) assertTrue(abs(split.durationMs - 300_000L) <= 1_000L)
        assertEquals(1000.0, splits[0].distanceM, 1e-9)
        assertEquals(1000.0, splits[1].distanceM, 1e-9)
        assertTrue(splits[2].distanceM in 999.0..1000.0)
    }

    @Test fun `two and a half kilometres give two full splits and one partial with its real distance`() {
        val splits = GhostSplits.kmSplits(straightLine(2500.0, 750_000))
        assertEquals(3, splits.size)
        assertEquals(1000.0, splits[0].distanceM, 1e-9)
        assertEquals(1000.0, splits[1].distanceM, 1e-9)
        assertTrue(splits[2].distanceM in 499.0..500.0)
    }

    @Test fun `four point four kilometres give four full splits and a partial of about 400 m`() {
        val splits = GhostSplits.kmSplits(straightLine(4400.0, 1_320_000))
        assertEquals(5, splits.size)
        for (i in 0..3) {
            assertEquals(1000.0, splits[i].distanceM, 1e-9)
            assertTrue(abs(splits[i].durationMs - 300_000L) <= 1_000L)
        }
        assertTrue(splits[4].distanceM in 399.0..401.0)
        assertTrue(abs(splits[4].durationMs - 120_000L) <= 1_000L)
    }

    @Test fun `fewer than two samples give no split`() {
        assertTrue(GhostSplits.kmSplits(emptyList()).isEmpty())
        assertTrue(GhostSplits.kmSplits(listOf(GhostSample(0, GeoPoint(45.0, 6.0)))).isEmpty())
    }
}
