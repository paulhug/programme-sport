package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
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

/** Real sheets/controller and geocoder decoder; only transport responses are synthetic. No GPS or Android START. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w411dp-h891dp",application=TestSportApplication::class)
class AssistantPlaceContinuityJourneyTest {
    @get:Rule val compose=createComposeRule()
    private val request=AssistantExecutableIntent.Outdoor(1000.0,"Synthetic place",TravelMode.RUN)
    private fun point(type:String="poi")="""{"features":[{"geometry":{"type":"Point","coordinates":[6.0,45.0]},"properties":{"name":"Synthetic place","_type":"poi","type":"$type"}}]}"""
    private fun tap(tag:String) {
        compose.awaitOrDump(tag,30_000) {compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()}
        val node=compose.onNodeWithTag(tag);runCatching{node.performScrollTo()};node.performClick()
    }
    @Test fun aDismissedPlaceCannotCalculateEvenWhenItsOperationIdentityIsStillCurrent() {
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate)
        val calls=mutableListOf<String>()
        val controller=RouteController(scope,RouteService {url->calls+=url;point()})
        try {
            compose.setContent {MaterialTheme {AssistantOutdoorPreparation(request,controller,{},{})}}
            tap("assistant-outdoor-search")
            compose.awaitOrDump("received exact point",30_000){!controller.state.value.loading && controller.state.value.places.isNotEmpty()}
            tap("assistant-outdoor-place")
            val operation=controller.state.value.operation
            val before=calls.toList()
            compose.runOnIdle {controller.dismissPlaces(operation)}
            assertSame(operation,controller.state.value.operation)
            assertTrue(controller.state.value.places.isEmpty())
            tap("assistant-outdoor-calculate")
            compose.onNodeWithText(AssistantPlaceAdmission.EXPIRED).assertExists()
            assertSame(operation,controller.state.value.operation)
            assertEquals(before,calls)
            assertNull(controller.requestFor(operation))
            assertNull(controller.state.value.selected)
        } finally {scope.cancel()}
    }
    @Test fun aProviderMunicipalityIsNotAnExactAssistantDeparture() {
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate)
        val controller=RouteController(scope,RouteService {point("municipality")})
        try {
            compose.setContent {MaterialTheme {AssistantOutdoorPreparation(request,controller,{},{})}}
            tap("assistant-outdoor-search")
            compose.awaitOrDump("provider extent",30_000){!controller.state.value.loading && controller.state.value.places.isNotEmpty()}
            assertFalse(AssistantPlaceAdmission.precise(controller.state.value.places.single()))
            tap("assistant-outdoor-place")
            compose.onNodeWithText(AssistantPlaceAdmission.PRECISE_REQUIRED).assertExists()
            compose.onAllNodesWithTag("assistant-outdoor-calculate").assertCountEquals(0)
            assertNull(controller.state.value.selected)
        } finally {scope.cancel()}
    }
    @Test fun offlineLookupDoesNotClaimNoExactPlaceExistsOrAdoptAnEarlierSelection() {
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate)
        val controller=RouteController(scope,RouteService {throw java.io.IOException("Synthetic offline transport")})
        try {
            compose.setContent {MaterialTheme {AssistantOutdoorPreparation(request,controller,{},{})}}
            tap("assistant-outdoor-search")
            compose.awaitOrDump("offline response",30_000){!controller.state.value.loading && controller.state.value.error!=null}
            compose.onNodeWithText(controller.state.value.error!!).assertExists()
            compose.onAllNodesWithText("Aucun lieu exact trouvé. Précise le lieu dans ton message.").assertCountEquals(0)
            compose.onAllNodesWithTag("assistant-outdoor-calculate").assertCountEquals(0)
            assertTrue(controller.state.value.places.isEmpty())
            assertNull(controller.state.value.selected)
        } finally {scope.cancel()}
    }
}
