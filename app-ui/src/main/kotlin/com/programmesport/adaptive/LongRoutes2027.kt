package com.programmesport.adaptive

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.programmesport.experience.outdoor.LongRouteScene

/**
 * R11. Pas de `ListRow` : cette ligne ouvre toujours une destination, et une partie d'itinéraire n'en a pas.
 * Monter et Descendre sont l'alternative au glisser.
 */
@Composable
internal fun LongRoutes2027(scene: LongRouteScene, onMoveUp: (String) -> Unit, onMoveDown: (String) -> Unit, showReorderControls: Boolean = true) {
    Column(Modifier.fillMaxWidth().testTag("outdoor-long-route"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PlanningHeader(scene.headlineFr, scene.detailFr, "outdoor-long-route-title")
        scene.totalFr?.let {
            Text(it, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.testTag("outdoor-long-route-total"))
        }
        scene.lines.forEach { line ->
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(line.titleFr, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.testTag("outdoor-stage-${line.id}"))
                Text(line.subtitleFr, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (showReorderControls) ActionPair(
                    start = {
                        OutlinedButton({ onMoveUp(line.id) }, Modifier.heightIn(min = 48.dp).testTag("outdoor-stage-up-${line.id}"), line.canMoveUp) { Text("Monter") }
                    },
                    end = {
                        OutlinedButton({ onMoveDown(line.id) }, Modifier.heightIn(min = 48.dp).testTag("outdoor-stage-down-${line.id}"), line.canMoveDown) { Text("Descendre") }
                    },
                )
            }
        }
    }
}
