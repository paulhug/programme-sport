package com.programmesport

import org.junit.Assert.*
import org.junit.Test

class TrekPlanningTest {
    // ≈ 111 m par pas de 0,001° de latitude : 400 points ≈ 44 km, montée régulière de 1 m par point.
    private val line = List(400) { GeoPoint(45.0 + it * 0.001, 6.0, 1000.0 + it) }

    @Test fun splitsIntoContiguousStagesOfSimilarLength() {
        val stages = TrekPlanning.split(line, 3)
        assertEquals(3, stages.size)
        assertEquals(line.first(), stages.first().points.first()); assertEquals(line.last(), stages.last().points.last())
        stages.zipWithNext().forEach { (a, b) -> assertEquals(a.points.last(), b.points.first()) }
        val km = stages.map { it.distanceM / 1000 }
        assertTrue(km.toString(), km.max() - km.min() < 0.5)
        assertEquals(1399.0, stages.last().highPointM!!, 0.01)
        assertEquals(399.0, stages.sumOf { it.ascentM!! }, 0.01)
    }

    @Test fun dryStretchAndLodgingWarningsAreFactual() {
        val stage = TrekPlanning.stage(1, line)
        val far = GeoPoint(45.2, 6.1) // à plus de 500 m du tracé : ignoré
        val near = GeoPoint(45.1, 6.002) // ≈ 160 m du tracé, à ≈ 11 km
        val kms = TrekPlanning.waterKms(line, listOf(far, near))
        assertEquals(1, kms.size); assertEquals(11.1, kms.single(), 0.2)
        assertEquals(44.3 - 11.1, TrekPlanning.longestDryKm(44.3, kms), 0.3)
        val w = TrekPlanning.warnings(stage, 600, null, true, listOf(near), 30)
        assertTrue(w[0], w[0].contains("prévoir tente et duvet"))
        assertTrue(w[1], w[1].contains("sans point d'eau") && w[1].contains("purificateur"))
        assertTrue(w.any { it.startsWith("D+ 399 m, point haut 1399 m") })
        assertTrue(w.last(), w.last().contains("30 min de marge"))
        val unknown = TrekPlanning.warnings(stage, 600, "Refuge du Lac", true, null, null)
        assertTrue(unknown[0].contains("Refuge du Lac")); assertTrue(unknown[1].contains("indisponible"))
    }

    @Test fun litresFollowHalfALitrePerHour() {
        assertEquals(2.5, TrekPlanning.litresFor(20.0, 40.0, 600), 0.01) // 5 h → 2,5 L
        assertEquals(0.5, TrekPlanning.litresFor(0.1, 40.0, 600), 0.01)
    }
}
