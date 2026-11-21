@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.programmesport.adaptive

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.programmesport.*
import kotlinx.coroutines.launch

/** The existing route engine calculates geometry. A place name never becomes guessed coordinates. */
@Composable
internal fun AssistantOutdoorPreparation(
    request: AssistantExecutableIntent.Outdoor,
    controller: RouteController,
    dismiss: () -> Unit,
    openRoutes: () -> Unit,
    isCurrent: () -> Boolean = { true },
    onSelectedRequest: (RouteRequest, String) -> Unit = { _, _ -> },
    validate: suspend () -> Boolean = { true },
) {
    val state by controller.state.collectAsState()
    val renderedOperation = state.operation
    var ownedOperation by remember(request) { mutableStateOf<RouteOperation?>(null) }
    var searched by remember(request) { mutableStateOf(false) }
    var selected by remember(request) { mutableStateOf<PlaceResult?>(null) }
    var calculating by remember(request) { mutableStateOf(false) }
    var requestStarted by remember(request) { mutableStateOf(false) }
    var preparedRequest by remember(request) { mutableStateOf<RouteRequest?>(null) }
    var selectionError by remember(request) { mutableStateOf<String?>(null) }
    var closed by remember(request) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val gate = remember(request) { AssistantOutdoorActionGate() }
    fun active() = !closed && isCurrent()
    fun close() { closed = true; ownedOperation?.let(controller::cancel); dismiss() }
    fun act(action: () -> Unit) { scope.launch {
        if (gate.run(::active, validate, action) == AssistantOutdoorActionGate.Result.STALE && active())
            selectionError = "La source ou l’autorisation a changé. Reprends le parcours depuis ton message actuel."
    } }
    DisposableEffect(request, controller) {
        onDispose { closed = true; if (requestStarted) ownedOperation?.let(controller::cancel) }
    }
    val allowed = active()
    LaunchedEffect(allowed) { if (!allowed) close() }
    if (!allowed) return
    val ownsOperation = ownedOperation != null && renderedOperation === ownedOperation
    // An old controller publication cannot be presented as this request's result.
    val routes = preparedRequest?.takeIf { calculating && renderedOperation === ownedOperation }?.let { expected ->
        state.routes.filter { route -> route.id in state.currentRouteIds && RouteFreshness.publishable(route,
            RouteFreshness.Request(expected.origin, expected.waypoints, expected.shape, expected.travel)) != null &&
                request.preferences.acceptsCalculated(route, request.travel) }
    }.orEmpty()
    ModalBottomSheet(onDismissRequest = ::close) {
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
            if (!searched) Button(onClick = { act action@{
                if (!controller.isCurrent(renderedOperation)) return@action
                controller.dismissPlaces(renderedOperation)
                selected = null
                searched = true
                requestStarted = true
                controller.search(request.place, venue = false)
                ownedOperation = controller.state.value.operation
            } }, modifier = Modifier.testTag("assistant-outdoor-search")) { Text("Rechercher ce lieu") }
            if (state.loading && searched && ownsOperation) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
                Text(state.progress ?: "Calcul en cours…")
            }
            if (searched && !calculating) {
                state.places.takeIf { ownsOperation }.orEmpty().take(12).forEach { place ->
                    OutlinedButton(onClick = { act {
                        if (controller.isCurrent(renderedOperation) && renderedOperation === ownedOperation && !calculating) {
                            selected=AssistantPlaceAdmission.current(place,controller.state.value.places)
                            selectionError=when {
                                place !in controller.state.value.places->AssistantPlaceAdmission.EXPIRED
                                selected==null->AssistantPlaceAdmission.PRECISE_REQUIRED
                                else->null
                            }
                        }
                    } }, enabled = !state.loading,
                        modifier = Modifier.fillMaxWidth().testTag("assistant-outdoor-place")) {
                        Text((if (selected == place) "✓ " else "") + place.label)
                    }
                }
                selected?.let { place ->
                    Button(onClick = { act action@{
                        if (!controller.isCurrent(renderedOperation) || renderedOperation !== ownedOperation) return@action
                        val currentPlace=AssistantPlaceAdmission.current(place,controller.state.value.places)
                        if(currentPlace==null) {
                            selected=null;selectionError=AssistantPlaceAdmission.EXPIRED;return@action
                        }
                        try {
                            val prepared = request.route(currentPlace.point)
                            calculating = true
                            preparedRequest = prepared
                            selectionError = null
                            controller.calculate(prepared)
                            ownedOperation = controller.state.value.operation
                        } catch (rejected: IllegalArgumentException) {
                            selectionError = rejected.message ?: "Ces paramètres ne peuvent pas être calculés."
                        }
                    } }, enabled = !state.loading, modifier = Modifier.testTag("assistant-outdoor-calculate")) {
                        Text("Calculer depuis ce lieu")
                    }
                }
                if (ownsOperation && !state.loading && state.error==null && state.places.isEmpty()) Text("Aucun lieu exact trouvé. Précise le lieu dans ton message.")
            }
            state.error?.takeIf { searched && ownsOperation }?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            selectionError?.let { message ->
                // Recette S21+ (D3) : le refus d'un lieu tombait hors écran, en bas de la feuille ; il défile jusqu'à être vu.
                val requester = remember { androidx.compose.foundation.relocation.BringIntoViewRequester() }
                LaunchedEffect(message) { requester.bringIntoView() }
                Text(message, color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.bringIntoViewRequester(requester).testTag("assistant-outdoor-selection-error"))
            }
            routes.forEach { route ->
                OutlinedButton(onClick = { act action@{
                    val expected = preparedRequest
                    if (!selectAssistantRoute(controller, route, expected, renderedOperation)) {
                        selectionError = "La demande de parcours a changé. Recalcule depuis ton message."
                        return@action
                    }
                    onSelectedRequest(requireNotNull(expected), selected?.label ?: request.place)
                    close()
                    openRoutes()
                } }, modifier = Modifier.fillMaxWidth().testTag("assistant-outdoor-open-route")) {
                    Text("Voir ${route.name} · ${number(route.distanceM / 1000)} km" +
                        if (request.preferences.desiredAscentM != null) " · ${number(requireNotNull(route.ascentM))} m D+ calculés" else "")
                }
            }
            if (calculating && ownsOperation && !state.loading && routes.isEmpty() && state.error == null)
                Text(if (request.preferences.desiredAscentM != null) "Aucun parcours dont le dénivelé calculé atteint l’objectif n’est confirmé. Une altitude absente n’est pas un dénivelé nul." else "Aucun parcours correspondant n’a été calculé.")
            TextButton(onClick = ::close, modifier = Modifier.testTag("assistant-outdoor-close")) { Text("Fermer") }
        }
    }
}
