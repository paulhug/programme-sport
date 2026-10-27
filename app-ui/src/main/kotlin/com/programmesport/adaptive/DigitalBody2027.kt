@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.programmesport.adaptive

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.programmesport.anatomy.Highlight
import com.programmesport.anatomy.HighlightRole
import com.programmesport.anatomy.StructureId
import com.programmesport.experience.body.*
import com.programmesport.experience.copilot.AskAction
import com.programmesport.experience.copilot.SelfNode
import com.programmesport.experience.copilot.SelfWorld
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * P7 — LE CORPS NUMÉRIQUE (écran). Un instrument sombre : la figure face et dos, une **couche** (sollicitation, charges,
 * mobilité, douleurs) et une **fenêtre de temps** qu'on fait glisser vers le passé. Chaque couche dit sa nature
 * (estimation, déclaré, pratique) ; une estimation est **hachurée**, jamais présentée comme une mesure. La comparaison
 * avec la fenêtre d'avant s'affiche en flèches sur la liste des régions, sans second corps qui encombrerait l'écran.
 * Toucher une région ouvre son histoire ; ce qui s'y ouvre (exercice, séance, objectif, séance à venir) ramène à la région.
 */
internal val LocalOpenDigitalBody = staticCompositionLocalOf<(() -> Unit)?> { null }

private val Ink = Color(0xFF0C0810)
private val Ember = Color(0xFFFF5A3F)
private val Amber = Color(0xFFFF9446)
private val Gold = Color(0xFFE9B865)
private val Scan = Color(0xFF8C7BFF)

private fun layerColor(l: BodyLayer) = when (l) { BodyLayer.LOAD -> Ember; BodyLayer.LOADS -> Gold; BodyLayer.MOBILITY -> Scan; BodyLayer.PAIN -> Color(0xFFFF4D6D) }
private fun changeColor(c: Change) = when (c) { Change.UP, Change.NEW -> Gold; Change.DOWN, Change.GONE -> Scan; Change.SAME -> Color.White.copy(alpha = .6f) }

