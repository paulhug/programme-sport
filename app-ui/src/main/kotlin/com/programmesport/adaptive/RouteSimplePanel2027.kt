package com.programmesport.adaptive

import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.programmesport.RouteWaypoint
import com.programmesport.RouteWaypointEdits
import kotlin.math.abs

/** Address entry remains a user gesture; this component neither geocodes nor starts GPS. */
@Composable
internal fun RouteEndpointField(label: String, value: String, onSearch: (String) -> Unit, onClear: () -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onSearch,
        label = { Text(label) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().onFocusChanged { if (it.isFocused) onSearch(value) }.testTag(if (label == "Départ") "route-departure-field" else "route-arrival-field"),
        trailingIcon = {
            if (value.isNotBlank()) IconButton(onClear, Modifier.semantics { contentDescription = "Effacer ${label.lowercase()}" }) {
                Icon(SportIcons.Close, null)
            }
        },
    )
}

/** Real layout centres make drag/drop work with long labels and large font sizes. */
@Composable
internal fun SimpleRouteStages(stops: List<RouteWaypoint>, onStops: (List<RouteWaypoint>) -> Unit, onEdit: (String) -> Unit) {
    val centres = rememberWaypointCenters(stops)
    stops.forEachIndexed { index, stop -> key(stop.id) {
        var drag by remember { mutableFloatStateOf(0f) }
        var start by remember { mutableFloatStateOf(0f) }
        var heldCentres by remember { mutableStateOf<Map<String, Float>>(emptyMap()) }
        fun move(to: Int) {
            if (to in stops.indices && to != index) onStops(RouteWaypointEdits.move(stops, stop.id, to).after)
        }
        Surface(Modifier.fillMaxWidth().graphicsLayer { translationY = drag }.zIndex(if (drag == 0f) 0f else 1f)
            .testTag("waypoint-${stop.id}").onGloballyPositioned { centres[stop.id] = it.positionInRoot().y + it.size.height / 2f }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(48.dp).semantics {
                    contentDescription = "Maintenir puis glisser l’étape ${index + 1}"
                    customActions = listOfNotNull(
                        (index > 0).takeIf { it }?.let { CustomAccessibilityAction("Déplacer avant") { move(index - 1); true } },
                        (index < stops.lastIndex).takeIf { it }?.let { CustomAccessibilityAction("Déplacer après") { move(index + 1); true } },
                    )
                }.pointerInput(stop.id, stops) {
                    detectDragGesturesAfterLongPress(
                        onDragStart = { drag = 0f; heldCentres = centres.toMap(); start = heldCentres[stop.id] ?: 0f },
                        onDragCancel = { drag = 0f },
                        onDragEnd = {
                            val target = stops.indices.minByOrNull { abs((heldCentres[stops[it].id] ?: Float.MAX_VALUE) - (start + drag)) } ?: index
                            move(target); drag = 0f
                        },
                    ) { change, amount -> change.consume(); drag += amount.y }
                }, contentAlignment = Alignment.Center) { Icon(SportIcons.Stages, null) }
                TextButton({ onEdit(stop.id) }, Modifier.weight(1f)) { Text("${index + 1}. ${stop.label}") }
                IconButton({ onStops(RouteWaypointEdits.remove(stops, stop.id).after) }, Modifier.semantics { contentDescription = "Supprimer l’étape ${index + 1}" }) {
                    Icon(SportIcons.Close, null)
                }
            }
        }
    } }
}
