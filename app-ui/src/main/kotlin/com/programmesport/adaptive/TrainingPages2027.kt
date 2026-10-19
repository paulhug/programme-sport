@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.programmesport.adaptive

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.programmesport.Equipment
import com.programmesport.experience.training.*

/**
 * La séance prévue, avant le démarrage volontaire : la prescription entière, bloc par bloc, et une
 * frise proportionnelle à la durée estimée de chaque bloc. Rien n'est lancé sans l'appui sur
 * « Commencer ».
 */
@Composable
internal fun TrainingPreview2027(
    scene: PlanPreviewScene,
    busy: Boolean,
    error: String?,
    onStart: () -> Unit,
    onDismiss: () -> Unit,
    openExercise: (String) -> Unit,
    route: (() -> Unit)? = null,
    /** Comprendre la séance (famille 12) : fermé par défaut, ouvert sur place. */
    guide: com.programmesport.experience.pedagogy.SessionGuideScene? = null,
    /** Séance enchaînée (D1, HYROX / multisport) : phases et transitions ; `null` = séance ordinaire, inchangée. */
    chain: com.programmesport.experience.training.ChainedPlan? = null,
) {
    var why by rememberSaveable(scene.planId) { mutableStateOf(false) }
    var understand by rememberSaveable(scene.planId) { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).testTag("training-preview")) {
        Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = Spacing.pageMargin, top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onDismiss, Modifier.testTag("training-preview-close")) { Text("Fermer") }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = Spacing.pageMargin),
            verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Overline(scene.overlineFr)
                FitText(scene.titleFr, MaterialTheme.typography.headlineMedium, Modifier.semantics { heading() }, fontWeight = FontWeight.Bold)
                Text("${scene.estimatedFr} · ${scene.stepsFr}", style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.testTag("training-preview-summary"))
            }
            // « À savoir » d'une séance de « Changer ma séance » : le même bloc que la carte de proposition (CV-SEANCE-8).
            scene.know?.let { KnowBlock(it, tag = "training-preview-know") }
            val score = remember(scene.planId, scene.blocks, chain) { com.programmesport.experience.training.SessionScores.of(scene.blocks, chain) }
            if (score != null) {
                SessionScore2027(score, tag = "training-preview-score")
                BlockLegend(scene.blocks)
            } else BlockFrieze(scene.blocks)
            scene.calibrationFr?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            if (scene.issuesFr.isNotEmpty()) Surface(color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().testTag("training-preview-issues")) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    scene.issuesFr.forEach { Text(it, color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodyMedium) }
                }
            }
            if (scene.reasonsFr.isNotEmpty()) {
                TextButton({ why = !why }, Modifier.testTag("training-preview-why")) { Text(if (why) "Masquer les raisons" else "Pourquoi cette séance ?") }
                if (why) scene.reasonsFr.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium) }
            }
            guide?.let { g ->
                TextButton({ understand = !understand }, Modifier.testTag("training-preview-understand")) {
                    Text(if (understand) "Refermer l'explication" else "Comprendre cette séance")
                }
                if (understand) SessionGuide2027(g)
            }
            scene.blocks.forEach { block ->
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.size(10.dp).clip(CircleShape).background(blockColor(block.block)))
                        Text(block.blockFr, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.semantics { heading() })
                        Text(block.minutesFr, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    block.steps.forEach { step ->
                        chain?.let { c -> c.phaseOf(step.id)?.takeIf { it.stepIds.first() == step.id }?.let { PhaseHeader(c, it) } }
                        PreviewStepCard(step, openExercise)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        Surface(tonalElevation = 3.dp, shadowElevation = 6.dp, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(horizontal = Spacing.pageMargin, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("plan-start-error")) }
                if (scene.run && route != null) OutlinedButton(route, Modifier.fillMaxWidth()) { Text("Préparer le parcours") }
                Button(onStart, enabled = !busy, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag("training-start")) {
                    Text("Commencer cette séance")
                }
            }
        }
    }
}

