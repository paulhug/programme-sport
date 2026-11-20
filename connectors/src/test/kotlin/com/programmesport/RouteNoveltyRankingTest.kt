package com.programmesport

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Option « Nouveauté » dans RouteService.compute : boucles synthétiques, aucun appel Internet. */
class RouteNoveltyRankingTest {
    private val france = GeoPoint(44.66, 6.65)

    /**
     * Boucle fermée qui part du départ (le service refuse un tracé qui ne le rejoint pas) vers le cap
     * [bearing] : trois sommets, [radius] mètres. Deux boucles à 72° l'une de l'autre ne partagent
     * que leurs ~35 premiers mètres.
     */
    private fun ring(bearing: Double, radius: Double): List<GeoPoint> = listOf(
        france,
        RouteMath.destination(france, radius, bearing - 15),
        RouteMath.destination(france, radius * 1.2, bearing),
        RouteMath.destination(france, radius, bearing + 15),
        france,
    )

    private fun metres(points: List<GeoPoint>) = points.zipWithNext().sumOf { RouteMath.distance(it.first, it.second) }

    private fun ign(points: List<GeoPoint>): String {
        val length = metres(points)
        val coords = points.joinToString(",") { "[${it.lon},${it.lat}]" }
        return """{"profile":"pedestrian","distance":$length,"distanceUnit":"meter","geometry":{"type":"LineString","coordinates":[$coords]},"portions":[{"steps":[{"distance":$length,"attributes":{"nature":"chemin"}}]}]}"""
    }

    // Boucle n°i de la recherche : cap i × 72° (elles ne se recouvrent presque pas), taille variable.
    // Écarts à la cible (boucle 2) : 5 %, 3 %, 0 %, 2 %, 3,5 % → ordre historique 2, 3, 1, 4, 0.
    private val scales = listOf(1.05, 1.03, 1.0, 1.02, 0.965)
    private fun loopAt(i: Int) = ring(bearing = i * 72.0, radius = 600.0 * scales[i])
    private val target = metres(loopAt(2))
    private val request = RouteRequest(france, mode = RunMode.EASY, travel = TravelMode.RUN, distanceM = target)

    /** Historique : les boucles 1, 2 et 3 en entier, le premier côté de la boucle 4 ; la boucle 0 est vierge. */
    private val history = listOf(loopAt(1), loopAt(2), loopAt(3), loopAt(4).take(2))
    private val index = RouteNovelty.index(history)

    private data class Run(val routes: List<RunningRoute>, val readings: List<NoveltyReading>, val calls: Int)

    private fun run(preference: Double?, withHistory: Boolean = true): Run {
        var calls = 0
        var readings = emptyList<NoveltyReading>()
        val service = RouteService { ign(loopAt(calls++)) }
        val routes = runBlocking {
            if (preference == null) service.compute(request)
            else service.compute(
                request,
                noveltyPreference = preference,
                noveltyHistory = index.takeIf { withHistory },
                onNovelty = { readings = it },
            )
        }
        return Run(routes, readings, calls)
    }

    private fun shares(run: Run) = run.routes.map { RouteNovelty.newShare(it.points, index) }

    @Test fun preferenceZeroIsStrictlyTheCurrentBehaviour() {
        val legacy = run(null)
        val zero = run(0.0)
        assertEquals(5, legacy.calls)
        assertEquals(legacy.calls, zero.calls)
        // Les identifiants sont tirés au hasard : on compare tout le reste, dans l'ordre.
        fun view(r: List<RunningRoute>) = r.map { it.copy(id = "", computedAt = 0L) }
        assertEquals(view(legacy.routes), view(zero.routes))
        assertTrue("aucune lecture de nouveauté à 0", zero.readings.isEmpty())
        // Ordre historique : écart de distance croissant.
        val gaps = legacy.routes.map { kotlin.math.abs(it.distanceM - target) }
        assertEquals(gaps.sorted(), gaps)
        assertEquals(5, legacy.routes.size)
    }

    @Test fun preferenceOneSendsTheMostNewVariantFirst() {
        val legacy = run(null)
        val novel = run(1.0)
        assertEquals(5, novel.calls)
        assertEquals(legacy.routes.size, novel.routes.size)
        val shares = shares(novel)
        assertEquals("la plus nouvelle d'abord", shares.max(), shares.first(), 0.0)
        assertTrue("quasi entièrement nouvelle : ${shares.first()}", shares.first() > 0.9)
        assertEquals("tri décroissant par nouveauté", shares.sortedDescending(), shares)
        // La boucle la plus proche de la distance demandée (déjà parcourue) n'est plus en tête.
        assertTrue(legacy.routes.first().id != novel.routes.first().id || shares.first() == 1.0)
        assertEquals(0.0, shares.last(), 0.01)
    }

    @Test fun readingsAreReturnedAlongsideInRankOrder() {
        val novel = run(1.0)
        assertEquals(novel.routes.map { it.id }, novel.readings.map { it.routeId })
        assertEquals(shares(novel), novel.readings.map { it.newShare })
        assertTrue(novel.readings.all { it.newShare in 0.0..1.0 })
    }

    @Test fun withoutHistoryNoveltyHasNoEffect() {
        val legacy = run(null)
        val none = run(1.0, withHistory = false)
        fun view(r: List<RunningRoute>) = r.map { it.copy(id = "", computedAt = 0L) }
        assertEquals(view(legacy.routes), view(none.routes))
        assertTrue(none.readings.isEmpty())
    }

    @Test fun intermediatePreferenceStillRespectsDistanceWhenNoveltyTies() {
        val mid = run(0.5)
        assertEquals(5, mid.routes.size)
        val scores = mid.routes.map {
            RouteNovelty.score(0.5, it.distanceM, target, RouteNovelty.newShare(it.points, index))
        }
        assertEquals(scores.sorted(), scores)
    }

    @Test fun invalidPreferenceIsRefused() {
        for (bad in listOf(-0.1, 1.1, Double.NaN)) {
            val error = runCatching { runBlocking { RouteService { error("réseau") }.compute(request, noveltyPreference = bad) } }.exceptionOrNull()
            assertTrue(bad.toString(), error is IllegalArgumentException)
        }
    }

    @Test fun noveltyExploresAnotherSeedWhenKnownDirectionsAreTaken() {
        val urls0 = mutableListOf<String>()
        val urls1 = mutableListOf<String>()
        var n = 0
        // Historique qui occupe les cinq directions de la graine 0 : la graine explorée doit changer.
        val known = RouteNovelty.index((0 until 5).map { RouteMath.waypoints(france, target, 0, it) })
        runBlocking {
            RouteService { urls0 += it; ign(loopAt(n++ % 5)) }.compute(request)
            n = 0
            RouteService { urls1 += it; ign(loopAt(n++ % 5)) }.compute(request, noveltyPreference = 1.0, noveltyHistory = known)
        }
        assertEquals(5, urls0.size)
        assertEquals(5, urls1.size)
        assertTrue("les URL demandées diffèrent : autre graine", urls0 != urls1)
    }
}
