package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

/** Existing form surface, read-only: inspecting a source is separate from asking about it. */
@Composable
internal fun ProofSource2027(state: ProofInspectionState, onClose: () -> Unit,
    onOpenCurrent: () -> Unit) {
    var page by remember(state.scene) { mutableIntStateOf(0) }
    FormDialog("Source de la preuve", onClose, actions = {
        TextButton(onClose, Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("proof-source-return")) {
            Text("Retour à l’ambition")
        }
    }) {
        if (state.busy) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
            Text("Lecture de la source…", Modifier.testTag("proof-source-loading"))
        }
        state.errorFr?.let { Text(it, Modifier.testTag("proof-source-error")) }
        state.scene?.let { scene ->
            Text(scene.titleFr, style = MaterialTheme.typography.titleLarge)
            Text(scene.statusFr, Modifier.fillMaxWidth().testTag("proof-source-status"), style = MaterialTheme.typography.labelLarge)
            Text(scene.noticeFr, Modifier.fillMaxWidth().testTag("proof-source-notice"))
            val count = (scene.fields.size + 11) / 12
            scene.fields.drop(page * 12).take(12).forEach { field ->
                SignatureSurface(SignatureTone.CALM) {
                    Text(field.labelFr, style = MaterialTheme.typography.labelLarge)
                    Text(field.valueFr, style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.testTag("proof-source-field"))
                }
            }
            if (count > 1) {
                Text("Détails · page ${page + 1} / $count")
                if (page > 0) TextButton({ page-- }, Modifier.heightIn(min = 48.dp)) { Text("Page précédente") }
                if (page + 1 < count) TextButton({ page++ }, Modifier.heightIn(min = 48.dp)) { Text("Détails suivants") }
            }
            if (scene.canOpenCurrent) OutlinedButton(onOpenCurrent,
                Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("proof-source-current-distinct")) {
                Text("Consulter la version actuelle distincte")
            }
        }
    }
}
