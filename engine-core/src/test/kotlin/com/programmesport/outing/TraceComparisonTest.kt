package com.programmesport.outing

import com.programmesport.GeoPoint
import org.junit.Assert.*
import org.junit.Test

class TraceComparisonTest {
    private val stepDeg = 0.00009 // ~10 m vers le nord

    /** Sortie droite vers le nord, un point tous les ~10 m ; [paces] = secondes par km, un par kilomètre. */
    private fun run(paces: List<Int>, startMs: Long = 1_700_000_000_000L, lonOffset: Double = 0.0, lat0: Double = 45.0): List<GpsSample> {
        val out = ArrayList<GpsSample>()
        var t = startMs
        var i = 0
        out += GpsSample(lat0, 6.0 + lonOffset, t, 5.0, null, SampleUse.ACCEPTED)
        for (pace in paces) repeat(100) {
            i++
            t += pace * 10L // 10 m = pace/100 s = pace × 10 ms
            out += GpsSample(lat0 + i * stepDeg, 6.0 + lonOffset, t, 5.0, null, SampleUse.ACCEPTED)
        }
        return out
    }
    private fun outing(samples: List<GpsSample>, title: String = "Sortie") =
        TraceComparison.Outing(title, samples.first().timeMs, samples, emptyList())
    private fun pts(s: List<GpsSample>) = TraceComparison.points(s, emptyList())

    @Test fun sameRouteWithinFiftyMetresIsTheSameRoute() {
        val a = pts(run(listOf(360, 360, 360)))
        assertTrue(TraceComparison.sameRoute(a, pts(run(listOf(330, 330, 330), lonOffset = 0.00025)))) // ~20 m
        assertFalse(TraceComparison.sameRoute(a, pts(run(listOf(330, 330, 330), lonOffset = 0.0030)))) // ~210 m
    }

    @Test fun halfOverlapIsNotTheSameRouteAndSharedPrefixNeedsEightyPercent() {
        val full = pts(run(listOf(360, 360, 360, 360))) // 4 km
        val half = pts(run(listOf(360, 360))) // 2 km, le même début
        assertFalse(TraceComparison.sameRoute(full, half)) // la grande n'est couverte qu'à 50 %
        val most = pts(run(listOf(360, 360, 360, 360, 360))) // 5 km contre 4 km : 80 % exactement des points de la longue
        assertTrue(TraceComparison.sameRoute(full, most, share = 0.75))
    }

    @Test fun tooFewPointsNeverMatch() {
        assertFalse(TraceComparison.sameRoute(emptyList(), emptyList()))
        assertFalse(TraceComparison.sameRoute(listOf(GeoPoint(45.0, 6.0)), listOf(GeoPoint(45.0, 6.0))))
    }

    @Test fun totalGapAndKilometreGapsAreMeasuredOnActiveTime() {
        val previous = outing(run(listOf(360, 360, 360)), "Avant")
        // Même parcours : km 2 plus rapide de 20 s, km 3 plus lent de 10 s.
        val latest = outing(run(listOf(360, 340, 370), startMs = 1_700_100_000_000L), "Dernière")
        val r = TraceComparison.compare(latest, previous)!!
        assertEquals(-10L, r.totalGapSeconds)
        assertEquals(2, r.bestGap!!.km); assertEquals(-20L, r.bestGap!!.gapSeconds)
        assertEquals(3, r.worstGap!!.km); assertEquals(10L, r.worstGap!!.gapSeconds)
        assertEquals(2, r.fastestKm!!.km)
        assertEquals(3, r.slowestKm!!.km)
    }

    @Test fun theTextNamesTheGapsAndNeverPrintsACoordinate() {
        val previous = outing(run(listOf(360, 360, 360)), "Avant")
        val latest = outing(run(listOf(360, 340, 370), startMs = 1_700_100_000_000L), "Dernière")
        val text = TraceComparison.linesFr(TraceComparison.compare(latest, previous)!!, "« Dernière »", "« Avant »").joinToString("\n")
        assertTrue(text, text.contains("Écart total : 10 s plus rapide"))
        assertTrue(text, text.contains("Kilomètre le plus rapide de la dernière sortie : km 2"))
        assertTrue(text, text.contains("le plus gagné au km 2 (−20 s)"))
        assertTrue(text, text.contains("le plus perdu au km 3 (+10 s)"))
        assertFalse(text, text.contains("45.") || text.contains("45,") || text.contains("6.0"))
    }

    @Test fun anUnmeasurableTraceGivesNothing() {
        val empty = outing(listOf(GpsSample(45.0, 6.0, 1L, 5.0, null, SampleUse.ACCEPTED)))
        assertNull(TraceComparison.compare(empty, empty))
    }
}