/** Hôte : la couche, la fenêtre, la comparaison et la région ouverte vivent au-dessus du calcul et survivent au retour. */
@Composable
internal fun DigitalBody2027(world: SelfWorld?, region: String?, openRegion: (String?) -> Unit, act: (AskAction) -> Unit, openPlan: (String) -> Unit) {
    if (world == null) {
        Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { Text("Lecture du corps…", Modifier.testTag("digital-body-loading")) }
        return
    }
    var layerName by rememberSaveable { mutableStateOf(BodyLayer.LOAD.name) }
    var spanName by rememberSaveable { mutableStateOf(BodySpan.WEEK.name) }
    var untilDay by rememberSaveable { mutableStateOf<String?>(null) }
    var compare by rememberSaveable { mutableStateOf(false) }
    val layer = BodyLayer.valueOf(layerName); val span = BodySpan.valueOf(spanName)
    val first = remember(world) { DigitalBody.firstDay(world) }
    val window = remember(world, span, untilDay) {
        val base = BodyWindow.ending(span, world.today, first)
        untilDay?.let { u -> span.days?.let { d -> val until = LocalDate.parse(u); BodyWindow(span, until, until.minusDays(d)) } } ?: base
    }
    val scene by produceState<Pair<BodyLayerScene, NativeDrawOps?>?>(null, world, layer, window, compare, region) {
        value = withContext(Dispatchers.Default) {
            runCatching {
                val s = DigitalBody.scene(world, layer, window, compare && layer != BodyLayer.PAIN)
                val role = when (layer) { BodyLayer.PAIN -> HighlightRole.SYMPTOM_ACTIVE; BodyLayer.LOADS -> HighlightRole.STABILIZER; else -> null }
                val highs = s.highlights.map { (id, v) -> Highlight(StructureId(id), role = if (layer == BodyLayer.PAIN && v < .5f) HighlightRole.SYMPTOM_HISTORY else role ?: when { v >= .6f -> HighlightRole.PRIMARY; v >= .3f -> HighlightRole.SECONDARY; else -> HighlightRole.STABILIZER }, intensity = v.coerceIn(.15f, 1f)) } +
                    region?.let { r -> world.anatomy?.taxonomy?.let { t -> runCatching { t.structuresIn(StructureId(r)) }.getOrDefault(emptyList()) }.orEmpty()
                        .filter { it.id.value.startsWith("muscle:") }.map { Highlight(it.id, role = HighlightRole.SELECTED, intensity = 1f) } }.orEmpty()
                s to runCatching { compileHolo(highs) }.getOrNull()
            }.getOrNull()
        }
    }
    val motion = rememberSportMotion()
    Column(Modifier.fillMaxWidth().testTag("digital-body"), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Surface(shape = RoundedCornerShape(32.dp), color = Ink, contentColor = Color.White, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // La couche affichée est toujours nommée, même si sa puce sort de l'écran en grand texte.
                Text("CORPS NUMÉRIQUE · ${layer.labelFr.uppercase(Locale.FRENCH)} · ${layer.natureFr.uppercase(Locale.FRENCH)}", style = SportType.overline,
                    color = Color.White.copy(alpha = .72f), modifier = Modifier.testTag("body-layer-title"))
                // Les couches : chacune porte sa nature, pour que la couleur ne soit jamais la seule information.
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BodyLayer.entries.forEach { l ->
                        val on = l == layer
                        Surface(onClick = { layerName = l.name }, shape = RoundedCornerShape(18.dp),
                            color = if (on) layerColor(l).copy(alpha = .22f) else Color.White.copy(alpha = .06f),
                            modifier = Modifier.askable(
                                SelfNode.Period(window.from, window.until),
                                "${l.labelFr} · ${window.labelFr}",
                                openAction = { layerName = l.name },
                                askActionLabelFr = "Demander",
                            ).semantics {
                                role = androidx.compose.ui.semantics.Role.Button
                                contentDescription = "${l.labelFr}, ${l.natureFr}. ${l.honestyFr}"
                                stateDescription = if (on) "affichée" else "non affichée"
                            }.testTag("body-layer-${l.name}")) {
                            Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                Text(l.labelFr, style = MaterialTheme.typography.labelLarge, fontWeight = if (on) FontWeight.Bold else FontWeight.Medium, color = Color.White)
                                Text(l.natureFr.lowercase(Locale.FRENCH), style = MaterialTheme.typography.labelSmall, color = layerColor(l))
                            }
                        }
                    }
                }
                Box(Modifier.fillMaxWidth().height(290.dp).semantics { contentDescription = scene?.first?.summaryFr ?: "Lecture du corps" }.testTag("digital-body-figure"),
                    contentAlignment = Alignment.Center) {
                    val ops = scene?.second
                    // Pendant un recalcul, l'ancienne figure s'estompe et le dit : jamais une couche affichée sous le nom d'une autre.
                    val stale = scene?.first?.let { it.layer != layer || it.window != window } ?: false
                    if (stale) Text("Lecture…", style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = .8f),
                        modifier = Modifier.align(Alignment.TopEnd).testTag("digital-body-reading"))
                    if (ops != null) Canvas(Modifier.fillMaxSize().then(if (stale) Modifier.graphicsLayer { alpha = .35f } else Modifier)) {
                        drawIntoCanvas { ops.draw(it.nativeCanvas, size.width, size.height) }
                        // Une estimation est hachurée : elle ne se lit pas comme une mesure pleine.
                        if (layer == BodyLayer.LOAD || layer == BodyLayer.MOBILITY) {
                            val step = 9.dp.toPx(); var x = -size.height
                            while (x < size.width) { drawLine(Color.White.copy(alpha = .05f), Offset(x, size.height), Offset(x + size.height, 0f), 1.2f); x += step }
                        }
                    } else CircularProgressIndicator(color = Amber, strokeWidth = 2.dp, modifier = Modifier.size(28.dp))
                }
                // Le temps : la durée, puis on glisse vers le passé ; « maintenant » ramène au présent.
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BodySpan.entries.forEach { s ->
                        FilterChip(s == span, { spanName = s.name; untilDay = null }, { Text(s.labelFr) }, Modifier.testTag("body-span-${s.name}"),
                            colors = FilterChipDefaults.filterChipColors(labelColor = Color.White.copy(alpha = .8f), selectedContainerColor = Color.White.copy(alpha = .18f), selectedLabelColor = Color.White))
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    val prev = window.previous(); val next = window.next(world.today)
                    TextButton({ prev?.let { untilDay = it.until.toString() } }, enabled = prev != null, modifier = Modifier.testTag("body-window-previous")) { Text("‹ Avant", color = if (prev != null) Color.White else Color.White.copy(alpha = .3f)) }
                    Text(window.labelFr, style = MaterialTheme.typography.titleSmall, color = Color.White, modifier = Modifier.weight(1f).testTag("body-window-label"))
                    TextButton({ next?.let { untilDay = if (!next.until.isBefore(world.today.plusDays(1))) null else next.until.toString() } }, enabled = next != null,
                        modifier = Modifier.testTag("body-window-next")) { Text("Après ›", color = if (next != null) Color.White else Color.White.copy(alpha = .3f)) }
                }
                if (layer != BodyLayer.PAIN && span != BodySpan.ALL) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Switch(compare, { compare = it }, Modifier.testTag("body-compare"))
                    Text("Comparer à la période d'avant", style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = .86f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                    Box(Modifier.padding(top = 4.dp).size(10.dp).clip(CircleShape).background(layerColor(layer)))
                    Text(layer.honestyFr, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = .72f), modifier = Modifier.testTag("body-honesty"))
                }
            }
        }
        val s = scene?.first?.takeIf { it.layer == layer && it.window == window }
        if (s != null) {
            Text(s.summaryFr, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("body-summary"))
            s.emptyFr?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.testTag("body-empty")) }
            s.readings.take(12).forEach { r -> RegionRow(r, layer, r.id == region) { openRegion(r.id) } }
            TextButton({ act(AskAction.OpenTimeline(window.from)) }, modifier = Modifier.testTag("body-open-thread")) { Text("Voir cette période dans le Fil") }
        }
    }
    region?.let { id ->
        val story = remember(world, id) { DigitalBody.story(world, id) }
        if (story != null) RegionSheet(story, { openRegion(null) }, act, openPlan)
    }
}

