package com.programmesport.adaptive

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.programmesport.experience.outdoor.LongRouteScene
import com.programmesport.experience.outdoor.OfflineZonesScene
import com.programmesport.experience.outdoor.PlaceSearchScene
import com.programmesport.experience.outdoor.PlanningPhase

/**
 * Recherche de lieux, itinéraire composé et zones hors ligne.
 * L'écran affiche la scène. Il ne cherche pas, ne trace pas et ne décide pas quelle zone est prête.
 * Le guidage (R13) n'est pas ici : il attend une décision de Claude.
 */
@Composable
internal fun PlaceSearch2027(scene: PlaceSearchScene, onChoose: (String) -> Unit, onRetry: () -> Unit) {
    Column(Modifier.fillMaxWidth().testTag("outdoor-places"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Header(scene.headlineFr, if (scene.phase == PlanningPhase.FAILED) null else scene.detailFr, "outdoor-places-title")
        if (scene.phase == PlanningPhase.READING) Reading2027("Recherche des lieux.", tag = "outdoor-places-reading")
        if (scene.phase == PlanningPhase.FAILED) Unavailable2027(scene.detailFr, onRetry, tag = "outdoor-places-unavailable")
        scene.lines.forEach { line ->
            ListRow(glyph = "·", title = line.titleFr, subtitle = line.subtitleFr, icon = SportIcons.Search,
                modifier = Modifier.testTag("outdoor-place-${line.id}"), onClick = { onChoose(line.id) })
        }
    }
}

@Composable
internal fun LongRoute2027(scene: LongRouteScene, onMoveUp: (String) -> Unit, onMoveDown: (String) -> Unit) {
    Column(Modifier.fillMaxWidth().testTag("outdoor-long-route"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Header(scene.headlineFr, scene.detailFr, "outdoor-long-route-title")
        scene.totalFr?.let { Text(it, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.testTag("outdoor-long-route-total")) }
        scene.lines.forEach { line ->
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(line.titleFr, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.testTag("outdoor-stage-${line.id}"))
                Text(line.subtitleFr, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { onMoveUp(line.id) }, enabled = line.canMoveUp,
                        modifier = Modifier.heightIn(min = 48.dp).testTag("outdoor-stage-up-${line.id}")) { Text("Monter") }
                    OutlinedButton(onClick = { onMoveDown(line.id) }, enabled = line.canMoveDown,
                        modifier = Modifier.heightIn(min = 48.dp).testTag("outdoor-stage-down-${line.id}")) { Text("Descendre") }
                }
            }
        }
    }
}

@Composable
internal fun OfflineZones2027(scene: OfflineZonesScene, onOpen: (String) -> Unit, onRetry: () -> Unit) {
    Column(Modifier.fillMaxWidth().testTag("outdoor-zones"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Header(scene.headlineFr, if (scene.phase == PlanningPhase.FAILED) null else scene.detailFr, "outdoor-zones-title")
        if (scene.phase == PlanningPhase.READING) Reading2027("Lecture des fonds déjà sur l’appareil.", tag = "outdoor-zones-reading")
        if (scene.phase == PlanningPhase.FAILED) Unavailable2027(scene.detailFr, onRetry, tag = "outdoor-zones-unavailable")
        scene.lines.forEach { line ->
            ListRow(glyph = "·", title = line.titleFr, subtitle = line.subtitleFr, icon = SportIcons.Archive,
                modifier = Modifier.testTag("outdoor-zone-${line.id}"), onClick = { onOpen(line.id) })
        }
    }
}

@Composable
private fun Header(title: String, detail: String?, tag: String) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        FitText(title, MaterialTheme.typography.headlineSmall, Modifier.semantics { heading() }.testTag(tag), fontWeight = FontWeight.SemiBold)
        detail?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}
