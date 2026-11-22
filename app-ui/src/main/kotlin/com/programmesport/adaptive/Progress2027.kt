@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.programmesport.adaptive

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.programmesport.experience.progress.*

/**
 * Progrès 2027 (contrat PROGRESS-2027) : les faits de la période, des lignes de progression qui
 * disent à quoi elles se comparent, et des pages de détail dont le graphe est un instrument
 * (toucher, glisser, lecture exacte, points non comparables visibles, lacunes dites).
 */
@Composable
internal fun Progress2027(
    scene: ProgressHomeScene,
    choosePeriod: (ProgressPeriod) -> Unit,
    openLine: (String) -> Unit,
    history: () -> Unit,
    section: (String) -> Unit,
    newGoal: () -> Unit,
    tests: () -> Unit,
    rhythm: @Composable () -> Unit = {},
) {
    Page("Progrès", "Lire le chemin parcouru. Choisir la suite.") {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.testTag("progress-periods")) {
            ProgressPeriod.entries.forEach { p ->
                FilterChip(selected = p == scene.period, onClick = { choosePeriod(p) }, label = { Text(p.labelFr) }, modifier = Modifier.testTag("progress-period-${p.name}"))
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Overline(scene.facts.rangeFr)
            Text(if (scene.facts.empty) "Ton histoire commence ici." else scene.facts.activitiesFr,
                style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
            // Deux mesures qui passent à la ligne plutôt que de couper « 7 h 44 min » en deux.
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(28.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                scene.facts.durationFr?.let { Metric(it, label = "Durée enregistrée") }
                // Un état vide se dit en phrase : jamais « aucun » dans la taille des chiffres.
                if (scene.facts.activeDays > 0)
                    Metric(scene.facts.activeDaysFr.substringBefore(' '), scene.facts.activeDaysFr.substringAfter(' '), label = "Régularité")
            }
            if (scene.facts.activeDays == 0) Text("Aucun jour actif sur cette période.", style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.testTag("progress-no-active-day"))
            scene.facts.notesFr.forEach { note ->
                Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.tertiary,
                    modifier = if (note.contains("relire")) Modifier.testTag("progress-volume-review") else Modifier)
            }
            TextButton(history, Modifier.testTag("progress-history")) { Text("Explorer tout l’historique →") }
        }
        // « 12 jours actifs » prend forme : les semaines de la période, et chaque jour se lit.
        scene.rhythm?.let { ProgressRhythm2027(it) }
        scene.emptyFr?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        scene.groups.forEach { group ->
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.headingGap)) {
                SectionHeader(group.titleFr, trailing = when (group.titleFr) {
                    "Course" -> ({ TextButton({ section("endurance") }, Modifier.testTag("endurance-progress")) { Text("Comparer") } })
                    "Force et exercices" -> ({ TextButton({ section("exercise") }, Modifier.testTag("exercise-progress")) { Text("Par exercice") } })
                    "Objectifs" -> ({ TextButton(newGoal) { Text("Ajouter") } })
                    else -> null
                })
                group.lines.forEach { LineView(it, openLine) }
            }
        }
        if (scene.groups.none { it.titleFr == "Objectifs" }) ListRow("", "Choisir ce qui compte", "Un objectif donne une cible à tes repères", icon = SportIcons.Goals, onClick = newGoal)
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.headingGap)) { rhythm() }
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.headingGap)) {
            SectionHeader("Analyses détaillées")
            ListRow("", "Mes ambitions et mes capacités", "Ce qui a été mesuré, démontré ou reste inconnu", icon = SportIcons.Progress) { section("ambitions") }
            ListRow("", "Tous mes objectifs et mesures", "Historique, projections et corrections", icon = SportIcons.Goals) { section("overview") }
            ListRow("", "Forme et capacités", "Corps · cardio · force · endurance · souplesse", Modifier.testTag("capacities-progress"), icon = SportIcons.Progress) { section("capacities") }
            ListRow("", "Évolution corporelle", "Mesures déclarées et corrections", icon = SportIcons.Body) { section("body") }
            ListRow("", "Tests et records", "Protocoles et résultats mesurés", icon = SportIcons.Tests, onClick = tests)
            ListRow("", "Qualités et équilibre", "Expositions, historique et modèle explicable", Modifier.testTag("quality-progress"), icon = SportIcons.Progress) { section("quality") }
        }
    }
}

