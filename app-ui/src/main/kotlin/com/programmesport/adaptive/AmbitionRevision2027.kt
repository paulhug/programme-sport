package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.programmesport.chemin.c4.PathSessionCandidate
import com.programmesport.experience.actions.ActionView
import com.programmesport.experience.actions.ActionPhase
import com.programmesport.experience.ambition.*

/** Two dated paths, one explicit decision. Previewing a candidate never places it in the journal. */
@Composable
internal fun AmbitionRevision2027(scene: AmbitionRevisionScene,
    onClose: () -> Unit, onPrepareAdoption: () -> Unit, onPrepareKeep: () -> Unit,
    onSession: (PathSessionCandidate) -> Unit,
    action: ActionView? = null, onConfirmAction: () -> Unit = {},
    onDismissAction: () -> Unit = {}, onUndoAction: () -> Unit = {},
    onPrepareReconfirmation: () -> Unit = {}, modifier: Modifier = Modifier) {
    val writing = action?.phase == ActionPhase.WRITING
    Column(modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp)
        .testTag("ambition-revision"), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        TextButton(onClose, Modifier.heightIn(min = 48.dp).testTag("ambition-revision-close"), enabled = !writing) { Text("Fermer sans décider") }
        Text(scene.titleFr, style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.semantics { heading() })
        Text(scene.statusFr, Modifier.testTag("ambition-revision-status"))
        scene.noticeFr?.let { notice -> Text(notice, Modifier.testTag("ambition-revision-notice")
            .semantics { liveRegion = LiveRegionMode.Polite }) }
        scene.causes.forEach { cause ->
            Text(cause.messageFr, style = MaterialTheme.typography.titleMedium)
            cause.observedAtFr?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            cause.sourceLabelsFr.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
        }
        scene.held?.let { PathVersion(it, proposed = false, onSession = onSession) }
        scene.proposed?.let { PathVersion(it, proposed = true, onSession = { candidate -> if (!writing) onSession(candidate) }) }
        if (scene.changesFr.isNotEmpty()) {
            Text("Ce qui changerait", style = MaterialTheme.typography.titleMedium)
            scene.changesFr.forEach { Text(it) }
        }
        Text("Aucune séance n'est ajoutée au planning par cette décision. L'ambition, sa cible et son échéance restent inchangées.")
        if (action != null) ActionCard2027(action, onConfirmAction, onDismissAction, onUndoAction,
            confirmEnabled = scene.canPrepareAdoption || scene.canPrepareKeep || scene.canPrepareReconfirmation)
        else {
            // Equal controls: keeping the held path is a first-class, separately reviewed decision.
            if (scene.canPrepareAdoption) OutlinedButton(onPrepareAdoption,
                Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("ambition-revision-prepare-adopt")) {
                Text(if (scene.held == null) "Revoir l'adoption de ce chemin" else "Revoir ce nouveau chemin")
            }
            if (scene.canPrepareReconfirmation) OutlinedButton(onPrepareReconfirmation,
                Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("ambition-revision-prepare-reconfirm")) {
                Text("Relire et confirmer le même chemin")
            }
            if (scene.canPrepareKeep) OutlinedButton(onPrepareKeep,
                Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("ambition-revision-prepare-keep")) { Text("Garder le chemin adopté") }
        }
        scene.limitsFr.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
        if (scene.history.isNotEmpty()) {
            Text("Décisions enregistrées", style = MaterialTheme.typography.titleMedium)
            scene.history.forEach { entry ->
                Text("${entry.atFr}\n${entry.causeFr}\n${entry.decisionFr}")
                entry.sourceLabelsFr.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun PathVersion(version: AmbitionPathVersionScene, proposed: Boolean,
    onSession: (PathSessionCandidate) -> Unit) {
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(version.labelFr, style = MaterialTheme.typography.titleLarge)
            Text(version.calculatedAtFr, style = MaterialTheme.typography.bodySmall)
            Text(version.sealFr)
            version.chapters.forEach { chapter ->
                Text(chapter.titleFr, style = MaterialTheme.typography.titleMedium)
                chapter.entryCriteriaFr.forEach { Text(it) }
                chapter.exitCriteriaFr.forEach { Text(it) }
            }
            version.sessions.forEach { session ->
                if (proposed) OutlinedButton({ onSession(session.candidate) },
                    Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        .testTag("ambition-revision-session-${session.candidate.id}")) {
                    Text("${session.titleFr} · ouvrir l'aperçu, sans placement")
                } else Text(session.titleFr)
            }
            version.limitsFr.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
        }
    }
}


/** Documentary C7 preview: there is deliberately no execution, placement or adoption callback. */
@Composable
internal fun AmbitionRevisionPreview2027(plan: com.programmesport.Plan, pack: com.programmesport.Pack, onClose: () -> Unit) {
    val scene = com.programmesport.experience.training.PlanPreviews.of(plan, pack.exercises.associateBy { it.id })
    FormDialog("Aperçu du chemin proposé", onClose, actions = {
        TextButton(onClose, Modifier.heightIn(min = 48.dp).testTag("ambition-revision-preview-close")) { Text("Fermer l’aperçu") }
    }) {
        Column(Modifier.testTag("ambition-revision-preview"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Document conditionnel : aucune séance n’est commencée ou placée depuis cet aperçu.")
            Text(scene.titleFr, style = MaterialTheme.typography.titleLarge)
            Text(scene.estimatedFr)
            scene.blocks.forEach { block ->
                Text(block.blockFr, style = MaterialTheme.typography.titleMedium)
                block.steps.forEach { step ->
                    Text(step.nameFr)
                    Text(step.prescription.lineFr)
                    Text(step.instructionFr)
                    Text(step.purposeFr, style = MaterialTheme.typography.bodySmall)
                }
            }
            scene.issuesFr.forEach { Text(it) }
            scene.reasonsFr.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
        }
    }
}
