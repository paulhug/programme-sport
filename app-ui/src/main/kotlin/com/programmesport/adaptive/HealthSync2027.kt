@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.programmesport.adaptive

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.times
import com.programmesport.experience.health.GlanceFact
import com.programmesport.experience.health.StopChoice
import com.programmesport.experience.health.StopKind
import com.programmesport.experience.health.SyncAction
import com.programmesport.experience.health.SyncGlance
import com.programmesport.experience.health.SyncScene
import com.programmesport.experience.health.SyncStepState
import com.programmesport.experience.health.SyncTone
import com.programmesport.experience.health.wordFr

/**
 * La synchronisation Santé lisible (WC-G46-SYNC-01) : où l'on en est — lecture, aperçu, votre
 * confirmation, journal —, l'action utile maintenant, ce qui ne se fait jamais, et trois façons
 * d'arrêter qu'on ne confond plus : on choisit, on lit ce qui change et ce qui reste, puis on agit.
 * Présentation pure de la scène `HealthSync` ; l'hôte exécute les actions existantes.
 */
@Composable
internal fun HealthSyncOverview2027(scene: SyncScene, onPrimary: (SyncAction) -> Unit, onStop: (StopKind) -> Unit,
    showPrimary: Boolean = true, automatic: Boolean? = null, onAutomatic: (Boolean) -> Unit = {},
    onAuthorize: ((String) -> Unit)? = null,
    showCalculation: Boolean = true,
    advanced: (@Composable ColumnScope.() -> Unit)? = null) {
    val result = scene.glance.result
    Column(Modifier.fillMaxWidth().testTag("health-sync"), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        HealthSyncGlance2027(scene.glance, { onPrimary(result?.action ?: SyncAction.READ_NOW) })
        if (showPrimary) Button({ onPrimary(SyncAction.READ_NOW) }, Modifier.fillMaxWidth().testTag("health-sync-primary")) {
            Text("Synchroniser maintenant")
        }
        val recordedFamilies = result?.families.orEmpty().filter { (family, _) -> family.hasData != false }
        if (recordedFamilies.isNotEmpty()) SectionHeader("Tes données")
        recordedFamilies.forEach { (family, status) ->
            Column(Modifier.fillMaxWidth().testTag("health-sync-family-${family.key}"), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(family.titleFr, style = MaterialTheme.typography.titleSmall)
                // An unknown date disappears; it never turns recorded/unknown data into an empty family.
                val visibleStatus = if (family.latestAt != null) status else family.reasonFr
                visibleStatus?.let { Text(it, style = MaterialTheme.typography.bodyMedium,
                    color = if (family.authorized == false || family.reasonFr != null && !family.unsupported)
                        MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant) }
                if (family.authorized == false) TextButton({ onAuthorize?.invoke(family.key) ?: onPrimary(SyncAction.GRANT) }) { Text("Autoriser") }
            }
        }
        automatic?.let { enabled ->
            SectionHeader("Automatique")
            HealthSyncAutomaticSwitch(enabled, onAutomatic, "health-sync-auto")
        }
        Disclosure("Réglages avancés", tag = "health-sync-advanced") {
            advanced?.invoke(this)
            Disclosure("Détail des lectures", tag = "health-sync-details") {
        Column(Modifier.testTag("health-sync-steps")) {
            scene.steps.forEachIndexed { i, step ->
                StepRow(step.titleFr, step.factFr, step.state, i == 0, i == scene.steps.lastIndex, "health-sync-step-${step.key}")
            }
        }
        scene.facts.forEach { (label, value) -> Text("$label : $value", style = MaterialTheme.typography.bodySmall) }
            }
        }
        var stopsOpen by rememberSaveable { mutableStateOf(false) }
        TextButton({ stopsOpen = !stopsOpen }, Modifier.testTag("health-sync-stop-open")) { Text("Arrêter ou déconnecter…") }
        if (stopsOpen) StopChooser(scene.stops, onStop)
        if (showCalculation) HealthSyncCalculation(scene)
    }
}

@Composable internal fun HealthSyncCalculation(scene: SyncScene, detail: @Composable ColumnScope.() -> Unit = {}) {
    Disclosure("Comment c’est calculé", tag = "health-sync-technical") {
        Text("Tes données de santé restent sur ce téléphone.")
        scene.neverFr.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
        detail()
    }
}