@Composable
private fun RegionRow(r: RegionReading, layer: BodyLayer, selected: Boolean, open: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(onClick = open, shape = RoundedCornerShape(20.dp), color = if (selected) colors.surfaceContainerHigh else colors.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
            .askable(SelfNode.Muscle(r.id), r.nameFr, openAction = open, askActionLabelFr = "Demander")
            .semantics(mergeDescendants = true) {
                role = androidx.compose.ui.semantics.Role.Button
                contentDescription = "${r.nameFr}, ${r.valueFr}. ${layer.labelFr} · ${layer.natureFr}. ${r.detailFr}" +
                    (r.change?.let { ", ${it.labelFr}" + (r.previousFr?.let { p -> ", avant $p" } ?: "") } ?: "")
            }.testTag("body-region-${r.id}")) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(Modifier.size(10.dp).clip(CircleShape).background(layerColor(layer)))
            Column(Modifier.weight(1f)) {
                Text(r.nameFr, style = MaterialTheme.typography.titleSmall)
                Text(r.detailFr, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(r.valueFr, style = SportType.metric.copy(fontSize = 24.sp, lineHeight = 26.sp))
                r.change?.let { c -> Text("${c.symbolFr} ${c.labelFr}" + (r.previousFr?.let { " · avant $it" } ?: ""), style = MaterialTheme.typography.labelSmall,
                    color = if (c == Change.SAME) colors.onSurfaceVariant else changeColor(c).let { if (it == Gold) Color(0xFFB07A1C) else Color(0xFF5B4BCF) },
                    modifier = Modifier.testTag("body-region-change-${r.id}")) }
            }
        }
    }
}

private val DAY = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.FRENCH)

