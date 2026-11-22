package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.*
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class RouteFailureJourneyTest {
    @get:Rule val compose=createComposeRule()
    @Test fun failedServicesNeverOfferAnInventedLoopAndRetryKeepsTheRequest() {
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate)
        val calls=mutableListOf<String>()
        val controller=RouteController(scope,RouteService {url->calls+=url;throw MapServiceUnavailable("Service indisponible (503)",503)})
        val request=RouteRequest(GeoPoint(44.66,6.65),mode=RunMode.EASY,distanceM=5000.0,shape=RouteShape.GENERATED_LOOP)
        try {
            compose.setContent {val state by controller.state.collectAsState();MaterialTheme {RouteSearchStatus(state,controller::cancel,controller::retry)}}
            compose.runOnIdle {controller.calculate(request)}
            compose.awaitOrDump("échec réel du service") {controller.state.value.error!=null && !controller.state.value.loading}
            compose.onNodeWithTag("route-failure-code").assertTextEquals("Service de calcul indisponible")
            assertTrue(controller.state.value.routes.isEmpty());assertNull(controller.state.value.selected)
            // plannedRequest describes an admitted selected route, not a failed search intention.
            assertNull(controller.plannedRequest())
            val first=calls.toList()
            assertTrue(first.isNotEmpty())
            compose.onNodeWithText("Réessayer avec les mêmes paramètres").performClick()
            compose.awaitOrDump("nouvelle tentative terminée") {calls.size>first.size && !controller.state.value.loading}
            // Compare the actual service requests, including their origin, mode, distance and seed.
            assertEquals(first,calls.drop(first.size))
            assertNull(controller.plannedRequest())
            assertNull(controller.state.value.selected)
            assertTrue(controller.state.value.routes.isEmpty())
        } finally {controller.cancel();scope.cancel()}
    }
    @Test fun recordedFootBanReachesTheLoopScreenWithoutAnyReplacement() {
        val body=java.io.File("../connectors/src/test/resources/proof-20261025-lille-foot-ban.json").readText()
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate)
        val controller=RouteController(scope,RouteService { url ->
            if("brouter" in url) body else throw MapRequestRejected("IGN unavailable",404)
        })
        try {
            compose.setContent {val state by controller.state.collectAsState();MaterialTheme {RouteSearchStatus(state,controller::cancel,controller::retry)}}
            compose.runOnIdle {controller.calculate(RouteRequest(GeoPoint(50.638075,3.050895),travel=TravelMode.RUN,
                shape=RouteShape.GENERATED_LOOP,distanceM=12000.0))}
            compose.awaitOrDump("refus à pied conservé jusqu’à l’écran") {controller.state.value.error!=null && !controller.state.value.loading}
            compose.onNodeWithText("8 m sont annoncés interdits à pied",substring=true).assertExists()
            assertNull(controller.state.value.selected);assertTrue(controller.state.value.routes.isEmpty())
        } finally {controller.cancel();scope.cancel()}
    }
    @Test fun bicycleBanReachesTheScreenWithItsMeasuredMetresAndNoReplacement() {
        val body=java.io.File("../connectors/src/test/resources/proof-20261025-paris-bike.json").readText()
            .replaceFirst("bicycle=yes", "bicycle=no")
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate)
        val controller=RouteController(scope,RouteService { url ->
            if ("brouter" in url) body else throw java.io.IOException("altitude unavailable")
        })
        try {
            compose.setContent {val state by controller.state.collectAsState();MaterialTheme {RouteSearchStatus(state,controller::cancel,controller::retry)}}
            compose.runOnIdle {controller.calculate(RouteRequest(GeoPoint(48.8674,2.3637), travel=TravelMode.BIKE,
                shape=RouteShape.POINT_TO_POINT,waypoints=listOf(RouteWaypoint("b","Arrivée",GeoPoint(48.8720,2.3700)))))}
            compose.awaitOrDump("refus vélo avec distance") {controller.state.value.error!=null && !controller.state.value.loading}
            compose.onNodeWithText("29 m sont annoncés interdits au vélo",substring=true).assertExists()
            assertNull(controller.state.value.selected);assertTrue(controller.state.value.routes.isEmpty())
        } finally {controller.cancel();scope.cancel()}
    }
}
