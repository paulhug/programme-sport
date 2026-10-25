package com.programmesport

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** Boucles synthétiques, aucun appel Internet. Course, marche, vélo, France et étranger. */
class RouteLoopFailureTest {
    private val france = GeoPoint(44.66, 6.65)
    private val abroad = GeoPoint(40.7128, -74.0060)

    private fun triangle(origin: GeoPoint, shift: Double = 0.0): List<GeoPoint> {
        val start = GeoPoint(origin.lat, origin.lon + shift)
        return listOf(
            start,
            GeoPoint(origin.lat + 0.005, origin.lon + 0.005 + shift),
            GeoPoint(origin.lat + 0.003, origin.lon + 0.008 + shift),
            start,
        )
    }

    private fun metres(points: List<GeoPoint>) =
        points.zipWithNext().sumOf { RouteMath.distance(it.first, it.second) }

    private fun ign(points: List<GeoPoint>): String {
        val length = metres(points)
        val coords = points.joinToString(",") { "[${it.lon},${it.lat}]" }
        return """{"profile":"pedestrian","distance":$length,"distanceUnit":"meter","geometry":{"type":"LineString","coordinates":[$coords]},"portions":[{"steps":[{"distance":$length,"attributes":{"nature":"chemin"}}]}]}"""
    }

    private fun brouter(points: List<GeoPoint>, profile: String, foot: Boolean): String {
        val length = metres(points)
        val coords = points.joinToString(",") { "[${it.lon},${it.lat}]" }
        val legs = points.zipWithNext().joinToString(",") { (a, b) ->
            val way = if (foot) "highway=path foot=designated" else "highway=path bicycle=designated"
            val node = if (foot) "foot=yes" else "bicycle=yes"
            """["${a.lon}","${a.lat}","10","${RouteMath.distance(a, b)}","$way","$node"]"""
        }
        return """{"type":"FeatureCollection","features":[{"type":"Feature","properties":{"creator":"BRouter-1.7.11-beta","name":"brouter_${profile}_0","track-length":"$length","messages":[["Longitude","Latitude","Elevation","Distance","WayTags","NodeTags"],$legs]},"geometry":{"type":"LineString","coordinates":[$coords]}}]}"""
    }

    private fun loop(origin: GeoPoint, travel: TravelMode, distanceM: Double) =
        RouteRequest(origin, mode = RunMode.EASY, travel = travel, shape = RouteShape.GENERATED_LOOP, distanceM = distanceM)

    @Test fun consentAbsentSendsNothing() {
        var calls = 0
        val error = assertThrows(RouteFailure::class.java) {
            runBlocking {
                RouteService { calls++; error("réseau") }
                    .compute(loop(france, TravelMode.RUN, 2000.0), onlineAllowed = false)
            }
        }
        assertEquals(0, calls)
        assertEquals(RouteFailureCode.CONSENTEMENT_ABSENT, error.code)
    }

    @Test fun networkLossStaysAnIoException() {
        var calls = 0
        val error = assertThrows(java.io.IOException::class.java) {
            runBlocking {
                RouteService { calls++; throw java.io.IOException("offline") }
                    .compute(loop(france, TravelMode.WALK, 2000.0))
            }
        }
        assertFalse(error is MapServiceUnavailable)
        assertEquals(1, calls)
        assertEquals(RouteFailureCode.PAS_DE_RESEAU, RouteFailure.codeOf(error))
    }

    @Test fun pedestrianOutageStaysMapServiceUnavailable() {
        var calls = 0
        val error = assertThrows(MapServiceUnavailable::class.java) {
            runBlocking {
                RouteService { calls++; throw MapServiceUnavailable("occupé", 503) }
                    .compute(loop(france, TravelMode.RUN, 2000.0))
            }
        }
        assertEquals(1, calls)
        assertEquals(503, error.httpStatus)
        assertEquals(RouteFailureCode.SERVICE_INDISPONIBLE, RouteFailure.codeOf(error))
    }

    @Test fun france404OnIgnAndHikingIsServiceIndisponible() {
        val urls = mutableListOf<String>()
        val error = assertThrows(RouteFailure::class.java) {
            runBlocking {
                RouteService { url ->
                    urls += url
                    throw MapRequestRejected("absent", 404)
                }.compute(loop(france, TravelMode.WALK, 2000.0))
            }
        }
        assertEquals(RouteFailureCode.SERVICE_INDISPONIBLE, error.code)
        assertEquals(5, urls.count { "navigation/itineraire" in it })
        assertEquals(5, urls.count { "hiking-beta" in it })
        assertTrue(error.message!!.contains("404"))
        assertTrue(error.message!!.contains("segment droit"))
    }

    @Test fun abroadFoot404IsHorsCouvertureForRunAndWalk() {
        assertTrue(FranceCoverage.contains(france.lat, france.lon))
        assertFalse(FranceCoverage.contains(abroad.lat, abroad.lon))
        for (travel in listOf(TravelMode.RUN, TravelMode.WALK)) {
            val urls = mutableListOf<String>()
            val error = assertThrows(RouteFailure::class.java) {
                runBlocking {
                    RouteService { url ->
                        urls += url
                        throw MapRequestRejected("absent", 404)
                    }.compute(loop(abroad, travel, 2000.0))
                }
            }
            assertEquals(travel.name, RouteFailureCode.HORS_COUVERTURE, error.code)
            assertTrue(urls.none { "navigation/itineraire" in it })
            assertEquals(5, urls.size)
            assertTrue(urls.all { "hiking-beta" in it })
        }
    }

