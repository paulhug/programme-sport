package com.programmesport.adaptive

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.programmesport.ScreenFailures
import com.programmesport.experience.health.*
import com.programmesport.healtharchive.HealthDataFiles
import com.programmesport.healtharchive.HealthDataStore
import kotlinx.coroutines.CancellationException

/*
 * L-CL-28 — l'état d'un canal Santé (Samsung Health direct ou Health Connect) dès l'ouverture : un titre, une phrase,
 * une action utile, puis les faits datés (lecture lancée, résultat, conservation) et, dépliables, les périodes lues, à
 * relire, en attente ou en échec. Présentation pure de `HealthChannels.scene` : l'hôte exécute les gestes existants.
 */

@Composable
private fun toneColor(tone: SyncTone) = when (tone) {
    SyncTone.OK -> MaterialTheme.colorScheme.primary
    SyncTone.BUSY -> MaterialTheme.colorScheme.tertiary
    SyncTone.ACTION -> MaterialTheme.colorScheme.secondary
    SyncTone.PROBLEM -> MaterialTheme.colorScheme.error
    SyncTone.OFF -> MaterialTheme.colorScheme.outline
}

internal fun spanKindFr(k: SpanKind) = when (k) {
    SpanKind.COVERED -> "Lu"
    SpanKind.UNREAD -> "À relire"
    SpanKind.NOT_AUTHORIZED -> "Non lisible"
    SpanKind.PENDING -> "En attente"
    SpanKind.FAILED -> "En échec"
}

@Composable
internal fun HealthChannelCard2027(scene: ChannelScene, onAction: (ChannelAction) -> Unit, enabled: Boolean = true, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    var open by rememberSaveable(scene.channel) { mutableStateOf(false) }
    val tag = "channel-${scene.channel.name.lowercase()}"
    Surface(shape = MaterialTheme.shapes.medium, color = c.surfaceContainerLow, modifier = modifier.fillMaxWidth().testTag(tag)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.testTag("$tag-head").semantics(mergeDescendants = true) {
                contentDescription = scene.accessibilityFr
                liveRegion = LiveRegionMode.Polite
            }) {
                Text(scene.channelFr.uppercase(), style = MaterialTheme.typography.labelMedium, color = toneColor(scene.tone))
                Text(scene.titleFr, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.semantics { heading() }.testTag("$tag-title"))
                Text(scene.bodyFr, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("$tag-body"))
            }
            scene.primary?.let { p ->
                Button({ onAction(p.action) }, Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("$tag-primary"), enabled = enabled) { Text(p.labelFr) }
                p.noteFr?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant) }
            }
            scene.secondary.forEach { s ->
                TextButton({ onAction(s.action) }, Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("$tag-action-${s.action.name.lowercase()}"), enabled = enabled) {
                    Text(s.labelFr)
                }
            }
            // Grands caractères : le libellé passe au-dessus de sa valeur, aucun mot n'est coupé.
            val stacked = LocalDensity.current.fontScale >= 1.3f
            scene.facts.forEach { f ->
                val m = Modifier.fillMaxWidth().semantics(mergeDescendants = true) { }.testTag("$tag-fact-${f.key}")
                val value = @Composable { w: Modifier -> Text(f.valueFr, style = MaterialTheme.typography.bodyMedium, color = if (f.alert) c.error else c.onSurface, modifier = w) }
                if (stacked) Column(m) {
                    Text(f.labelFr, style = MaterialTheme.typography.labelLarge, color = c.onSurfaceVariant)
                    value(Modifier)
                } else Row(m, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(f.labelFr, style = MaterialTheme.typography.labelLarge, color = c.onSurfaceVariant, modifier = Modifier.weight(.42f))
                    value(Modifier.weight(.58f))
                }
            }
            if (scene.spans.isNotEmpty() || scene.notesFr.isNotEmpty()) {
                TextButton({ open = !open }, Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("$tag-details")
                    .semantics { stateDescription = if (open) "déplié" else "replié" }) {
                    Text((if (open) "Masquer les périodes" else "Périodes lues et à relire") + (scene.spansSummaryFr?.let { " · $it" } ?: ""))
                }
            }
            if (open) {
                scene.spans.forEachIndexed { i, s ->
                    val m = Modifier.fillMaxWidth().semantics(mergeDescendants = true) { }.testTag("$tag-span-$i")
                    val kind = @Composable { Text(spanKindFr(s.kind), style = MaterialTheme.typography.labelMedium,
                        color = if (s.kind == SpanKind.FAILED) c.error else c.onSurfaceVariant, modifier = if (stacked) Modifier else Modifier.widthIn(min = 72.dp)) }
                    if (stacked) Column(m) { kind(); Text(s.textFr, style = MaterialTheme.typography.bodyMedium) }
                    else Row(m, verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        kind(); Text(s.textFr, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    }
                }
                scene.notesFr.forEach { Text(it, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant) }
            }
        }
    }
}

/** « Données et sources » : une ligne par canal, ses propres dates ; un toucher ouvre l'écran du canal. */
@Composable
internal fun HealthChannelsOverview2027(scenes: List<ChannelScene>, onOpen: (BackfillChannel) -> Unit, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    Column(modifier.fillMaxWidth().testTag("channels-overview"), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Vos canaux Santé", style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
        scenes.forEach { s ->
            Column(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(onClickLabel = "Ouvrir ${s.channelFr}") { onOpen(s.channel) }
                .semantics(mergeDescendants = true) { contentDescription = s.accessibilityFr }
                .testTag("channels-overview-${s.channel.name.lowercase()}").padding(vertical = 8.dp)) {
                Text(s.channelFr, style = MaterialTheme.typography.labelLarge, color = toneColor(s.tone))
                Text(s.titleFr, style = MaterialTheme.typography.bodyLarge)
                s.facts.firstOrNull { it.key == "archive" }?.let { Text("${it.labelFr} ${it.valueFr}", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant) }
            }
        }
    }
}

/** Hôte de lecture seule pour [HealthChannelsOverview2027] : ouvre l'archive locale, sans IPC fournisseur. */
@Composable
internal fun HealthChannelsOverviewHost(channels: List<BackfillChannel>, onOpen: (BackfillChannel) -> Unit,
    dataOverride: HealthDataStore? = null, refresh: Int = 0) {
    if (channels.isEmpty()) return
    val context = LocalContext.current
    var scenes by remember { mutableStateOf<List<ChannelScene>?>(null) }
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(dataOverride, refresh, channels) {
        try {
            val data = dataOverride ?: kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { HealthDataFiles.open(context) }
            scenes = channels.map { HealthChannels.scene(data.channelFacts(it, supported = emptySet())) }
            failed = false
        } catch (c: CancellationException) { throw c }
        catch (t: Throwable) { if (ScreenFailures.fatal(t)) throw t; failed = true }
    }
    when {
        failed -> Text("État des canaux illisible pour l’instant ; vos archives restent intactes.", Modifier.testTag("channels-overview-failed"))
        scenes != null -> HealthChannelsOverview2027(scenes!!, onOpen)
    }
}
