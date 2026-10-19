@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.programmesport.adaptive

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.programmesport.experience.planning.*
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/*
 * Planning sportif vivant 2027 (décisions docs/contracts/PLANNING-GUIDANCE-EXPERIENCE-20261018.md §A) : l'agenda des
 * quatorze jours, les trois natures (Prévu : contour ; Proposé : contour pointillé ; Fait : fond plein et coche), la
 * raison de chaque créneau, les écarts dits, la feuille d'un cours, la feuille d'ajout, le reçu (D6) et la section
 * compacte « Cette semaine » d'Entraînement ; §A.7 : la ligne « Utile à : … » d'une séance proposée, la bande « Pour vos
 * objectifs » (par programme) et la feuille d'un objectif. Présentation pure de `PlanningAgenda` / `PlanningForm` : les écritures
 * sont des `PlanningIntent` que l'hôte traduit (Codex : journal + `SportPlanner.plan`). [Planning2027Prototype] les
 * applique en mémoire et le dit à l'écran ; l'écran final ne porte pas ce bandeau.
 */

/** Ce que le prototype dit de lui-même, en tête de l'agenda. */
internal const val PLANNING_PROTOTYPE_FR = "Prototype : écritures en mémoire. Les séances du Coach ne sont pas replacées."

private val RowShape = RoundedCornerShape(18.dp)

/** Deux pictogrammes propres au planning, dans la grammaire de `SportIcons` (grille 24, trait 1,8, bouts ronds). */
private object PlanningIcons {
    val Add: ImageVector by lazy { stroked("planning-add") { moveTo(12f, 5f); lineTo(12f, 19f); moveTo(5f, 12f); lineTo(19f, 12f) } }
    val Check: ImageVector by lazy { stroked("planning-check") { moveTo(5f, 12.5f); lineTo(10f, 17.5f); lineTo(19f, 7.5f) } }

    private fun stroked(name: String, block: androidx.compose.ui.graphics.vector.PathBuilder.() -> Unit): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = null, stroke = SolidColor(Color.Black), strokeLineWidth = 1.8f, strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round, pathBuilder = block)
        }.build()
}

/**
 * L'agenda : « Ajouter un cours ou une activité » en tête, puis les jours, la ligne repliée des séances non placées et
 * les cours suspendus. [prototypeFr] (prototype seulement) dit ce qui n'est pas encore raccordé. [openDone] nul : une
 * ligne « Fait » ne s'ouvre pas. §A.7 : « Pour vos objectifs » entre les jours et les séances non placées ([onGoal]
 * ouvre la feuille d'un objectif, [onChooseGoals] le choix des objectifs du Coach) ; chaque nouvelle valeur de
 * [revealUnplaced] déplie les séances non placées et les amène à l'écran (« Voir les séances non placées »).
 */
