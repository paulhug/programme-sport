@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.programmesport.adaptive

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.programmesport.experience.actions.ActionPhase
import com.programmesport.experience.actions.ActionView
import com.programmesport.experience.outdoor.AtlasReading
import com.programmesport.experience.outdoor.AtlasRibbon
import com.programmesport.experience.outdoor.GhostKind
import com.programmesport.experience.outdoor.SegmentState
import com.programmesport.experience.timeline.ArmReading
import com.programmesport.experience.timeline.DivergenceKind
import com.programmesport.experience.timeline.FutureArm
import com.programmesport.experience.timeline.FutureComparison
import com.programmesport.experience.timeline.FutureState
import com.programmesport.experience.timeline.LifeTimeline
import java.time.format.DateTimeFormatter
import java.util.Locale

// Encodage des graphiques (données, pas décor), sans orange : ardoise pour le réel, bleu pour l'hypothèse.
private val ScanA = Color(0xFF2F6BEF)
private val AmberA = Color(0xFF46536B)  // ardoise : le réel (prévu, proposé) ; le bleu reste l'hypothèse

// ─────────────────────────────────────────────────────────────────────────────────────────────────────────────────
// P4 — L'ACTION : préparée (cadre braise pointillé, rien n'est écrit), réalisée (cadre or plein, reçu, annulation).
// ─────────────────────────────────────────────────────────────────────────────────────────────────────────────────

/**
 * Une action se lit comme une transformation : l'objet, puis chaque champ **avant → après**. Préparée, le cadre est
 * pointillé et dit « rien n'est écrit » ; pendant l'écriture, seuls des mots, pas de faux avancement ; réalisée, le
 * cadre devient plein, le reçu le dit et l'anneau de l'annulation se vide pendant sa fenêtre réelle.
 */
