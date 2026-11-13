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

private enum class ItineraryStep { IDLE, DEPARTURE, ARRIVAL, READY, CALCULATING }

/** Two explicit place choices precede the existing route solver. Nothing is saved or recorded. */
@Composable
internal fun AssistantItineraryPreparation(request: AssistantItineraryRequest, controller: RouteController,
    dismiss: () -> Unit, openRoutes: () -> Unit, isCurrent: () -> Boolean,
    onSelectedRequest: (RouteRequest, String) -> Unit) {
    val state by controller.state.collectAsState()
    var step by remember(request) { mutableStateOf(ItineraryStep.IDLE) }
    var chosen by remember(request) { mutableStateOf<List<PlaceResult>>(emptyList()) }
    var prepared by remember(request) { mutableStateOf<RouteRequest?>(null) }
    var error by remember(request) { mutableStateOf<String?>(null) }
    DisposableEffect(request, controller) { onDispose { if (step != ItineraryStep.IDLE) controller.cancel() } }
    val routes = prepared?.takeIf { step == ItineraryStep.CALCULATING }?.let { expected ->
        state.routes.filter { route -> route.id in state.currentRouteIds && RouteFreshness.publishable(route,
            RouteFreshness.Request(expected.origin, expected.waypoints, expected.shape, expected.travel)) != null &&
                request.preferences.acceptsCalculated(route, request.travel) }
    }.orEmpty()
    ModalBottomSheet(onDismissRequest = dismiss) {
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
            if (step == ItineraryStep.IDLE) Button(onClick = {
                if (isCurrent()) {
                    controller.dismissPlaces()
                    step = ItineraryStep.DEPARTURE
                    controller.search(request.departure, venue = false)
                }
            }, modifier = Modifier.testTag("assistant-itinerary-search")) { Text("Rechercher les lieux") }
            if (state.loading && step != ItineraryStep.IDLE) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
                Text(state.progress ?: "Recherche en cours…")
            }
            if (step in setOf(ItineraryStep.DEPARTURE, ItineraryStep.ARRIVAL)) {
                val choosing = step
                val choosingIndex = chosen.size
                Text("Choisis le lieu ${choosingIndex + 1}/${request.places.size} : ${request.places.getOrNull(choosingIndex).orEmpty()}",
                    style = MaterialTheme.typography.titleMedium)
                state.places.take(12).forEach { place ->
                    OutlinedButton(onClick = {
                        if (!isCurrent() || step != choosing || chosen.size != choosingIndex || place !in controller.state.value.places) return@OutlinedButton
                        if (chosen.lastOrNull()?.point?.let { RouteMath.distance(it, place.point) < 5 } == true) {
                            error = "Choisis un lieu distinct de l’étape précédente."
                        } else {
                            chosen = chosen + place
                            controller.dismissPlaces()
                            error = null
                            if (chosen.size == request.places.size) step = ItineraryStep.READY
                            else {
                                step = ItineraryStep.ARRIVAL
                                controller.search(request.places[chosen.size], venue = false, around = place.point)
                            }
                        }
                    }, enabled = !state.loading, modifier = Modifier.fillMaxWidth().testTag("assistant-itinerary-place")) { Text(place.label) }
                }
                if (!state.loading && state.places.isEmpty()) Text("Aucun lieu exact trouvé. Précise son nom dans ton message.")
            }
            if (step == ItineraryStep.READY) Button(onClick = {
                if (!isCurrent()) return@Button
                if (chosen.size != request.places.size) return@Button
                val from = chosen.first()
                val to = chosen.last()
                try {
                    val next = request.route(from, to, chosen.drop(1).dropLast(1))
                    prepared = next
                    step = ItineraryStep.CALCULATING
                    controller.calculate(next)
                } catch (rejected: IllegalArgumentException) { error = rejected.message }
            }, modifier = Modifier.testTag("assistant-itinerary-calculate")) { Text("Calculer entre ces lieux") }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            state.error?.takeIf { step != ItineraryStep.IDLE }?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            routes.forEach { route ->
                OutlinedButton(onClick = {
                    if (!isCurrent()) return@OutlinedButton
                    controller.select(route)
                    val expected = prepared
                    if (expected == null || controller.plannedRequest() != expected) {
                        error = "La demande a changé. Recalcule le trajet depuis ton message."
                        return@OutlinedButton
                    }
                    onSelectedRequest(expected, chosen.firstOrNull()?.label ?: request.departure)
                    dismiss()
                    openRoutes()
                }, modifier = Modifier.fillMaxWidth().testTag("assistant-itinerary-open")) {
                    Text("Voir le trajet · ${number(route.distanceM / 1000)} km calculés")
                }
            }
            if (step == ItineraryStep.CALCULATING && !state.loading && routes.isEmpty() && state.error == null)
                Text("Aucun trajet complet correspondant aux deux lieux n’a été calculé.")
            Text("Le calcul d’un trajet ne démarre aucune sortie et ne crée aucune activité réalisée.", style = MaterialTheme.typography.bodySmall)
            TextButton(onClick = dismiss) { Text("Fermer") }
        }
    }
}
