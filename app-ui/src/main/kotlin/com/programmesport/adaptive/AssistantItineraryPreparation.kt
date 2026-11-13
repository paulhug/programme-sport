@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.programmesport.*
import kotlinx.coroutines.launch

private enum class ItineraryStep { IDLE, DEPARTURE, ARRIVAL, READY, CALCULATING }

/** Two explicit place choices precede the existing route solver. Nothing is saved or recorded. */
@Composable
internal fun AssistantItineraryPreparation(request: AssistantItineraryRequest, controller: RouteController,
    dismiss: () -> Unit, openRoutes: () -> Unit, isCurrent: () -> Boolean,
    onSelectedRequest: (RouteRequest, String) -> Unit, validate: suspend () -> Boolean = { true }) {
    val state by controller.state.collectAsState()
    val renderedOperation = state.operation
    var ownedOperation by remember(request) { mutableStateOf<RouteOperation?>(null) }
    var step by remember(request) { mutableStateOf(ItineraryStep.IDLE) }
    var chosen by remember(request) { mutableStateOf<List<PlaceResult>>(emptyList()) }
    var prepared by remember(request) { mutableStateOf<RouteRequest?>(null) }
    var error by remember(request) { mutableStateOf<String?>(null) }
    var closed by remember(request) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val gate = remember(request) { AssistantOutdoorActionGate() }
    fun active() = !closed && isCurrent()
    fun close() { closed = true; ownedOperation?.let(controller::cancel); dismiss() }
    fun act(action: () -> Unit) { scope.launch {
        if (gate.run(::active, validate, action) == AssistantOutdoorActionGate.Result.STALE && active())
            error = "La source ou l’autorisation a changé. Reprends le trajet depuis ton message actuel."
    } }
    DisposableEffect(request, controller) { onDispose { closed = true; if (step != ItineraryStep.IDLE) ownedOperation?.let(controller::cancel) } }
    val allowed = active()
    LaunchedEffect(allowed) { if (!allowed) close() }
    if (!allowed) return
    val ownsOperation = ownedOperation != null && renderedOperation === ownedOperation
    val routes = prepared?.takeIf { step == ItineraryStep.CALCULATING && renderedOperation === ownedOperation }?.let { expected ->
        state.routes.filter { route -> route.id in state.currentRouteIds && RouteFreshness.publishable(route,
            RouteFreshness.Request(expected.origin, expected.waypoints, expected.shape, expected.travel)) != null &&
                request.preferences.acceptsCalculated(route, request.travel) }
    }.orEmpty()
    ModalBottomSheet(onDismissRequest = ::close) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp)
            .testTag("assistant-itinerary-preparation"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Préparer ton trajet", style = MaterialTheme.typography.headlineSmall)
            Text(request.places.joinToString(" → "))
            Text(request.shapeFr, style = MaterialTheme.typography.labelLarge)
            request.preferences.facts(request.travel).forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
            Text(when (request.travel) { TravelMode.BIKE -> "À vélo"; TravelMode.WALK -> "À pied · marche"; TravelMode.RUN -> "À pied · course" },
                style = MaterialTheme.typography.labelLarge)
            Text("Chaque lieu dans l’ordre puis le trajet seront recherchés auprès des services cartographiques en ligne. Tu choisis les endroits exacts ; aucune position GPS n’est devinée.")
            chosen.forEachIndexed { index, place -> Text("Lieu ${index + 1} choisi : ${place.label}") }
            if (step == ItineraryStep.IDLE) Button(onClick = { act {
                if (controller.isCurrent(renderedOperation)) {
                    controller.dismissPlaces(renderedOperation)
                    step = ItineraryStep.DEPARTURE
                    controller.search(request.departure, venue = false)
                    ownedOperation = controller.state.value.operation
                }
            } }, modifier = Modifier.testTag("assistant-itinerary-search")) { Text("Rechercher les lieux") }
            if (ownsOperation && state.loading && step != ItineraryStep.IDLE) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
                Text(state.progress ?: "Recherche en cours…")
            }
            if (step in setOf(ItineraryStep.DEPARTURE, ItineraryStep.ARRIVAL)) {
                val choosing = step
                val choosingIndex = chosen.size
                Text("Choisis le lieu ${choosingIndex + 1}/${request.places.size} : ${request.places.getOrNull(choosingIndex).orEmpty()}",
                    style = MaterialTheme.typography.titleMedium)
                state.places.takeIf { ownsOperation }.orEmpty().take(12).forEach { place ->
                    OutlinedButton(onClick = { act action@{
                        if (!controller.isCurrent(renderedOperation) || renderedOperation !== ownedOperation || step != choosing || chosen.size != choosingIndex || place !in controller.state.value.places) return@action
                        if (!AssistantPlaceAdmission.precise(place)) {
                            error=AssistantPlaceAdmission.PRECISE_REQUIRED
                        } else if (chosen.lastOrNull()?.point?.let { RouteMath.distance(it, place.point) < 5 } == true) {
                            error = "Choisis un lieu distinct de l’étape précédente."
                        } else {
                            chosen = chosen + place
                            controller.dismissPlaces(renderedOperation)
                            error = null
                            if (chosen.size == request.places.size) step = ItineraryStep.READY
                            else {
                                step = ItineraryStep.ARRIVAL
                                controller.search(request.places[chosen.size], venue = false, around = place.point)
                                ownedOperation = controller.state.value.operation
                            }
                        }
                    } }, enabled = !state.loading, modifier = Modifier.fillMaxWidth().testTag("assistant-itinerary-place")) { Text(place.label) }
                }
                if (ownsOperation && !state.loading && state.error==null && state.places.isEmpty()) Text("Aucun lieu exact trouvé. Précise son nom dans ton message.")
            }
            if (step == ItineraryStep.READY) Button(onClick = { act action@{
                if (!controller.isCurrent(renderedOperation) || renderedOperation !== ownedOperation) return@action
                if (chosen.size != request.places.size) return@action
                if(chosen.any {!AssistantPlaceAdmission.precise(it)}) {error=AssistantPlaceAdmission.PRECISE_REQUIRED;return@action}
                val from = chosen.first()
                val to = chosen.last()
                try {
                    val next = request.route(from, to, chosen.drop(1).dropLast(1))
                    prepared = next
                    step = ItineraryStep.CALCULATING
                    controller.calculate(next)
                    ownedOperation = controller.state.value.operation
                } catch (rejected: IllegalArgumentException) { error = rejected.message }
            } }, modifier = Modifier.testTag("assistant-itinerary-calculate")) { Text("Calculer entre ces lieux") }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            state.error?.takeIf { ownsOperation && step != ItineraryStep.IDLE }?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            routes.forEach { route ->
                OutlinedButton(onClick = { act action@{
                    val expected = prepared
                    if (!selectAssistantRoute(controller, route, expected, renderedOperation)) {
                        error = "La demande a changé. Recalcule le trajet depuis ton message."
                        return@action
                    }
                    onSelectedRequest(requireNotNull(expected), chosen.firstOrNull()?.label ?: request.departure)
                    close()
                    openRoutes()
                } }, modifier = Modifier.fillMaxWidth().testTag("assistant-itinerary-open")) {
                    Text("Voir le trajet · ${number(route.distanceM / 1000)} km calculés")
                }
            }
            if (ownsOperation && step == ItineraryStep.CALCULATING && !state.loading && routes.isEmpty() && state.error == null)
                Text("Aucun trajet complet correspondant aux deux lieux n’a été calculé.")
            Text("Le calcul d’un trajet ne démarre aucune sortie et ne crée aucune activité réalisée.", style = MaterialTheme.typography.bodySmall)
            TextButton(onClick = ::close, modifier = Modifier.testTag("assistant-itinerary-close")) { Text("Fermer") }
        }
    }
}
