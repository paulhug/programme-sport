package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.programmesport.experience.ambition.*

/** Inline brief content; the host owns navigation to the existing C7 card. */
@Composable
internal fun AmbitionPathDay2027(scene: AmbitionPathFeedScene, onReviewPath: (String) -> Unit,
    modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        scene.notices.forEach { notice ->
            PathFeedRow(notice.goalTitleFr, notice.messageFr, null,
                "path-notice-${notice.goalId}", { onReviewPath(notice.goalId) })
        }
        scene.unavailable.filter { it.visibleInFeed }.forEach { error ->
            PathFeedRow("Chemin à relire", error.messageFr, null,
                "path-unavailable-${error.goalId}", { onReviewPath(error.goalId) })
        }
    }
}

/** The host supplies only the decisions of the selected Fil period. These rows are not sporting events. */
@Composable
internal fun AmbitionPathDecisions2027(events: List<AmbitionPathDecisionScene>, onReviewPath: (String) -> Unit,
    modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        events.forEach { event ->
            PathFeedRow("${event.kind.labelFr} · ${event.goalTitleFr}", event.detailFr,
                event.atFr, "path-event-${event.decisionId}", { onReviewPath(event.goalId) })
        }
    }
}

@Composable
private fun PathFeedRow(title: String, detail: String, provenance: String?, tag: String, open: () -> Unit) {
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth().testTag(tag)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            // Le nom d'une ambition peut être la demande entière : sa première ligne suffit ici.
            Text(title.lineSequence().first().trim(), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium,
                maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            Text(detail)
            provenance?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            TextButton(open, Modifier.heightIn(min = 48.dp).testTag("$tag-open")) { Text("Voir le chemin") }
        }
    }
}
