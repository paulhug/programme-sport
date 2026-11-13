package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.*
import java.net.URLDecoder
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Real sheets/controller with synthetic provider responses; no location or network request. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34, 36], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
class AssistantOutdoorOwnershipJourneyTest {
    @get:Rule val compose = createComposeRule()
    private fun place(label: String) = """{"features":[{"geometry":{"type":"Point","coordinates":[6.0,45.0]},"properties":{"name":"$label","_type":"poi"}}]}"""
    private val request = AssistantExecutableIntent.Outdoor(1000.0, "Départ", TravelMode.RUN)
    private fun tap(tag: String) {
        compose.awaitOrDump(tag, 30_000) { compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
        val node = compose.onNodeWithTag(tag)
        runCatching { node.performScrollTo() }
        node.performClick()
    }

    @Test fun closingAnOlderSheetCannotCancelANewerExternalSearch() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        val external = CompletableDeferred<Unit>(); val release = CompletableDeferred<Unit>()
        val controller = RouteController(scope, RouteService { url ->
            if ("External" in URLDecoder.decode(url, "UTF-8")) { external.complete(Unit); release.await() }
            place("Synthetic place")
        })
        try {
            compose.setContent { MaterialTheme { AssistantOutdoorPreparation(request, controller, {}, {}) } }
            tap("assistant-outdoor-search")
            compose.awaitOrDump("old search", 30_000) { !controller.state.value.loading && controller.state.value.places.isNotEmpty() }
            compose.runOnIdle { controller.search("External", false) }
            compose.awaitOrDump("external search", 30_000) { external.isCompleted }
            val operation = controller.state.value.operation
            tap("assistant-outdoor-close")
            assertTrue(controller.state.value.loading)
            assertSame(operation, controller.state.value.operation)
            release.complete(Unit)
            compose.awaitOrDump("external completion", 30_000) { !controller.state.value.loading }
            assertTrue(controller.state.value.places.isNotEmpty())
        } finally { release.complete(Unit); scope.cancel() }
    }

    @Test fun foreignPlacePublicationIsNeitherShownNorAdoptableInTheItineraryReview() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        val controller = RouteController(scope, RouteService { url ->
            place(if ("External" in URLDecoder.decode(url, "UTF-8")) "OTHER_PRIVATE_PLACE" else "Départ choisi")
        })
        val intent = AssistantOutdoorRequests.resolve("Prépare un trajet depuis Départ vers Arrivée à pied")!!.intent as AssistantExecutableIntent.Itinerary
        var transferred = false
        try {
            compose.setContent { MaterialTheme {
                AssistantItineraryPreparation(intent.request, controller, {}, {}, { true }, { _, _ -> transferred = true })
            } }
            tap("assistant-itinerary-search")
            compose.awaitOrDump("own departure", 30_000) { !controller.state.value.loading && controller.state.value.places.isNotEmpty() }
            compose.runOnIdle { controller.search("External", false) }
            compose.awaitOrDump("foreign departure", 30_000) {
                !controller.state.value.loading && controller.state.value.places.any { "OTHER_PRIVATE_PLACE" in it.label }
            }
            compose.onAllNodesWithTag("assistant-itinerary-place").assertCountEquals(0)
            compose.onAllNodesWithText("OTHER_PRIVATE_PLACE", substring = true).assertCountEquals(0)
            compose.onAllNodesWithTag("assistant-itinerary-calculate").assertCountEquals(0)
            assertFalse(transferred)
        } finally { scope.cancel() }
    }

    @Test fun closingDuringCanonicalAdmissionPreventsTheLateSearchCallbackFromStartingAnyServiceCall() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        val entered = CompletableDeferred<Unit>(); val release = CompletableDeferred<Unit>()
        var calls = 0
        val controller = RouteController(scope, RouteService { calls++; place("Never requested") })
        try {
            compose.setContent { MaterialTheme {
                AssistantOutdoorPreparation(request, controller, {}, {}, validate = {
                    entered.complete(Unit); release.await(); true
                })
            } }
            tap("assistant-outdoor-search")
            compose.awaitOrDump("canonical admission", 30_000) { entered.isCompleted }
            assertEquals(0, calls)
            tap("assistant-outdoor-close")
            compose.runOnIdle { release.complete(Unit) }
            compose.waitForIdle()
            assertEquals(0, calls)
            assertNull(controller.state.value.operation)
            assertTrue(controller.state.value.places.isEmpty())
        } finally { release.complete(Unit); scope.cancel() }
    }
}
