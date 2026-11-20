package com.programmesport.outing

import com.programmesport.GeoPoint
import kotlin.math.*
import org.junit.Assert.*
import org.junit.Test

class GhostRaceTest {
    private val start = GeoPoint(45.0, 6.0)
    private val end = GeoPoint(45.0 + 1000.0 / 111195.0, 6.0)

    private fun straightReference(): List<GhostSample> =
        (0..10).map { i ->
            val f = i / 10.0
            GhostSample(
                elapsedMs = i * 30_000L,
                point = GeoPoint(start.lat + (end.lat - start.lat) * f, start.lon + (end.lon - start.lon) * f),
            )
        }

    private fun distanceM(a: GeoPoint, b: GeoPoint): Double {
        val dLat = Math.toRadians(b.lat - a.lat)
        val dLon = Math.toRadians(b.lon - a.lon)
        val h =
            sin(dLat / 2).pow(2) +
                cos(Math.toRadians(a.lat)) * cos(Math.toRadians(b.lat)) * sin(dLon / 2).pow(2)
        return 2 * 6_371_000.0 * asin(sqrt(h.coerceIn(0.0, 1.0)))
    }

    @Test fun `at half distance and half time the delta is zero`() {
        val race = GhostRace(straightReference())
        assertEquals(0L, race.read(500.0, 150_000).deltaSeconds)
    }

    @Test fun `ten seconds ahead of the ghost at half distance`() {
        val race = GhostRace(straightReference())
        assertEquals(10L, race.read(500.0, 140_000).deltaSeconds)
    }

    @Test fun `ten seconds behind the ghost at half distance`() {
        val race = GhostRace(straightReference())
        assertEquals(-10L, race.read(500.0, 160_000).deltaSeconds)
    }

    @Test fun `at the finish the reading is finished and ten seconds ahead`() {
        val race = GhostRace(straightReference())
        val reading = race.read(1000.0, 290_000)
        assertTrue(reading.finished)
        assertEquals(10L, reading.deltaSeconds)
    }

    @Test fun `ghost point at half time is within one metre of the geographic midpoint`() {
        val race = GhostRace(straightReference())
        val midpoint = GeoPoint((start.lat + end.lat) / 2, (start.lon + end.lon) / 2)
        val reading = race.read(500.0, 150_000)
        assertTrue(distanceM(reading.ghostPoint, midpoint) < 1.0)
    }

    @Test fun `single sample or non increasing times are rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            GhostRace(listOf(GhostSample(0, start)))
        }
        assertThrows(IllegalArgumentException::class.java) {
            GhostRace(listOf(GhostSample(0, start), GhostSample(0, end)))
        }
        assertThrows(IllegalArgumentException::class.java) {
            GhostRace(listOf(GhostSample(0, start), GhostSample(10_000, end), GhostSample(5_000, end)))
        }
    }
}
