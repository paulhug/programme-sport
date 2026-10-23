@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.programmesport.adaptive

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
    /** Faux quand la page hôte porte déjà la même action en tête (« Données et sources ») : jamais deux boutons pour un geste. */
    showPrimary: Boolean = true) {
    Column(Modifier.fillMaxWidth().testTag("health-sync"), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Overline("Health Connect · synchronisation")
            Text(scene.headlineFr, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.semantics { heading(); liveRegion = LiveRegionMode.Polite }.testTag("health-sync-headline"))
            scene.detailFr?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        GlanceFacts(scene.glance.facts)
        Column(Modifier.testTag("health-sync-steps")) {
            scene.steps.forEachIndexed { i, step ->
                StepRow(step.titleFr, step.factFr, step.state, first = i == 0, last = i == scene.steps.lastIndex, tag = "health-sync-step-${step.key}")
            }
        }
        if (showPrimary && scene.primary != null && scene.primaryFr != null)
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
    val tone = glance.tone.color()
    val spoken = glance.titleFr + ". " + glance.facts.joinToString(". ") { "${it.labelFr} : ${it.valueFr}" }
    // Ligne : « À jour · aujourd'hui à 08:12 › » ; rien d'autre quand tout va bien.
    val inline = glance.facts.firstOrNull { it.key == "success" }?.takeIf { glance.tone == SyncTone.OK }?.valueFr
    Surface(shape = RoundedCornerShape(if (compact) 16.dp else 24.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .45f),
        // Une seule annonce (titre puis faits) au lieu de chaque texte : `clearAndSetSemantics` porte aussi le toucher.
        modifier = modifier.fillMaxWidth().testTag("health-sync-glance")
            .clearAndSetSemantics {
                contentDescription = spoken; role = Role.Button; liveRegion = LiveRegionMode.Polite
                onClick("Ouvrir la synchronisation") { onOpen(); true }
            }
            .clickable(onClickLabel = "Ouvrir la synchronisation", role = Role.Button, onClick = onOpen)) {
        Column(Modifier.heightIn(min = 48.dp).padding(horizontal = 18.dp, vertical = if (compact) 12.dp else 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically)) {
            val style = if (compact) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.titleMedium
            // Pastille et chevron à hauteur de la première ligne (le titre passe à la ligne en grand texte).
            val line = with(LocalDensity.current) { (if (style.lineHeight.isSpecified) style.lineHeight else style.fontSize * 1.3f).toDp() }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.height(line), contentAlignment = Alignment.Center) { Box(Modifier.size(10.dp).background(tone, CircleShape)) }
                Text(if (compact && inline != null) "${glance.titleFr} · $inline" else glance.titleFr, Modifier.weight(1f).testTag("health-sync-glance-title"),
                    style = style, fontWeight = if (compact) FontWeight.Medium else FontWeight.SemiBold)
                Box(Modifier.height(line), contentAlignment = Alignment.Center) {
                    Icon(SportIcons.ChevronForward, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                }
            }
            if (!compact) GlanceFacts(glance.facts)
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
