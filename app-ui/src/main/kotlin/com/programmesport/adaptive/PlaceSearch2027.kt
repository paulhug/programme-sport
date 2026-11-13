package com.programmesport.adaptive

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.programmesport.experience.outdoor.PlaceSearchScene
import com.programmesport.experience.outdoor.PlanningPhase

/** R10. L'écran n'interroge aucun géocodeur. Le choix vient du geste. */
@Composable
internal fun PlaceSearch2027(scene: PlaceSearchScene, onChoose: (String) -> Unit, onRetry: () -> Unit,
    icons: Map<String, androidx.compose.ui.graphics.vector.ImageVector> = emptyMap()) {
    Column(Modifier.fillMaxWidth().testTag("outdoor-places"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PlanningHeader(scene.headlineFr, if (scene.phase == PlanningPhase.FAILED) null else scene.detailFr, "outdoor-places-title")
        if (scene.phase == PlanningPhase.READING) Reading2027("Recherche des lieux.", tag = "outdoor-places-reading")
        if (scene.phase == PlanningPhase.FAILED) Unavailable2027(scene.detailFr, onRetry, tag = "outdoor-places-unavailable")
        scene.lines.forEach { line ->
            ListRow("·", line.titleFr, line.subtitleFr, Modifier.testTag("outdoor-place-${line.id}"), icons[line.id] ?: SportIcons.Routes) { onChoose(line.id) }
        }
    }
}

@Composable
internal fun PlanningHeader(title: String, detail: String?, tag: String) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        FitText(title, MaterialTheme.typography.headlineSmall, Modifier.semantics { heading() }.testTag(tag), fontWeight = FontWeight.SemiBold)
        detail?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}
