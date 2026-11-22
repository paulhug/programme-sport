package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Recette S21+ (D4) : la boucle choisie dans l'Assistant arrive dans le vrai planificateur, sélectionnée et affichée. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
class AssistantLoopPlannerJourneyTest {
    @get:Rule val compose = androidx.compose.ui.test.junit4.createComposeRule()
    private val start = GeoPoint(50.641191, 3.043524)

    @Test fun theChosenLoopIsStillSelectedOnceThePlannerHasOpened() {
        val app = AppModel(ApplicationProvider.getApplicationContext())
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        val body = java.io.File("../connectors/src/test/resources/proof-20261025-lille-loop-12.json").readText()
        val controller = RouteController(scope, RouteService { url ->
            when {
                "altimetrie" in url -> throw java.io.IOException("SYNTHETIC relief")
                "photon.komoot.io" in url || "geocodage" in url -> """{"features":[]}"""
                else -> body
            }
        })
        try {
            val snapshot = runBlocking {
                app.repo.reset()
                app.repo.put("settings", "preferences", Codec.json.encodeToString(Settings(departure = GeoPoint(51.84, 5.86), departureLabel = "Nimègue")))
                Snapshot(app.repo.current(), true)
            }
            val request = RouteRequest(start, distanceM = 12_000.0, travel = TravelMode.RUN, shape = RouteShape.GENERATED_LOOP)
            controller.calculate(request)
            compose.waitUntil(30_000) { !controller.state.value.loading && controller.state.value.currentRouteIds.isNotEmpty() }
            val live = controller.state.value
            val route = live.routes.first { it.id in live.currentRouteIds }
            assertTrue(selectAssistantRoute(controller, route, request, live.operation))
            app.routePlannerPrivateDraft.offerAssistantRequest(request, "les Baladins — Ceillac", controller)
            assertTrue(app.routePlannerPrivateDraft.hasCurrentAssistantTransfer(controller))
            compose.setContent { MaterialTheme { Surface { RoutePlannerScreen(app, snapshot, null, "Retour", {}, controller) } } }
            compose.waitForIdle()
            compose.mainClock.advanceTimeBy(2_000)
            compose.waitForIdle()
            assertNull("transfert refusé : " + app.routePlannerPrivateDraft.current.assistantTransferIssue.value,
                app.routePlannerPrivateDraft.current.assistantTransferIssue.value)
            assertEquals("la boucle reste sélectionnée", route.id, controller.state.value.selected?.id)
            assertEquals(start.lat.toString(), app.routePlannerPrivateDraft.current.lat.value)
        } finally { scope.cancel() }
    }
}