@Composable
internal fun Planning2027(
    scene: PlanningScene,
    onAdd: () -> Unit,
    onRow: (PlanningRow) -> Unit,
    onRestore: (PlannedRow) -> Unit,
    onResume: (SuspendedLine) -> Unit,
    modifier: Modifier = Modifier,
    openDone: ((DoneRow) -> Unit)? = null,
    prototypeFr: String? = null,
    onGoal: (GoalLine) -> Unit = {},
    onChooseGoals: () -> Unit = {},
    revealUnplaced: Int = 0,
    /** « Temps disponible pour mes séances » (L-CL-27) ; null tant que le réglage n'est pas raccordé. */
    budget: BudgetSection? = null,
    onEditBudget: () -> Unit = {},
) {
    var open by rememberSaveable { mutableStateOf(listOf<String>()) }
    var unplacedOpen by rememberSaveable { mutableStateOf(false) }
    val unplacedView = remember { BringIntoViewRequester() }
    LaunchedEffect(revealUnplaced) {
        if (revealUnplaced > 0) {
            unplacedOpen = true
            withFrameNanos { }
            unplacedView.bringIntoView()
        }
    }
    Column(modifier.fillMaxWidth().testTag("planning"), verticalArrangement = Arrangement.spacedBy(Spacing.pageGap)) {
        prototypeFr?.let {
            Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.tertiaryContainer, modifier = Modifier.fillMaxWidth().testTag("planning-prototype")) {
                Text(it, Modifier.padding(horizontal = 12.dp, vertical = 8.dp), style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onTertiaryContainer)
            }
        }
        FilledTonalButton(onAdd, Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("planning-add")) {
            Icon(PlanningIcons.Add, null, Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(scene.addFr, style = MaterialTheme.typography.labelLarge)
        }
        scene.emptyFr?.let {
            Text(it, Modifier.testTag("planning-empty"), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (scene.days.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(22.dp)) {
            scene.days.forEach { day ->
                Column(Modifier.fillMaxWidth().testTag("planning-day-${day.date}"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(day.titleFr, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                        color = if (day.isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                    day.emptyFr?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    day.rows.forEach { row ->
                        PlanningRow2027(row, expanded = row.key in open,
                            onClick = when (row) { is DoneRow -> openDone?.let { f -> { f(row) } }; else -> { { onRow(row) } } },
                            onWhy = { open = if (row.key in open) open - row.key else open + row.key },
                            onRestore = { if (row is PlannedRow) onRestore(row) })
                    }
                }
            }
        }
        scene.goals?.let { GoalsBand2027(it, onGoal, onChooseGoals) }
        budget?.let { BudgetSection2027(it, onEditBudget) }
        scene.unplaced?.let { u -> UnplacedLine2027(u, unplacedOpen, Modifier.bringIntoViewRequester(unplacedView)) { unplacedOpen = !unplacedOpen } }
        if (scene.suspended.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(Spacing.headingGap)) {
            SectionHeader("Cours suspendus")
            scene.suspended.forEach { s ->
                LabelAndTrailing(Modifier.fillMaxWidth().testTag("planning-suspended-${s.engagementId}"), label = {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(s.titleFr, style = MaterialTheme.typography.titleMedium)
                        Text(s.detailFr, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }) {
                    TextButton({ onResume(s) }, Modifier.heightIn(min = 48.dp).testTag("planning-resume-${s.engagementId}")) { Text(s.actionFr) }
                }
            }
        }
    }
}

/**
 * Une ligne de l'agenda, aux trois apparences : Prévu (contour, sans fond), Proposé (contour pointillé), Fait (fond
 * plein, coche). Un cours annulé reste là, barré, avec « Rétablir ». [compact] (section « Cette semaine ») : l'heure et
 * le nom sur une ligne, la nature dessous, sans action secondaire.
 */
@Composable
internal fun PlanningRow2027(
    row: PlanningRow,
    expanded: Boolean = false,
    onClick: (() -> Unit)?,
    onWhy: () -> Unit = {},
    onRestore: () -> Unit = {},
    compact: Boolean = false,
) {
    val c = MaterialTheme.colorScheme
    val cancelled = row is PlannedRow && row.state == PlannedState.CANCELLED
    val shaped = Modifier.fillMaxWidth().clip(RowShape).let { m ->
        when (row) {
            is DoneRow -> m.background(c.secondaryContainer)
            is ProposedRow -> m.dashedOutline(c.primary, 18.dp)
            is PlannedRow -> m.border(1.dp, if (cancelled) c.outlineVariant else c.outline, RowShape)
        }
    }
    val clickable = if (onClick != null) shaped.clickable(role = Role.Button, onClickLabel = when (row) {
        is PlannedRow -> "Ouvrir le cours"; is ProposedRow -> "Ouvrir la séance"; is DoneRow -> "Ouvrir l'activité"
    }, onClick = onClick) else shaped
    val ink = if (row is DoneRow) c.onSecondaryContainer else c.onSurface
    val quiet = if (row is DoneRow) c.onSecondaryContainer else c.onSurfaceVariant
    val strike = if (cancelled) TextDecoration.LineThrough else null
    Column(clickable.semantics { if (cancelled) stateDescription = PlanningAgenda.CANCELLED }
        .padding(horizontal = 16.dp, vertical = if (compact) 10.dp else 12.dp).testTag("planning-row-${row.key}"),
        verticalArrangement = Arrangement.spacedBy(2.dp)) {
        if (compact) {
            Text("${row.timeFr} · ${row.titleFr}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold,
                color = if (cancelled) quiet else ink, textDecoration = strike)
        } else {
            Text(row.timeFr, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = if (cancelled) quiet else ink,
                textDecoration = strike)
            Text(row.titleFr, style = MaterialTheme.typography.titleMedium, color = if (cancelled) quiet else ink, textDecoration = strike,
                modifier = Modifier.testTag("planning-title-${row.key}"))
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (row is DoneRow) Icon(PlanningIcons.Check, null, Modifier.size(16.dp), c.onSecondaryContainer)
            val nature = if (row is ProposedRow && !compact) "${row.natureFr} · ${row.detailFr}" else row.natureFr
            Text(nature, style = MaterialTheme.typography.bodySmall, color = if (row is ProposedRow) c.primary else quiet,
                modifier = Modifier.testTag("planning-nature-${row.key}"))
        }
        if (!compact && row is ProposedRow) row.servesFr?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, modifier = Modifier.testTag("planning-serves-${row.key}"))
        }
        if (!compact && row is PlannedRow) row.zoneFr?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = quiet) }
        if (!compact && row is PlannedRow) row.detailFr?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = c.onSurface, modifier = Modifier.testTag("planning-detail-${row.key}"))
        }
        if (!compact && row is ProposedRow) row.budgetFr?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, modifier = Modifier.testTag("planning-budget-${row.key}"))
        }
        if (!compact && row is PlannedRow) row.restoreFr?.let {
            TextButton(onRestore, Modifier.heightIn(min = 48.dp).testTag("planning-restore-${row.key}"), contentPadding = PaddingValues(horizontal = 0.dp)) {
                Text(it, style = MaterialTheme.typography.labelLarge)
            }
        }
        if (!compact && row is ProposedRow) {
            TextButton(onWhy, Modifier.heightIn(min = 48.dp).semantics { stateDescription = if (expanded) "déplié" else "replié" }
                .testTag("planning-why-${row.key}"), contentPadding = PaddingValues(horizontal = 0.dp)) {
                Text(row.whyFr, style = MaterialTheme.typography.labelLarge)
            }
            if (expanded) Text(row.reasonFr, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("planning-reason-${row.key}"))
        }
    }
}

