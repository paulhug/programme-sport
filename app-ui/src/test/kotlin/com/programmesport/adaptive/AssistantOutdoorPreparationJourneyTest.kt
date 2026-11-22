package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.*
import java.net.URLDecoder
import kotlinx.coroutines.*
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Real review, geocoder decoder, RouteController and RouteService; only provider responses are synthetic. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
class AssistantOutdoorPreparationJourneyTest {
    @get:Rule val compose = createComposeRule()
    private val a = GeoPoint(45.0, 6.0)
    private val b = GeoPoint(45.004, 6.002)
    private val c = GeoPoint(45.008, 6.004)
    private fun route(from: GeoPoint, to: GeoPoint) = buildJsonObject {
        put("profile", "pedestrian"); put("distance", RouteMath.distance(from, to))
        putJsonObject("geometry") {
            put("type", "LineString")
            putJsonArray("coordinates") { listOf(from, to).forEach { p -> addJsonArray { add(p.lon); add(p.lat) } } }
        }
    }.toString()
    private fun place(name: String, point: GeoPoint) = """{"features":[{"geometry":{"type":"Point","coordinates":[${point.lon},${point.lat}]},"properties":{"name":"$name","_type":"poi"}}]}"""
    private fun tap(tag: String) {
        compose.awaitOrDump(tag, 30_000) { compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
        val node = compose.onNodeWithTag(tag)
        runCatching { node.performScrollTo() }
        node.performClick()
    }

    @Test fun everyRequiredPlaceIsChosenBeforeTheRealOrderedRequestIsCalculatedAndTransferred() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        val calls = mutableListOf<String>()
        val controller = RouteController(scope, RouteService { url ->
            val decoded = URLDecoder.decode(url, "UTF-8")
            calls += decoded
            when {
                "/geocodage/" in url -> when {
                    "Départ" in decoded -> place("Départ", a)
                    "Étape" in decoded -> place("Étape", b)
                    else -> place("Arrivée", c)
                }
                "altimetrie" in url -> throw java.io.IOException("SYNTHETIC relief unavailable")
                "start=${a.lon},${a.lat}" in decoded -> route(a, b)
                else -> route(b, c)
            }
        })
        val text = "Prépare un trajet depuis Départ vers Arrivée via Étape à pied à 12 min/km sur route"
        val request = (AssistantOutdoorRequests.resolve(text)!!.intent as AssistantExecutableIntent.Itinerary).request
        var transferred: RouteRequest? = null
        var opened = false
        try {
            compose.setContent { MaterialTheme {
                AssistantItineraryPreparation(request, controller, {}, { opened = true }, { true }, { selected, _ -> transferred = selected })
            } }
            assertTrue(calls.isEmpty())
            tap("assistant-itinerary-search")
            listOf("Départ", "Étape", "Arrivée").forEach { expected ->
                compose.awaitOrDump("choix exact $expected", 30_000) {
                    !controller.state.value.loading && controller.state.value.places.singleOrNull()?.label?.contains(expected) == true
                }
                assertNull(transferred)
                tap("assistant-itinerary-place")
            }
            assertTrue(calls.none { "start=" in it })
            tap("assistant-itinerary-calculate")
            compose.awaitOrDump("trajet complet calculé", 30_000) {
                !controller.state.value.loading && controller.state.value.currentRouteIds.isNotEmpty()
            }
            tap("assistant-itinerary-open")
            assertTrue(opened)
            val actual = requireNotNull(transferred)
            assertEquals(actual, controller.plannedRequest())
            assertEquals(a, actual.origin)
            assertEquals(listOf(b, c), actual.waypoints.map { it.point })
            assertEquals(RouteShape.ORDERED, actual.shape)
            assertEquals(TravelMode.WALK, actual.travel)
            assertEquals(RunMode.ROAD, actual.mode)
            assertEquals(720, actual.paceSecondsPerKm)
            assertNull(actual.distanceM)
            assertNull(actual.durationSeconds)
            val routingCalls = calls.filter { "start=" in it }
            assertTrue(routingCalls.any { "start=${a.lon},${a.lat}" in it })
            assertTrue(routingCalls.any { "start=${b.lon},${b.lat}" in it })
            assertNull(controller.state.value.selected!!.ascentM)
            assertNull(controller.state.value.selected!!.durationEstimateSeconds)
        } finally { controller.cancel(); scope.cancel() }
    }
}
