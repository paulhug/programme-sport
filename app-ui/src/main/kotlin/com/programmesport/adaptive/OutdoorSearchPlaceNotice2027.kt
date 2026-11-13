package com.programmesport.adaptive

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/** The host keeps the place/marker when this notice is dismissed. */
@Composable
internal fun OutdoorSearchPlaceNotice2027(
    placeLabelFr: String,
    onRouteTo: () -> Unit,
    onStartFrom: () -> Unit,
    onDismiss: () -> Unit,
    sourceIdentity: String = placeLabelFr,
) {
    val dismiss by rememberUpdatedState(onDismiss)
    val dismissDistance = with(LocalDensity.current) { 48.dp.toPx() }
    Card(Modifier.fillMaxWidth().testTag("outdoor-search-place")
        .pointerInput(sourceIdentity, dismissDistance) {
            awaitEachGesture {
                // Buttons retain their taps; only a clear directional drag
                // consumes movement and closes the notice.
                val down = awaitFirstDown(requireUnconsumed = false)
                var travel = Offset.Zero
                do {
                    val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                    if (change.isConsumed) break
                    travel += change.positionChange()
                    val upward = travel.y <= -dismissDistance && -travel.y >= abs(travel.x)
                    val sideways = abs(travel.x) >= dismissDistance && abs(travel.x) >= abs(travel.y)
                    if (change.pressed && (upward || sideways)) {
                        change.consume()
                        dismiss()
                        break
                    }
                } while (change.pressed)
            }
        }) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(placeLabelFr, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                IconButton(onDismiss, Modifier.testTag("outdoor-search-place-dismiss")) {
                    Icon(SportIcons.Close, contentDescription = "Fermer la fiche du lieu")
                }
            }
            Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onRouteTo, Modifier.weight(1f).testTag("outdoor-search-place-route"),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)) { Text("Itinéraire") }
                OutlinedButton(onStartFrom, Modifier.weight(1f).testTag("outdoor-search-place-start"),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)) { Text("Partir d’ici") }
            }
        }
    }
}
