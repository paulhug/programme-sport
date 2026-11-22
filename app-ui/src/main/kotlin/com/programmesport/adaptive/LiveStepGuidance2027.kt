package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

internal enum class LiveGuidancePhase { WORK, REST, TRANSITION, PAUSED }

/** Les repères viennent des fiches existantes ; une question part avec l'identité rendue, jamais le brouillon. */
@Composable
internal fun LiveStepGuidance2027(stepId: String, phase: LiveGuidancePhase, busy: Boolean,
    openExercise: (String) -> Unit, recordedResultId: String? = null) {
    val guide = LocalLiveStepGuidance.current(stepId) ?: return
    val explain = LocalTrainingExplanation.current
    var details by rememberSaveable(guide.sessionId, guide.stepId) { mutableStateOf(false) }
    Surface(shape = RoundedCornerShape(Spacing.panelCorner), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .45f),
        modifier = Modifier.fillMaxWidth().testTag("training-guidance")) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(when (phase) {
                LiveGuidancePhase.REST -> "Récupérer avant la suite"
                LiveGuidancePhase.TRANSITION -> "Préparer le prochain geste"
                LiveGuidancePhase.PAUSED -> "Les repères de ton étape"
                else -> "Réaliser cette étape"
            }, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
            Text(guide.nameFr, style = MaterialTheme.typography.titleSmall, modifier = Modifier.testTag("training-guidance-exercise"))
            Text(guide.purposeFr, modifier = Modifier.testTag("training-guidance-purpose"))
            guide.sheet.coachedFr?.let { Text(it, color = MaterialTheme.colorScheme.onSurface) }
            guide.prerequisitesFr.forEach { Text(it, modifier = Modifier.testTag("training-guidance-prerequisite")) }
            if (phase == LiveGuidancePhase.REST) {
                guide.prescription.restFr?.let { Text("Repos prévu : $it", modifier = Modifier.testTag("training-guidance-recovery")) }
                guide.recoveryFr.drop(1).forEach { Text(it) }
            } else {
                guide.equipmentFr?.let { Text("Matériel prévu : $it") }
                guide.sheet.setup.take(2).forEach { Text(it, modifier = Modifier.testTag("training-guidance-setup")) }
                guide.sheet.countingFr?.let { Text(it, modifier = Modifier.testTag("training-guidance-counting")) }
                if (guide.sheet.breathingFr.isNotBlank()) Text(guide.sheet.breathingFr)
                Text(guide.prescription.loadFr, modifier = Modifier.testTag("training-guidance-load"))
            }
            if (guide.sheet.stopFr.isNotBlank()) Text(guide.sheet.stopFr)
            TextButton({ details = !details }, modifier = Modifier.testTag("training-guidance-details")) {
                Text(if (details) "Replier les consignes" else "Voir le geste et ses points de contrôle")
            }
            if (details) {
                guide.sheet.execution.forEach { Text(it, modifier = Modifier.testTag("training-guidance-execution")) }
                guide.sheet.keyPoints.forEach { Text(it) }
                guide.sheet.errors.forEach { error -> Text(error.errorFr); error.fixFr?.let { Text(it) } }
                Text(guide.sheet.doseNoteFr, style = MaterialTheme.typography.bodySmall)
                Text(guide.sheet.provenanceFr, style = MaterialTheme.typography.bodySmall)
                TextButton({ openExercise(guide.exerciseId) }, modifier = Modifier.testTag("training-guidance-full-guide")) { Text("Ouvrir la fiche complète") }
            }
            explain?.let { ask ->
                TextButton({ ask(guide.question(TrainingExplanationTopic.MOVEMENT)) }, enabled = !busy,
                    modifier = Modifier.testTag("training-explain-movement")) { Text("Expliquer ${guide.nameFr} avec l’IA") }
                if (phase == LiveGuidancePhase.REST) {
                    TextButton({ ask(guide.question(TrainingExplanationTopic.RECOVERY)) }, enabled = !busy,
                        modifier = Modifier.testTag("training-explain-recovery")) { Text("Expliquer cette récupération") }
                } else {
                    TextButton({ ask(guide.question(TrainingExplanationTopic.PLANNED_LOAD)) }, enabled = !busy,
                        modifier = Modifier.testTag("training-explain-planned-load")) { Text("Expliquer la charge prévue") }
                    Text("La saisie en cours reste un brouillon ; une série devient une source après sa validation.",
                        style = MaterialTheme.typography.bodySmall)
                }
                recordedResultId?.let { id ->
                    TextButton({ ask(guide.question(TrainingExplanationTopic.RECORDED_SET, id)) }, enabled = !busy,
                        modifier = Modifier.testTag("training-explain-recorded-set")) { Text("Expliquer la dernière série enregistrée") }
                }
            }
        }
    }
}
