@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.programmesport.adaptive

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.programmesport.experience.pedagogy.EssentialGuides
import com.programmesport.experience.today.*
import com.programmesport.visual.guide.Guides
import java.util.Locale

/**
 * Bas d'Aujourd'hui 2027 (recette Galaxy 0.46, WC-G46-TODAY-01 : « trop plat, parfois vide ») :
 * quatre modules utiles, chacun sa forme — la semaine par sport, le geste du jour, les signaux, le
 * cap. Présentation pure (scène du moteur `experience.today`), vérifiable sur le banc Compose.
 */

internal data class Dawn(val colors: List<Color>, val ink: Color, val muted: Color)

@Composable
internal fun dawn(): Dawn {
    val dark = MaterialTheme.colorScheme.background.luminance() < .2f
    return if (dark) Dawn(listOf(Color(0xFF3B2230), Color(0xFF261F47), Color(0xFF0F3539)), Color(0xFFF4EEF7), Color(0xFFC5B6C9))
    else Dawn(listOf(Color(0xFFFFD8C4), Color(0xFFE6D9FF), Color(0xFFD2EEEE)), Color(0xFF1B1622), Color(0xFF5C4F62))
}

/** Repères pour le geste du jour : guide complet (consignes détaillées, erreurs et corrections), sinon fiche essentielle. */
internal fun todayGestureFacts(exerciseId: String): GestureFacts? =
    runCatching { Guides.of(exerciseId) }.getOrNull()?.let { g ->
        GestureFacts(g.cues.map { it.detailFr }, g.errors.map { it.titleFr to it.fixFr }, "Guide complet")
    } ?: runCatching { EssentialGuides.of(exerciseId) }.getOrNull()?.let { e ->
        GestureFacts(e.keyPoints, e.errors.map { it.errorFr to it.fixFr }, "Fiche essentielle")
    }

/** Une couleur par famille de sport, lisible en clair et en sombre ; toujours doublée d'une légende écrite. */
internal fun familyColor(f: SportFamily, dark: Boolean): Color = when (f) {
    SportFamily.STRENGTH -> if (dark) Color(0xFF9EA7FF) else Color(0xFF4B53D6)
    SportFamily.RUN -> if (dark) Color(0xFFFF8FB1) else Color(0xFFC2255C)
    SportFamily.WALK -> if (dark) Color(0xFF6DD3A0) else Color(0xFF23915D)
    SportFamily.BIKE -> if (dark) Color(0xFF7FC4FF) else Color(0xFF1F78D1)
    SportFamily.SWIM -> if (dark) Color(0xFF67D9E6) else Color(0xFF0F94A6)
    SportFamily.OTHER -> if (dark) Color(0xFFB4B9C9) else Color(0xFF7A8094)
}

/**
 * Ma semaine : quatorze jours en barres empilées par famille de sport (durées vérifiées seulement),
 * des points pour les activités sans durée, une marque pour ce qui est à relire ; la semaine
 * précédente en comparaison écrite, la dernière activité en une ligne. Toucher ou glisser un jour.
 */
