@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.programmesport.adaptive

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.programmesport.experience.assistant.ReadinessAction
import com.programmesport.experience.assistant.ReadinessPhase
import com.programmesport.experience.assistant.ReadinessScene
import com.programmesport.experience.assistant.StepState

/**
 * Disponibilité de l'Assistant (WC-G46-AI-01) : une bannière quand le modèle n'est pas en marche
 * normale, et une feuille « Où en est le modèle » avec l'échelle des preuves — fichier, vérification,
 * moteur, modèle, réponse. Présentation pure ; la scène vient de `AssistantReadiness`.
 */
@Composable
internal fun ReadinessBanner(scene: ReadinessScene, onAction: () -> Unit, onDetails: () -> Unit) {
    val failed = scene.phase == ReadinessPhase.FAILED
    Surface(onClick = onDetails, color = if (failed) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer,
        shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).testTag("assistant-model-banner")) {
        val text: @Composable () -> Unit = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(scene.headlineFr, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold,
                    color = if (failed) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSecondaryContainer)
                Text(scene.meanwhileFr, style = MaterialTheme.typography.labelSmall,
                    color = (if (failed) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSecondaryContainer).copy(alpha = .8f))
            }
        }
        val action = scene.actionFr?.takeIf { scene.action == ReadinessAction.OPEN_SETTINGS }
        // Texte agrandi : l'action passe sous le message au lieu de le réduire à rien.
        Box(Modifier.padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp)) {
            if (action == null) text()
            else LabelAndTrailing(Modifier.fillMaxWidth(), labelShare = .55f, label = text) {
                TextButton(onAction, modifier = Modifier.testTag("assistant-configure")) { Text(action) }
            }
        }
    }
}

@Composable
internal fun ReadinessSheet(scene: ReadinessScene, onAction: () -> Unit, dismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = dismiss) {
        ReadinessDetails(scene, onAction)
    }
}

/** Le contenu de la feuille, séparé pour le banc de rendu et les tests. */
@Composable
internal fun ReadinessDetails(scene: ReadinessScene, onAction: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = Spacing.pageMargin).padding(bottom = 28.dp).testTag("assistant-readiness"),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("OÙ EN EST LE MODÈLE", style = SportType.overline, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(scene.headlineFr, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.semantics { heading() })
        Text(scene.bodyFr, style = MaterialTheme.typography.bodyMedium)
        Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .5f), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(vertical = 6.dp)) {
                scene.steps.forEachIndexed { i, step ->
                    val (mark, tint) = when (step.state) {
                        StepState.DONE -> "✓" to MaterialTheme.colorScheme.primary
                        StepState.PENDING -> "·" to MaterialTheme.colorScheme.onSurfaceVariant
                        StepState.FAILED -> "✕" to MaterialTheme.colorScheme.error
                        StepState.UNKNOWN -> "?" to MaterialTheme.colorScheme.outline
                    }
                    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp)
                        .semantics(mergeDescendants = true) { contentDescription = "${step.labelFr} : ${step.detailFr}" }
                        .testTag("assistant-readiness-step-$i"), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(Modifier.size(26.dp).background(tint.copy(alpha = .14f), CircleShape), contentAlignment = Alignment.Center) {
                            Text(mark, color = tint, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        }
                        val detailColor = if (step.state == StepState.FAILED) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                        // Texte agrandi : l'étape au-dessus de son détail (la colonne de 96 dp coupait les mots).
                        if (largeText()) Column(Modifier.weight(1f)) {
                            Text(step.labelFr, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text(step.detailFr, style = MaterialTheme.typography.bodyMedium, color = detailColor)
                        } else {
                            Text(step.labelFr, Modifier.width(96.dp), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text(step.detailFr, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = detailColor)
                        }
                    }
                }
            }
        }
        Text(scene.meanwhileFr, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("« ? » : pas encore éprouvé dans cette session. Un fichier installé ne prouve pas qu'une conversation fonctionne.",
            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        scene.actionFr?.takeIf { scene.action == ReadinessAction.OPEN_SETTINGS }?.let {
            Button(onAction, Modifier.fillMaxWidth().testTag("assistant-readiness-action")) { Text(it) }
        }
    }
}

/** Sous une réponse qui ne vient pas du modèle : d'où elle vient, et pourquoi. */
@Composable
internal fun TurnOrigin(text: String) {
    Text(text, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.background(Color.Transparent).testTag("assistant-turn-origin"))
}
