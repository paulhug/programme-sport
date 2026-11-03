package com.programmesport.adaptive

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/** Presentation labels only; the opaque identity is passed back for inspection, never displayed. */
internal data class JournalRecoveryPointView(
    val id: String,
    val whenFr: String,
    val summaryFr: String,
)

/** Consultation only. Loading and inspection require their own explicit gestures. */
@Composable
internal fun AutomaticJournalRecoveryPanel(
    points: List<JournalRecoveryPointView>?,
    busy: Boolean,
    errorFr: String?,
    onLoad: () -> Unit,
    onInspect: (String) -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth().testTag("journal-recovery-panel"),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("États précédents du journal", style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() })
            Text("Examine un état conservé avant une restauration. Cette consultation ne modifie pas ton journal.",
                style = MaterialTheme.typography.bodyMedium)
            WideButton("Consulter les états précédents", enabled = !busy,
                modifier = Modifier.testTag("journal-recovery-load"), onClick = onLoad)
            if (busy) {
                Text("Opération en cours…", style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.testTag("journal-recovery-busy").semantics { liveRegion = LiveRegionMode.Polite })
            }
            when {
                errorFr != null -> {
                    // A storage exception can contain a private filename or other technical data.
                    // The panel needs only its presence; it never renders the supplied diagnostic.
                    Text("Impossible de consulter les états précédents pour le moment.",
                        color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.testTag("journal-recovery-error").semantics { liveRegion = LiveRegionMode.Polite })
                    OutlinedButton(onClick = onLoad, enabled = !busy,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("journal-recovery-retry")) {
                        Text("Réessayer", Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                    }
                }
                points == null -> if (!busy) {
                    Text("Choisis « Consulter les états précédents » pour voir les états disponibles.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                points.isEmpty() -> {
                    Text("Aucun état précédent n’est disponible.", style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.testTag("journal-recovery-empty").semantics { liveRegion = LiveRegionMode.Polite })
                }
                else -> points.forEachIndexed { index, point ->
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth().testTag("journal-recovery-point-$index")) {
                        Text(point.whenFr, style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.semantics { heading() })
                        Text(point.summaryFr, style = MaterialTheme.typography.bodyMedium)
                        OutlinedButton(onClick = { onInspect(point.id) }, enabled = !busy,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                .testTag("journal-recovery-inspect-$index")
                                .semantics { contentDescription = "Examiner cet état : ${point.whenFr}" }) {
                            Text("Examiner cet état", Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                        }
                    }
                }
            }
        }
    }
}
