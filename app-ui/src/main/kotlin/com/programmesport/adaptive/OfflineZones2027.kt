package com.programmesport.adaptive

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.programmesport.experience.outdoor.OfflineZonesScene
import com.programmesport.experience.outdoor.PlanningPhase

/** R12. L'écran ne télécharge rien et ne décide pas qu'une zone est prête. */
@Composable
internal fun OfflineZones2027(scene: OfflineZonesScene, onOpen: (String) -> Unit, onRetry: () -> Unit) {
    Column(Modifier.fillMaxWidth().testTag("outdoor-zones"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PlanningHeader(scene.headlineFr, if (scene.phase == PlanningPhase.FAILED) null else scene.detailFr, "outdoor-zones-title")
        if (scene.phase == PlanningPhase.READING) Reading2027("Lecture des fonds déjà sur l’appareil.", tag = "outdoor-zones-reading")
        if (scene.phase == PlanningPhase.FAILED) Unavailable2027(scene.detailFr, onRetry, tag = "outdoor-zones-unavailable")
        scene.lines.forEach { line ->
            ListRow("·", line.titleFr, line.subtitleFr, Modifier.testTag("outdoor-zone-${line.id}"), SportIcons.Archive) { onOpen(line.id) }
        }
    }
}