@Composable
private fun LineView(line: ProgressLine, open: (String) -> Unit) {
    val color = MaterialTheme.colorScheme.primary
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).clickable { open(line.key) }.padding(vertical = 8.dp)
        .semantics(mergeDescendants = true) { }.testTag("progress-line-${line.key}"),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(line.titleFr, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(line.latestFr, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Text(line.whenFr, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = if (line.domain == ProgressDomain.RUN) Modifier.testTag("progress-latest-activity-time") else Modifier)
            line.compareFr?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        }
        if (line.spark.size >= 2) Canvas(Modifier.size(64.dp, 32.dp).clearAndSetSemantics { }) {
            val path = Path()
            line.spark.forEachIndexed { i, v ->
                val x = size.width * i / (line.spark.size - 1); val y = size.height * (1f - v)
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(path, color, style = Stroke(2.dp.toPx()))
            val last = line.spark.last()
            drawCircle(color, 3.dp.toPx(), Offset(size.width, size.height * (1f - last)))
        }
    }
}

/** Page de détail : graphe-instrument, lecture exacte, faits datés, notes de comparabilité. */
@Composable
internal fun ProgressDetail2027(detail: ProgressDetail, manageGoal: (() -> Unit)? = null, contextFr: String? = null,
    onOpenSource: ((com.programmesport.GoalFactSource)->Unit)? = null, back: () -> Unit) {
    var selected by remember(detail.key) { mutableStateOf<String?>(null) }
    val sourceOwner=remember(detail.key) {java.util.concurrent.atomic.AtomicBoolean(true)}
    DisposableEffect(sourceOwner) {onDispose {sourceOwner.set(false)}}
    fun openSource(proof:com.programmesport.GoalFactSource) {if(sourceOwner.get())onOpenSource?.invoke(proof)}
    // Legacy goal scenes still use ordinal IDs. A changed reading cannot prove that
    // ordinal refers to the same fact; keep this proof in RAM and require a new choice.
    var selectedRevision by remember(detail.key) {mutableStateOf<Any?>(null)}
    val legacyGoal=detail.key.startsWith("goal:") && !detail.sourceIdentityStable
    val readingRevision=if(legacyGoal)listOf(detail.chart,detail.rows) else null
    val selectionCurrent=selected==null || !legacyGoal || selectedRevision==readingRevision
    val pointIds=if(selectionCurrent)detail.chart?.points.orEmpty().map {it.point.id} else emptyList()
    val selectedId=ProgressReadingRules.selectedId(pointIds,selected)
    fun choose(id:String) {selected=id;selectedRevision=readingRevision}
    SideEffect {if(!selectionCurrent)selectedRevision=null}
    Page("") {
        TextButton(back, Modifier.testTag("progress-detail-back")) { Text("← Progrès") }
        contextFr?.let { Text(it, Modifier.testTag("progress-battery-context")) }
        manageGoal?.let { manage ->
            TextButton(manage, Modifier.testTag("progress-goal-manage")) { Text("Gérer cet objectif") }
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            FitText(detail.titleFr, MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, modifier = Modifier.semantics { heading() })
            Text(detail.subtitleFr, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        detail.chart?.let { chart ->
            ProgressChart2027(chart, selectedId, selectionUnavailable=selected!=null && selectedId==null) { choose(it.point.id) }
            if (selected != null && selectedId == null) Text(
                "Le repère choisi a été corrigé, retiré ou se trouve hors de la période affichée.",
                Modifier.testTag("progress-selection-missing").semantics {liveRegion=LiveRegionMode.Polite})
            if (selected != null) TextButton({selected=null;selectedRevision=null},Modifier.testTag("progress-follow-latest")) {Text("Lire le dernier repère")}
            chart.points.singleOrNull { it.point.id == selectedId }?.let { p ->
                Text(p.point.readingFr, style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }.testTag("progress-readout"))
            }
            if(selectedId!=null) {
                val proof=detail.rows.singleOrNull {it.id==selectedId}?.sourceProof
                if(proof!=null && onOpenSource!=null) OutlinedButton({openSource(proof)},
                    Modifier.fillMaxWidth().heightIn(min=48.dp).testTag("progress-open-source")) {Text("Ouvrir la source de ce repère")}
                else if(proof==null) Text("Source exacte non fournie pour ce repère.",Modifier.testTag("progress-source-unknown"),style=MaterialTheme.typography.bodySmall)
            }
            chart.axisNoteFr?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            Text("Points pleins : comparables et reliés. Points creux : présents mais pas comparables. Une période sans mesure n'est jamais reliée.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } ?: Text("Pas encore de valeur à tracer.", style = MaterialTheme.typography.bodyMedium)
        detail.notesFr.forEach { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        SectionHeader("Faits")
        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.testTag("progress-rows")) {
            detail.rows.take(60).forEach { r ->
                // Date au-dessus de la valeur : rien ne se coupe sur un téléphone, même avec l'heure et « non comparable ».
                Column(Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(12.dp)).clickable { choose(r.id) }.padding(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(r.dateFr, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f, fill = false))
                        if (!r.comparable) Text("non comparable", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
                    }
                    Text(r.valueFr, style = MaterialTheme.typography.bodyMedium, fontWeight = if (r.id == selectedId) FontWeight.SemiBold else FontWeight.Normal)
                    r.noteFr?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    r.sourceProof?.let {proof -> onOpenSource?.let {open ->
                        TextButton({openSource(proof)},Modifier.fillMaxWidth().heightIn(min=48.dp).testTag("progress-row-source-${r.id}")) {Text("Ouvrir cette source")}
                    } }
                }
            }
            if (detail.rows.size > 60) Text("${detail.rows.size - 60} faits plus anciens restent dans l'historique.", style = MaterialTheme.typography.bodySmall)
        }
    }
}

/** Le graphe-instrument : toucher ou glisser choisit un point exact ; TalkBack passe d'un point à l'autre. */
@Composable
internal fun ProgressChart2027(scene: ProgressChartScene, selectedId: String?, selectionUnavailable: Boolean = false, onSelect: (PlacedPoint) -> Unit) {
    val primary = MaterialTheme.colorScheme.primary
    val ink = MaterialTheme.colorScheme.onSurface
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val grid = MaterialTheme.colorScheme.outlineVariant
    val target = MaterialTheme.colorScheme.tertiary
    val measurer = rememberTextMeasurer()
    val label = MaterialTheme.typography.labelSmall.copy(color = muted)
    val current by rememberUpdatedState(scene)
    // Marges mesurées sur les étiquettes réelles (texte agrandi) : l'axe des valeurs ne mord plus sur la courbe,
    // celui des dates garde sa hauteur ; les dates qui se chevaucheraient sont omises, jamais superposées.
    val density = androidx.compose.ui.platform.LocalDensity.current
    val leftDp = with(density) { ((scene.yTicks.maxOfOrNull { measurer.measure(it.labelFr, label).size.width } ?: 0).toDp() + 8.dp).coerceAtLeast(48.dp) }
    val bottomDp = with(density) { measurer.measure("Mg", label).size.height.toDp() } + 8.dp
    Canvas(Modifier.fillMaxWidth().height(198.dp + bottomDp).testTag("progress-chart")
        .semantics {
            contentDescription = scene.descriptionFr
            customActions = listOf(
                CustomAccessibilityAction("Point précédent") {
                    if(selectionUnavailable)return@CustomAccessibilityAction false
                    val id=ProgressReadingRules.neighbor(current.points.map {it.point.id},selectedId,-1)
                    current.points.singleOrNull {it.point.id==id}?.let {onSelect(it);true} ?: false
                },
                CustomAccessibilityAction("Point suivant") {
                    if(selectionUnavailable)return@CustomAccessibilityAction false
                    val id=ProgressReadingRules.neighbor(current.points.map {it.point.id},selectedId,1)
                    current.points.singleOrNull {it.point.id==id}?.let {onSelect(it);true} ?: false
                },
            )
        }
        .pointerInput(scene, leftDp) {
            val left = leftDp.toPx(); val right = 8.dp.toPx()
            fun pick(x: Float) = ProgressCharts.nearest(current, ((x - left) / (size.width - left - right)).coerceIn(0f, 1f))?.let(onSelect)
            detectTapGestures { pick(it.x) }
        }
        .pointerInput(scene, leftDp) {
            val left = leftDp.toPx(); val right = 8.dp.toPx()
            detectHorizontalDragGestures { change, _ ->
                ProgressCharts.nearest(current, ((change.position.x - left) / (size.width - left - right)).coerceIn(0f, 1f))?.let(onSelect)
            }
        }) {
        val left = leftDp.toPx(); val right = 8.dp.toPx(); val top = 8.dp.toPx(); val bottom = bottomDp.toPx()
        val w = size.width - left - right; val h = size.height - top - bottom
        fun X(f: Float) = left + w * f
        fun Y(f: Float) = top + h * f
        scene.yTicks.forEach { t ->
            drawLine(grid, Offset(left, Y(t.position)), Offset(left + w, Y(t.position)), 1f)
            val layout = measurer.measure(t.labelFr, label)
            drawText(layout, topLeft = Offset((left - layout.size.width - 4.dp.toPx()).coerceAtLeast(0f), Y(t.position) - layout.size.height / 2))
        }
        var free = 0f
        scene.xTicks.forEach { t ->
            val layout = measurer.measure(t.labelFr, label)
            val x0 = (X(t.position) - layout.size.width / 2).coerceIn(left, (size.width - layout.size.width).coerceAtLeast(left))
            if (x0 >= free) { drawText(layout, topLeft = Offset(x0, top + h + 4.dp.toPx())); free = x0 + layout.size.width + 6.dp.toPx() }
        }
        scene.gaps.forEach { g ->
            drawRect(grid.copy(alpha = .35f), Offset(X(g.x0), top), androidx.compose.ui.geometry.Size(X(g.x1) - X(g.x0), h))
        }
        scene.targetY?.let { y ->
            drawLine(target, Offset(left, Y(y)), Offset(left + w, Y(y)), 2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)))
            scene.targetFr?.let { t -> drawText(measurer.measure(t, label.copy(color = target)), topLeft = Offset(left + 4.dp.toPx(), Y(y) - 16.dp.toPx())) }
        }
        scene.points.filter { it.segment != null }.groupBy { it.segment }.values.filter { it.size > 1 }.forEach { seg ->
            val path = Path()
            seg.forEachIndexed { i, p -> if (i == 0) path.moveTo(X(p.x), Y(p.y)) else path.lineTo(X(p.x), Y(p.y)) }
            drawPath(path, primary, style = Stroke(2.5.dp.toPx()))
        }
        scene.points.forEach { p ->
            val c = Offset(X(p.x), Y(p.y))
            if (p.point.comparable) drawCircle(primary, 4.dp.toPx(), c)
            else drawCircle(muted, 4.dp.toPx(), c, style = Stroke(1.5.dp.toPx()))
        }
        scene.points.firstOrNull { it.point.id == selectedId }?.let { p ->
            drawLine(ink.copy(alpha = .5f), Offset(X(p.x), top), Offset(X(p.x), top + h), 1.5f)
            drawCircle(ink, 6.dp.toPx(), Offset(X(p.x), Y(p.y)), style = Stroke(2.dp.toPx()))
        }
    }
}
