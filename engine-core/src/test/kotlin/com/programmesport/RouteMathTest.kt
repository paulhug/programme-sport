package com.programmesport

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class RouteMathTest {
    @Test
    fun IgnPoiArrayNamesAndCitiesAreNotSilentlyDiscarded() {
        val places = RouteMath.parsePlaces("""{"features":[
            {"geometry":{"type":"Point","coordinates":[3.06,50.63]},"properties":{"name":["Stade A"],"city":["Lille"],"_type":"poi"}},
            {"geometry":{"type":"Point","coordinates":[3.05,50.62]},"properties":{"label":"Parc B","city":"Lille","_type":"poi"}},
            {"geometry":{"type":"Point","coordinates":[200,95]},"properties":{"name":["Invalide"]}}
        ]}""")
        assertEquals(listOf("Stade A", "Parc B"), places.map { it.label })
        assertEquals(listOf("Lille", "Lille"), places.map { it.city })
    }

    @Test fun sourcedElevationsKeepHolesAndRejectAShortArray() {
        val parsed = RouteMath.parseSourcedElevations("""{"elevations":[1.0, null, 9001, {"z":12}]}""", 4)
        assertEquals(listOf(1.0, null, null, 12.0), parsed)
        assertNull(RouteMath.parseSourcedElevations("""{"elevations":[1.0]}""", 2))
        assertNull(RouteMath.parseElevation("""{"elevations":[1.0, null]}""", listOf(GeoPoint(45.0, 6.0), GeoPoint(45.1, 6.1))))
    }

    @Test fun aWaterCategoryIsKeptAndNotInventedFromTheName() {
        val places = RouteMath.parsePlaces("""{"features":[
            {"geometry":{"type":"Point","coordinates":[6.81,44.61]},"properties":{"name":"Lac Sainte-Anne","city":"Ceillac","type":"poi","_type":"poi","category":["lac","hydrographie"]}},
            {"geometry":{"type":"Point","coordinates":[6.78,44.66]},"properties":{"label":"12 rue de la Gare","city":"Ceillac","type":"housenumber","_type":"address"}}
        ]}""")
        assertEquals(listOf("lac", "hydrographie"), places[0].categories)
        assertEquals("poi", places[0].ignType)
        assertEquals(emptyList<String>(), places[1].categories)
        assertEquals("housenumber", places[1].ignType)
    }
    private val origin = GeoPoint(48.8674, 2.3637) // public Place de la République, Paris
    private val request = RouteRequest(origin, distanceM = 2500.0, paceSecondsPerKm = 360)

    private fun fixture() =
        javaClass.getResourceAsStream("/ign-public-loop.json")!!.bufferedReader().readText()

    private fun route() = RouteMath.parseRoute(fixture(), request, 1000)

    private fun mutated(change: (MutableMap<String, JsonElement>) -> Unit): String {
        val obj = Codec.json.parseToJsonElement(fixture()).jsonObject.toMutableMap()
        change(obj)
        return JsonObject(obj).toString()
    }

    private fun rejects(block: () -> Unit) {
        try {
            block()
            fail("The invalid route must be rejected")
        } catch (_: IllegalArgumentException) {}
    }

    @Test
    fun realPublicRouteIsClosedAndUsesTheRunnersPaceInsteadOfPedestrianDuration() {
        val r = route()
        assertEquals(2589.6, r.distanceM, .01)
        assertEquals(932, r.durationEstimateSeconds)
        assertEquals(108, r.points.size)
        assertTrue(RouteMath.distance(r.points.first(), r.points.last()) < 1)
        assertTrue(RouteMath.distance(r.points.first(), origin) < 100)
        assertEquals("2026-09-08", r.sourceVersion)
        assertTrue(RouteMath.valid(r))
    }

    @Test
    fun minutesNeedAnExplicitPaceAndDoNotInventOne() {
        assertEquals(
            2000.0,
            RouteMath.target(RouteRequest(origin, durationSeconds = 1200, paceSecondsPerKm = 600)),
            .01,
        )
        rejects { RouteMath.target(RouteRequest(origin, durationSeconds = 1200)) }
        rejects { RouteMath.target(request.copy(durationSeconds = 1200)) }
        assertNull(
            RouteMath.parseRoute(fixture(), request.copy(paceSecondsPerKm = null), 0)
                .durationEstimateSeconds
        )
    }

    @Test
    fun nonPedestrianAndWrongDistanceResponsesCannotBePresentedAsValidLoops() {
        rejects {
            RouteMath.parseRoute(mutated { it["profile"] = JsonPrimitive("car") }, request, 0)
        }
        rejects {
            RouteMath.parseRoute(mutated { it["distance"] = JsonPrimitive(15000) }, request, 0)
        }
        rejects { RouteMath.parseRoute(fixture(), request.copy(origin = GeoPoint(43.0, 1.0)), 0) }
    }

    @Test
    fun restrictedAccessIsRejectedEvenWhenTheServiceSaysPedestrian() {
        val text = mutated { root ->
            root["portions"] = buildJsonArray {
                add(
                    buildJsonObject {
                        put(
                            "steps",
                            buildJsonArray {
                                add(
                                    buildJsonObject {
                                        put("distance", 2589.6)
                                        put(
                                            "attributes",
                                            buildJsonObject {
                                                put("nature", "Sentier")
                                                put("acces_pieton", "Restreint aux ayants droit")
                                            },
                                        )
                                    }
                                )
                            },
                        )
                    }
                )
            }
        }
        rejects { RouteMath.parseRoute(text, request, 0) }
    }

    @Test
    fun outboundOnlyGeometryCannotBecomeALoopByChangingTheLabel() {
        rejects {
            RouteMath.parseRoute(
                mutated { root ->
                    val geom = root["geometry"]!!.jsonObject.toMutableMap()
                    geom["coordinates"] = JsonArray(geom["coordinates"]!!.jsonArray.take(70))
                    root["geometry"] = JsonObject(geom)
                },
                request,
                0,
            )
        }
    }

    @Test
    fun allModesAskForFootRoutingAndRoadConstraintsAreExplicit() {
        for (mode in RunMode.entries) {
            val url =
                java.net.URLDecoder.decode(
                    RouteMath.routeUrl(RouteMath.waypoints(origin, 2500.0, 0, 0), mode),
                    "UTF-8",
                )
            assertTrue(url.contains("profile=pedestrian"))
            assertTrue(url.contains("intermediates="))
            if (mode == RunMode.ROAD) {
                assertTrue(url.contains("sentier"))
                assertTrue(url.contains("escalier"))
            }
        }
    }

    @Test
    fun plannedRoutesSurviveBackupWithoutBecomingCompletedActivities() {
        val r = route()
        val event = Entry("event", r.id, "route", 0, 0, "UTC", Codec.json.encodeToString(r))
        val restored =
            Journal.inspect(Codec.json.encodeToString(Backup(Versions.DB, 0, listOf(event))))
        assertEquals("route", restored.entries.single().kind)
        assertTrue(restored.entries.none { it.kind == "activity" })
        assertEquals(
            r,
            Codec.json.decodeFromString<RunningRoute>(restored.entries.single().payload),
        )
    }

    @Test
    fun unknownAltitudeStaysUnknownAndAscentIgnoresTinyOscillations() {
        val points = listOf(GeoPoint(48.0, 2.0), GeoPoint(48.001, 2.001), GeoPoint(48.002, 2.002))
        assertNull(RouteMath.parseElevation("""{"elevations":[10,-99999,12]}""", points))
        assertEquals(
            10.0,
            RouteMath.ascent(
                points.mapIndexed { i, p -> p.copy(elevation = listOf(10.0, 11.0, 20.0)[i]) }
            )!!,
            .001,
        )
        assertNull(RouteMath.ascent(points))
    }

    @Test
    fun gpxContainsTheMeasuredGeometryAndEscapesUserText() {
        val r = route().copy(name = "Test <course> & parcours")
        val gpx = RouteMath.gpx(r)
        assertTrue(gpx.contains("Test &lt;course&gt; &amp; parcours"))
        assertEquals(108, Regex("<trkpt ").findAll(gpx).count())
        assertFalse(gpx.contains("<time>"))
    }
}