/** Contour pointillé d'une séance proposée : on la distingue d'un cours sans lire son mot. */
private fun Modifier.dashedOutline(color: Color, radius: Dp) = drawBehind {
    val w = 1.5.dp.toPx()
    drawRoundRect(color, topLeft = Offset(w / 2, w / 2), size = Size(size.width - w, size.height - w), cornerRadius = CornerRadius(radius.toPx() - w / 2),
        style = Stroke(w, pathEffect = PathEffect.dashPathEffect(floatArrayOf(7.dp.toPx(), 5.dp.toPx()))))
}

/** « 1 séance non placée · Pourquoi ? », repliée ; dépliée, chaque raison. Jamais d'écart silencieux. */
@Composable
private fun UnplacedLine2027(u: UnplacedLine, open: Boolean, modifier: Modifier = Modifier, toggle: () -> Unit) {
    Column(modifier.fillMaxWidth().testTag("planning-unplaced"), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Surface(onClick = toggle, shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .45f),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).semantics { stateDescription = if (open) "déplié" else "replié" }.testTag("planning-unplaced-toggle")) {
            Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${u.countFr} · ${u.whyFr}", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                Icon(SportIcons.ChevronDown, null, Modifier.size(18.dp), MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (open) u.reasonsFr.forEachIndexed { i, r ->
            Text(r, Modifier.padding(horizontal = 16.dp).testTag("planning-unplaced-reason-$i"), style = MaterialTheme.typography.bodyMedium)
        }
        // Les phrases du Coach, telles quelles, sous les causes typées (PR #127) : un détail, jamais la cause.
        if (open && u.detailFr.isNotEmpty()) {
            Text(u.detailTitleFr, Modifier.padding(horizontal = 16.dp).padding(top = 4.dp), style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            u.detailFr.forEachIndexed { i, r ->
                Text(r, Modifier.padding(horizontal = 16.dp).testTag("planning-unplaced-detail-$i"), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/**
 * « Pour vos objectifs » (§A.7) : les objectifs que le Coach sert, groupés par programme dans l'ordre du programme, et
 * pour chacun ce que l'agenda en fait (« 1 séance proposée utile », « Aucune séance proposée utile sur 14 jours »).
 * Une ligne touchée ouvre la feuille de l'objectif ; « Choisir les objectifs du Coach » mène au choix existant.
 */
@Composable
internal fun GoalsBand2027(band: GoalsBand, onGoal: (GoalLine) -> Unit, onChoose: () -> Unit, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    Column(modifier.fillMaxWidth().testTag("planning-goals"), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(band.titleFr, Modifier.fillMaxWidth().semantics { heading() }, style = MaterialTheme.typography.titleMedium)
            band.subtitleFr?.let { Text(it, Modifier.testTag("planning-goals-subtitle"), style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant) }
        }
        band.emptyFr?.let { Text(it, Modifier.testTag("planning-goals-empty"), style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant) }
        band.groups.forEachIndexed { i, g ->
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                g.titleFr?.let { Text(it, Modifier.testTag("planning-goals-group-$i"), style = MaterialTheme.typography.labelLarge, color = c.onSurfaceVariant) }
                g.goals.forEach { line ->
                    Surface(onClick = { onGoal(line) }, shape = RoundedCornerShape(14.dp), color = c.surfaceVariant.copy(alpha = .45f),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("planning-goal-${line.goalId}")) {
                        Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(line.titleFr, style = MaterialTheme.typography.titleSmall)
                                line.detailFr?.let {
                                    Text(it, Modifier.testTag("planning-goal-detail-${line.goalId}"), style = MaterialTheme.typography.bodySmall,
                                        color = if (line.served == 0) c.onSurfaceVariant else c.primary)
                                }
                            }
                            Icon(SportIcons.ChevronForward, null, Modifier.size(18.dp), c.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        TextButton(onChoose, Modifier.heightIn(min = 48.dp).testTag("planning-goals-choose"), contentPadding = PaddingValues(horizontal = 0.dp)) {
            Text(band.chooseFr, style = MaterialTheme.typography.labelLarge)
        }
    }
}

/**
 * La feuille d'un objectif (§A.7) : son programme, ses séances proposées utiles (touchées : leur feuille), ou la phrase
 * qui dit qu'il n'en a pas et le chemin vers les raisons du moteur ; « Voir l'objectif », « Choisir les objectifs du
 * Coach ». Aucune priorité n'est dite : le planificateur n'en applique pas.
 */
@Composable
internal fun GoalSheet2027(
    sheet: GoalSheet,
    onProposal: (ProposedRow) -> Unit,
    onSeeUnplaced: () -> Unit,
    onOpenGoal: () -> Unit,
    onChoose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = MaterialTheme.colorScheme
    Column(modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp).testTag("planning-goal-sheet"),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Overline(sheet.overlineFr)
            FitText(sheet.titleFr, MaterialTheme.typography.headlineSmall, Modifier.semantics { heading() }, fontWeight = FontWeight.SemiBold)
            sheet.programFr?.let { Text(it, Modifier.testTag("planning-goal-sheet-program"), style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant) }
        }
        sheet.proposals.forEachIndexed { i, s ->
            Column(Modifier.testTag("planning-goal-session-$i"), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(s.dayFr, style = MaterialTheme.typography.labelLarge, color = c.onSurfaceVariant)
                PlanningRow2027(s.row, onClick = { onProposal(s.row) }, compact = true)
            }
        }
        sheet.noneFr?.let { Text(it, Modifier.testTag("planning-goal-sheet-none"), style = MaterialTheme.typography.bodyMedium) }
        sheet.whyFr?.let { Text(it, Modifier.testTag("planning-goal-sheet-why"), style = MaterialTheme.typography.bodyMedium) }
        sheet.skippedFr.forEachIndexed { i, t ->
            Text(t, Modifier.testTag("planning-goal-sheet-skipped-$i"), style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
        }
        sheet.seeUnplacedFr?.let {
            OutlinedButton(onSeeUnplaced, Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("planning-goal-sheet-unplaced")) { Text(it) }
        }
        OutlinedButton(onOpenGoal, Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("planning-goal-sheet-open")) { Text(sheet.openGoalFr) }
        TextButton(onChoose, Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("planning-goal-sheet-choose")) { Text(sheet.chooseFr) }
        Text(sheet.noteFr, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
    }
}

/**
 * « Cette semaine » (première section d'Entraînement) : aujourd'hui et les deux jours suivants, en lignes compactes, et
 * « Voir le planning ». Les mêmes trois apparences que l'agenda.
 */
@Composable
internal fun PlanningWeek2027(week: PlanningWeek, onOpen: () -> Unit, onRow: (PlanningRow) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().testTag("planning-week"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionHeader(week.titleFr, trailing = {
            TextButton(onOpen, Modifier.heightIn(min = 48.dp).testTag("planning-week-open")) { Text(week.openFr) }
        })
        week.emptyFr?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        week.days.forEach { d ->
            Column(Modifier.fillMaxWidth().testTag("planning-week-day-${d.date}"), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Overline(d.titleFr)
                d.emptyFr?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                d.rows.forEach { r -> PlanningRow2027(r, onClick = if (r is DoneRow) null else ({ onRow(r) }), compact = true) }
            }
        }
    }
}

/** La ligne d'Aujourd'hui quand un cours a lieu le jour même (« Ce soir : Judo · 18:30 – 20:00 »). */
@Composable
internal fun PlanningTodayLine2027(textFr: String, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    Surface(onClick = onOpen, shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .45f),
        modifier = modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("planning-today-line")) {
        Text(textFr, Modifier.padding(horizontal = 16.dp, vertical = 12.dp), style = MaterialTheme.typography.bodyLarge)
    }
}

/**
 * La feuille d'un cours : « Ce jour-là seulement » (annuler, déplacer, ou rétablir) puis « Tous les cours » (modifier,
 * suspendre, arrêter). « Arrêter ce cours » se confirme dans la feuille même.
 */
@Composable
internal fun CourseSheet2027(sheet: CourseSheet, onAction: (CourseAction) -> Unit, modifier: Modifier = Modifier) {
    var confirmEnd by remember(sheet.engagementId) { mutableStateOf(false) }
    Column(modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp).testTag("planning-course-sheet"),
        verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            FitText(sheet.titleFr, MaterialTheme.typography.headlineSmall, Modifier.semantics { heading() }, fontWeight = FontWeight.SemiBold)
            Text(sheet.subtitleFr, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            sheet.stateFr?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.tertiary) }
        }
        if (confirmEnd) Column(Modifier.testTag("planning-end-confirmation"), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(sheet.endConfirmTitleFr, style = MaterialTheme.typography.titleMedium)
            Text(sheet.endConfirmFr, style = MaterialTheme.typography.bodyMedium)
            Button({ onAction(CourseAction.END) }, Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("planning-end-confirm"),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error, contentColor = MaterialTheme.colorScheme.onError)) {
                Text("Arrêter ce cours")
            }
            OutlinedButton({ confirmEnd = false }, Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("planning-end-keep")) { Text("Garder ce cours") }
        } else {
            SheetGroup(sheet.dayGroupFr, sheet.dayActions, onAction)
            SheetGroup(sheet.allGroupFr, sheet.allActions) { a -> if (a == CourseAction.END) confirmEnd = true else onAction(a) }
        }
    }
}

@Composable
private fun SheetGroup(titleFr: String, actions: List<SheetAction>, onAction: (CourseAction) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Overline(titleFr)
        actions.forEach { a ->
            Surface(onClick = { onAction(a.action) }, shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .45f),
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("planning-action-${a.action.name.lowercase()}")) {
                Box(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), contentAlignment = Alignment.CenterStart) {
                    Text(a.labelFr, style = MaterialTheme.typography.bodyLarge,
                        color = if (a.action == CourseAction.END) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                }
            }
        }
    }
}

