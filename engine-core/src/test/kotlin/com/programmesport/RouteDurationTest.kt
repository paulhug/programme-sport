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
}
