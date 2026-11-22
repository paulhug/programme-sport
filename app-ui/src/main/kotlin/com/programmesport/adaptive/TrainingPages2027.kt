@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.programmesport.adaptive

import kotlin.math.roundToInt
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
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
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.Color
import com.programmesport.Plan
import kotlinx.coroutines.launch
import com.programmesport.Equipment
import com.programmesport.number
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
    startLabel: String = "Commencer cette séance",
    startAllowed: Boolean = true,
) {
    val gestureCurrent = trainingGestureCurrent()
    val attached = remember(scene.planId) { booleanArrayOf(true) }
    DisposableEffect(attached) { onDispose { attached[0] = false } }
    val latestScene by rememberUpdatedState(scene)
    val latestBusy by rememberUpdatedState(busy)
    val latestAllowed by rememberUpdatedState(startAllowed)
    var requested by remember(scene) { mutableStateOf(false) }
    LaunchedEffect(error, busy) { if (error != null && !busy) requested = false }
    fun start() {
        if (attached[0] && gestureCurrent() && latestScene == scene && !latestBusy && latestAllowed && scene.staleFr == null && !requested) {
            requested = true
            onStart()
        }
    }
    var why by rememberSaveable(scene.planId) { mutableStateOf(false) }
    var understand by rememberSaveable(scene.planId) { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).testTag("training-preview")) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(18.dp)) {
            // L'aperçu s'ouvre sur la séance elle-même (refonte 26/10) : un héros braise, son nom, ses repères en pastilles
            // et sa partition ; la prescription détaillée suit, bloc par bloc.
            val u = universe(Universe.TRAINING)
            val colors = MaterialTheme.colorScheme
            HeroBackground(u, Modifier.fillMaxWidth().clip(RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp))) {
                MaterialTheme(colorScheme = colors.copy(onSurface = u.onHero, onSurfaceVariant = u.onHeroMuted, primary = u.onHero,
                    outlineVariant = u.onHero.copy(alpha = .30f), outline = u.onHero.copy(alpha = .55f))) {
                    CompositionLocalProvider(LocalContentColor provides u.onHero) {
                        Column(Modifier.fillMaxWidth().statusBarsPadding().padding(bottom = 22.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(Modifier.fillMaxWidth().padding(start = 4.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                TextButton(onDismiss, Modifier.testTag("training-preview-close"),
                                    colors = ButtonDefaults.textButtonColors(contentColor = u.onHero)) { Text("Fermer") }
                            }
                            Column(Modifier.padding(horizontal = Spacing.pageMargin), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(scene.overlineFr.replaceFirstChar { it.titlecase(java.util.Locale.FRENCH) }, style = SportType.overline, color = u.onHeroMuted)
                                FitText(scene.titleFr, MaterialTheme.typography.headlineLarge, Modifier.semantics { heading() }, fontWeight = FontWeight.Bold)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.semantics(mergeDescendants = true) { }.testTag("training-preview-summary")) {
                                    HeroFigures(listOf(scene.estimatedFr, scene.stepsFr).flatMap { it.split(" · ") }, u)
                                }
                                scene.staleFr?.let {
                                    Text(it, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("training-preview-stale"))
                                    // Passe de clôture du S21+ : l'aperçu périmé (après une sortie) n'offrait aucune issue. Un toucher
                                    // le ferme ; la séance du jour, recalculée, se rouvre et démarre.
                                    OutlinedButton(onDismiss, Modifier.heightIn(min = 48.dp).testTag("training-preview-stale-reopen"),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = u.onHero)) { Text("Revoir la séance à jour") }
                                }
                                val score = remember(scene.planId, scene.blocks) { com.programmesport.experience.training.SessionScores.of(scene.blocks) }
                                if (score != null) {
                                    SessionScore2027(score, tag = "training-preview-score")
                                    BlockLegend(scene.blocks)
                                } else BlockFrieze(scene.blocks)
                            }
                        }
                    }
                }
            }
            Column(Modifier.padding(horizontal = Spacing.pageMargin), verticalArrangement = Arrangement.spacedBy(18.dp)) {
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
                    block.steps.forEach { PreviewStepCard(it, openExercise) }
                }
            }
            scene.know?.let { KnowBlock(it, "preview-know") }
            Spacer(Modifier.height(8.dp))
            }
        }
        Surface(tonalElevation = 3.dp, shadowElevation = 6.dp, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.navigationBarsPadding().padding(horizontal = Spacing.pageMargin, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("plan-start-error")) }
                if (scene.run && route != null) OutlinedButton(route, Modifier.fillMaxWidth()) { Text("Préparer le parcours") }
                if (scene.staleFr != null) TextButton(onDismiss, Modifier.fillMaxWidth().testTag("training-preview-return")) { Text("Revenir aux propositions") }
                LiveButton(::start, busy, enabled = startAllowed && scene.staleFr == null && !requested,
                    modifier = Modifier.fillMaxWidth().testTag("training-start")) {
                    Text(startLabel, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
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
                Text(p.loadFr, style = MaterialTheme.typography.bodyMedium)
                p.paceFr?.let { Text("Allure $it", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium) }
                p.paceProvenanceFr?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                p.tempo?.let { Text(it.textFr, style = MaterialTheme.typography.bodySmall) }
                p.rirFr?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                p.restFr?.let { Text("Repos $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            // Pourquoi cette dose : la cause dite par l'Experience et ce qui a changé ; une cause inconnue garde les mots du moteur.
            val why = step.whyFr
            if (why != null) Column(Modifier.semantics(mergeDescendants = true) { }.testTag("training-preview-why-${step.id}"), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(why, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                step.changeFr?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            } else if (step.changeFr != null) Text(requireNotNull(step.changeFr), style = MaterialTheme.typography.bodySmall)
            else step.adjustmentFr?.let { Text("Adapté : $it", style = MaterialTheme.typography.bodySmall) }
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
    /** Retrait ciblé de cet entraînement. Les objectifs ne sont pas concernés. */
    onDelete: (() -> Unit)? = null,
    assessment: (@Composable () -> Unit)? = null,
    /** D-14 : « Et maintenant », calculé par l'hôte ; null tant qu'il n'est pas lu (rien n'est inventé en attendant). */
    next: com.programmesport.experience.training.NextAfterSessionScene? = null,
    openNext: ((String) -> Unit)? = null,
    /** Exact selected post-session proposal; opening a preview never starts or places it. */
    openSportProposal: ((Plan, Int) -> Unit)? = null,
    ask: (() -> Unit)? = null,
    nextUnavailableFr: String? = null,
    saveCorrection: ((com.programmesport.SetResult, () -> Unit) -> Unit)? = null,
    comparison: List<SessionComparisonBlock> = emptyList(),
    askComparison: ((SessionComparisonRow) -> Unit)? = null,
    deleteError: String? = null,
    askStep: ((String) -> Unit)? = null,
    askSet: ((String) -> Unit)? = null,
    proactive: (@Composable () -> Unit)? = null,
    /** « Annuler » explicite : l'hôte efface le brouillon RAM de ce bilan. */
    discardCorrectionDraft: () -> Unit = {},
) {
    var timeline by rememberSaveable(report.sessionId) { mutableStateOf(false) }
    val sourceRequests = remember(report.sessionId, report.lines.map { it.stepId }) {
        report.lines.associate { it.stepId to BringIntoViewRequester() }
    }
    val scope = rememberCoroutineScope()
    var editing by rememberSaveable(report.sessionId) { mutableStateOf<String?>(null) }
    var deletion by remember(report.sessionId) { mutableStateOf<TrainingRecapDeleteReview?>(null) }
    var deletionAdmission by remember(report.sessionId) { mutableStateOf<(() -> Boolean)?>(null) }
    var deletionNotice by remember(report.sessionId) { mutableStateOf<String?>(null) }
    val deletionAttached = remember(report.sessionId) { booleanArrayOf(true) }
    DisposableEffect(deletionAttached) { onDispose { deletionAttached[0] = false } }
    val gestureCurrent = trainingGestureCurrent()
    val recapHeroMotion = rememberSportMotion()
    val recapHeroBurst = remember(report.sessionId) { androidx.compose.animation.core.Animatable(
        if (report.complete && report.totals.workSetsDone != 0 && recapHeroMotion) 0f else 1f) }
    val source = LocalTrainingSource.current
    val sourceCurrent = LocalTrainingSourceCurrent.current
    val latestReport by rememberUpdatedState(report)
    val latestSource by rememberUpdatedState(source)
    val readReview = remember(source, report) { TrainingRecapReads.review(source, report) }
    var readNotice by remember(report.sessionId) { mutableStateOf<String?>(null) }
    var sourceScrollJob by remember(report.sessionId) { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    DisposableEffect(source, report) { onDispose { sourceScrollJob?.cancel() } }
    val inheritedAsk = LocalAsk.current
    val latestBusy by rememberUpdatedState(busy)
    val currentDeletion = deletionAttached[0] && deletion?.let { TrainingRecapActions.accepts(it, source, report) } == true &&
        deletionAdmission?.invoke() == true && gestureCurrent() && (source == null || sourceCurrent(source))
    LaunchedEffect(deletion, currentDeletion) {
        if (deletion != null && !currentDeletion) {
            deletion = null; deletionAdmission = null
            deletionNotice = "La séance ou son affichage a changé. Relis le bilan avant de redemander sa suppression."
        }
    }
    fun readCurrent(stepId: String? = null, resultId: String? = null): Boolean =
        deletionAttached[0] && !latestBusy && gestureCurrent() &&
            TrainingRecapReads.accepts(readReview, latestSource, latestReport) &&
            (stepId == null || TrainingRecapReads.hasStep(readReview, stepId)) &&
            (resultId == null || TrainingRecapReads.hasSet(readReview, resultId)) && source != null && sourceCurrent(source)
    fun readAction(stepId: String? = null, resultId: String? = null, action: () -> Unit) {
        if (readCurrent(stepId, resultId)) { readNotice = null; action() }
        else if (deletionAttached[0]) readNotice = "Cette séance, cette série ou son affichage a changé. Relis le bilan conservé avant d’ouvrir sa source ou de poser une question."
    }
    fun showSource(id: String) = readAction(stepId = id) {
        sourceRequests[id]?.let { requester ->
            sourceScrollJob?.cancel()
            sourceScrollJob = scope.launch {
                if (readCurrent(stepId = id)) requester.bringIntoView(androidx.compose.ui.geometry.Rect(0f, 0f, 1f, 1f))
            }
        }
    }
    val scopedAsk: ((com.programmesport.experience.copilot.SelfNode) -> Unit)? = inheritedAsk?.let { ask -> { node ->
        val permitted = when (node) {
            is com.programmesport.experience.copilot.SelfNode.Session -> node.id == report.sessionId
            is com.programmesport.experience.copilot.SelfNode.Exercise -> TrainingRecapReads.hasExercise(readReview, node.id)
            is com.programmesport.experience.copilot.SelfNode.SetRecord -> node.sessionId == report.sessionId && TrainingRecapReads.hasSet(readReview, node.setId)
            else -> false
        }
        if (permitted) readAction { ask(node) }
    } }
    Page("") {
        // askable keys its pointer coroutine by node identity; renew only reading surfaces on a new source/lease.
        CompositionLocalProvider(LocalAsk provides scopedAsk) {
            key(readReview, gestureCurrent) {
                RecapHero(report, Modifier.askable(com.programmesport.experience.copilot.SelfNode.Session(report.sessionId), "cette séance").testTag("training-recap"), recapHeroBurst)
            }
        }
        SessionReview2027(report)
        ask?.let { action -> TextButton({ readAction { action() } }, enabled = !busy && readReview != null,
            modifier = Modifier.testTag("training-recap-ask")) { Text("Demander à l’IA") } }
        readNotice?.let { Text(it, modifier = Modifier.testTag("training-recap-read-stale")) }
        // Une séance terminée ou arrêtée laisse sa signature ; une séance encore ouverte n'en a pas encore.
        proactive?.invoke()
        RecapNext(next, openNext, nextUnavailableFr)
        // #300 — « Ma prochaine séance » : la suite sportive est un bloc À PART, après « Et maintenant ».
        // D-14 garde sa phrase mot pour mot ; ce bloc, lui, porte la proposition (durée réelle,
        // écart expliqué, contenu). Rien n'est inscrit : c'est une proposition, pas un planning.
        next?.sport?.let { sport ->
            Box(Modifier.padding(top = 12.dp)) { NextSportSession2027(sport, onPreview = openSportProposal, busy = busy,
                onSource = ::showSource) }
        }
        SessionComparison2027(report.sessionId, comparison, busy,
            openSource = ::showSource, ask = askComparison?.let { action -> { row -> readAction(stepId = row.stepId) { action(row) } } })
        if (report.closed) SessionSignature2027(report)
        assessment?.invoke()
        if (report.lines.isNotEmpty()) SectionHeader("Le détail")
        report.totals.volumeNoteFr?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        report.lines.groupBy { it.blockFr }.forEach { (blockFr, lines) ->
            Text(blockFr, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.semantics { heading() })
            lines.forEach { line ->
                Surface(shape = RoundedCornerShape(Spacing.panelCorner), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .45f),
                    modifier = Modifier.fillMaxWidth().bringIntoViewRequester(sourceRequests.getValue(line.stepId)).testTag("training-recap-line-${line.stepId}")) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        LabelAndTrailing(Modifier.fillMaxWidth(), label = {
                            CompositionLocalProvider(LocalAsk provides scopedAsk) {
                                key(readReview, gestureCurrent) {
                                    Text(line.nameFr, style = MaterialTheme.typography.titleMedium, modifier = Modifier
                                        .askable(com.programmesport.experience.copilot.SelfNode.Exercise(line.exerciseId), line.nameFr).clickable { readAction(stepId = line.stepId) { openExercise(line.exerciseId) } })
                                }
                            }
                        }) {
                            Text(line.statusFr, style = MaterialTheme.typography.labelLarge, color = when (line.status) {
                                LineStatus.COMPLETE -> MaterialTheme.colorScheme.primary
                                LineStatus.NOT_DONE, LineStatus.RETIRED,
                                LineStatus.SKIPPED, LineStatus.DEFERRED, LineStatus.INTERRUPTED -> MaterialTheme.colorScheme.onSurfaceVariant
                                else -> MaterialTheme.colorScheme.tertiary
                            })
                        }
                        Text("Prévu : ${line.plannedFr}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        askStep?.let { action -> TextButton({ readAction(stepId = line.stepId) { action(line.stepId) } }, enabled = !busy,
                            modifier = Modifier.testTag("training-recap-explain-step-${line.stepId}")) { Text("Expliquer cette étape avec l’IA") } }
                        if (line.addedLive) Text("Ajouté pendant la séance", style = MaterialTheme.typography.bodySmall)
                        line.preparesFr?.let { Text("Échauffement spécifique de $it", style = MaterialTheme.typography.bodySmall) }
                        line.sets.forEach { set ->
                            Column(Modifier.fillMaxWidth().testTag("training-recap-set-${set.resultId}")) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    CompositionLocalProvider(LocalAsk provides scopedAsk) {
                                        key(readReview, gestureCurrent) {
                                            Column(Modifier.weight(1f).askable(com.programmesport.experience.copilot.SelfNode.SetRecord(report.sessionId, set.resultId),
                                                "${line.nameFr}, série ${set.ordinal}").testTag("training-recap-set-reading-${set.resultId}")) {
                                                Text("Série ${set.ordinal} : ${set.actualFr}${if (set.corrected) " · corrigée" else ""}", style = MaterialTheme.typography.bodyMedium)
                                                set.deltaFr?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                                            }
                                        }
                                    }
                                    val resultId = set.resultId
                                    if (correction != null && editing != resultId && correction(resultId) != null)
                                        TextButton({ if (source == null) { if (deletionAttached[0] && !latestBusy && gestureCurrent() && latestReport == report) editing = resultId } else readAction(resultId = resultId) { editing = resultId } }, Modifier.testTag("training-correct-$resultId")) { Text("Corriger") }
                                }
                                askSet?.let { action -> TextButton({ readAction(resultId = set.resultId) { action(set.resultId) } }, enabled = !busy,
                                    modifier = Modifier.testTag("training-recap-explain-set-${set.resultId}")) { Text("Expliquer cette série enregistrée") } }
                                if (editing == set.resultId) CorrectionEditor(correction?.invoke(set.resultId), busy, inventory,
                                    { editing = null; discardCorrectionDraft() }, committed = { editing = null },
                                    refuseStale = saveCorrection?.let { sc -> { result -> sc(result) { } } }) {
                                    if (saveCorrection != null) saveCorrection(it) { /* Le journal rendu constate l'effet exact. */ }
                                    else send(TrainingCommand.Correct(it))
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
        deletionNotice?.let { Text(it, modifier = Modifier.testTag("training-recap-delete-stale")) }
        deleteError?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("training-recap-delete-error")) }
        if (onDelete != null) TextButton({ if (deletionAttached[0] && !latestBusy && gestureCurrent() && latestReport == report && (source == null || sourceCurrent(source))) {
            deletion = TrainingRecapActions.review(source, report); deletionAdmission = gestureCurrent; deletionNotice = null
        } }, Modifier.testTag("training-recap-delete"), enabled = !busy) {
            Text("Supprimer cet entraînement")
        }
        WideButton("Fermer", onClick = onClose)
    }
    val shownDeletion = deletion
    if (shownDeletion != null && currentDeletion && onDelete != null) Confirm(
        "Supprimer cet entraînement ?",
        "Il quitte les calculs et l'historique affiché. Le journal garde la trace de la suppression. Tes objectifs et tes autres séances restent.",
        "Supprimer",
        { if (deletion === shownDeletion && gestureCurrent()) { deletion = null; deletionAdmission = null } },
        busy = busy,
    ) {
        if (deletionAttached[0] && deletion === shownDeletion && !latestBusy && deletionAdmission?.invoke() == true && gestureCurrent() &&
            TrainingRecapActions.accepts(shownDeletion, source, latestReport) && (source == null || sourceCurrent(source))) {
            deletion = null; deletionAdmission = null; onDelete()
        }
    }
}

/** Le bilan parle immédiatement du réalisé ; le calcul de la prochaine séance reste indépendant. */
@Composable
private fun SessionReview2027(report: SessionReport) {
    val reading = remember(report) { sessionReviewFacts(report) }
    val summary = rememberScopedNarration(com.programmesport.FactNarrator.Scene.SESSION_REVIEW, reading.factsFr, reading.leadFr)
    Surface(shape = RoundedCornerShape(Spacing.panelCorner), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .45f),
        modifier = Modifier.fillMaxWidth().testTag("training-recap-reading")) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Overline("Ton bilan")
            Text(reading.leadFr, style = MaterialTheme.typography.titleMedium)
            summary?.let {
                Text(it, modifier = Modifier.testTag("training-recap-immediate-narration"))
                Text("Lecture de l’IA à partir des séries validées et du programme.", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            reading.highlightsFr.forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
            if (report.totals.setsDone == 0) Text("Aucune performance n’est déduite des efforts non validés.")
        }
    }
}

/**
 * D-14 — « Et maintenant » : la prochaine séance, ce qui découle de celle-ci, ce que la séance apprend
 * (docs/BOUCLE-BILAN-ET-SUITE.md). Trois lignes au plus ; tous les mots viennent de la scène.
 * IA-5 (DIRECTION-IA §9) : l'IA en ligne peut AJOUTER une phrase de synthèse au-dessus, rédigée sur ces mêmes lignes ;
 * la phrase du moteur reste affichée mot pour mot (D-14 : identique à la carte « Faite » de Jour).
 */
@Composable
private fun RecapNext(next: com.programmesport.experience.training.NextAfterSessionScene?, openNext: ((String) -> Unit)?, unavailableFr: String? = null) {
    val gestureCurrent = trainingGestureCurrent()
    val source = LocalTrainingSource.current
    val sourceCurrent = LocalTrainingSourceCurrent.current
    val latestNext by rememberUpdatedState(next)
    val attached = remember { booleanArrayOf(true) }
    DisposableEffect(Unit) { onDispose { attached[0] = false } }
    fun current() = attached[0] && gestureCurrent() && latestNext == next &&
        (source == null || sourceCurrent(source))
    Surface(shape = RoundedCornerShape(Spacing.panelCorner), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .45f),
        modifier = Modifier.fillMaxWidth().testTag("training-recap-next")) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Overline("Et maintenant")
            if (next == null) {
                Text(unavailableFr ?: "Calcul de la suite…", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("training-recap-change"))
                return@Column
            }
            val facts = remember(next) {
                listOfNotNull(next.nextTitleFr?.let { "Prochaine séance : " + listOfNotNull(it, next.nextWhenFr).joinToString(" · ") }) +
                    next.learned.map { "${it.natureFr} : ${it.textFr}" }
            }
            val reviewFacts = remember(facts, next) { facts + next.changeFr }
            val summary = rememberScopedNarration(com.programmesport.FactNarrator.Scene.SESSION_REVIEW, reviewFacts, next.changeFr)
            summary?.let {
                Text(it, style = MaterialTheme.typography.titleSmall, modifier = Modifier.testTag("training-recap-summary"))
                Text("Synthèse rédigée par l'IA à partir des lignes ci-dessous.", style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            val title = next.nextTitleFr
            if (title != null) {
                val planId = next.nextPlanId
                val label = listOfNotNull(title, next.nextWhenFr).joinToString(" · ")
                if (planId != null && openNext != null) ListRow("", "Prochaine séance : $label", "Ouvrir son aperçu", icon = SportIcons.Today,
                    modifier = Modifier.testTag("training-recap-next-session")) { if (current()) openNext(planId) }
                else Text("Prochaine séance : $label", style = MaterialTheme.typography.titleMedium, modifier = Modifier.testTag("training-recap-next-session"))
            }
            Text(next.changeFr, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("training-recap-change"))
            Column(Modifier.testTag("training-recap-learned"), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Ce que j'apprends", style = SportType.overline, color = MaterialTheme.colorScheme.onSurfaceVariant)
                next.learned.forEach { l ->
                    Text(l.textFr, style = MaterialTheme.typography.bodyMedium)
                    l.natureFr.removePrefix("déduit").trimStart(' ', '·').takeIf {it.isNotBlank()}?.let {
                        Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                next.learnedEmptyFr?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
    }
}

/**
 * Le haut du bilan (refonte 26/10) : la séance réellement faite, ses chiffres en grand. Une séance terminée s'ouvre
 * sur la braise et une gerbe de lumière (une seule fois, sans animation si elle est réduite) ; une séance arrêtée garde
 * un fond calme — on ne fête pas ce qui n'a pas été fait.
 */
@Composable
private fun RecapHero(report: com.programmesport.experience.training.SessionReport, modifier: Modifier,
    burst: androidx.compose.animation.core.Animatable<Float, androidx.compose.animation.core.AnimationVector1D>) {
    val u = universe(Universe.TRAINING)
    // Closing a session is distinct from validating any work; keep canonical closure in the heading.
    val complete = report.complete && report.totals.workSetsDone != 0
    val motion = rememberSportMotion()
    LaunchedEffect(report.sessionId, complete, motion) {
        if (complete && motion) burst.animateTo(1f, androidx.compose.animation.core.tween(1100, easing = androidx.compose.animation.core.FastOutSlowInEasing))
    }
    val ink = if (complete) u.onHero else MaterialTheme.colorScheme.onSurface
    val muted = if (complete) u.onHeroMuted else MaterialTheme.colorScheme.onSurfaceVariant
    val shape = RoundedCornerShape(32.dp)
    Box(modifier.fillMaxWidth().clip(shape).then(
        if (complete) Modifier.background(u.brush) else Modifier.background(u.tint))) {
        if (complete) Canvas(Modifier.matchParentSize()) {
            // Gerbe : des éclats qui partent du haut à droite et s'estompent ; décor d'un fait réel (séance terminée).
            val origin = Offset(size.width * .86f, size.height * .18f)
            val t = burst.value
            for (k in 0 until 18) {
                val a = (k / 18f) * 2f * Math.PI.toFloat()
                val r = (40f + 140f * ((k * 37) % 11) / 11f) * t
                val p = Offset(origin.x + kotlin.math.cos(a) * r, origin.y + kotlin.math.sin(a) * r * .8f)
                drawCircle(Color.White.copy(alpha = (1f - t * .6f) * .55f), radius = (3f + (k % 4)) * (1.2f - t * .4f), center = p)
            }
            drawCircle(androidx.compose.ui.graphics.Brush.radialGradient(listOf(Color.White.copy(alpha = .25f), Color.Transparent),
                center = origin, radius = size.maxDimension * .6f), radius = size.maxDimension * .6f, center = origin)
        }
        Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(report.dateFr.replaceFirstChar { it.titlecase(java.util.Locale.FRENCH) }, style = SportType.overline, color = muted)
            Text(if (report.closed && report.complete) "Séance terminée" else if (report.closed) "Séance arrêtée" else "Séance en cours",
                style = MaterialTheme.typography.labelLarge, color = muted)
            FitText(report.titleFr, MaterialTheme.typography.headlineLarge, Modifier.semantics { heading() }, fontWeight = FontWeight.Bold, color = ink)
            Text(report.outcomeFr, style = MaterialTheme.typography.titleMedium, color = ink, modifier = Modifier.testTag("training-recap-outcome"))
            Text(report.durationFr, style = MaterialTheme.typography.bodyMedium, color = muted, modifier = Modifier.testTag("training-recap-duration"))
            val workSets = report.totals.workSetsDone
            val preparationSets = report.totals.preparationSetsDone
            if (workSets != null && preparationSets != null) Text(
                "$workSets séries de travail · $preparationSets d’échauffement, préparation ou retour au calme",
                style = MaterialTheme.typography.bodySmall, color = muted, modifier = Modifier.testTag("training-recap-work-breakdown"))
            // Texte agrandi : les chiffres passent l'un sous l'autre au lieu de s'écraser en colonne.
            FlowRow(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(28.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                RecapFigure("${report.totals.setsDone}", "${if (report.totals.setsDone <= 1) "série" else "séries"} sur ${report.totals.setsPlanned}", ink, muted)
                report.totals.loadVolumeKg?.let { RecapFigure(com.programmesport.number(Math.round(it).toDouble()), "kg de volume calculé", ink, muted) }
            }
        }
    }
}

@Composable
private fun RecapFigure(value: String, label: String, ink: Color, muted: Color) {
    // Le chiffre monte jusqu'à sa valeur réelle (compteur), puis s'arrête dessus ; lu d'emblée en entier par TalkBack.
    val target = value.toIntOrNull()
    val motion = rememberSportMotion()
    val count = remember(value) { androidx.compose.animation.core.Animatable(if (target != null && motion) 0f else (target ?: 0).toFloat()) }
    LaunchedEffect(value, motion) { if (target != null && motion) count.animateTo(target.toFloat(), androidx.compose.animation.core.tween(900, 150, androidx.compose.animation.core.FastOutSlowInEasing)) }
    Column(Modifier.semantics(mergeDescendants = true) { contentDescription = "$value $label" }) {
        Text(if (target != null) "${count.value.roundToInt()}" else value, style = SportType.hero.copy(fontSize = 64.sp, lineHeight = 62.sp), color = ink)
        Text(label, style = MaterialTheme.typography.bodySmall, color = muted)
    }
}

@Composable
internal fun CorrectionEditor(seed: SetDraft?, busy: Boolean, inventory: List<Equipment>, cancel: () -> Unit,
    committed: () -> Unit = {}, refuseStale: ((com.programmesport.SetResult) -> Unit)? = null,
    save: (com.programmesport.SetResult) -> Unit) {
    val gestureCurrent = trainingGestureCurrent()
    val session = LocalTrainingSource.current
    val sessionCurrent = LocalTrainingSourceCurrent.current
    val owner = "correction:${seed?.originId}"
    val attached = remember(owner) { booleanArrayOf(true) }
    DisposableEffect(attached) { onDispose { attached[0] = false } }
    fun closeEditor(action: () -> Unit) { if (attached[0]) { attached[0] = false; action() } }
    var d by rememberSaveable(owner, saver = draftSaver(seed, owner)) { mutableStateOf(seed) }
    var originalSource by rememberSaveable(owner, saver = ownedSetInputSaver(owner, seed.toString())) { mutableStateOf(seed.toString()) }
    var submitted by rememberSaveable(owner, saver = ownedSetInputSaver(owner, "")) { mutableStateOf("") }
    val initialDistance = seed?.distanceM?.let(::recordedNumberFr).orEmpty()
    var distanceText by rememberSaveable(owner, saver = ownedSetInputSaver(owner, initialDistance)) { mutableStateOf(initialDistance) }
    val initialLoad = seed?.loadInputFr.orEmpty()
    var loadText by rememberSaveable(owner, saver = ownedSetInputSaver(owner, initialLoad)) { mutableStateOf(initialLoad) }
    val initialSeconds = seed?.seconds?.toString().orEmpty()
    var secondsText by rememberSaveable(owner, saver = ownedSetInputSaver(owner, initialSeconds)) { mutableStateOf(initialSeconds) }
    var durationOpen by rememberSaveable(owner, saver = ownedSetInputSaver(owner, seed?.seconds != null)) { mutableStateOf(seed?.seconds != null) }
    val initialRest = seed?.realRest?.toString().orEmpty()
    var restText by rememberSaveable(owner, saver = ownedSetInputSaver(owner, initialRest)) { mutableStateOf(initialRest) }
    var restOpen by rememberSaveable(owner, saver = ownedSetInputSaver(owner, seed?.realRest != null)) { mutableStateOf(seed?.realRest != null) }
    val initialRpe = seed?.rpe?.let(::recordedNumberFr).orEmpty()
    var rpeText by rememberSaveable(owner, saver = ownedSetInputSaver(owner, initialRpe)) { mutableStateOf(initialRpe) }
    val draft = d ?: return
    val latestSeed by rememberUpdatedState(seed)
    val latestBusy by rememberUpdatedState(busy)
    fun editable() = attached[0] && gestureCurrent() && !latestBusy && d == draft && latestSeed == seed &&
        (session == null || sessionCurrent(session))
    fun change(value: SetDraft, sync: Boolean = true) {
        if (!editable()) return
        if (sync) {
            if (draft.load != value.load) loadText = value.loadInputFr
            if (draft.seconds != value.seconds) secondsText = value.seconds?.toString().orEmpty()
            if (draft.distanceM != value.distanceM) distanceText = value.distanceM?.let(::recordedNumberFr).orEmpty()
            if (draft.realRest != value.realRest) restText = value.realRest?.toString().orEmpty()
            if (draft.rpe != value.rpe) rpeText = value.rpe?.let(::recordedNumberFr).orEmpty()
        }
        d = value
    }
    val currentResult = seed?.build("", 0L)?.toString()
    val exactEffect = submitted.isNotEmpty() && submitted == currentResult && submitted == draft.build("", 0L)?.toString()
    val conflict = seed.toString() != originalSource && !exactEffect
    val latestConflict by rememberUpdatedState(conflict)
    LaunchedEffect(exactEffect) { if (exactEffect) closeEditor(committed) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.testTag("training-correction")) {
        Text("La série garde son identité, son instant et sa convention de charge. Les valeurs non renseignées restent inconnues.", style = MaterialTheme.typography.bodySmall)
        if (conflict) {
            Text("La série conservée a changé. Ton brouillon est gardé ; relis la source avant de remplacer tes saisies.",
                color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("training-correction-conflict"))
            seed?.let { current ->
                Text("Série conservée : ${current.summaryFr}", modifier = Modifier.testTag("training-correction-current"))
                OutlinedButton({ if (editable()) {
                    d = current; originalSource = current.toString(); submitted = ""
                    distanceText = current.distanceM?.let(::recordedNumberFr).orEmpty()
                    loadText = current.loadInputFr
                    secondsText = current.seconds?.toString().orEmpty(); durationOpen = current.seconds != null
                    restText = current.realRest?.toString().orEmpty(); restOpen = current.realRest != null
                    rpeText = current.rpe?.let(::recordedNumberFr).orEmpty()
                } }, enabled = !busy, modifier = Modifier.fillMaxWidth().testTag("training-correction-reload")) {
                    Text("Remplacer mon brouillon par la série conservée")
                }
            }
        }
        draft.reps?.let { r -> CorrectionRow("Répétitions", "$r", { change(draft.stepReps(-1)) }.takeIf { r > 1 }, { change(draft.stepReps(1)) }, "training-correct-reps", enabled = !busy) }
        draft.seconds?.let { value -> CorrectionRow("Durée", com.programmesport.HumanDuration.seconds(value.toLong(), com.programmesport.HumanDuration.Precision.SECONDS),
            { change(draft.stepSeconds(-5)) }.takeIf { value > 5 }, { change(draft.stepSeconds(5)) }, "training-correct-seconds", enabled = !busy) }
        if (durationOpen || draft.seconds != null) {
            OutlinedTextField(secondsText, { raw -> if (editable()) { secondsText = raw; change(SetCorrection.seconds(draft, raw), false) } },
                enabled = !busy, label = { Text("Durée réellement effectuée (secondes)") }, singleLine = true,
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
                modifier = Modifier.fillMaxWidth().testTag("training-correct-seconds-input"))
            if (draft.reps?.let { it > 0 } == true || draft.distanceM?.let { it > 0 } == true) TextButton({ if (editable()) {
                change(draft.copy(seconds = null)); secondsText = ""; durationOpen = false
            } }, enabled = !busy, modifier = Modifier.testTag("training-correct-seconds-remove")) { Text("Durée inconnue : retirer cette mesure") }
        } else TextButton({ if (editable()) { durationOpen = true; secondsText = "" } }, enabled = !busy,
            modifier = Modifier.testTag("training-correct-seconds-open")) { Text("Renseigner une durée réellement connue") }
        if (seed?.distanceM != null || draft.targetDistanceM != null || draft.distanceM != null || draft.exercise == "swim_freestyle") {
            OutlinedTextField(distanceText, { raw -> if (editable()) {
                distanceText = raw
                change(draft.copy(distanceM = raw.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() && it > 0 } ?: 0.0), false)
            } }, enabled = !busy, label = { Text("Distance réellement effectuée (mètres)") },
                supportingText = { Text("Uniquement une mesure connue. Une durée ne permet pas de déduire cette distance.") },
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth().testTag("training-correct-distance-input"))
            if (draft.distanceM != null && (draft.reps?.let { it > 0 } == true || draft.seconds?.let { it > 0 } == true)) TextButton({ if (editable()) {
                change(draft.copy(distanceM = null)); distanceText = ""
            } }, enabled = !busy, modifier = Modifier.testTag("training-correct-distance-remove")) { Text("Distance inconnue : retirer cette mesure") }
        }
        if (draft.loadAdjustable) {
            val down = SetCorrectionLoadSteps.next(draft, inventory, false)
            val up = SetCorrectionLoadSteps.next(draft, inventory, true)
            CorrectionRow("Charge", recordedLoadFr(draft.load), down?.let { { change(draft.withLoad(it)) } }, up?.let { { change(draft.withLoad(it)) } }, "training-correct-load", enabled = !busy)
            OutlinedTextField(loadText, { raw -> if (editable()) { loadText = raw; change(SetCorrection.load(draft, raw), false) } },
                enabled = !busy, label = { Text("Charge réellement utilisée (kg)") }, singleLine = true,
                supportingText = { Text("Convention historique conservée : ${recordedLoadFr(draft.load)}. Le matériel actuel ne remplace pas celui de cette série.") },
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth().testTag("training-correct-load-input"))
            SetCorrectionLoadSteps.noticeFr(draft, inventory)?.let { Text(it, style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.testTag("training-correct-stock-unrelated")) }
        }
        if (draft.load.kind == com.programmesport.LoadKind.BAND) {
            OutlinedTextField(loadText, { raw -> if (editable()) {
                loadText = raw; change(draft.withBand(raw), false)
            } }, enabled = !busy, singleLine = true,
                label = { Text("Élastique réellement utilisé · nom ou couleur") },
                supportingText = { Text("Corrige uniquement l’élastique de cette série historique, sans équivalent en kg. L’inventaire actuel ne remplace pas cette déclaration.") },
                modifier = Modifier.fillMaxWidth().testTag("training-correct-band-input"))
        }
        SetEffortInput(draft, { change(it) }, prefix = "training-correct", enabled = !busy)
        if (draft.effortApplies) {
            OutlinedTextField(rpeText, { raw -> if (editable()) { rpeText = raw; change(SetCorrection.rpe(draft, raw), false) } },
                enabled = !busy, label = { Text("RPE réellement ressenti (0 à 10)") }, singleLine = true,
                supportingText = { Text("Un RPE explicite remplace le RIR ; aucune conversion n’est faite. Ne complète pas si tu ne sais pas.") },
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth().testTag("training-correct-rpe-input"))
            if (draft.rpe != null) TextButton({ if (editable()) { change(draft.copy(rpe = null)); rpeText = "" } }, enabled = !busy,
                modifier = Modifier.testTag("training-correct-rpe-remove")) { Text("RPE inconnu : retirer ce ressenti") }
        }
        if (restOpen || draft.realRest != null) {
            OutlinedTextField(restText, { raw -> if (editable()) { restText = raw; change(SetCorrection.rest(draft, raw), false) } },
                enabled = !busy, label = { Text("Repos réellement effectué avant cette série (secondes)") }, singleLine = true,
                supportingText = { Text("Le repos prescrit n’est pas repris comme une mesure. Zéro n’est enregistré que si tu saisis 0.") },
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
                modifier = Modifier.fillMaxWidth().testTag("training-correct-rest-input"))
            TextButton({ if (editable()) { change(draft.copy(realRest = null)); restText = ""; restOpen = false } }, enabled = !busy,
                modifier = Modifier.testTag("training-correct-rest-remove")) { Text("Repos réel inconnu : retirer cette mesure") }
        } else TextButton({ if (editable()) { restOpen = true; restText = "" } }, enabled = !busy,
            modifier = Modifier.testTag("training-correct-rest-open")) { Text("Renseigner le repos réellement effectué") }
        draft.blockerFr?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("training-correct-blocker")) }
        val prepared = SetCorrection.prepare(seed, draft)
        if (prepared != null) Text(SetResultPhrase.reviewFr(draft).joinToString("\n"),
            style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("training-correct-preview"))
        val cancelAction: @Composable (Modifier) -> Unit = { modifier ->
            OutlinedButton({ if (gestureCurrent() && !latestBusy) closeEditor(cancel) }, modifier.testTag("training-correct-cancel"), enabled = !busy) { Text("Annuler") }
        }
        val saveAction: @Composable (Modifier) -> Unit = { modifier ->
            Button({ if (editable() && !latestConflict && SetCorrection.isCurrent(seed, draft, latestSeed, d, latestBusy)) {
                prepared?.let { result -> submitted = result.toString(); save(result) }
            } else if (refuseStale != null && attached[0] && gestureCurrent() && !latestBusy && !latestConflict &&
                session != null && !sessionCurrent(session)) {
                // The rendered source is older than the journal: never write, but say so instead of a silent no-op.
                prepared?.let(refuseStale)
            } }, modifier.testTag("training-correct-save"), enabled = !busy && !conflict && prepared != null && seed?.let { draft.sameValues(it) } != true) { Text("Enregistrer") }
        }
        if (largeText()) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            cancelAction(Modifier.fillMaxWidth()); saveAction(Modifier.fillMaxWidth())
        } else Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            cancelAction(Modifier.weight(1f)); saveAction(Modifier.weight(1f))
        }
    }
}

@Composable
private fun CorrectionRow(label: String, value: String, minus: (() -> Unit)?, plus: (() -> Unit)?, tag: String, enabled: Boolean = true) {
    Row(Modifier.fillMaxWidth().testTag(tag), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleMedium, modifier = Modifier.testTag("$tag-value"))
        }
        OutlinedButton({ minus?.invoke() }, enabled = enabled && minus != null, modifier = Modifier.testTag("$tag-minus")) { Text("−") }
        Spacer(Modifier.width(8.dp))
        OutlinedButton({ plus?.invoke() }, enabled = enabled && plus != null, modifier = Modifier.testTag("$tag-plus")) { Text("+") }
    }
}