/** La feuille d'une séance proposée : sa raison, « Voir la séance », « Commencer » le jour même ; elle suit les cours. */
@Composable
internal fun ProposalSheet2027(sheet: ProposalSheet, onView: () -> Unit, onStart: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp).testTag("planning-proposal-sheet"),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Overline(PlanningAgenda.PROPOSED)
            FitText(sheet.titleFr, MaterialTheme.typography.headlineSmall, Modifier.semantics { heading() }, fontWeight = FontWeight.SemiBold)
            Text(sheet.subtitleFr, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(sheet.detailFr, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (sheet.servesFr != null || sheet.programFr != null) Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            sheet.servesFr?.let { Text(it, Modifier.testTag("planning-proposal-serves"), style = MaterialTheme.typography.titleSmall) }
            sheet.programFr?.let {
                Text(it, Modifier.testTag("planning-proposal-program"), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        sheet.budgetFr?.let { Text(it, Modifier.testTag("planning-proposal-budget"), style = MaterialTheme.typography.bodyMedium) }
        Text(sheet.reasonFr, style = MaterialTheme.typography.bodyMedium)
        sheet.startFr?.let { Button(onStart, Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("planning-proposal-start")) { Text(it) } }
        OutlinedButton(onView, Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("planning-proposal-view")) { Text(sheet.viewFr) }
        Text(sheet.noteFr, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * La feuille d'ajout (et de modification) : Nom, Sport, « Chaque semaine » / « Une seule fois », jours ou date, heure,
 * durée, « Jusqu'au ». [check] nul tant que la personne n'a pas validé : on ne crie pas avant le premier essai.
 * [editing] : un seul jour (un cours modifié garde son jour ; un second jour s'ajoute).
 */
@Composable
internal fun EngagementForm2027(
    titleFr: String,
    draft: EngagementDraft,
    onDraft: (EngagementDraft) -> Unit,
    check: DraftCheck?,
    submitFr: String,
    onSubmit: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    editing: Boolean = false,
) {
    Column(modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp).testTag("planning-form"), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        FitText(titleFr, MaterialTheme.typography.headlineSmall, Modifier.semantics { heading() }, fontWeight = FontWeight.SemiBold)
        PlanningField("Nom", draft.name, { onDraft(draft.copy(name = it)) }, check?.get(DraftField.NAME), "planning-form-name", placeholder = "Judo, natation club…")
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Overline("Sport")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                PlanningForm.sports.forEach { s ->
                    FilterChip(draft.sport == s.id, { onDraft(draft.copy(sport = if (draft.sport == s.id) null else s.id)) }, { Text(s.labelFr) },
                        Modifier.testTag("planning-form-sport-${s.id}"))
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Overline("Quand")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                FilterChip(draft.weekly, { onDraft(draft.copy(weekly = true)) }, { Text("Chaque semaine") }, Modifier.testTag("planning-form-weekly"))
                FilterChip(!draft.weekly, { onDraft(draft.copy(weekly = false)) }, { Text("Une seule fois") }, Modifier.testTag("planning-form-once"))
            }
            if (draft.weekly) {
                // Les sept jours sur une ligne, à parts égales ; texte agrandi : ils passent à la ligne plutôt que de rétrécir.
                val dayChip: @Composable (DayChip, Modifier, Boolean) -> Unit = { d, m, fill ->
                    val on = d.iso in draft.days
                    FilterChip(on, {
                        onDraft(draft.copy(days = if (editing) setOf(d.iso) else if (on) draft.days - d.iso else draft.days + d.iso))
                    }, { Text(d.letterFr, if (fill) Modifier.fillMaxWidth() else Modifier, textAlign = TextAlign.Center) },
                        m.semantics { contentDescription = d.nameFr }.testTag("planning-form-day-${d.iso}"))
                }
                if (largeText()) FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    PlanningForm.weekdays.forEach { dayChip(it, Modifier, false) }
                } else Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    PlanningForm.weekdays.forEach { dayChip(it, Modifier.weight(1f), true) }
                }
                check?.get(DraftField.DAYS)?.let { FieldError(it, "planning-form-error-days") }
            } else {
                PlanningField("Date", draft.dateText, { onDraft(draft.copy(dateText = it)) }, check?.get(DraftField.DATE), "planning-form-date", placeholder = "22/10")
            }
        }
        PlanningField("Heure de début", draft.timeText, { onDraft(draft.copy(timeText = it)) }, check?.get(DraftField.TIME), "planning-form-time", placeholder = "18:30")
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Overline("Durée")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                PlanningForm.durations.forEach { m ->
                    FilterChip(!draft.customMinutes && draft.minutes == m, { onDraft(draft.copy(minutes = m, customMinutes = false)) },
                        { Text(PlanningWords.duration(m)) }, Modifier.testTag("planning-form-minutes-$m"))
                }
                FilterChip(draft.customMinutes, { onDraft(draft.copy(customMinutes = true, minutes = null)) }, { Text("Autre") },
                    Modifier.testTag("planning-form-minutes-other"))
            }
            if (draft.customMinutes) PlanningField("Durée en minutes", draft.customMinutesText, { onDraft(draft.copy(customMinutesText = it)) },
                check?.get(DraftField.MINUTES), "planning-form-custom-minutes", placeholder = "75")
            else check?.get(DraftField.MINUTES)?.let { FieldError(it, "planning-form-error-minutes") }
        }
        PlanningField("Jusqu'au (facultatif)", draft.untilText, { onDraft(draft.copy(untilText = it)) }, check?.get(DraftField.UNTIL), "planning-form-until", placeholder = "30/06/2027")
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Button(onSubmit, Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("planning-form-submit")) { Text(submitFr) }
            TextButton(onClose, Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("planning-form-close")) { Text("Fermer") }
        }
    }
}

