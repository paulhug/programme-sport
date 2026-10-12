package com.programmesport.experience.outdoor

import com.programmesport.GeoPoint
import com.programmesport.RouteMath
import com.programmesport.RunMode
import com.programmesport.RunningRoute
import com.programmesport.TravelMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Relief lisible : DÉMONSTRATION sur un profil synthétique (0,001° ≈ 111 m), aucun relevé réel. */
class OutdoorReliefTest {
    // Montée de 82 m avec un replat de 5 m (non coupant), descente de 60 m, remontée de 20 m (trop faible pour compter).
    private val z = listOf(500, 511, 522, 533, 544, 555, 550, 560, 571, 582, 582, 572, 562, 552, 542, 532, 522, 527, 532, 537, 542)
    private fun route(z: List<Int?>, legs: List<IntRange>? = null): RunningRoute {
        val pts = z.mapIndexed { k, e -> GeoPoint(45.0 + k * 0.001, 6.0, e?.toDouble()) }
        val segments = legs?.map { r -> pts.subList(r.first, r.last + 1) } ?: listOf(pts)
        return RunningRoute("r", "Crêtes", pts.first(), pts, segments.sumOf { s -> s.zipWithNext { a, b -> RouteMath.distance(a, b) }.sum() }, null, 3600,
            mode = RunMode.TRAIL, computedAt = 0, travel = TravelMode.WALK, segments = segments,
            elevationSegments = segments.map { s -> if (s.all { it.elevation != null }) s else emptyList() })
    }

    @Test fun climbsAreTheOnesThatCountInRouteOrder() {
        val s = OutdoorRelief.scene(OutdoorScenes.profile(route(z))!!)
        assertEquals(1, s.climbs.size)
        val c = s.climbs.single()
        assertEquals(82.0, c.gainM, 0.5)
        assertEquals(0.0, c.fromM, 1.0)
        assertEquals(8.2, c.meanGradePct, 0.2)
        assertEquals("km 0 → 1 · +82 m · 8 % en moyenne", c.labelFr)
        assertEquals(1, s.descents.size)
        // 582 → 522 reçus ; le creux d'un seul point est lissé à 527 (médiane) : une estimation prudente, jamais gonflée.
        assertEquals(55.0, s.descents.single().gainM, 0.5)
        assertTrue(s.descents.single().descending)
        assertEquals(10.0, s.steepestUp!!.gradePct, 0.5)
        assertTrue(s.steepestUp!!.labelFr, s.steepestUp!!.labelFr.startsWith("10 % en montée vers km"))
        assertEquals(9.0, s.steepestDown!!.gradePct, 0.5)
        assertNull("profil dense : rien à dire sur sa résolution", s.resolutionFr)
        assertTrue(s.summaryFr, s.summaryFr.startsWith("+107 m et −65 m · une montée de +82 m · pente la plus raide 10 % en montée vers km 0,1"))
    }

    @Test fun aClimbNeverCrossesAGapAndTotalsBecomeMinimums() {
        // Tronçon central sans relief : la montée du premier tronçon s'arrête à la lacune.
        val holed = z.mapIndexed { k, e -> if (k in 7..12) null else e }
        val s = OutdoorRelief.scene(OutdoorScenes.profile(route(holed, listOf(0..6, 6..12, 12..20)))!!)
        assertTrue(s.partial)
        assertTrue(s.summaryFr, s.summaryFr.startsWith("Au moins +"))
        s.climbs.forEach { c -> assertTrue("une montée reste dans une suite reçue", c.toM <= 6 * 111.2 + 1 || c.fromM >= 12 * 111.1 - 1) }
        assertEquals(1, s.climbs.size)
        // 500 → 555 reçus ; le pic isolé de 555 est lissé à 550 (médiane), comme le moteur de confiance par segment.
        assertEquals(50.0, s.climbs.single().gainM, 0.5)
    }

    @Test fun aSparseProfileSaysItCanHideASteeperPart() {
        val pts = listOf(500, 560, 620).mapIndexed { k, e -> GeoPoint(45.0 + k * 0.004, 6.0, e.toDouble()) }
        val r = RunningRoute("s", "Clairsemé", pts.first(), pts, pts.zipWithNext { a, b -> RouteMath.distance(a, b) }.sum(), null, null,
            mode = RunMode.TRAIL, computedAt = 0, travel = TravelMode.WALK, elevationProfile = pts)
        val s = OutdoorRelief.scene(OutdoorScenes.profile(r)!!)
        assertNotNull(s.resolutionFr)
        assertTrue(s.resolutionFr!!, s.resolutionFr!!.startsWith("Profil échantillonné tous les 445 m environ"))
    }
}