@Composable
internal fun ActionCard2027(view: ActionView, onConfirm: () -> Unit, onDismiss: () -> Unit, onUndo: () -> Unit, modifier: Modifier = Modifier, confirmLabel:String="Valider", confirmEnabled:Boolean=true, dismissLabel:String="Pas maintenant") {
    val colors = MaterialTheme.colorScheme
    val done = view.phase == ActionPhase.DONE || view.phase == ActionPhase.UNDOING
    val training = universe(Universe.TRAINING); val health = universe(Universe.HEALTH)
    // L'état se lit à l'icône et au libellé, sur une surface teintée : préparé (rien n'est écrit), fait, annulé, refusé.
    val frame = when (view.phase) { ActionPhase.PREPARED, ActionPhase.WRITING -> training.accent; ActionPhase.DONE, ActionPhase.UNDOING -> health.accent; ActionPhase.UNDONE -> colors.onSurfaceVariant; ActionPhase.REFUSED -> colors.error }
    val surface = when (view.phase) { ActionPhase.PREPARED, ActionPhase.WRITING -> training.tint; ActionPhase.DONE, ActionPhase.UNDOING -> health.tint; else -> colors.surfaceContainerLow }
    val stateIcon = when (view.phase) { ActionPhase.PREPARED, ActionPhase.WRITING -> SportIcons.Edit; ActionPhase.DONE -> SportIcons.Check; ActionPhase.UNDOING, ActionPhase.UNDONE -> SportIcons.Undo; ActionPhase.REFUSED -> SportIcons.Info }
    val overline = when (view.phase) {
        ActionPhase.PREPARED -> "Préparé · rien n'est écrit"; ActionPhase.WRITING -> "Écriture en cours"; ActionPhase.DONE -> "Fait"
        ActionPhase.UNDOING -> "Annulation en cours"; ActionPhase.UNDONE -> "Annulé"; ActionPhase.REFUSED -> "Rien n'a été écrit"
    }
    Column(modifier.fillMaxWidth().clip(Calm.cardShape).background(surface)
        .semantics { liveRegion = LiveRegionMode.Polite }
        .padding(Calm.padding).testTag("action-card-${view.phase.name.lowercase()}"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            IconBadge(stateIcon, frame, 32.dp)
            Text(overline, style = MaterialTheme.typography.labelLarge, color = colors.onSurface, modifier = Modifier.testTag("action-card-overline"))
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(view.verbFr, style = MaterialTheme.typography.labelLarge, color = colors.onSurfaceVariant)
            Text(view.objectFr, style = MaterialTheme.typography.titleLarge)
        }
        // Avant → après : la seule chose qui change, en deux pastilles ; l'après prend la couleur de l'état.
        view.changes.forEach { c ->
            Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.semantics(mergeDescendants = true) {
                contentDescription = "${c.labelFr} : ${c.beforeFr}, puis ${c.afterFr}"
            }.testTag("action-change")) {
                CalmLabel(c.labelFr)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                    Pill(c.beforeFr, colors.surface.copy(alpha = .7f), colors.onSurfaceVariant, struck = done)
                    Icon(SportIcons.ChevronForward, null, Modifier.size(18.dp), colors.onSurfaceVariant)
                    Pill(c.afterFr, colors.surface, colors.onSurface, struck = view.phase == ActionPhase.UNDONE)
                }
            }
        }
        view.keptFr?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant) }
        val motion = rememberSportMotion()
        AnimatedContent(view.phase, transitionSpec = { if (motion) fadeIn(tween(200)) togetherWith fadeOut(tween(150)) else EnterTransition.None togetherWith ExitTransition.None }, label = "action-phase") { phase ->
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                when (phase) {
                    ActionPhase.PREPARED -> {
                        Text(view.provenanceFr, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onConfirm, enabled=confirmEnabled, modifier = Modifier.testTag("action-confirm")) { Text(confirmLabel) }
                            TextButton(onDismiss, modifier = Modifier.testTag("action-dismiss")) { Text(dismissLabel) }
                        }
                    }
                    ActionPhase.WRITING, ActionPhase.UNDOING -> Text(if (phase == ActionPhase.WRITING) "Écriture dans ton journal…" else "Retour à l'état d'avant…",
                        style = MaterialTheme.typography.bodyMedium)
                    ActionPhase.DONE -> {
                        view.refusedFr?.let { Text(it, modifier=Modifier.testTag("action-undo-refused")) }
                        view.receiptFr?.let { Text(it, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("action-receipt")) }
                        view.undoSecondsLeft?.let { left ->
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                UndoRing(left)
                                FilledTonalButton(onUndo, modifier = Modifier.heightIn(min = 48.dp).testTag("action-undo")) { Text("Annuler ($left s)") }
                            }
                        } ?: Text("La fenêtre d'annulation est close ; l'objet garde son nouvel état.", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                        TextButton(onDismiss, Modifier.testTag("action-close")) { Text("Fermer") }
                    }
                    ActionPhase.UNDONE -> {
                        view.receiptFr?.let { Text(it, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("action-receipt")) }
                        TextButton(onDismiss, Modifier.testTag("action-close")) { Text("Fermer") }
                    }
                    ActionPhase.REFUSED -> {
                        Text(view.refusedFr ?: "Refusé.", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("action-refused"))
                        TextButton(onDismiss) { Text("Fermer") }
                    }
                }
            }
        }
    }
}

@Composable
private fun Pill(text: String, bg: Color, fg: Color, struck: Boolean) {
    Text(text, Modifier.clip(RoundedCornerShape(50)).background(bg).padding(horizontal = 14.dp, vertical = 8.dp),
        style = MaterialTheme.typography.titleSmall.copy(textDecoration = if (struck) androidx.compose.ui.text.style.TextDecoration.LineThrough else null), color = fg)
}

@Composable
private fun UndoRing(left: Int) {
    val motion = rememberSportMotion()
    val ring = universe(Universe.HEALTH).accent
    val sweep = remember { Animatable(left / 8f) }
    LaunchedEffect(left, motion) { if (motion) sweep.animateTo(((left - 1).coerceAtLeast(0)) / 8f, tween(1000, easing = LinearEasing)) else sweep.snapTo(left / 8f) }
    Canvas(Modifier.size(28.dp)) {
        val s = 3.dp.toPx()
        drawCircle(ring.copy(alpha = .25f), style = Stroke(s))
        drawArc(ring, -90f, 360f * sweep.value.coerceIn(0f, 1f), false, style = Stroke(s, cap = StrokeCap.Round),
            topLeft = Offset(s / 2, s / 2), size = Size(size.width - s, size.height - s))
    }
}

