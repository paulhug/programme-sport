package com.programmesport.adaptive

import com.programmesport.*
import org.junit.Assert.*
import org.junit.Test

class AssistantRouteMemoryTest {
    private val line = List(600) { GeoPoint(45.0 + it * 1e-4, 6.0) }

    @Test fun stageUnknownToTheControllerOpensWithItsFullGeometry() {
        val p = RouteProposal("trek-test#2", "Étape 2", 6600.0, 120.0, 150, "Randonnée", RouteProposal.reduce(line), stage = 2,
            warningsFr = listOf("Aucun hébergement trouvé à moins de 1 km de la fin d'étape : prévoir tente et duvet."))
        val reduced = AssistantRouteMemory.asRoute(p)!!
        assertEquals("trek-test#2", reduced.id); assertEquals("Jour 2 · Étape 2", reduced.name)
        assertEquals(RouteProposal.MAX_POINTS, reduced.points.size); assertEquals(150 * 60, reduced.durationEstimateSeconds)
        assertEquals(p.warningsFr, reduced.notes)
        AssistantRouteMemory.keepGeometry(p.id, line)
        assertEquals(600, AssistantRouteMemory.asRoute(p)!!.points.size)
    }

    @Test fun failedStageOrSinglePlaceIsNotDrawn() {
        assertNull(AssistantRouteMemory.asRoute(RouteProposal("trek-x#1", "Étape 1", 0.0, stage = 1)))
        assertNull(AssistantRouteMemory.asRoute(RouteProposal("lieu-park-0", "Parc", 0.0, points = listOf(GeoPoint(48.0, 2.0)))))
    }

    @Test fun geometryCacheKeepsOnlyTheMostRecentTracks() {
        repeat(30) { AssistantRouteMemory.keepGeometry("lru-$it", line.take(3)) }
        assertNull(AssistantRouteMemory.geometry("lru-0"))
        assertNotNull(AssistantRouteMemory.geometry("lru-29"))
    }
}
