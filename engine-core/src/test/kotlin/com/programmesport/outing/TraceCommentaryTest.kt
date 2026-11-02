package com.programmesport.outing

import org.junit.Assert.*
import org.junit.Test

class TraceCommentaryTest {
    // Un pas de 0,0009° de latitude ≈ 100 m. Chaque pas dure [secondsPerStep] secondes.
    private fun run(steps: Int, secondsPerStep: Long, startLat: Double = 45.0, startMs: Long = 0, elevation: (Int) -> Double? = { null }) =
        (0..steps).map { i -> GpsSample(startLat + i * 0.0009, 6.0, startMs + i * secondsPerStep * 1000, 5.0, elevation(i), SampleUse.ACCEPTED) }

    @Test fun splitsFollowTheKilometres() {
        val first = run(20, 30)            // 2 km à ~5:00/km
        val second = run(10, 24, startLat = 45.0 + 20 * 0.0009, startMs = 600_000).drop(1) // 1 km à ~4:00/km
        val f = TraceCommentary.facts(first + second, emptyList(), plannedM = 3000.0)!!
        assertEquals(3, f.splits.size)
        assertTrue(f.splits.toString(), f.splits.take(2).all { it.seconds in 295..305 })
        assertTrue(f.splits.toString(), f.splits[2].seconds in 230..250)
        val lines = TraceCommentary.linesFr(f)
        assertTrue(lines.joinToString("\n"), lines.any { it.startsWith("Kilomètre le plus rapide : km 3") })
        assertTrue(lines.joinToString("\n"), lines.any { it.contains("seconde moitié plus rapide") })
        assertTrue(lines.joinToString("\n"), lines.any { it.startsWith("Prévu : 3,00 km") })
    }

    @Test fun aPauseIsNeverBridged() {
        val before = run(10, 30)
        val after = run(10, 30, startLat = 45.0 + 15 * 0.0009, startMs = 3_600_000)
        val marks = listOf(OutingMark(OutingMarkKind.PAUSE, 400_000, afterSamples = before.size))
        val f = TraceCommentary.facts(before + after, marks, null)!!
        assertEquals(1, f.cuts)
        assertTrue("ni les 500 m ni l'heure de pause ne comptent : $f", f.distanceM in 1950.0..2050.0 && f.movingSeconds == 600L)
        assertTrue(TraceCommentary.linesFr(f).last().startsWith("1 coupure"))
    }

    @Test fun gpsNoiseDoesNotAddClimb() {
        assertEquals(0.0, TraceCommentary.ascent(listOf(100.0, 101.5, 99.0, 101.0, 100.0))!!, 0.0)
        assertEquals(50.0, TraceCommentary.ascent(listOf(100.0, 110.0, 120.0, 118.0, 150.0))!!, 0.0)
    }

    @Test fun rejectedPointsAloneGiveNothing() {
        val bad = run(5, 30).map { it.copy(use = SampleUse.JUMP) }
        assertNull(TraceCommentary.facts(bad, emptyList(), null))
    }
}