    @Test fun http400IsPasDeCheminProcheAndDoesNotTryTheHikingFallback() {
        val urls = mutableListOf<String>()
        val error = assertThrows(RouteFailure::class.java) {
            runBlocking {
                RouteService { url ->
                    urls += url
                    throw MapRequestRejected("point not found", 400)
                }.compute(loop(france, TravelMode.RUN, 2000.0))
            }
        }
        assertEquals(RouteFailureCode.PAS_DE_CHEMIN_PROCHE, error.code)
        assertEquals(5, urls.size)
        assertTrue(urls.none { "brouter.de" in it })
    }

    @Test fun bike404IsUnavailableInFranceAndAbroadRatherThanOutOfCoverage() {
        for (origin in listOf(france, abroad)) {
            val urls = mutableListOf<String>()
            val error = assertThrows(RouteFailure::class.java) {
                runBlocking {
                    RouteService { url ->
                        urls += url
                        throw MapRequestRejected("absent", 404)
                    }.compute(loop(origin, TravelMode.BIKE, 2000.0))
                }
            }
            assertEquals(RouteFailureCode.SERVICE_INDISPONIBLE, error.code)
            assertEquals(5, urls.size)
            assertTrue(urls.all { "brouter.de" in it && "navigation/itineraire" !in it })
        }
    }

    @Test fun distanceOutsideTenPercentIsNotPublished() {
        val points = triangle(france)
        val length = metres(points)
        val body = ign(points)
        var calls = 0
        var published = 0
        val error = assertThrows(RouteFailure::class.java) {
            runBlocking {
                RouteService { calls++; body }.compute(
                    loop(france, TravelMode.WALK, length * 2),
                    onRoutes = { published += it.size },
                )
            }
        }
        assertEquals(RouteFailureCode.DISTANCE_INATTEIGNABLE, error.code)
        assertEquals(0, published)
        assertEquals(10, calls)
        assertTrue(error.message!!.contains("±10"))
        assertTrue(error.message!!.contains("segment droit"))
    }

    @Test fun anOpenLineIsNotClosedWithAStraightSegment() {
        val origin = france
        val mid = GeoPoint(origin.lat + 0.004, origin.lon)
        val end = GeoPoint(origin.lat + 0.00045, origin.lon)
        val points = listOf(origin, mid, end)
        val body = ign(points)
        var published = 0
        val error = assertThrows(RouteFailure::class.java) {
            runBlocking {
                RouteService { body }.compute(
                    loop(origin, TravelMode.RUN, metres(points)),
                    onRoutes = { published += it.size },
                )
            }
        }
        assertEquals(RouteFailureCode.PAS_DE_CHEMIN_PROCHE, error.code)
        assertEquals(0, published)
        assertTrue(error.message!!.contains("segment droit"))
        assertFalse(error.message!!.contains("LineString"))
    }

    @Test fun threeDistinctClosedLoopsStayInsideTenPercent() {
        val length = metres(triangle(france))
        var calls = 0
        val routes = runBlocking {
            RouteService {
                ign(triangle(france, shift = calls++ * 0.0002))
            }.compute(loop(france, TravelMode.RUN, length))
        }
        assertEquals(5, calls)
        assertTrue(routes.size >= 3)
        assertEquals(routes.size, routes.map { it.points }.distinct().size)
        assertTrue(routes.all { it.closed && it.points.size == 4 && it.points.first() == it.points.last() })
        assertTrue(routes.all { kotlin.math.abs(it.distanceM - length) / length <= 0.10 })
        assertTrue(routes.all { it.notes.any { note -> "±10 %" in note } })
    }

    @Test fun runWalkAndBikeReturnAClosedLoopInFranceAndAbroad() {
        data class Case(val travel: TravelMode, val origin: GeoPoint, val inFrance: Boolean)
        val cases = listOf(
            Case(TravelMode.RUN, france, true),
            Case(TravelMode.WALK, france, true),
            Case(TravelMode.BIKE, france, true),
            Case(TravelMode.RUN, abroad, false),
            Case(TravelMode.WALK, abroad, false),
            Case(TravelMode.BIKE, abroad, false),
        )
        for (case in cases) {
            val urls = mutableListOf<String>()
            val points = triangle(case.origin)
            val length = metres(points)
            val profile = if (case.travel == TravelMode.BIKE) BicycleRoutes.profile(RunMode.EASY) else BicycleRoutes.HIKING_PROFILE
            val network = brouter(points, profile, foot = case.travel != TravelMode.BIKE)
            val pedestrian = ign(points)
            val routes = runBlocking {
                RouteService { url ->
                    urls += url
                    when {
                        "navigation/itineraire" in url -> pedestrian
                        "brouter.de" in url -> network
                        else -> error("adresse inattendue $url")
                    }
                }.compute(loop(case.origin, case.travel, length))
            }
            assertTrue(case.toString(), routes.isNotEmpty())
            assertTrue(case.toString(), routes.all {
                it.closed && it.points.first() == it.points.last() && it.travel == case.travel &&
                    kotlin.math.abs(it.distanceM - length) / length <= 0.10
            })
            if (case.travel == TravelMode.BIKE || !case.inFrance) {
                assertTrue(case.toString(), urls.none { "navigation/itineraire" in it })
                assertTrue(case.toString(), urls.any { "brouter.de" in it })
            } else {
                assertTrue(case.toString(), urls.any { "navigation/itineraire" in it })
                assertTrue(case.toString(), urls.none { "brouter.de" in it })
            }
        }
    }
}
