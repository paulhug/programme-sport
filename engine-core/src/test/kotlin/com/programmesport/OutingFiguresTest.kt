package com.programmesport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OutingFiguresTest {
    private val p = GeoPoint(44.66, 6.77)

    private fun line(n: Int, climb: Double): List<GeoPoint> {
        val step = 0.00008 // ~9 m
        return (0 until n).map { i ->
            GeoPoint(p.lat + i * step, p.lon, 1400.0 + climb * i / (n - 1))
        }
    }

    @Test fun betaMountainWalkIsAnEstimateNotAMeasurement() {
        val applied = RouteDuration.apply(
            RunningRoute("b", "b", p, listOf(p, p), 81_000.0, null, null, ascentM = 4588.0,
                mode = RunMode.TRAIL, computedAt = 0, travel = TravelMode.WALK),
            RouteRequest(p, mode = RunMode.TRAIL, travel = TravelMode.WALK),
        )
        val fig = OutingFigures.assess(applied)
        assertEquals(OutingFigures.Kind.MEASURED, fig.distance.kind)
        assertEquals(OutingFigures.Kind.UNCERTAIN, fig.ascent.kind)
        assertEquals(OutingFigures.Kind.UNCERTAIN, fig.duration.kind)
        assertEquals(100428.0, fig.duration.value!!, 0.0)
        assertTrue(fig.duration.textFr.contains("pas serré"))
    }

    @Test fun denseProfileWalkIsAJustifiedEstimate() {
        val pts = line(400, 120.0)
        val dist = pts.zipWithNext().sumOf { RouteMath.distance(it.first, it.second) }
        val ascent = RouteMath.ascent(pts)!!
        val route = RunningRoute("d", "d", pts.first(), pts, dist, null, null, ascentM = ascent,
            mode = RunMode.TRAIL, computedAt = 0, travel = TravelMode.WALK)
        val applied = RouteDuration.apply(route, RouteRequest(pts.first(), travel = TravelMode.WALK, mode = RunMode.TRAIL))
        val fig = OutingFigures.assess(applied)
        assertEquals(OutingFigures.Kind.JUSTIFIED_ESTIMATE, fig.ascent.kind)
        assertEquals(OutingFigures.Kind.JUSTIFIED_ESTIMATE, fig.duration.kind)
        assertTrue(fig.duration.textFr.contains("1 min"))
    }

    @Test fun easyMountainHasNoDurationToMisread() {
        val applied = RouteDuration.apply(
            RunningRoute("e", "e", p, listOf(p, p), 81_000.0, null, 29_160, ascentM = 4588.0,
                mode = RunMode.EASY, computedAt = 0, travel = TravelMode.RUN),
            RouteRequest(p, mode = RunMode.EASY, travel = TravelMode.RUN, paceSecondsPerKm = 360),
        )
        assertNull(applied.durationEstimateSeconds)
        assertEquals(OutingFigures.Kind.NOT_CALCULABLE, OutingFigures.assess(applied).duration.kind)
    }

    @Test fun importedJumpIsNotAMeasuredPath() {
        val a = GeoPoint(44.66, 6.77, 1400.0)
        val b = GeoPoint(44.90, 6.77, 1600.0)
        val route = RunningRoute("j", "j", a, listOf(a, b), RouteMath.distance(a, b), null, null,
            ascentM = 200.0, mode = RunMode.EASY, computedAt = 0, travel = TravelMode.WALK, imported = true)
        val fig = OutingFigures.assess(route)
        assertEquals(OutingFigures.Kind.UNCERTAIN, fig.distance.kind)
        assertTrue(fig.distance.textFr.contains("n'est pas un chemin"))
        assertNull(RouteDuration.apply(route, RouteRequest(a, travel = TravelMode.WALK)).durationEstimateSeconds)
    }

    @Test fun missingElevationIsNotZero() {
        val route = RunningRoute("z", "z", p, listOf(p, GeoPoint(44.67, 6.77)), 1200.0, null, null,
            mode = RunMode.EASY, computedAt = 0, travel = TravelMode.WALK)
        val fig = OutingFigures.assess(route)
        assertEquals(OutingFigures.Kind.NOT_CALCULABLE, fig.ascent.kind)
        assertNull(fig.ascent.value)
    }
}