@Composable
internal fun WeekModule(rhythm: Rhythm, focus: Int?, motion: Boolean, dispatch: (TodayEvent) -> Unit) {
    val dark = MaterialTheme.colorScheme.background.luminance() < .2f
    val primary = MaterialTheme.colorScheme.primary
    val ink = MaterialTheme.colorScheme.onSurface
    val line = MaterialTheme.colorScheme.outlineVariant
    val highlight = MaterialTheme.colorScheme.primary.copy(alpha = .10f)
    val review = MaterialTheme.colorScheme.error
    val reveal = remember { Animatable(if (motion) 0f else 1f) }
    LaunchedEffect(motion) { if (motion) reveal.animateTo(1f, tween(520)) else reveal.snapTo(1f) }
    val n = rhythm.days.size
    Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .45f), modifier = Modifier.fillMaxWidth().testTag("today-week")) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            LabelAndTrailing(Modifier.fillMaxWidth(), label = { Text("Ma semaine", style = SportType.overline, color = MaterialTheme.colorScheme.onSurfaceVariant) }) {
                TextButton({ dispatch(TodayEvent.OpenProgress) }, Modifier.testTag("today-week-details")) { Text("Mes progrès") }
            }
            Text(rhythm.headlineFr, style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold))
            Text(listOfNotNull(rhythm.verified7Fr?.let { "$it vérifiées" }, rhythm.toReview7.takeIf { it > 0 }?.let { "$it à relire, exclues du volume" },
                "semaine d'avant : ${rhythm.previousActiveDays7} jour${if (rhythm.previousActiveDays7 > 1) "s" else ""} actif${if (rhythm.previousActiveDays7 > 1) "s" else ""}")
                .joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Canvas(Modifier.fillMaxWidth().height(120.dp).testTag("today-rhythm").semantics {
                    contentDescription = rhythm.descriptionFr
                    customActions = rhythm.days.mapIndexed { i, day -> CustomAccessibilityAction(day.detailFr) { dispatch(TodayEvent.ScrubRhythm(i)); true } }
                }
                .pointerInput(rhythm) { detectTapGestures { p -> dispatch(TodayEvent.ScrubRhythm((p.x / size.width * n).toInt().coerceIn(0, n - 1))) } }
                .pointerInput(rhythm) {
                    detectHorizontalDragGestures(onDragStart = { p -> dispatch(TodayEvent.ScrubRhythm((p.x / size.width * n).toInt().coerceIn(0, n - 1))) },
                        onDragEnd = { dispatch(TodayEvent.ScrubRhythm(null)) }) { change, _ ->
                        dispatch(TodayEvent.ScrubRhythm((change.position.x / size.width * n).toInt().coerceIn(0, n - 1)))
                    }
                }) {
                val col = size.width / n
                val barW = (col * .58f).coerceAtMost(20.dp.toPx())
                val base = size.height - 4f
                val top = 12f
                // Séparation discrète entre la semaine d'avant et les 7 derniers jours.
                drawLine(line, Offset(col * 7, 0f), Offset(col * 7, base), 1.5f)
                rhythm.days.forEachIndexed { i, day ->
                    val cx = col * i + col / 2
                    if (focus == i) drawRoundRect(highlight, Offset(col * i + 1f, 0f), Size(col - 2f, size.height), CornerRadius(10f, 10f))
                    drawLine(line, Offset(cx - barW / 2, base + 2f), Offset(cx + barW / 2, base + 2f), 3f)
                    var y = base
                    day.segments.forEach { seg ->
                        val h = (base - top) * seg.height * reveal.value
                        if (h > 0f) {
                            drawRoundRect(familyColor(seg.family, dark).copy(alpha = if (day.isToday || focus == i) 1f else .82f),
                                Offset(cx - barW / 2, y - h), Size(barW, h), CornerRadius(5f, 5f))
                            y -= h + 1.5f
                        }
                    }
                    if (day.toReview > 0 && day.height == 0f) drawRect(review.copy(alpha = .55f), Offset(cx - barW / 2, base - 10f), Size(barW, 8f))
                    day.unknownFamilies.take(3).forEachIndexed { k, f -> drawCircle(familyColor(f, dark), 4.5f, Offset(cx, y - 10f - k * 11f)) }
                    if (day.isToday) drawCircle(primary, 3f, Offset(cx, base + 9f))
                }
            }
            Row(Modifier.fillMaxWidth()) {
                rhythm.days.forEach { d -> Text(d.initialFr, Modifier.weight(1f), style = MaterialTheme.typography.labelSmall,
                    color = if (d.isToday) primary else MaterialTheme.colorScheme.onSurfaceVariant, textAlign = androidx.compose.ui.text.style.TextAlign.Center) }
            }
            if (rhythm.families.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                rhythm.families.forEach { f ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Box(Modifier.size(9.dp).background(familyColor(f, dark), CircleShape))
                        Text(f.labelFr, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Text("· point = durée inconnue", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(rhythm.days[focus ?: (n - 1)].detailFr, style = MaterialTheme.typography.bodyMedium, color = ink, modifier = Modifier.testTag("today-rhythm-detail"))
            rhythm.last?.let { last ->
                HorizontalDivider(color = line.copy(alpha = .6f))
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).combinedClickable(onClickLabel = "Voir dans mes progrès") { dispatch(TodayEvent.TapLastActivity) }
                    .padding(vertical = 4.dp).testTag("today-last-activity"), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(SportIcons.Progress, null, Modifier.size(18.dp), MaterialTheme.colorScheme.onSurfaceVariant)
                    Column(Modifier.weight(1f)) {
                        Text("Dernière activité", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(last.textFr, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                    }
                    Icon(SportIcons.ChevronForward, null, Modifier.size(16.dp), MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

/** Ancien nom du module semaine, gardé pour les sondes de Work (`tools/platform-2027`). */
@Composable
internal fun RhythmBand(rhythm: Rhythm, focus: Int?, motion: Boolean, dispatch: (TodayEvent) -> Unit) = WeekModule(rhythm, focus, motion, dispatch)

/** Le geste du jour : l'exercice dessiné, un repère, une erreur fréquente et sa correction ; toucher → la fiche. */
@Composable
internal fun GestureCard(g: GestureFocus, sketch: @Composable (String) -> Unit, dispatch: (TodayEvent) -> Unit) {
    val d = dawn()
    Surface(shape = RoundedCornerShape(28.dp), color = Color.Transparent, modifier = Modifier.fillMaxWidth().testTag("today-gesture")
        .semantics(mergeDescendants = true) { contentDescription = "Le geste du jour : ${g.nameFr}. Repère : ${g.keyPointFr}." + (g.errorFr?.let { " Erreur fréquente : $it." } ?: "") }) {
        Box(Modifier.background(Brush.linearGradient(d.colors.map { it.copy(alpha = .55f) }))
            .combinedClickable(onClickLabel = "Revoir la fiche de l'exercice") { dispatch(TodayEvent.TapGesture) }) {
            // Texte agrandi : le croquis passe au-dessus, le texte garde toute la largeur (plus de nom coupé en syllabes).
            val stacked = largeText()
            val sketchBox: @Composable () -> Unit = {
                Box(Modifier.size(if (stacked) 120.dp else 96.dp).background(d.ink.copy(alpha = .06f), RoundedCornerShape(20.dp)), contentAlignment = Alignment.Center) {
                    sketch(g.exerciseId)
                }
            }
            val content: @Composable (Modifier) -> Unit = { m -> Column(m, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Le geste du jour · ${g.tierFr}", style = SportType.overline, color = d.muted)
                    Text(g.nameFr, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold), color = d.ink)
                    Text(g.keyPointFr, style = MaterialTheme.typography.bodyMedium, color = d.ink)
                    g.errorFr?.let { err ->
                        Text(buildString { append("Erreur fréquente : ").append(err); g.fixFr?.let { append(" → ").append(it) } },
                            style = MaterialTheme.typography.bodySmall, color = d.muted)
                    }
                    Text(g.whyFr, style = MaterialTheme.typography.labelSmall, color = d.muted)
                } }
            if (stacked) Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) { sketchBox(); content(Modifier.fillMaxWidth()) }
            else Row(Modifier.padding(18.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) { sketchBox(); content(Modifier.weight(1f)) }
        }
    }
}

/** Le cap : les objectifs suivis, l'échéance la plus proche d'abord ; toucher → leur trajectoire. */
@Composable
internal fun CapModule(cap: Cap, dispatch: (TodayEvent) -> Unit) {
    Column(Modifier.fillMaxWidth().testTag("today-cap"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        cap.inviteFr?.let { invite ->
            Text(invite, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FilledTonalButton({ dispatch(TodayEvent.TapGoal(null)) }, Modifier.testTag("today-cap-start")) { Text("Construire ma trajectoire") }
        }
        var shownProgram: String? = null
        cap.goals.forEach { g ->
            // Recette S21+ (G1) : le programme qui regroupe ces objectifs est nommé au-dessus d'eux.
            if (g.programFr != null && g.programFr != shownProgram) {
                Text("Programme « ${g.programFr} »", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.testTag("today-cap-program"))
            }
            shownProgram = g.programFr
            Surface(onClick = { dispatch(TodayEvent.TapGoal(g.id)) }, shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .45f),
                modifier = Modifier.fillMaxWidth().testTag("today-goal-${g.id}")) {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(SportIcons.Goals, null, Modifier.size(20.dp), MaterialTheme.colorScheme.primary)
                    LabelAndTrailing(Modifier.weight(1f), labelShare = .55f, label = {
                        // Recette 18/11 : un titre court, pas la demande entière (lue en entier par TalkBack).
                        Text(shortTitleFr(g.nameFr), style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold), maxLines = 1,
                            overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { contentDescription = g.nameFr })
                    }) {
                        Text(g.deadlineFr, style = MaterialTheme.typography.labelMedium,
                            color = if (g.soon) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.background(if (g.soon) MaterialTheme.colorScheme.tertiaryContainer else Color.Transparent, RoundedCornerShape(50))
                                .padding(horizontal = 8.dp, vertical = 3.dp))
                    }
                }
            }
        }
        cap.moreFr?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        if (cap.goals.isNotEmpty()) TextButton({ dispatch(TodayEvent.TapGoal(null)) }, Modifier.heightIn(min = 48.dp).testTag("today-cap-trajectory")) {
            Text("Voir la trajectoire"); Icon(SportIcons.ChevronForward, null, Modifier.size(16.dp))
        }
    }
}

/**
 * Cockpit de la semaine (refonte « Bugatti », 26/10) : deux anneaux concentriques lus d'un regard, comme un cadran.
 * Anneau extérieur : jours actifs sur les 7 derniers jours. Anneau intérieur : minutes **vérifiées** rapportées au repère
 * de l'OMS (150 min d'activité modérée par semaine), dit comme un repère public et jamais comme un objectif inventé.
 * Une durée inconnue ne compte pas ; aucun anneau ne se remplit sans fait du journal.
 */
@Composable
internal fun WeekCockpit(rhythm: Rhythm, motion: Boolean, open: () -> Unit) {
    val last7 = rhythm.days.takeLast(7)
    val minutes = (last7.sumOf { it.verifiedSeconds } / 60).toInt()
    val days = rhythm.activeDays7.coerceIn(0, 7)
    val reference = 150
    val u = universe(Universe.TODAY)
    val outer = universe(Universe.TRAINING).hero
    val inner = universe(Universe.HEALTH).hero
    val reveal = remember { Animatable(if (motion) 0f else 1f) }
    LaunchedEffect(days, minutes, motion) { if (motion) { reveal.snapTo(0f); reveal.animateTo(1f, tween(1100, easing = androidx.compose.animation.core.FastOutSlowInEasing)) } else reveal.snapTo(1f) }
    val t = reveal.value
    val track = u.onHero.copy(alpha = .14f)
    val description = "Cette semaine : $days jour${if (days > 1) "s" else ""} actif${if (days > 1) "s" else ""} sur 7, " +
        "$minutes minute${if (minutes > 1) "s" else ""} d'activité vérifiée, repère OMS $reference minutes."
    val large = largeText()
    Surface(onClick = open, shape = RoundedCornerShape(32.dp), color = Color.Transparent,
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) { contentDescription = description }.testTag("today-cockpit")) {
        HeroBackground(u) {
            val content: @Composable () -> Unit = {
                Box(Modifier.size(if (large) 150.dp else 168.dp), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.fillMaxSize()) {
                        val s1 = 16.dp.toPx(); val s2 = 16.dp.toPx(); val gap = 6.dp.toPx()
                        fun ring(inset: Float, stroke: Float, fraction: Float, colors: List<Color>) {
                            val sz = Size(size.width - 2 * inset, size.height - 2 * inset)
                            val o = Offset(inset, inset)
                            drawArc(track, -90f, 360f, false, o, sz, style = androidx.compose.ui.graphics.drawscope.Stroke(stroke))
                            if (fraction > 0f) rotate(-90f) {
                                drawArc(Brush.sweepGradient(colors + colors.first(), center = center), 0f, 360f * fraction.coerceAtMost(1f), false, o, sz,
                                    style = androidx.compose.ui.graphics.drawscope.Stroke(stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round))
                            }
                        }
                        ring(s1 / 2, s1, t * days / 7f, outer)
                        ring(s1 + gap + s2 / 2, s2, t * minutes / reference.toFloat(), inner)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("${(days * t).toInt()}", style = SportType.hero.copy(fontSize = 56.sp, lineHeight = 54.sp), color = u.onHero)
                        Text("sur 7", style = MaterialTheme.typography.labelLarge, color = u.onHeroMuted)
                    }
                }
            }
            val legend: @Composable () -> Unit = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Ma semaine", style = SportType.overline, color = u.onHeroMuted)
                    CockpitFigure(outer.first(), "${(days * t).toInt()}", "jour${if (days > 1) "s" else ""} actif${if (days > 1) "s" else ""}", u)
                    CockpitFigure(inner.first(), "${(minutes * t).toInt()}", "min vérifiées · repère OMS $reference", u)
                }
            }
            if (large) Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) { content(); legend() }
            else Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                content(); Box(Modifier.weight(1f)) { legend() }
            }
        }
    }
}

@Composable
private fun CockpitFigure(color: Color, value: String, label: String, u: UniversePalette) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(color))
        Column {
            Text(value, style = SportType.metric.copy(fontSize = 34.sp, lineHeight = 34.sp), color = u.onHero)
            Text(label, style = MaterialTheme.typography.bodySmall, color = u.onHeroMuted)
        }
    }
}
