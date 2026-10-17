package com.programmesport

import org.junit.Assert.*
import org.junit.Test

class RouteDurationTest {
    private val p = GeoPoint(44.66, 6.77)
    private fun route(travel: TravelMode = TravelMode.WALK, gain: Double? = 4588.0) =
        RunningRoute("SYNTHETIC", "Trek", p, listOf(p, p), 81000.0, null, 29160,
            ascentM = gain, mode = RunMode.TRAIL, computedAt = 0, travel = travel)
    private fun request(travel: TravelMode = TravelMode.WALK, pace: Int? = null) =
        RouteRequest(p, mode = RunMode.TRAIL, travel = travel, paceSecondsPerKm = pace)

    @Test fun mountainWalkWithoutPaceIncludesClimbAndDoesNotReuseEasyRunningPace() {
        val r = RouteDuration.apply(route(), request())
        assertEquals(100428, r.durationEstimateSeconds) // 27 h 53, not 8 h 06
        assertTrue(r.notes.single().contains("4 km/h"))
        assertTrue(r.notes.single().contains("journées"))
        assertTrue(r.notes.single().contains("terrain technique"))
    }
    @Test fun explicitWalkingPaceRemainsEditableAndReliefIsStillAccountedFor() {
        assertEquals(85848, RouteDuration.apply(route(), request(pace = 720)).durationEstimateSeconds)
    }
    @Test fun unknownReliefIsNotFlatAndMountainRunningDoesNotBecomeATrekPrediction() {
        assertNull(RouteDuration.apply(route(gain = null), request()).durationEstimateSeconds)
        assertNull(RouteDuration.apply(route(TravelMode.RUN), request(TravelMode.RUN, 360)).durationEstimateSeconds)
        assertEquals(29160, RouteDuration.apply(route(TravelMode.RUN, 0.0), request(TravelMode.RUN, 360)).durationEstimateSeconds)
    }
    @Test fun repeatedEnrichmentKeepsOtherNotesWithoutDuplicatingAssumptions() {
        val r = route().copy(notes = listOf("Accès inconnu"))
        val once = RouteDuration.apply(r, request())
        assertEquals(once, RouteDuration.apply(once, request()))
        assertEquals("Accès inconnu", once.notes.first())
    }
    @Test fun trailRunningWithUnknownReliefIsNotTimedAsFlat() {
        // Constat Grok (jalon 6) : avant correction, 29160 s (allure plate) sur relief inconnu en trail.
        val r = RouteDuration.apply(route(TravelMode.RUN, null), request(TravelMode.RUN, 360))
        assertNull(r.durationEstimateSeconds)
        assertTrue(r.notes.single().contains("dénivelé reste inconnu"))
        // Course facile sur relief inconnu : repère d'allure inchangé, explicitement « hors relief ».
        val easy = RouteDuration.apply(route(TravelMode.RUN, null).copy(mode = RunMode.EASY), RouteRequest(p, mode = RunMode.EASY, travel = TravelMode.RUN, paceSecondsPerKm = 360))
        assertEquals(29160, easy.durationEstimateSeconds)
    }

    @Test fun easyPaceOnTheBetaMountainIsNotTheDuration() {
        val mountain = route(TravelMode.RUN, 4588.0).copy(mode = RunMode.EASY)
        val r = RouteDuration.apply(mountain, RouteRequest(p, mode = RunMode.EASY, travel = TravelMode.RUN, paceSecondsPerKm = 360))
        assertNull(r.durationEstimateSeconds)
        assertTrue(r.notes.single().contains("Aucune allure de montagne"))
    }

    @Test fun roadRunningKeepsItsPaceMarker() {
        val mountain = route(TravelMode.RUN, 4588.0).copy(mode = RunMode.ROAD)
        val r = RouteDuration.apply(mountain, RouteRequest(p, mode = RunMode.ROAD, travel = TravelMode.RUN, paceSecondsPerKm = 360))
        assertEquals(29160, r.durationEstimateSeconds)
    }

    @Test fun smallHillKeepsTheEasyPaceMarker() {
        val hill = route(TravelMode.RUN, 30.0).copy(distanceM = 10_000.0, mode = RunMode.EASY)
        val r = RouteDuration.apply(hill, RouteRequest(p, mode = RunMode.EASY, travel = TravelMode.RUN, paceSecondsPerKm = 360))
        assertEquals(3600, r.durationEstimateSeconds)
    }

    @Test fun coarseReliefIsNotAWalkingTime() {
        val a = GeoPoint(44.66, 6.77, 1000.0)
        val b = GeoPoint(44.72, 6.77, 2500.0)
        val coarse = RunningRoute("c", "c", a, listOf(a, b), 6700.0, null, null, ascentM = 1500.0,
            mode = RunMode.TRAIL, computedAt = 0, travel = TravelMode.WALK)
        val r = RouteDuration.apply(coarse, RouteRequest(a, mode = RunMode.TRAIL, travel = TravelMode.WALK))
        assertNull(r.durationEstimateSeconds)
        assertTrue(r.notes.single().contains("discontinu"))
    }
}
