@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.programmesport.adaptive

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.programmesport.experience.health.StopChoice
import com.programmesport.experience.health.StopKind
import com.programmesport.experience.health.SyncAction
import com.programmesport.experience.health.SyncScene
import com.programmesport.experience.health.SyncStepState

/**
 * La synchronisation Santé lisible (WC-G46-SYNC-01) : où l'on en est — lecture, aperçu, votre
 * confirmation, journal —, l'action utile maintenant, ce qui ne se fait jamais, et trois façons
 * d'arrêter qu'on ne confond plus : on choisit, on lit ce qui change et ce qui reste, puis on agit.
 * Présentation pure de la scène `HealthSync` ; l'hôte exécute les actions existantes.
 */
@Composable
internal fun HealthSyncOverview2027(scene: SyncScene, onPrimary: (SyncAction) -> Unit, onStop: (StopKind) -> Unit) {
    Column(Modifier.fillMaxWidth().testTag("health-sync"), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Overline("Health Connect · synchronisation")
            Text(scene.headlineFr, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.semantics { heading(); liveRegion = LiveRegionMode.Polite }.testTag("health-sync-headline"))
            scene.detailFr?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        Column(Modifier.testTag("health-sync-steps")) {
            scene.steps.forEachIndexed { i, step ->
                StepRow(step.titleFr, step.factFr, step.state, first = i == 0, last = i == scene.steps.lastIndex, tag = "health-sync-step-${step.key}")
            }
        }
        if (scene.primary != null && scene.primaryFr != null)
            Button({ onPrimary(scene.primary!!) }, Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("health-sync-primary")) { Text(scene.primaryFr!!) }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            scene.facts.forEach { (label, value) ->
                // Texte agrandi : le libellé au-dessus de sa valeur (deux colonnes coupaient « automatiques »).
                if (largeText()) Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { }) {
                    Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(value, style = MaterialTheme.typography.bodySmall)
                } else Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { }, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(label, Modifier.weight(.45f), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(value, Modifier.weight(.55f), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        Column(Modifier.testTag("health-sync-never"), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Overline("Ce qui ne se fait jamais")
            scene.neverFr.forEach { line ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("—", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold)
                    Text(line, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        StopChooser(scene.stops, onStop)
    }
}

@Composable
private fun StepRow(title: String, fact: String, state: SyncStepState, first: Boolean, last: Boolean, tag: String) {
    val color = when (state) {
        SyncStepState.DONE -> MaterialTheme.colorScheme.secondary
        SyncStepState.CURRENT -> MaterialTheme.colorScheme.primary
        SyncStepState.WAITING -> MaterialTheme.colorScheme.outline
        SyncStepState.BLOCKED -> MaterialTheme.colorScheme.error
    }
    val rail = MaterialTheme.colorScheme.outlineVariant
    val word = when (state) { SyncStepState.DONE -> "fait"; SyncStepState.CURRENT -> "à vous"; SyncStepState.WAITING -> "en attente"; SyncStepState.BLOCKED -> "bloqué" }
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).semantics(mergeDescendants = true) { contentDescription = "$title, $word : $fact" }.testTag(tag),
        horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(Modifier.width(22.dp).fillMaxHeight()) {
            Canvas(Modifier.matchParentSize()) {
                val cx = size.width / 2
                if (!first) drawLine(rail, Offset(cx, 0f), Offset(cx, 12.dp.toPx()), 2.dp.toPx())
                if (!last) drawLine(rail, Offset(cx, 12.dp.toPx()), Offset(cx, size.height), 2.dp.toPx())
            }
            Box(Modifier.padding(top = 4.dp).align(Alignment.TopCenter).size(16.dp).then(
                when (state) {
                    SyncStepState.DONE, SyncStepState.BLOCKED -> Modifier.background(color, CircleShape)
                    SyncStepState.CURRENT -> Modifier.border(4.dp, color, CircleShape).background(MaterialTheme.colorScheme.surface, CircleShape)
                    SyncStepState.WAITING -> Modifier.border(1.5.dp, color, CircleShape).background(MaterialTheme.colorScheme.surface, CircleShape)
                }))
        }
        Column(Modifier.weight(1f).padding(bottom = if (last) 0.dp else 14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = if (state == SyncStepState.CURRENT) FontWeight.Bold else FontWeight.Medium,
                color = if (state == SyncStepState.CURRENT) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
            Text(fact, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Trois arrêts, un seul ouvert à la fois : ce qui change, ce qui reste, puis le bouton. */
@Composable
private fun StopChooser(stops: List<StopChoice>, onStop: (StopKind) -> Unit) {
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxWidth().testTag("health-sync-stops"), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Overline("Arrêter : trois choses différentes")
        // Largeur au contenu, retour à la ligne en grands caractères : un libellé n'est jamais coupé.
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            stops.forEach { s ->
                FilterChip(open == s.kind.name, { open = if (open == s.kind.name) null else s.kind.name },
                    label = { Text(s.shortFr) }, modifier = Modifier.semantics { contentDescription = s.titleFr }
                        .testTag("health-sync-stop-${s.kind.name.lowercase()}"))
            }
        }
        stops.firstOrNull { it.kind.name == open }?.let { s ->
            Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .45f),
                modifier = Modifier.fillMaxWidth().testTag("health-sync-consequences")) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(s.titleFr, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(s.summaryFr, style = MaterialTheme.typography.bodyMedium)
                    s.consequences.forEach { c ->
                        Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { }, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box(Modifier.padding(top = 2.dp).size(18.dp).background(
                                if (c.kept) MaterialTheme.colorScheme.secondary.copy(alpha = .18f) else MaterialTheme.colorScheme.tertiary.copy(alpha = .18f), CircleShape),
                                contentAlignment = Alignment.Center) {
                                Text(if (c.kept) "✓" else "×", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold,
                                    color = if (c.kept) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.tertiary)
                            }
                            Column(Modifier.weight(1f)) {
                                Text(c.whatFr, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(c.effectFr, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                    s.whereFr?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    s.actionFr?.let { action ->
                        val tone = if (s.kind == StopKind.PAUSE) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                        OutlinedButton({ onStop(s.kind) }, enabled = s.available, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("health-sync-stop-action"),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = tone)) { Text(action) }
                        if (!s.available) Text(if (s.kind == StopKind.PAUSE) "Les lectures automatiques sont déjà en pause." else "Aucun accès à retirer.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