@Composable
private fun PreviewStepCard(step: PreviewStep, openExercise: (String) -> Unit) {
    Surface(shape = RoundedCornerShape(Spacing.panelCorner), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .45f),
        modifier = Modifier.fillMaxWidth().testTag("training-preview-step-${step.id}")) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${step.index}", style = SportType.overline, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(24.dp))
                LabelAndTrailing(Modifier.weight(1f), label = { Text(step.nameFr, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold) }) {
                    TextButton({ openExercise(step.exerciseId) }) { Text("Fiche") }
                }
            }
            step.preparesFr?.let { Text("Échauffement spécifique : prépare $it", style = MaterialTheme.typography.bodySmall) }
            val p = step.prescription
            Column(Modifier.semantics(mergeDescendants = true) { contentDescription = p.lineFr }, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(p.doseFr, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                p.loadLineFr?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                p.paceFr?.let { Text("Allure $it", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium) }
                p.tempo?.let { Text(it.textFr, style = MaterialTheme.typography.bodySmall) }
                p.rirFr?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                p.restFr?.let { Text("Repos $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            // Pourquoi cette dose : la cause dite par l'Experience et ce qui a changé ; une cause inconnue garde les mots du moteur.
            val why = step.whyFr
            if (why != null) Column(Modifier.semantics(mergeDescendants = true) { }.testTag("training-preview-why-${step.id}"), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(why, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                step.changeFr?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            } else step.adjustmentFr?.let { Text("Adapté : $it", style = MaterialTheme.typography.bodySmall) }
            if (step.instructionFr.isNotBlank()) Text(step.instructionFr, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            p.issues.forEach { Text(it.messageFr, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
        }
    }
}

/** Frise des blocs, à l'échelle de leur durée estimée (estimation dite dans le résumé). */
@Composable
private fun BlockFrieze(blocks: List<PreviewBlock>) {
    val colors = blocks.map { blockColor(it.block) }
    val description = blocks.joinToString(", ") { "${it.blockFr} ${it.minutesFr}" }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Canvas(Modifier.fillMaxWidth().height(14.dp).semantics { contentDescription = "Déroulé estimé : $description" }.testTag("training-preview-frieze")) {
            val gap = 3.dp.toPx()
            blocks.forEachIndexed { i, b ->
                val x = size.width * b.start
                val w = (size.width * (b.end - b.start) - gap).coerceAtLeast(2f)
                drawRoundRect(colors[i], Offset(x, 0f), Size(w, size.height), CornerRadius(7f))
            }
        }
        BlockLegend(blocks)
    }
}

/** Légende des blocs : couleur, nom, durée estimée. */
@Composable
private fun BlockLegend(blocks: List<PreviewBlock>) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        blocks.forEach { b ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(blockColor(b.block)))
                Text("${b.blockFr} ${b.minutesFr}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/**
 * Le bilan d'une séance, juste après ou depuis l'historique : prévu et réalisé côte à côte, écarts
 * dits en clair, changements en séance, corrections, chronologie. Une série se corrige ici
 * (identité, instant et convention conservés : seule la valeur change).
 */
@Composable
internal fun TrainingRecap2027(
    report: SessionReport,
    onClose: () -> Unit,
    openExercise: (String) -> Unit,
    /** Série corrigeable : son brouillon de correction, ou `null` (aucune correction possible). */
    correction: ((String) -> SetDraft?)? = null,
    send: (TrainingCommand) -> Unit = {},
    busy: Boolean = false,
    inventory: List<Equipment> = emptyList(),
    /** Fiche de l'activité enregistrée (ressenti, notes, sources), quand elle existe. */
    editActivity: (() -> Unit)? = null,
    /** Prise de repères (CV-TESTS-3) : « Préparer le test de tractions » ou « Refaire la prise de repères » ; `null` = la ligne seule. */
    openMarker: ((com.programmesport.experience.training.MarkerLine) -> Unit)? = null,
) {
    var timeline by rememberSaveable(report.sessionId) { mutableStateOf(false) }
    var editing by rememberSaveable(report.sessionId) { mutableStateOf<String?>(null) }
    Page("") {
        Column(Modifier.testTag("training-recap"), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Overline(report.dateFr)
            FitText(report.titleFr, MaterialTheme.typography.headlineMedium, Modifier.semantics { heading() }, fontWeight = FontWeight.Bold)
            Text(report.outcomeFr, style = MaterialTheme.typography.titleMedium, modifier = Modifier.testTag("training-recap-outcome"))
            Text(report.durationFr, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            // La durée de l'aperçu, à côté du temps réel : une seule estimation, de l'aperçu au bilan.
            if (report.plannedFr.isNotEmpty()) Text(report.plannedFr, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.testTag("training-recap-planned"))
        }
        // Ce que la prise de repères ouvre pour le test, ou pourquoi elle ne l'ouvre pas : juste sous l'issue de la séance.
        report.marker?.let { m ->
            Column(Modifier.fillMaxWidth().testTag("training-recap-marker"), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(m.textFr, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium,
                    color = if (m.retained) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.testTag("training-recap-marker-text"))
                openMarker?.let { open ->
                    TextButton({ open(m) }, Modifier.heightIn(min = 48.dp).testTag("training-recap-marker-action"),
                        contentPadding = PaddingValues(horizontal = 0.dp), shape = RoundedCornerShape(8.dp)) { Text(m.actionFr) }
                }
            }
        }
        // Texte agrandi : les deux chiffres passent l'un sous l'autre au lieu de s'écraser en colonne.
        FlowRow(horizontalArrangement = Arrangement.spacedBy(24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Metric("${report.totals.setsDone}", "séries sur ${report.totals.setsPlanned}")
            report.totals.loadVolumeKg?.let { Metric(com.programmesport.number(Math.round(it).toDouble()), "kg de volume calculé") }
        }
        report.totals.volumeNoteFr?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        report.lines.groupBy { it.blockFr }.forEach { (blockFr, lines) ->
            Text(blockFr, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.semantics { heading() })
            lines.forEach { line ->
                Surface(shape = RoundedCornerShape(Spacing.panelCorner), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .45f),
                    modifier = Modifier.fillMaxWidth().testTag("training-recap-line-${line.stepId}")) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        LabelAndTrailing(Modifier.fillMaxWidth(), label = {
                            Text(line.nameFr, style = MaterialTheme.typography.titleMedium, modifier = Modifier.clickable { openExercise(line.exerciseId) })
                        }) {
                            Text(line.statusFr, style = MaterialTheme.typography.labelLarge, color = when (line.status) {
                                LineStatus.COMPLETE -> MaterialTheme.colorScheme.primary
                                LineStatus.NOT_DONE, LineStatus.RETIRED -> MaterialTheme.colorScheme.onSurfaceVariant
                                else -> MaterialTheme.colorScheme.tertiary
                            })
                        }
                        Text("Prévu : ${line.plannedFr}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (line.addedLive) Text("Ajouté pendant la séance", style = MaterialTheme.typography.bodySmall)
                        line.preparesFr?.let { Text("Échauffement spécifique de $it", style = MaterialTheme.typography.bodySmall) }
                        line.sets.forEach { set ->
                            Column(Modifier.fillMaxWidth()) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text("Série ${set.ordinal} : ${set.actualFr}${if (set.corrected) " · corrigée" else ""}", style = MaterialTheme.typography.bodyMedium)
                                        set.deltaFr?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                                    }
                                    val resultId = set.resultId
                                    if (correction != null && editing != resultId && correction(resultId) != null)
                                        TextButton({ editing = resultId }, Modifier.testTag("training-correct-$resultId")) { Text("Corriger") }
                                }
                                if (editing == set.resultId) CorrectionEditor(correction?.invoke(set.resultId), busy, inventory, { editing = null }) {
                                    send(TrainingCommand.Correct(it)); editing = null
                                }
                            }
                        }
                    }
                }
            }
        }
        if (report.changesFr.isNotEmpty()) {
            SectionHeader("Changements en séance")
            report.changesFr.forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
        }
        if (report.correctionsFr.isNotEmpty()) {
            SectionHeader("Corrections")
            report.correctionsFr.forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
        }
        if (report.interruptionsFr.isNotEmpty()) {
            SectionHeader("Interruptions notées")
            report.interruptionsFr.forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
        }
        TextButton({ timeline = !timeline }, Modifier.testTag("training-recap-timeline-toggle")) { Text(if (timeline) "Masquer la chronologie" else "Chronologie") }
        if (timeline) report.timeline.forEach { Text("${it.timeFr} · ${it.textFr}", style = MaterialTheme.typography.bodySmall) }
        editActivity?.let { TextButton(it, Modifier.testTag("training-recap-activity")) { Text("Ressenti, notes et sources de l’activité") } }
        WideButton("Fermer", onClick = onClose)
    }
}

@Composable
internal fun CorrectionEditor(seed: SetDraft?, busy: Boolean, inventory: List<Equipment>, cancel: () -> Unit, save: (com.programmesport.SetResult) -> Unit) {
    var d by remember(seed) { mutableStateOf(seed) }
    val draft = d ?: return
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.testTag("training-correction")) {
        Text("La série garde son instant et sa convention ; seules les valeurs changent.", style = MaterialTheme.typography.bodySmall)
        draft.reps?.let { r -> CorrectionRow("Répétitions", "$r", { d = draft.stepReps(-1) }.takeIf { r > 1 }, { d = draft.stepReps(1) }, "training-correct-reps") }
        draft.seconds?.let { s -> CorrectionRow("Durée", com.programmesport.HumanDuration.seconds(s.toLong(), com.programmesport.HumanDuration.Precision.SECONDS),
            { d = draft.stepSeconds(-5) }.takeIf { s > 5 }, { d = draft.stepSeconds(5) }, "training-correct-seconds") }
        if (draft.loadAdjustable) {
            val down = LoadSteps.next(draft.load, inventory, false); val up = LoadSteps.next(draft.load, inventory, true)
            CorrectionRow("Charge", Prescriptions.loadFr(draft.load), down?.let { { d = draft.withLoad(it) } }, up?.let { { d = draft.withLoad(it) } }, "training-correct-load")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(cancel, Modifier.weight(1f)) { Text("Annuler") }
            Button({ draft.build("", 0L)?.let(save) }, Modifier.weight(1f).testTag("training-correct-save"),
                enabled = !busy && draft.isCorrection && draft.blockerFr == null && seed?.let { draft.sameValues(it) } != true) { Text("Enregistrer") }
        }
    }
}

@Composable
private fun CorrectionRow(label: String, value: String, minus: (() -> Unit)?, plus: (() -> Unit)?, tag: String) {
    Row(Modifier.fillMaxWidth().testTag(tag), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleMedium, modifier = Modifier.testTag("$tag-value"))
        }
        OutlinedButton({ minus?.invoke() }, enabled = minus != null, modifier = Modifier.testTag("$tag-minus")) { Text("−") }
        Spacer(Modifier.width(8.dp))
        OutlinedButton({ plus?.invoke() }, enabled = plus != null, modifier = Modifier.testTag("$tag-plus")) { Text("+") }
    }
}

/**
 * En tête d'une phase de séance enchaînée (D1) : la transition qui y mène (durée fondée avec sa base, ou dite inconnue),
 * puis la phase, sa position et **sa** métrique. Aucune durée inventée, aucune conversion entre disciplines.
 */
@Composable
private fun PhaseHeader(chain: com.programmesport.experience.training.ChainedPlan, phase: com.programmesport.experience.training.ChainedPhase) {
    val previous = chain.phases.firstOrNull { it.order == phase.order - 1 }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(top = 4.dp)) {
        previous?.let { chain.after(it.id) }?.let { t ->
            Text(com.programmesport.experience.training.ChainedPlans.transitionFr(chain, t), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.testTag("training-preview-transition-${phase.id}"))
        }
        Column(Modifier.semantics(mergeDescendants = true) { heading() }.testTag("training-preview-phase-${phase.id}"),
            verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Overline("Phase ${phase.order} sur ${chain.phases.size}")
            Text(phase.titleFr, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            phase.metricFr?.let { Text(it, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium) }
            phase.chainedNoteFr?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}
