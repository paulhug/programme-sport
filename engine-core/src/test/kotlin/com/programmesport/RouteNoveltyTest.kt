package com.programmesport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Nouveauté d'un parcours d'après l'historique GPS. Géométrie synthétique, aucun réseau. */
class RouteNoveltyTest {
    private val start = GeoPoint(44.66, 6.65)

    /** Ligne droite de [lengthM] mètres vers l'est, décalée de [offsetNorthM] vers le nord. */
    private fun line(lengthM: Double, offsetNorthM: Double = 0.0, fromEastM: Double = 0.0, stepM: Double = 7.0): List<GeoPoint> {
        val base = RouteMath.destination(start, offsetNorthM, 0.0)
        val n = (lengthM / stepM).toInt()
        return (0..n).map { RouteMath.destination(base, fromEastM + it * stepM, 90.0) }
    }

    @Test fun identicalRouteIsAboutZeroPercentNew() {
        val route = line(2000.0)
        val share = RouteNovelty.newShare(route, RouteNovelty.index(listOf(route)))
        assertEquals(0.0, share, 0.01)
    }

    @Test fun parallelRouteAtHundredMetersIsAboutHundredPercentNew() {
        val share = RouteNovelty.newShare(line(2000.0, offsetNorthM = 100.0), RouteNovelty.index(listOf(line(2000.0))))
        assertEquals(1.0, share, 0.01)
    }

    @Test fun halfCommonRouteIsAboutFiftyPercentNew() {
        val history = line(2000.0)
        // Même ligne sur 1 000 m, puis un virage de 1 000 m vers le nord.
        val turn = RouteMath.destination(start, 1000.0, 90.0)
        val north = (1..142).map { RouteMath.destination(turn, it * 7.0, 0.0) }
        val route = line(1000.0) + north
        val share = RouteNovelty.newShare(route, RouteNovelty.index(listOf(history)))
        assertEquals(0.5, share, 0.05)
    }

    @Test fun noHistoryMeansEverythingIsNew() {
        assertEquals(1.0, RouteNovelty.newShare(line(500.0), RouteNovelty.index(emptyList())), 0.0)
    }

    @Test fun emptyRouteAndSinglePointAreHandled() {
        val index = RouteNovelty.index(listOf(line(500.0)))
        assertEquals(0.0, RouteNovelty.newShare(emptyList(), index), 0.0)
        assertEquals(0.0, RouteNovelty.newShare(listOf(start), index), 0.0)
        assertEquals(1.0, RouteNovelty.newShare(listOf(RouteMath.destination(start, 300.0, 0.0)), index), 0.0)
    }

    @Test fun sparseHistoryIsDensifiedEveryTenMeters() {
        // Deux points à 1 km : sans densification, la ligne intermédiaire paraîtrait neuve.
        val history = listOf(line(1.0), listOf(start, RouteMath.destination(start, 1000.0, 90.0)))
        val index = RouteNovelty.index(history)
        assertTrue("segment densifié : ~100 échantillons, trouvé ${index.pointCount}", index.pointCount in 90..130)
        assertEquals(0.0, RouteNovelty.newShare(line(1000.0), index), 0.01)
    }

    @Test fun toleranceDecidesWhatIsNew() {
        val index = RouteNovelty.index(listOf(line(1000.0)))
        val near = line(1000.0, offsetNorthM = 20.0)
        assertEquals(0.0, RouteNovelty.newShare(near, index, toleranceMeters = 25.0), 0.01)
        assertEquals(1.0, RouteNovelty.newShare(near, index, toleranceMeters = 10.0), 0.01)
        // Tolérance plus grande que la cellule : la recherche s'étend aux cellules voisines.
        assertEquals(0.0, RouteNovelty.newShare(line(1000.0, offsetNorthM = 70.0), index, toleranceMeters = 80.0), 0.01)
    }

    @Test fun invalidPointsAreIgnoredAndDoNotInventAStraightLine() {
        val bad = GeoPoint(Double.NaN, 6.0)
        val index = RouteNovelty.index(listOf(line(300.0) + bad + line(300.0, fromEastM = 5000.0)))
        // Le trou de 4,7 km entre les deux segments n'est pas densifié.
        assertTrue(index.pointCount < 200)
        assertEquals(1.0, RouteNovelty.newShare(line(300.0, fromEastM = 2000.0), index), 0.01)
    }

