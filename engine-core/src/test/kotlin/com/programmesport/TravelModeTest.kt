package com.programmesport

import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class TravelModeTest {
    private val origin = GeoPoint(48.8674, 2.3637)
    private val fixture =
        javaClass.getResourceAsStream("/brouter-public-loop.json")!!.bufferedReader().readText()
    private val bicycle =
        RouteRequest(origin, durationSeconds = 1200, travel = TravelMode.BIKE, speedKmh = 18.0)

    @Test
    fun liveLongBicycleResponsePassesTheAppParserAndGpxRoundTrip() {
        val actual =
            javaClass
                .getResourceAsStream("/brouter-public-long-loop.json")!!
                .bufferedReader()
                .readText()
        val request =
            RouteRequest(
                origin,
                mode = RunMode.ROAD,
                distanceM = 200000.0,
                travel = TravelMode.BIKE,
                speedKmh = 20.0,
            )
        val route = BicycleRoutes.parse(actual, request, 100)
        assertEquals(210354.0, route.distanceM, .01)
        assertEquals(6555, route.points.size)
        assertTrue(RouteMath.valid(route))
        assertTrue(RouteMath.distance(route.points.first(), route.points.last()) <= 30)
        assertEquals(TravelMode.BIKE, route.travel)
        val imported = GpxImport.parse(RouteMath.gpx(route).toByteArray(), 200).single()
        assertEquals(route.points.size, imported.points.size)
        assertEquals(route.distanceM, imported.distanceM, route.distanceM * .01)
    }

    @Test
    fun explicitCyclePermissionDoesNotHideAnExplicitCycleProhibition() {
        // The provider's actual 215.8 km response contains a bicycle=no crossing.
        val rejected =
            javaClass
                .getResourceAsStream("/brouter-public-long-rejected.json")!!
                .bufferedReader()
                .readText()
        val request =
            RouteRequest(
                origin,
                mode = RunMode.ROAD,
                distanceM = 200000.0,
                travel = TravelMode.BIKE,
            )
        assertThrows(IllegalArgumentException::class.java) {
            BicycleRoutes.parse(rejected, request, 100)
        }
        val allowed = fixture.replace("bicycle=yes", "access=no vehicle=no bicycle=designated")
        assertTrue(RouteMath.valid(BicycleRoutes.parse(allowed, bicycle, 100)))
        for (value in listOf("no", "private", "dismount", "use_sidepath")) {
            assertThrows(IllegalArgumentException::class.java) {
                BicycleRoutes.parse(
                    fixture.replace("bicycle=yes", "access=yes bicycle=$value"),
                    bicycle,
                    100,
                )
            }
        }
    }

    @Test
    fun bicycleAcceptsTwoHundredKilometresByDistanceAndByDuration() {
        val request = RouteRequest(origin, distanceM = 200000.0, travel = TravelMode.BIKE)
        assertEquals(200000.0, RouteMath.target(request), .001)
        assertEquals(
            200000.0,
            RouteMath.target(
                request.copy(distanceM = null, durationSeconds = 10 * 3600, speedKmh = 20.0)
            ),
            .001,
        )
        assertThrows(IllegalArgumentException::class.java) {
            RouteMath.target(request.copy(distanceM = 200001.0))
        }
        assertThrows(IllegalArgumentException::class.java) {
            RouteMath.target(
                request.copy(distanceM = null, durationSeconds = 10 * 3600 + 1, speedKmh = 20.0)
            )
        }
        for (travel in listOf(TravelMode.RUN, TravelMode.WALK)) {
            assertEquals(
                50000.0,
                RouteMath.target(request.copy(travel = travel, distanceM = 50000.0)),
                .001,
            )
            assertThrows(IllegalArgumentException::class.java) {
                RouteMath.target(request.copy(travel = travel, distanceM = 50001.0))
            }
        }
    }

    @Test
    fun longBicycleGeometryCanBeParsedSavedRestoredAndExported() {
        // Synthetic 200 km response exercises limits without claiming it is a rideable route.
        val center = RouteMath.destination(origin, 31832.0, 0.0)
        val points =
            listOf(origin) +
                (1 until 720).map {
                    RouteMath.destination(center, 31832.0, 180.0 + it * .5)
                } +
                origin
        val measured = points.zipWithNext().sumOf { RouteMath.distance(it.first, it.second) }
        assertTrue(measured in 199000.0..201000.0)
        val root = Codec.json.parseToJsonElement(fixture).jsonObject.toMutableMap()
        root["features"] = buildJsonArray {
            addJsonObject {
                put("type", "Feature")
                putJsonObject("properties") {
                    val original =
                        root
                            .getValue("features")
                            .jsonArray
                            .single()
                            .jsonObject
                            .getValue("properties")
                            .jsonObject
                    original.forEach { (k, v) -> put(k, v) }
                    put("track-length", measured.toString())
                }
                putJsonObject("geometry") {
                    put("type", "LineString")
                    putJsonArray("coordinates") {
                        points.forEach { p ->
                            addJsonArray {
                                add(p.lon)
                                add(p.lat)
                            }
                        }
                    }
                }
            }
        }
        val route =
            RouteMath.parseRoute(
                JsonObject(root).toString(),
                RouteRequest(
                    origin,
                    distanceM = 200000.0,
                    travel = TravelMode.BIKE,
                    speedKmh = 20.0,
                ),
                100,
            )
        assertTrue(RouteMath.valid(route))
        assertEquals(36000.0, route.durationEstimateSeconds!!.toDouble(), 180.0)
        val event =
            Entry(
                "long-loop",
                route.id,
                "route",
                100,
                100,
                "UTC",
                Codec.json.encodeToString(RunningRoute.serializer(), route),
            )
        val restored =
            Journal.inspect(
                Codec.json.encodeToString(
                    Backup.serializer(),
                    Backup(Versions.DB, 100, listOf(event)),
                )
            )
        assertEquals(
            route,
            Codec.json.decodeFromString<RunningRoute>(restored.entries.single().payload),
        )
        assertEquals(
            points.size,
            GpxImport.parse(RouteMath.gpx(route).toByteArray(), 100).single().points.size,
        )
        assertFalse(RouteMath.valid(route.copy(travel = TravelMode.RUN)))
        assertFalse(RouteMath.valid(route.copy(distanceM = 400001.0)))
    }

    @Test
    fun distanceFromTimeUsesTheSelectedActivitysActualInput() {
        assertEquals(
            5000.0,
            RouteMath.target(RouteRequest(origin, durationSeconds = 1800, paceSecondsPerKm = 360)),
            .01,
        )
        assertEquals(
            2500.0,
            RouteMath.target(
                RouteRequest(
                    origin,
                    durationSeconds = 1800,
                    paceSecondsPerKm = 720,
                    travel = TravelMode.WALK,
                )
            ),
            .01,
        )
        assertEquals(6000.0, RouteMath.target(bicycle), .01)
        assertThrows(IllegalArgumentException::class.java) {
            RouteMath.target(bicycle.copy(paceSecondsPerKm = 360))
        }
        assertThrows(IllegalArgumentException::class.java) {
            RouteMath.target(bicycle.copy(speedKmh = null))
        }
        assertThrows(IllegalArgumentException::class.java) {
            RouteMath.target(bicycle.copy(speedKmh = Double.NaN))
        }
    }

    @Test
    fun bicycleRequestNamesItsBicycleProfileAndForbidsStraightSegmentsAndSteps() {
        val url =
            java.net.URL(
                RouteMath.routeUrl(
                    listOf(origin, GeoPoint(48.87, 2.37), origin),
                    RunMode.ROAD,
                    TravelMode.BIKE,
                )
            )
        val q = java.net.URLDecoder.decode(url.query, "UTF-8")
        assertEquals("brouter.de", url.host)
        assertTrue(q.contains("profile=fastbike-verylowtraffic"))
        assertTrue(q.contains("profile:allow_steps=0"))
        assertTrue(q.contains("profile:add_beeline=0"))
        assertFalse(q.contains("pedestrian"))
        assertTrue(
            RouteMath.routeUrl(listOf(origin, origin), RunMode.EASY, TravelMode.WALK)
                .contains("profile=pedestrian")
        )
    }

    @Test
    fun realBicycleGeometryProducesDurationAndPreservesTheTravelModeInBackupAndGpx() {
        val route = RouteMath.parseRoute(fixture, bicycle, 100)
        assertEquals(5965.0, route.distanceM, .01)
        assertEquals(325, route.points.size)
        assertEquals(1193, route.durationEstimateSeconds)
        assertEquals(TravelMode.BIKE, route.travel)
        assertTrue(RouteMath.valid(route))
        val encoded = Codec.json.encodeToString(RunningRoute.serializer(), route)
        assertEquals(route, Codec.json.decodeFromString<RunningRoute>(encoded))
        assertEquals(
            route.points.size,
            GpxImport.parse(RouteMath.gpx(route).toByteArray(), 200).single().points.size,
        )
    }

    @Test
    fun wrongProfileBrokenClosureAndRestrictedWaysAreRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            RouteMath.parseRoute(
                fixture.replace("brouter_trekking_0", "brouter_car_0"),
                bicycle,
                100,
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            RouteMath.parseRoute(fixture, bicycle.copy(origin = GeoPoint(47.0, 3.0)), 100)
        }
        assertThrows(IllegalArgumentException::class.java) {
            RouteMath.parseRoute(fixture.replace("highway=footway", "highway=steps"), bicycle, 100)
        }
        assertThrows(IllegalArgumentException::class.java) {
            RouteMath.parseRoute(fixture.replace("bicycle=yes", "bicycle=no"), bicycle, 100)
        }
    }

    @Test
    fun oldSavedRoutesKeepTheirPedestrianMeaning() {
        val ign =
            javaClass.getResourceAsStream("/ign-public-loop.json")!!.bufferedReader().readText()
        val route = RouteMath.parseRoute(ign, RouteRequest(origin, distanceM = 2500.0), 100)
        val old =
            Codec.json
                .encodeToJsonElement(RunningRoute.serializer(), route)
                .jsonObject
                .toMutableMap()
                .also { it.remove("travel") }
        assertEquals(
            TravelMode.RUN,
            Codec.json.decodeFromString<RunningRoute>(JsonObject(old).toString()).travel,
        )
    }
}
