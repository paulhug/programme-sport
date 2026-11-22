package com.programmesport

import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

/** RouteController : « Découvrir » transmet la préférence à compute et publie « X % de rues nouvelles ». */
class RouteControllerNoveltyTest {
    private val france = GeoPoint(44.66, 6.65)
    private fun ring(bearing: Double, radius: Double) = listOf(
        france, RouteMath.destination(france, radius, bearing - 15), RouteMath.destination(france, radius * 1.2, bearing),
        RouteMath.destination(france, radius, bearing + 15), france)
    private fun ign(points: List<GeoPoint>): String {
        val length = points.zipWithNext().sumOf { RouteMath.distance(it.first, it.second) }
        val coords = points.joinToString(",") { "[${it.lon},${it.lat}]" }
        return """{"profile":"pedestrian","distance":$length,"distanceUnit":"meter","geometry":{"type":"LineString","coordinates":[$coords]},"portions":[{"steps":[{"distance":$length,"attributes":{"nature":"chemin"}}]}]}"""
    }
    private val scales = listOf(1.05, 1.03, 1.0, 1.02, 0.965)
    private fun loopAt(i: Int) = ring(i * 72.0, 600.0 * scales[i])
    private val target = loopAt(2).zipWithNext().sumOf { RouteMath.distance(it.first, it.second) }
    private val request = RouteRequest(france, mode = RunMode.EASY, travel = TravelMode.RUN, distanceM = target)
    private val index = RouteNovelty.index(listOf(loopAt(1), loopAt(2), loopAt(3), loopAt(4).take(2)))

    private fun run(preference: Double, history: (suspend () -> NoveltyIndex?)?): PlannerState = runBlocking {
        var calls = 0
        val controller = RouteController(this, RouteService { ign(loopAt(calls++ % 5)) })
        controller.noveltyPreference = preference
        controller.noveltyHistory = history
        controller.calculate(request)
        withTimeout(20_000) { while (controller.state.value.loading || controller.state.value.routes.size < 5) delay(20) }
        controller.state.value.also { controller.cancel(); }
    }

    @Test fun preferenceIsClampedAndDefaultsToTheCurrentBehaviour() {
        val controller = RouteController(CoroutineScope(Job()), RouteService { error("réseau") })
        assertEquals(0.0, controller.noveltyPreference, 0.0)
        controller.noveltyPreference = 0.8; assertEquals(0.8, controller.noveltyPreference, 0.0)
        controller.noveltyPreference = 7.0; assertEquals(1.0, controller.noveltyPreference, 0.0)
        controller.noveltyPreference = Double.NaN; assertEquals(0.0, controller.noveltyPreference, 0.0)
    }

    @Test fun discoverPublishesReadingsAndRanksTheNewestLoopFirst() {
        var asked = 0
        val state = run(0.8) { asked++; index }
        assertEquals(1, asked)
        assertEquals(5, state.routes.size)
        assertEquals(5, state.noveltyReadings.size)
        assertTrue(state.noveltyReadings.keys.all { id -> state.routes.any { it.id == id } })
        assertTrue(state.noveltyReadings.values.all { it in 0.0..1.0 })
        val shares = state.routes.map { state.noveltyReadings.getValue(it.id) }
        assertTrue("la plus nouvelle d'abord : $shares", shares.first() > 0.9)
        assertEquals("la proposition retenue est la plus nouvelle", state.routes.first().id, state.selected?.id)
        val scores = state.routes.map { RouteNovelty.score(0.8, it.distanceM, target, state.noveltyReadings.getValue(it.id)) }
        assertEquals(scores.sorted(), scores)
    }

    @Test fun classicsNeverAskForTheHistoryAndPublishNoReading() {
        var asked = 0
        val state = run(0.0) { asked++; index }
        assertEquals(0, asked)
        assertTrue(state.noveltyReadings.isEmpty())
        assertEquals(5, state.routes.size)
        // Ordre historique de la fusion : écart de distance croissant.
        val gaps = state.routes.map { kotlin.math.abs(it.distanceM - target) }
        assertEquals(gaps.sorted(), gaps)
    }

    @Test fun anUnavailableHistoryFallsBackToTheClassicBehaviour() {
        assertTrue(run(0.8) { null }.noveltyReadings.isEmpty())
        assertTrue(run(0.8) { error("journal illisible") }.noveltyReadings.isEmpty())
    }
}