// ─────────────────────────────────────────────────────────────────────────────────────────────────────────────────
// P6 — LES AVENIRS : la trajectoire telle qu'elle est contre une hypothèse, semaine par semaine, avec les causes.
// ─────────────────────────────────────────────────────────────────────────────────────────────────────────────────

private val WEEK = DateTimeFormatter.ofPattern("d MMM", Locale.FRENCH)

/**
 * Deux rivières superposées : en haut « tel qu'il est » (prévu en contour plein, proposé en pointillé), en bas
 * l'hypothèse en **fantôme** violet de balayage. Une hypothèse refusée ou non calendaire n'a pas de barre : une bande
 * hachurée « non calculable » la remplace. Sous les rivières, les causes de chaque écart, tirées des lectures.
 */
@Composable
internal fun FuturesCompare2027(arms: List<FutureArm>, modifier: Modifier = Modifier, chosenId:String?=null,onChoose:((String)->Unit)?=null,comparisons:Map<String,com.programmesport.experience.timeline.FutureComparisonScene>?=null) {
    val base = arms.firstOrNull() ?: return
    val alternatives = arms.drop(1)
    var localChosen by rememberSaveable(arms.map {it.id}) { mutableStateOf(alternatives.firstOrNull()?.id) }
    val chosen=if(onChoose!=null)chosenId else localChosen
    val alt = alternatives.firstOrNull { it.id == chosen }
    val scene = remember(base, alt,comparisons) { alt?.let { if(comparisons!=null)comparisons[it.id] else FutureComparison.compare(base,it) } }
    val colors = MaterialTheme.colorScheme
    Column(modifier.fillMaxWidth().testTag("futures-compare"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (alternatives.isEmpty()) {
            Text("Aucune hypothèse à comparer.", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            return@Column
        }
        Row(Modifier.horizontalScroll(rememberScrollState()).testTag("futures-arm-choices"), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            alternatives.forEach { a -> FilterChip(a.id == chosen, { if(onChoose!=null)onChoose(a.id) else localChosen=a.id }, { Text(a.labelFr) }, Modifier.heightIn(min=48.dp).testTag("futures-arm-${a.id}")) }
        }
        val s = scene ?: return@Column
        StateLegend()
        val weeks = s.weeks
        val top = (s.base.weeks + s.alt.weeks).maxOfOrNull { it.totalSeconds }?.coerceAtLeast(1) ?: 1
        ArmRiver("Tel qu'il est", s.base, weeks, top, ghost = false)
        ArmRiver("Sous hypothèse · ${s.alt.arm.labelFr}", s.alt, weeks, top, ghost = true)
        CalmLabel("Pourquoi elles divergent")
        if (s.identical) Text("Aucun écart : l'hypothèse ne change rien à ce qui est prévu ni proposé.", style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.testTag("futures-identical"))
        var page by rememberSaveable(base.id,alt?.id,s.divergences.size) {mutableIntStateOf(0)}
        val start=(page*8).coerceAtMost((s.divergences.size-1).coerceAtLeast(0)/8*8)
        s.divergences.drop(start).take(8).forEach { d ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.testTag("futures-divergence-${d.kind.name.lowercase()}")) {
                Icon(when (d.kind) { DivergenceKind.REMOVED -> OutdoorIcons2027.Minus; DivergenceKind.ADDED -> SportIcons.Add; DivergenceKind.REFUSED -> SportIcons.Close; else -> OutdoorIcons2027.Transfer },
                    null, Modifier.size(18.dp), if (d.kind == DivergenceKind.REFUSED) colors.error else universe(Universe.ASSISTANT).accent)
                Text(d.textFr, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            }
        }
        if(s.divergences.size>8) {
            Text("Écarts ${start+1} à ${minOf(start+8,s.divergences.size)} sur ${s.divergences.size}",style=MaterialTheme.typography.bodySmall)
            FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                TextButton({page=(page-1).coerceAtLeast(0)},enabled=start>0) {Text("Écarts précédents")}
                TextButton({page++},enabled=start+8<s.divergences.size) {Text("Écarts suivants")}
            }
        }
        Text("D'où vient cette hypothèse : ${s.alt.arm.provenanceFr}", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
        Text("Une hypothèse n'est ni un fait ni un engagement : l'adopter passera par une action préparée et validée.",
            style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
    }
}

@Composable
private fun StateLegend() {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.testTag("futures-legend")) {
        FutureState.entries.forEach { st ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Canvas(Modifier.size(width = 14.dp, height = 16.dp)) {
                    val r = CornerRadius(3.dp.toPx())
                    when (st) {
                        FutureState.DONE -> drawRoundRect(AmberA, cornerRadius = r)
                        FutureState.PLANNED -> drawRoundRect(AmberA, cornerRadius = r, style = Stroke(1.5.dp.toPx()))
                        FutureState.PROPOSED -> drawRoundRect(AmberA, cornerRadius = r, style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 3f))))
                        FutureState.HYPOTHESIS -> drawRoundRect(ScanA.copy(alpha = .45f), cornerRadius = r)
                        FutureState.NOT_COMPUTABLE -> hatch(Color.Gray)
                    }
                }
                Text(st.labelFr, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.hatch(c: Color) {
    clipRect {
        var x = -size.height
        while (x < size.width) { drawLine(c.copy(alpha = .6f), Offset(x, size.height), Offset(x + size.height, 0f), 1.2f); x += 5.dp.toPx() }
    }
}

@Composable
private fun ArmRiver(title: String, r: ArmReading, weeks: List<java.time.LocalDate>, top: Long, ghost: Boolean) {
    val colors = MaterialTheme.colorScheme
    val desc = if (!r.computable) "$title : non calculable. ${r.arm.refusedFr ?: r.arm.calendarFr}"
        else "$title : " + r.weeks.joinToString(", ") { "semaine du ${WEEK.format(it.start)}, ${LifeTimeline.durationFr(it.totalSeconds)}" } + ". Les semaines sans événement daté connu ne prouvent pas une semaine vide."
    Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = desc }
        .testTag(if (ghost) "futures-river-alt" else "futures-river-base")) {
        // Le nom de l'avenir a toute la largeur ; sa lecture de calendrier dessous (jamais côte à côte en grand texte).
        Text(title, style = MaterialTheme.typography.titleSmall.readable(), modifier = Modifier.fillMaxWidth())
        Text(r.arm.calendarFr, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
        r.arm.zoneId?.let {Text("Fuseau de lecture : $it",style=MaterialTheme.typography.bodySmall)}
        r.arm.calendarGapFr?.let {Text(it,style=MaterialTheme.typography.bodySmall)}
        r.arm.unknown.forEach { gap ->
            Column(Modifier.testTag("futures-unknown-${gap.from}")) {
                Canvas(Modifier.fillMaxWidth().height(12.dp)) {hatch(Color.Gray)}
                Text("${gap.from} → ${gap.until} (exclu) · ${gap.reasonFr}",style=MaterialTheme.typography.bodySmall)
            }
        }
        r.arm.conditional.forEach { (name,minutes) -> Text("Sous conditions, sans date · $name · $minutes min",style=MaterialTheme.typography.bodySmall) }
        Canvas(Modifier.fillMaxWidth().height(64.dp).testTag(if(ghost) "futures-canvas-alt" else "futures-canvas-base")) {
            if (!r.computable || weeks.isEmpty()) { hatch(Color.Gray); return@Canvas }
            val w = size.width / weeks.size; val gap = w * .18f
            weeks.forEachIndexed { i, start ->
                val wk = r.weeks.firstOrNull { it.start == start }
                if(wk==null) {
                    clipRect(left=i*w,right=(i+1)*w) {hatch(Color.Gray)}
                    return@forEachIndexed
                }
                val x = i * w + gap / 2; val bw = w - gap
                fun h(s: Long) = size.height * .9f * s / top
                val c = if (ghost) ScanA else AmberA
                val hp = h(wk.plannedSeconds); val hq = h(wk.proposedSeconds)
                if (hp > 0) {
                    drawRoundRect(c.copy(alpha = if (ghost) .35f else .18f), Offset(x, size.height - hp), Size(bw, hp), CornerRadius(4.dp.toPx()))
                    drawRoundRect(c, Offset(x, size.height - hp), Size(bw, hp), CornerRadius(4.dp.toPx()), style = Stroke(1.5.dp.toPx()))
                }
                if (hq > 0) drawRoundRect(c, Offset(x, size.height - hp - hq), Size(bw, hq), CornerRadius(4.dp.toPx()),
                    style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 5f))))
            }
        }
        if (!r.computable) Text(r.arm.refusedFr ?: "Non calculable : ${r.arm.calendarFr}", style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant, modifier = Modifier.testTag(if (ghost) "futures-alt-not-computable" else "futures-base-not-computable"))
        else Text(listOfNotNull("${r.weeks.sumOf { it.planned }} prévus", "${r.weeks.sumOf { it.proposed }} proposés",
            r.conditionalCount.takeIf { it > 0 }?.let { "$it sans date" }).joinToString(" · "), style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
    }
}

