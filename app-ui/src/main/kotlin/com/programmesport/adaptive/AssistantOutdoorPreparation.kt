@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.programmesport.adaptive

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.programmesport.*

/** The existing route engine calculates geometry. A place name never becomes guessed coordinates. */
@Composable
internal fun AssistantOutdoorPreparation(
    request: AssistantExecutableIntent.Outdoor,
    controller: RouteController,
    dismiss: () -> Unit,
    openRoutes: () -> Unit,
    isCurrent: () -> Boolean = { true },
    onSelectedRequest: (RouteRequest, String) -> Unit = { _, _ -> },
) {
    val state by controller.state.collectAsState()
    var searched by remember(request) { mutableStateOf(false) }
    var selected by remember(request) { mutableStateOf<PlaceResult?>(null) }
    var calculating by remember(request) { mutableStateOf(false) }
    var requestStarted by remember(request) { mutableStateOf(false) }
    var preparedRequest by remember(request) { mutableStateOf<RouteRequest?>(null) }
    var selectionError by remember(request) { mutableStateOf<String?>(null) }
    DisposableEffect(request, controller) {
        onDispose { if (requestStarted) controller.cancel() }
    }
    // An old controller publication cannot be presented as this request's result.
    val routes = preparedRequest?.takeIf { calculating }?.let { expected ->
        state.routes.filter { route -> route.id in state.currentRouteIds && RouteFreshness.publishable(route,
            RouteFreshness.Request(expected.origin, expected.waypoints, expected.shape, expected.travel)) != null &&
                request.preferences.acceptsCalculated(route, request.travel) }
    }.orEmpty()
    ModalBottomSheet(onDismissRequest = {
        if (requestStarted) controller.cancel()
        dismiss()
    }) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Préparer ton parcours", style = MaterialTheme.typography.headlineSmall)
            Text((request.distanceM?.let { "${number(it / 1000)} km souhaités" } ?: "${requireNotNull(request.durationSeconds) / 60} minutes souhaitées") + " depuis ${request.place}")
            request.preferences.facts(request.travel).forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
            Text(when (request.travel) {
                TravelMode.RUN -> "À pied · course"
                TravelMode.WALK -> "À pied · marche"
                TravelMode.BIKE -> "À vélo"
            }, style = MaterialTheme.typography.labelLarge)
            Text("La recherche de lieu et le calcul utilisent les services cartographiques en ligne. Aucune sortie sportive n’est enregistrée.",
                style = MaterialTheme.typography.bodyMedium)
            if (!searched) Button(onClick = {
                if (!isCurrent()) return@Button
                controller.dismissPlaces()
                selected = null
                searched = true
                requestStarted = true
                controller.search(request.place, venue = false)
            }, modifier = Modifier.testTag("assistant-outdoor-search")) { Text("Rechercher ce lieu") }
            if (state.loading && searched) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
                Text(state.progress ?: "Calcul en cours…")
            }
            if (searched && !calculating) {
                state.places.take(12).forEach { place ->
                    OutlinedButton(onClick = {
                        if (isCurrent() && !calculating && place in controller.state.value.places) selected = place
                    }, enabled = !state.loading,
                        modifier = Modifier.fillMaxWidth().testTag("assistant-outdoor-place")) {
                        Text((if (selected == place) "✓ " else "") + place.label)
                    }
                }
                selected?.let { place ->
                    Button(onClick = {
                        if (!isCurrent()) return@Button
                        try {
                            val prepared = request.route(place.point)
                            calculating = true
                            preparedRequest = prepared
                            selectionError = null
                            controller.calculate(prepared)
                        } catch (rejected: IllegalArgumentException) {
                            selectionError = rejected.message ?: "Ces paramètres ne peuvent pas être calculés."
                        }
                    }, enabled = !state.loading, modifier = Modifier.testTag("assistant-outdoor-calculate")) {
                        Text("Calculer depuis ce lieu")
                    }
                }
                if (!state.loading && state.places.isEmpty()) Text("Aucun lieu exact trouvé. Précise le lieu dans ton message.")
            }
            state.error?.takeIf { searched }?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            selectionError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            routes.forEach { route ->
                OutlinedButton(onClick = {
                    if (!isCurrent()) return@OutlinedButton
                    controller.select(route)
                    val expected = preparedRequest
                    if (expected == null || controller.plannedRequest() != expected) {
                        selectionError = "La demande de parcours a changé. Recalcule depuis ton message."
                        return@OutlinedButton
                    }
                    onSelectedRequest(expected, selected?.label ?: request.place)
                    dismiss()
                    openRoutes()
                }, modifier = Modifier.fillMaxWidth().testTag("assistant-outdoor-open-route")) {
                    Text("Voir ${route.name} · ${number(route.distanceM / 1000)} km" +
                        if (request.preferences.desiredAscentM != null) " · ${number(requireNotNull(route.ascentM))} m D+ calculés" else "")
                }
            }
            if (calculating && !state.loading && routes.isEmpty() && state.error == null)
                Text(if (request.preferences.desiredAscentM != null) "Aucun parcours dont le dénivelé calculé atteint l’objectif n’est confirmé. Une altitude absente n’est pas un dénivelé nul." else "Aucun parcours correspondant n’a été calculé.")
            TextButton(onClick = {
                if (requestStarted) controller.cancel()
                dismiss()
            }) { Text("Fermer") }
        }
    }
}
