package com.programmesport.adaptive

import com.programmesport.*
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Test

/** Recette S21+ (D4) : « Voir Boucle 1 » touché pendant que les autres boucles se calculent encore. */
class AssistantLoopHandoffTest {
    private val a = GeoPoint(50.641191, 3.043524) // citadelle de Lille, corps enregistré le 25/10

    @Test fun aLoopChosenWhileOtherLoopsAreStillCalculatingStaysTheProvenPlannerSelection() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val gate = CountDownLatch(1)
        val calls = java.util.concurrent.atomic.AtomicInteger()
        val controller = RouteController(scope, RouteService { url ->
            if ("altimetrie" in url) throw java.io.IOException("SYNTHETIC relief")
            if (calls.incrementAndGet() > 1) gate.await(20, TimeUnit.SECONDS)
            java.io.File("../connectors/src/test/resources/proof-20261025-lille-loop-12.json").readText()
        })
        try {
            val request = RouteRequest(a, distanceM = 12_000.0, travel = TravelMode.RUN, shape = RouteShape.GENERATED_LOOP)
            controller.calculate(request)
            val first = withTimeout(20_000) { controller.state.first { it.currentRouteIds.isNotEmpty() } }
            val operation = first.operation
            val route = first.routes.first { it.id in first.currentRouteIds }
            assertTrue(selectAssistantRoute(controller, route, request, operation))
            val holder = RoutePlannerPrivateDraft()
            holder.offerAssistantRequest(request, "les Baladins — Ceillac", controller)
            controller.cancel(operation) // close() de la feuille de l'assistant
            gate.countDown()
            delay(300)
            assertTrue("le transfert doit rester prouvé après la fermeture de la feuille", holder.hasCurrentAssistantTransfer(controller))
            val live = controller.state.value
            assertNotNull(holder.consumeAssistantRequest(controller.plannedRequest(), live.selected, live.currentRouteIds, live.operation))
            assertEquals(route.id, controller.state.value.selected?.id)
            assertEquals(a.lat.toString(), holder.current.lat.value)
        } finally { gate.countDown(); scope.cancel() }
    }
}