/** « Déplacer ce jour-là » : la date et l'heure du nouveau moment, préremplies avec le moment prévu. */
@Composable
internal fun MoveForm2027(
    titleFr: String,
    subtitleFr: String,
    draft: MoveDraft,
    onDraft: (MoveDraft) -> Unit,
    check: DraftCheck?,
    onSubmit: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp).testTag("planning-move"), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            FitText(titleFr, MaterialTheme.typography.headlineSmall, Modifier.semantics { heading() }, fontWeight = FontWeight.SemiBold)
            Text(subtitleFr, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        PlanningField("Nouvelle date", draft.dateText, { onDraft(draft.copy(dateText = it)) }, check?.get(DraftField.DATE), "planning-move-date", placeholder = "22/10")
        PlanningField("Nouvelle heure", draft.timeText, { onDraft(draft.copy(timeText = it)) }, check?.get(DraftField.TIME), "planning-move-time", placeholder = "18:30")
        Text("Les autres cours ne changent pas.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Button(onSubmit, Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("planning-move-submit")) { Text("Déplacer") }
            TextButton(onClose, Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Fermer") }
        }
    }
}

@Composable
private fun PlanningField(label: String, value: String, onValue: (String) -> Unit, error: String?, tag: String, placeholder: String? = null) {
    OutlinedTextField(value, onValue, Modifier.fillMaxWidth().testTag(tag), label = { Text(label) },
        placeholder = placeholder?.let { { Text(it) } }, singleLine = true, isError = error != null,
        supportingText = error?.let { { Text(it, Modifier.testTag("$tag-error")) } })
}