// ─────────────────────────────────────────────────────────────────────────────────────────────────────────────────
// P9 — L'ATLAS : un ruban de terrain, tronçon par tronçon, et un fantôme qui ne parle que s'il a mesuré.
// ─────────────────────────────────────────────────────────────────────────────────────────────────────────────────

private fun segmentColor(s: SegmentState) = when (s) {
    SegmentState.FOLLOWED -> Color(0xFF2FBF71); SegmentState.PARTIAL -> Color(0xFF2FBF71).copy(alpha = .5f); SegmentState.REVERSED -> AmberA
    SegmentState.NOT_FOLLOWED -> Color.Gray.copy(alpha = .35f); SegmentState.UNPROVEN -> Color.Gray
}

/**
 * Le ruban : la longueur du parcours, découpée en tronçons à leur échelle réelle. Plein vert = parcouru, demi-teinte =
 * en partie, ambre = à l'envers, contour = non parcouru, hachures = la trace ne prouve rien. La pente du tronçon se lit
 * en haut, en petite marche ; le fantôme se pose à sa distance mesurée, ou dit pourquoi il se tait.
 */
@Composable
internal fun TerrainRibbon2027(reading: AtlasReading, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val u = universe(Universe.OUTDOOR)
    var selected by remember(reading) { mutableStateOf<String?>(null) }
    Column(modifier.fillMaxWidth().clip(Calm.cardShape).background(colors.surfaceContainerLow).padding(Calm.padding).testTag("terrain-ribbon"),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        CalmCardHeader(SportIcons.Mountain, reading.routeNameFr, u.accent)
        Text(AtlasRibbon.summaryFr(reading), style = MaterialTheme.typography.titleMedium, modifier = Modifier.testTag("terrain-summary"))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            Column { Text(LifeTimeline.distanceFr(reading.followedM), style = SportType.metric.copy(fontSize = 26.sp)); Text("prouvés sur ${LifeTimeline.distanceFr(reading.routeM)}", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant) }
            Column { Text(AtlasRibbon.activeFr(reading.activeSeconds), style = SportType.metric.copy(fontSize = 26.sp)); Text("temps actif", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant) }
        }
        val total = reading.segments.sumOf { it.lengthM }.coerceAtLeast(1.0)
        val desc = reading.segments.joinToString(". ") { s -> "Tronçon ${LifeTimeline.distanceFr(s.fromM)} à ${LifeTimeline.distanceFr(s.toM)} : ${AtlasRibbon.state(s).labelFr}" }
        Canvas(Modifier.fillMaxWidth().height(70.dp).semantics { contentDescription = desc }.testTag("terrain-ribbon-canvas")) {
            val band = size.height * .45f; val y0 = size.height - band
            var x = 0f
            reading.segments.forEach { s ->
                val w = (s.lengthM / total * size.width).toFloat()
                val st = AtlasRibbon.state(s)
                val r = CornerRadius(3.dp.toPx())
                when (st) {
                    SegmentState.NOT_FOLLOWED -> drawRoundRect(Color.Gray, Offset(x + 1, y0), Size(w - 2, band), r, style = Stroke(1.dp.toPx()))
                    SegmentState.UNPROVEN -> { drawRoundRect(Color.Gray.copy(alpha = .15f), Offset(x + 1, y0), Size(w - 2, band), r)
                        clipRect(x, y0, x + w, size.height) { var hx = x - band; while (hx < x + w) { drawLine(Color.Gray, Offset(hx, size.height), Offset(hx + band, y0), 1.2f); hx += 6.dp.toPx() } } }
                    else -> drawRoundRect(segmentColor(st), Offset(x + 1, y0), Size(w - 2, band), r)
                }
                if (s.id == selected) drawRoundRect(u.accent, Offset(x, y0 - 3), Size(w, band + 6), r, style = Stroke(2.dp.toPx()))
                // Pente : une petite marche au-dessus du tronçon (jamais une altitude inventée).
                s.gradePercent?.let { g ->
                    val hy = y0 - 8.dp.toPx() - (g.coerceIn(-15.0, 15.0) / 15.0 * 14.dp.toPx()).toFloat()
                    drawLine(colors.onSurfaceVariant, Offset(x + 2, hy), Offset(x + w - 2, hy), 2.dp.toPx(), StrokeCap.Round)
                }
                x += w
            }
            reading.ghost?.let { g -> val at = g.atM; if (g.kind == GhostKind.TIME_DELTA && at != null) {
                val gx = (at / total * size.width).toFloat()
                drawLine(ScanA, Offset(gx, 0f), Offset(gx, size.height), 2.dp.toPx())
                drawCircle(ScanA, 5.dp.toPx(), Offset(gx, y0 - 2))
            } }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SegmentState.entries.forEach { st -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.size(12.dp).clip(RoundedCornerShape(3.dp)).background(segmentColor(st))); Text(st.labelFr, style = MaterialTheme.typography.labelMedium) } }
        }
        reading.ghost?.let { g -> Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.testTag("terrain-ghost-${g.kind.name.lowercase()}")) {
            Box(Modifier.size(12.dp).clip(CircleShape).background(ScanA))
            Text(AtlasRibbon.ghostFr(g), style = MaterialTheme.typography.bodyMedium, fontWeight = if (g.kind == GhostKind.TIME_DELTA) FontWeight.SemiBold else FontWeight.Normal)
        } }
        reading.segments.forEach { s ->
            val st = AtlasRibbon.state(s)
            Surface(onClick = { selected = if (selected == s.id) null else s.id }, shape = RoundedCornerShape(16.dp),
                color = if (selected == s.id) colors.surfaceContainerHigh else Color.Transparent, modifier = Modifier.fillMaxWidth().testTag("terrain-segment-${s.id}")) {
                Column(Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(Modifier.size(10.dp).clip(RoundedCornerShape(2.dp)).background(segmentColor(st)))
                        Text("${LifeTimeline.distanceFr(s.fromM)} → ${LifeTimeline.distanceFr(s.toM)}", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                        Text(st.labelFr, style = MaterialTheme.typography.labelMedium)
                    }
                    if (selected == s.id) {
                        Text(listOfNotNull(s.gradePercent?.let { "pente moyenne ${"%.1f".format(Locale.FRENCH, it)} %" }, s.activeSeconds?.let { "temps actif ${AtlasRibbon.activeFr(it)}" })
                            .joinToString(" · ").ifEmpty { "Aucune mesure sur ce tronçon." }, style = MaterialTheme.typography.bodySmall)
                        s.causesFr.forEach { Text(it, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant) }
                    }
                }
            }
        }
        if (reading.notesFr.isNotEmpty()) Disclosure("Ce que la trace ne prouve pas", "terrain-notes", icon = SportIcons.Info) {
            reading.notesFr.take(5).forEach { Text(it, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant) }
        }
    }
}