/** L'histoire d'une région, de ses muscles à la vie sportive. Chaque ligne s'ouvre ; le retour ramène ici. */
@Composable
private fun RegionSheet(story: RegionStory, dismiss: () -> Unit, act: (AskAction) -> Unit, openPlan: (String) -> Unit) {
    val colors = MaterialTheme.colorScheme
    ModalBottomSheet(onDismissRequest = dismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), modifier = Modifier.testTag("region-sheet")) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Column(Modifier.semantics(mergeDescendants = true) { heading() }) {
                Text("RÉGION", style = SportType.overline, color = colors.onSurfaceVariant)
                Text(story.nameFr, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.testTag("region-title"))
                Text(story.exposureFr, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant, modifier = Modifier.testTag("region-exposure"))
            }
            LocalAsk.current?.let { ask ->
                story.exercises.firstOrNull()?.let { e -> TextButton({ ask(SelfNode.Exercise(e.id)) }) { Text("✦ Demander à propos de ${e.nameFr}") } }
            }
            Section("EXERCICES DU JOURNAL", story.exercises.isEmpty(), "Aucun exercice enregistré ne sollicite cette région.") {
                story.exercises.forEach { e ->
                    StoryRow(e.nameFr, listOfNotNull("${e.roleFr} · ${e.lastFr}", e.bestFr).joinToString("\n"), e.change?.let { "${it.symbolFr} ${it.labelFr}" }, "region-exercise-${e.id}") {
                        act(AskAction.Open(SelfNode.Exercise(e.id)))
                    }
                }
            }
            Section("SÉANCES", story.sessions.isEmpty(), "Aucune séance ne l'a sollicitée.") {
                story.sessions.forEach { s ->
                    StoryRow(s.titleFr, "${DAY.format(s.day)} · ${s.setsFr}", null, "region-session-${s.id}") { act(AskAction.Open(SelfNode.Session(s.id))) }
                }
                story.sessions.firstOrNull()?.let { s -> TextButton({ act(AskAction.OpenTimeline(s.day)) }, modifier = Modifier.testTag("region-open-thread")) { Text("Situer dans le Fil") } }
            }
            if (story.restrictions.isNotEmpty()) Section("DOULEURS ET RESTRICTIONS DÉCLARÉES", false, "") {
                story.restrictions.forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
            }
            if (story.goals.isNotEmpty()) Section("OBJECTIFS QU'ELLE SERT", false, "") {
                story.goals.forEach { (id, name) -> StoryRow(name, "objectif d'exercice", null, "region-goal-$id") { act(AskAction.Open(SelfNode.Goal(id))) } }
            }
            Section("À VENIR", story.upcoming.isEmpty(), "Aucune séance à venir connue ne la sollicite.") {
                story.upcoming.forEach { u ->
                    StoryRow(u.titleFr, "${DAY.format(u.day)} · ${u.whyFr}", null, "region-upcoming-${u.planId}") { u.planId?.let(openPlan) ?: act(AskAction.OpenPlanning) }
                }
            }
            if (story.catalogExercises.isNotEmpty()) Section("À DÉCOUVRIR DANS LE CATALOGUE", false, "") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    story.catalogExercises.forEach { (id, name) -> AssistChip({ act(AskAction.Open(SelfNode.Exercise(id))) }, { Text(name) }, Modifier.testTag("region-catalog-$id")) }
                }
            }
            Section("CE QUI N'EST PAS MESURÉ", false, "") {
                story.unknown.forEach { Text("○ $it", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant) }
            }
        }
    }
}

@Composable
private fun Section(title: String, empty: Boolean, emptyFr: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = SportType.overline, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (empty) Text(emptyFr, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) else content()
    }
}

@Composable
private fun StoryRow(title: String, detail: String, trailing: String?, tag: String, open: () -> Unit) {
    Surface(onClick = open, shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth().testTag(tag)) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            // L'évolution se lit sous le nom, jamais à côté : le nom garde toute la largeur, même à 200 %.
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall.readable())
                Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                trailing?.let { Text(it, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold) }
            }
            Text("›", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
