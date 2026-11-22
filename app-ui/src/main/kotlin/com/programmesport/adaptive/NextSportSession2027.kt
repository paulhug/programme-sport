@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.programmesport.experience.training.NextSportSessionBinding
import com.programmesport.experience.training.PlanPreviewScene

/**
 * #300 — lot C : « Ma prochaine séance, réellement adaptée ».
 *
 * Le composant SPORTIFIQUE de la suite : il ne montre que ce que la personne doit savoir
 * avant de faire la prochaine séance — ce qui a été fait, ce qui est proposé, à quelle
 * durée RÉELLE, et pourquoi la suite change (ou ne change pas).
 *
 * Trois durées, jamais confondues :
 * - la **demande** (30, 45 ou 60 minutes) ;
 * - l'**estimation** : la durée affichée du contenu réel — échauffement, exercices, séries,
 *   repos, transitions et retour au calme compris ;
 * - l'**observée** : la durée de séance OBSERVÉE hors pause, repos inclus, de la dernière séance, quand elle est prouvée ;
 *   jamais un chiffre deviné.
 *
 * L'écart entre la demande et l'estimation est DIT (les mots du moteur), avec ce qu'il faut
 * mesurer ou déclarer. Aucun exercice n'est ajouté pour combler un quota : la proposition
 * reste celle du moteur sportif.
 */
@Composable
internal fun NextSportSession2027(
    scene: NextSportSessionBinding.Scene,
    modifier: Modifier = Modifier,
    onPreview: ((com.programmesport.Plan, Int) -> Unit)? = null,
    busy: Boolean = false,
    onSource: ((String) -> Unit)? = null,
) {
    val gestureCurrent = trainingGestureCurrent()
    val source = LocalTrainingSource.current
    val sourceCurrent = LocalTrainingSourceCurrent.current
    val latestScene by rememberUpdatedState(scene)
    val latestBusy by rememberUpdatedState(busy)
    val attached = remember { booleanArrayOf(true) }
    DisposableEffect(Unit) { onDispose { attached[0] = false } }
    fun current() = attached[0] && !latestBusy && gestureCurrent() && latestScene == scene &&
        (source == null || sourceCurrent(source))
    var selected by rememberSaveable(scene.requestedMinutes) { mutableStateOf(scene.requestedMinutes) }
    val variant = scene.variants.firstOrNull { it.minutes == selected } ?: scene.variants.firstOrNull()
    Surface(
        shape = RoundedCornerShape(Spacing.panelCorner),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .45f),
        modifier = modifier.fillMaxWidth().testTag("next-sport-session"),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Overline("Ma prochaine séance")
            scene.doneSummaryFr?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("next-sport-session-done"))
            }
            DurationChips(scene, selected) { if (current()) selected = it }
            variant?.let { c ->
                val reason = c.reasonFr
                if (!c.available && reason != null) {
                    Text(reason, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }.testTag("next-sport-session-refused"))
                }
            }
            val proposal = variant?.proposal
            val durations = proposal?.durations
            if (durations != null) {
                Column(Modifier.testTag("next-sport-session-durations"), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        "${durations.requestedMinutes} min demandées · environ ${durations.estimatedMinutes} min en tout",
                        style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.testTag("next-sport-session-requested"),
                    )
                    Text(
                        NextSportSessionBinding.observedDurationFr(durations.observedMinutes),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("next-sport-session-observed"),
                    )
                }
            }
            variant?.gapFr?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("next-sport-session-gap"))
            }
            // Continue through the existing preview: the selected engine plan is never
            // written or started by this panel. Refused/stale requests expose no action.
            val selectedPlan = proposal?.takeIf { it.accepted && variant?.available == true }?.plan
            if (selectedPlan != null && onPreview != null) {
                Button(onClick = { if (current() && selected == variant?.minutes) onPreview(selectedPlan, requireNotNull(variant).minutes) }, enabled = !busy,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("next-sport-session-preview")) {
                    Text("Voir cette séance")
                }
            }
            val changes = variant?.changes.orEmpty()
            if (changes.isNotEmpty()) {
                Overline("Réalisé et proposé")
                Column(Modifier.testTag("next-sport-session-changes"), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    changes.forEach { c ->
                        Text("${c.exerciseFr} : ${c.beforeFr} → ${c.afterFr}", style = MaterialTheme.typography.bodyMedium)
                        c.noticeFr?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        c.whyFr?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        val sourceStepId = c.sourceStepId
                        if (onSource != null && sourceStepId != null) TextButton({ if (current()) onSource(sourceStepId) },
                            modifier = Modifier.testTag("next-sport-session-source-$sourceStepId")) { Text("Voir les séries sources") }
                    }
                }
            } else {
                Text("Aucun écart de dose comparable à présenter ici.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("next-sport-session-unchanged"))
            }
            variant?.preview?.let { preview ->
                Overline("Le contenu")
                NextSportSessionBlocks(preview)
            }
            val reasons = variant?.reasons.orEmpty()
            if (reasons.isNotEmpty()) {
                Overline("Pourquoi")
                Column(Modifier.testTag("next-sport-session-reasons"), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    reasons.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium) }
                }
            }
        }
    }
}

/** Les durées demandables : 30, 45 ou 60 minutes. La durée impossible reste visible, désactivée, avec sa raison. */
@Composable
private fun DurationChips(scene: NextSportSessionBinding.Scene, selected: Int, pick: (Int) -> Unit) {
    FlowRow(
        modifier = Modifier.fillMaxWidth().testTag("next-sport-session-choices"),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        scene.variants.forEach { c ->
            val isSelected = c.minutes == selected
            val label = c.estimatedMinutes?.let { "${c.minutes} min · ≈ $it" } ?: "${c.minutes} min"
            FilterChip(
                selected = isSelected,
                onClick = { pick(c.minutes) },
                enabled = c.available,
                label = { Text(label) },
                modifier = Modifier.heightIn(min = 48.dp).testTag("next-sport-session-choice-${c.minutes}"),
            )
        }
    }
}

/** Le contenu réel de la séance proposée, bloc par bloc, avec la durée RÉELLE de chaque bloc. */
@Composable
private fun NextSportSessionBlocks(preview: PlanPreviewScene) {
    Column(Modifier.testTag("next-sport-session-blocks"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        preview.blocks.forEach { block ->
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                LabelAndTrailing(Modifier.fillMaxWidth(), label = {
                    Text(block.blockFr, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.semantics { heading() })
                }) {
                    Text(block.minutesFr, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                block.steps.forEach { step ->
                    Column(Modifier.fillMaxWidth().testTag("next-sport-session-step-${step.id}"), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(step.nameFr, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                        Text(step.prescription.doseFr, style = MaterialTheme.typography.bodyMedium)
                        Text(step.prescription.loadFr, style = MaterialTheme.typography.bodyMedium)
                        step.prescription.paceFr?.let {
                            Text("Allure $it", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            step.prescription.paceProvenanceFr?.let {
                                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        step.prescription.rirFr?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                        step.prescription.restFr?.let { Text("Repos $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        step.prescription.issues.forEach {
                            Text(it.messageFr, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
}