@Composable
private fun FieldError(text: String, tag: String) =
    Text(text, Modifier.testTag(tag), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)

/** Ce que l'hôte du prototype a ouvert par-dessus l'agenda. */
private sealed interface PlanningOverlay {
    data class Course(val key: String) : PlanningOverlay
    data class Proposal(val key: String) : PlanningOverlay
    data object Add : PlanningOverlay
    data class Edit(val engagementId: String) : PlanningOverlay
    data class Move(val key: String) : PlanningOverlay
    data class Goal(val goalId: String) : PlanningOverlay
    data object Budget : PlanningOverlay
}

/**
 * Hôte du PROTOTYPE : l'agenda complet, ses feuilles et ses reçus, avec les écritures appliquées EN MÉMOIRE
 * (`PlanningPrototype.reduce`) et sans recalcul des séances du Coach — ce que [prototype] dit à l'écran. En produit,
 * l'hôte Codex garde la même composition et remplace `write` par : journal, `SportPlanner.plan`, nouvel
 * `PlanningInput2027`, reçu avec les propositions avant / après. [newId] fournit les identifiants neufs. §A.7 :
 * [onOpenGoal] mène à la fiche existante de l'objectif, [onChooseGoals] au choix des objectifs du Coach.
 */
@Composable
internal fun Planning2027Prototype(
    initial: PlanningInput2027,
    newId: () -> String,
    prototype: Boolean = true,
    onViewSession: (String?) -> Unit = {},
    onStartSession: (String?) -> Unit = {},
    onWrite: (PlanningIntent) -> Unit = {},
    onOpenGoal: (String) -> Unit = {},
    onChooseGoals: () -> Unit = {},
    /** L'intention d'enregistrement du temps disponible, après confirmation (Codex écrit `Settings.weeklyMinutes`). */
    onBudget: (WeeklyBudgetIntent.Save) -> Unit = {},
) {
    var input by remember { mutableStateOf(initial) }
    var budgetReceipt by remember { mutableStateOf<Pair<String, WeeklyBudgetIntent.Save>?>(null) }
    var revealUnplaced by remember { mutableIntStateOf(0) }
    var before by remember { mutableStateOf<PlanningInput2027?>(null) }
    var receipt by remember { mutableStateOf<PlanningReceipt?>(null) }
    var receiptKey by remember { mutableIntStateOf(0) }
    var overlay by remember { mutableStateOf<PlanningOverlay?>(null) }
    var draft by remember { mutableStateOf(EngagementDraft()) }
    var move by remember { mutableStateOf(MoveDraft("", "")) }
    var attempted by remember { mutableStateOf(false) }
    val scene = remember(input) { PlanningAgenda.scene(input) }
    val today: LocalDate = remember(input.nowAt, input.zoneId) { Instant.ofEpochMilli(input.nowAt).atZone(ZoneId.of(input.zoneId)).toLocalDate() }
    val rows = scene.days.flatMap { it.rows }

    fun write(intent: PlanningIntent) {
        budgetReceipt = null
        receipt = PlanningReceipts.of(intent, input.engagements, input.zoneId)
        before = input
        input = PlanningPrototype.reduce(input, intent)
        receiptKey++
        overlay = null
        onWrite(intent)
    }
    fun undo() {
        val last = receipt?.undo ?: return
        before?.let { input = it }
        before = null
        receipt = PlanningReceipts.of(last, input.engagements, input.zoneId)
        receiptKey++
        onWrite(last)
    }
    fun saveBudget(intent: WeeklyBudgetIntent.Save) {
        val previous = input.weeklyBudget ?: WeeklyBudget2027()
        budgetReceipt = WeeklyBudgets.receipt(previous, intent.budget, input.zoneId)
        input = input.copy(weeklyBudget = intent.budget)
        receiptKey++
        overlay = null
        onBudget(intent)
    }
    fun openForm(d: EngagementDraft, o: PlanningOverlay) { draft = d; attempted = false; overlay = o }

    Box(Modifier.fillMaxSize()) {
        Page(scene.titleFr, scene.subtitleFr) {
            Planning2027(scene,
                onAdd = { openForm(EngagementDraft(), PlanningOverlay.Add) },
                onRow = { row -> overlay = when (row) { is PlannedRow -> PlanningOverlay.Course(row.key); is ProposedRow -> PlanningOverlay.Proposal(row.key); is DoneRow -> null } },
                onRestore = { row -> write(PlanningIntent.RestoreOn(row.engagementId, row.occurrenceDay)) },
                onResume = { s -> write(PlanningIntent.Resume(s.engagementId)) },
                prototypeFr = if (prototype) PLANNING_PROTOTYPE_FR else null,
                onGoal = { overlay = PlanningOverlay.Goal(it.goalId) },
                onChooseGoals = onChooseGoals,
                revealUnplaced = revealUnplaced,
                budget = input.weeklyBudget?.let(WeeklyBudgets::section),
                onEditBudget = { overlay = PlanningOverlay.Budget })
            // La place du reçu, pour que la dernière ligne ne passe pas dessous.
            if (receipt != null) Spacer(Modifier.height(80.dp))
        }
        budgetReceipt?.let { (text, undo) ->
            Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surface, shadowElevation = 6.dp,
                modifier = Modifier.align(Alignment.BottomCenter).padding(horizontal = Spacing.pageMargin, vertical = 12.dp).widthIn(max = 720.dp)) {
                Receipt2027(text, undo = { input = input.copy(weeklyBudget = undo.budget); budgetReceipt = null; onBudget(undo) }, key = receiptKey, tag = "budget-receipt")
            }
        }
        receipt?.takeIf { budgetReceipt == null }?.let { r ->
            Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surface, shadowElevation = 6.dp,
                modifier = Modifier.align(Alignment.BottomCenter).padding(horizontal = Spacing.pageMargin, vertical = 12.dp).widthIn(max = 720.dp)) {
                Receipt2027(r.textFr, undo = r.undo?.let { { undo() } }, key = receiptKey, tag = "planning-receipt")
            }
        }
    }

    val content: (@Composable () -> Unit)? = when (val o = overlay) {
        is PlanningOverlay.Course -> rows.filterIsInstance<PlannedRow>().firstOrNull { it.key == o.key }?.let { row ->
            {
                CourseSheet2027(PlanningAgenda.courseSheet(row, input), onAction = { action ->
                    when (action) {
                        CourseAction.MOVE_DAY -> { move = PlanningForm.moveDraftOf(row, input.zoneId); attempted = false; overlay = PlanningOverlay.Move(row.key) }
                        CourseAction.EDIT -> input.engagements.firstOrNull { it.id == row.engagementId }?.let { e ->
                            openForm(PlanningForm.draftOf(e, today), PlanningOverlay.Edit(e.id))
                        }
                        else -> PlanningAgenda.intentFor(row, action, newId)?.let(::write)
                    }
                })
            }
        }
        is PlanningOverlay.Proposal -> rows.filterIsInstance<ProposedRow>().firstOrNull { it.key == o.key }?.let { row ->
            {
                ProposalSheet2027(PlanningAgenda.proposalSheet(row, input),
                    onView = { overlay = null; onViewSession(row.planId) }, onStart = { overlay = null; onStartSession(row.planId) })
            }
        }
        PlanningOverlay.Add -> {
            {
                EngagementForm2027(PlanningForm.TITLE_ADD, draft, { draft = it }, if (attempted) PlanningForm.check(draft, today) else null,
                    "Ajouter au planning", onSubmit = {
                        attempted = true
                        PlanningForm.toAdd(draft, input.zoneId, today, newId)?.let(::write)
                    }, onClose = { overlay = null })
            }
        }
        is PlanningOverlay.Edit -> input.engagements.firstOrNull { it.id == o.engagementId }?.let { e ->
            {
                EngagementForm2027(PlanningForm.TITLE_EDIT, draft, { draft = it }, if (attempted) PlanningForm.check(draft, today, editing = true) else null,
                    "Enregistrer", onSubmit = {
                        attempted = true
                        PlanningForm.toEdit(draft, e, today)?.let(::write)
                    }, onClose = { overlay = null }, editing = true)
            }
        }
        is PlanningOverlay.Move -> rows.filterIsInstance<PlannedRow>().firstOrNull { it.key == o.key }?.let { row ->
            {
                val date = Instant.ofEpochMilli(row.startAt).atZone(ZoneId.of(input.zoneId)).toLocalDate()
                MoveForm2027("Déplacer ${row.titleFr} ce jour-là", "Prévu ${PlanningWords.shortDate(date)} · ${row.timeFr}", move, { move = it },
                    if (attempted) PlanningForm.checkMove(move, today) else null, onSubmit = {
                        attempted = true
                        PlanningForm.toMove(move, row, input.engagements.firstOrNull { it.id == row.engagementId }, today, newId)?.let(::write)
                    }, onClose = { overlay = null })
            }
        }
        is PlanningOverlay.Goal -> PlanningGoals.sheet(o.goalId, scene, input)?.let { sheet ->
            {
                GoalSheet2027(sheet,
                    onProposal = { row -> overlay = PlanningOverlay.Proposal(row.key) },
                    onSeeUnplaced = { overlay = null; revealUnplaced++ },
                    onOpenGoal = { overlay = null; onOpenGoal(sheet.goalId) },
                    onChoose = { overlay = null; onChooseGoals() })
            }
        }
        PlanningOverlay.Budget -> input.weeklyBudget?.let { saved ->
            { WeeklyBudgetSheet2027(saved, onSave = ::saveBudget, onCancel = { overlay = null }) }
        }
        null -> null
    }
    if (content != null) ModalBottomSheet(onDismissRequest = { overlay = null }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.verticalScroll(rememberScrollState())) { content() }
    }
}