@Composable internal fun HealthSyncAutomaticSwitch(checked: Boolean, change: (Boolean) -> Unit, tag: String) {
    Row(Modifier.fillMaxWidth().toggleable(checked, role = Role.Switch, onValueChange = change).testTag(tag).padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Synchroniser automatiquement", style = MaterialTheme.typography.titleSmall)
            Text("À l'ouverture de l'application et deux fois par jour", style = MaterialTheme.typography.bodyMedium)
        }
        Switch(checked, onCheckedChange = null)
    }
}

@Composable
private fun StepRow(title: String, fact: String, state: SyncStepState, first: Boolean, last: Boolean, tag: String) {
    val color = when (state) {
        SyncStepState.DONE -> MaterialTheme.colorScheme.secondary
        SyncStepState.CURRENT -> MaterialTheme.colorScheme.primary
        // « non indiqué » (Work, `confirmedAt` absent) se dessine comme une attente : jamais comme « fait ».
        SyncStepState.WAITING, SyncStepState.UNSTATED -> MaterialTheme.colorScheme.outline
        SyncStepState.BLOCKED -> MaterialTheme.colorScheme.error
    }
    val rail = MaterialTheme.colorScheme.outlineVariant
    val word = state.wordFr()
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
                    SyncStepState.WAITING, SyncStepState.UNSTATED -> Modifier.border(1.5.dp, color, CircleShape).background(MaterialTheme.colorScheme.surface, CircleShape)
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

/** Teinte d'un état ; jamais seule : le titre dit toujours l'état en mots. */
@Composable
private fun SyncTone.color(): Color = when (this) {
    SyncTone.OK -> MaterialTheme.colorScheme.secondary
    SyncTone.BUSY, SyncTone.ACTION -> MaterialTheme.colorScheme.primary
    SyncTone.PROBLEM -> MaterialTheme.colorScheme.error
    SyncTone.OFF -> MaterialTheme.colorScheme.outline
}

/**
 * L'état de la synchronisation d'un coup d'œil (bêta 0.46 : la date de dernière lecture ne se voyait qu'en lisant une
 * phrase, et se disait « à jour » neuf jours après). Une carte : pastille + titre court, puis toujours les mêmes faits
 * — dernière lecture réussie, dernière tentative, ce qui vous attend, lectures automatiques. Un toucher ouvre la page
 * de synchronisation ; TalkBack lit le tout en une phrase.
 */
@Composable
internal fun HealthSyncGlance2027(glance: SyncGlance, onOpen: () -> Unit, modifier: Modifier = Modifier, compact: Boolean = false) {
    val result = glance.result
    val tone = (result?.tone ?: glance.tone).color()
    val cardLines = result?.cardLines ?: (listOf(glance.titleFr) + glance.facts.take(2).map { "${it.labelFr} : ${it.valueFr}" })
    val title = cardLines.first()
    val lines = cardLines.drop(1)
    val action = result?.actionFr
    val spoken = (listOf(title) + lines).joinToString(". ")
    Surface(shape = RoundedCornerShape(if (compact) 16.dp else 24.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .45f),
        modifier = modifier.fillMaxWidth().testTag("health-sync-glance")
            .clearAndSetSemantics {
                contentDescription = spoken; role = Role.Button; liveRegion = LiveRegionMode.Polite
                onClick(action ?: "Ouvrir la synchronisation") { onOpen(); true }
            }.clickable(onClickLabel = action ?: "Ouvrir la synchronisation", role = Role.Button, onClick = onOpen)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).background(tone, CircleShape))
                Text(title, Modifier.weight(1f).testTag("health-sync-glance-title"),
                    style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            lines.forEach { Text(it, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
    }
}

/** Deux colonnes de faits (une seule en grand texte) ; un fait en alerte prend la teinte d'erreur et le dit. */
@Composable
private fun GlanceFacts(facts: List<GlanceFact>) {
    val columns = if (largeText()) 1 else 2
    Column(Modifier.fillMaxWidth().testTag("health-sync-facts"), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        facts.chunked(columns).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                row.forEach { f ->
                    Column(Modifier.weight(1f).semantics(mergeDescendants = true) { }.testTag("health-sync-fact-${f.key}"),
                        verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(f.labelFr, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(f.valueFr, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium,
                            color = if (f.alert) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                    }
                }
                if (row.size < columns) Spacer(Modifier.weight(1f))
            }
        }
    }
}