    @Test fun readingsFollowRouteOrderAndAreNotPersisted() {
        val index = RouteNovelty.index(listOf(line(1000.0)))
        fun route(id: String, points: List<GeoPoint>) = RunningRoute(
            id, id, start, points, 1000.0, 1000.0, null, mode = RunMode.EASY, computedAt = 0L,
        )
        val readings = RouteNovelty.readings(
            listOf(route("a", line(1000.0)), route("b", line(1000.0, offsetNorthM = 200.0))), index,
        )
        assertEquals(listOf("a", "b"), readings.map { it.routeId })
        assertEquals(0.0, readings[0].newShare, 0.01)
        assertEquals(1.0, readings[1].newShare, 0.01)
    }

    @Test fun twoHundredTracksOfTenThousandPointsAreIndexedInUnder300Ms() {
        // 200 parcours × 10 000 points (pas de ~3 m, 30 km chacun), sur des lignes différentes.
        val history = (0 until 200).map { k ->
            val base = RouteMath.destination(start, k * 60.0, 0.0)
            List(10_000) { i -> GeoPoint(base.lat, base.lon + i * 4.0e-5) }
        }
        // Échauffement de la JVM sur un jeu réduit, comme tout test de performance JVM honnête.
        RouteNovelty.index(history.take(10))
        val t0 = System.nanoTime()
        val index = RouteNovelty.index(history)
        val ms = (System.nanoTime() - t0) / 1_000_000
        println("RouteNoveltyTest perf : index(200 × 10 000 points) = $ms ms, ${index.pointCount} échantillons")
        assertTrue("index trop lent : $ms ms", ms < 300)
        assertEquals(0.0, RouteNovelty.newShare(history[0].take(500), index), 0.01)
    }

    private fun route(id: String, distanceM: Double, points: List<GeoPoint>) = RunningRoute(
        id, id, start, points, distanceM, 1000.0, null, mode = RunMode.EASY, computedAt = 0L,
    )

    @Test fun scoreCombinesDistanceGapAndNovelty() {
        // p = 0 : seule la distance compte ; p = 1 : seule la nouveauté.
        assertEquals(0.0, RouteNovelty.score(0.0, 1000.0, 1000.0, 0.0), 1e-9)
        assertEquals(0.5, RouteNovelty.score(0.0, 1050.0, 1000.0, 1.0), 1e-9)
        assertEquals(0.0, RouteNovelty.score(1.0, 1090.0, 1000.0, 1.0), 1e-9)
        assertEquals(1.0, RouteNovelty.score(1.0, 1000.0, 1000.0, 0.0), 1e-9)
        assertEquals(0.5, RouteNovelty.score(0.5, 1000.0, 1000.0, 0.0), 1e-9)
    }

    @Test fun preferenceZeroKeepsTheReceivedOrderAndPreferenceOneSortsByNovelty() {
        val index = RouteNovelty.index(listOf(line(1000.0)))
        val old = route("ancienne", 1000.0, line(1000.0))
        val half = route("moitie", 1010.0, line(1000.0).take(70) + line(500.0, offsetNorthM = 300.0))
        val fresh = route("nouvelle", 1080.0, line(1000.0, offsetNorthM = 500.0))
        val received = listOf(old, half, fresh)
        assertEquals(received, RouteNovelty.rank(received, 1000.0, 0.0, index))
        assertTrue(RouteNovelty.rank(received, 1000.0, 0.0, index) === received)
        assertEquals(listOf("nouvelle", "moitie", "ancienne"), RouteNovelty.rank(received, 1000.0, 1.0, index).map { it.id })
        // Préférence intermédiaire : la distance pèse encore, le classement reste stable en cas d'égalité.
        val tie = listOf(route("a", 1000.0, line(1000.0, offsetNorthM = 500.0)), route("b", 1000.0, line(1000.0, offsetNorthM = 700.0)))
        assertEquals(listOf("a", "b"), RouteNovelty.rank(tie, 1000.0, 0.5, index).map { it.id })
    }

    @Test fun explorationSeedMovesAwayFromKnownDirections() {
        val target = 5000.0
        val sameSeed = RouteNovelty.explorationSeed(start, target, 0, RouteNovelty.index(emptyList()))
        assertEquals("sans historique, la graine est inchangée", 0, sameSeed)
        // Historique : les cinq triangles de la graine 0 sont déjà parcourus.
        val history = (0 until 5).map { RouteMath.waypoints(start, target, 0, it) }
        val index = RouteNovelty.index(history)
        val chosen = RouteNovelty.explorationSeed(start, target, 0, index)
        assertTrue("graine explorée : $chosen", chosen != 0)
        fun mean(seed: Int) = (0 until 5).map { RouteNovelty.newShare(RouteMath.waypoints(start, target, seed, it), index, 50.0) }.average()
        assertTrue(mean(chosen) > mean(0) + 0.1)
        // Déterministe.
        assertEquals(chosen, RouteNovelty.explorationSeed(start, target, 0, index))
    }
}
