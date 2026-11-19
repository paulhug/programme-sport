@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.programmesport.adaptive

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import com.programmesport.number
import com.programmesport.chemin.c4.PathSessionCandidate
import com.programmesport.experience.actions.ActionView
import com.programmesport.experience.ambition.*
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** A canonical ambition and a freshly qualified read. The host owns recalculation, navigation and P4.
 * Saved adoption notes stay a document: they are never decoded as today's proof or prescription.
 */
private val detailCatalog: List<com.programmesport.Exercise> by lazy { com.programmesport.ContentPack.load().exercises }

@Composable
internal fun AmbitionDetail2027(
    scene: AmbitionPageScene,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onSession: (PathSessionCandidate) -> Unit,
    onPreparePause: () -> Unit,
    onConfirmAction: () -> Unit,
    onDismissAction: () -> Unit,
    onUndoAction: () -> Unit,
    modifier: Modifier = Modifier,
    onPrepareAbandon: (() -> Unit)? = null,
    action: ActionView? = null,
    onOpenThread: (() -> Unit)? = null,
    onInspectProof: ((String) -> Unit)? = null,
    refreshing: Boolean = false,
    zoneId: String = "UTC",
    onClarifyConditions: (() -> Unit)? = null,
    onInspectSource: ((ProofSource) -> Unit)? = null,
    onReviewPath: (() -> Unit)? = null,
    onPrepareDeadline: ((com.programmesport.Goal, Long?) -> Unit)? = null,
    onPlaceSession: ((PathSessionCandidate) -> Unit)? = null,
    /** Retained for host compatibility. Availability alone never assigns a candidate to another civil day. */
    availableDays: Set<Int> = emptySet(),
    /** V1.1 : repères à jour de ce programme (déclaré, mesuré, battu). */
    referenceLines: List<String> = emptyList(),
    progressReadings: List<AmbitionProgressReading> = emptyList(),
    progressSelectionMemory: ProgressPointSelectionMemory? = null,
    onOpenProgressSource: ((ProgressSource) -> Unit)? = null,
    onAskProgressSource: ((ProgressSource) -> Unit)? = null,
    onAsk: (() -> Unit)? = null,
    firstReferences: FirstProgramReferenceRead? = null,
    onChooseReferenceConditions: ((String) -> Unit)? = null,
    onOpenReferenceTest: ((String) -> Unit)? = null,
    onRecordReferenceWeight: (() -> Unit)? = null,
    onOpenProgram: ((com.programmesport.GoalProgram) -> Unit)? = null,
    backLabel: String = "Retour aux ambitions",
) {
    BackHandler(onBack = onBack)
    val programCurrent = scene.isCurrent && firstReferences?.sourceCurrent != false && firstReferences?.actionable != false
    var tab by rememberSaveable(scene.goalId) { mutableStateOf("chemin") }
    var notesOpen by rememberSaveable(scene.goalId) { mutableStateOf(false) }
    var receiptSourceOpen by rememberSaveable(scene.goalId) { mutableStateOf(false) }
    var detailsOpen by rememberSaveable(scene.goalId) { mutableStateOf(false) }
    var deadlineGoal by remember(scene.goalId) { mutableStateOf<com.programmesport.Goal?>(null) }
    val palette = universe(Universe.TRAINING)
    val canonicalContext = firstReferences?.takeIf { it.sourceCurrent }?.programContext?.takeIf { it.sourceGoal == scene.goal }
    val requiresParentContext = scene.goal.programId != null &&
        (scene.goal.inheritProgramDeadline || scene.goal.inheritProgramPriority)
    val effectiveDeadline = if (canonicalContext != null) canonicalContext.resolved.deadline else scene.goal.deadline
    val destinationFr = if (canonicalContext == null && (requiresParentContext || firstReferences?.sourceCurrent == false))
        if (requiresParentContext) "Lecture des valeurs héritées du programme…" else "Lecture des valeurs actuelles du programme…"
        else effectiveDeadline?.let { "Échéance enregistrée : ${com.programmesport.GoalDates.display(it, ZoneId.of(zoneId))}" +
            if (canonicalContext?.resolved?.deadlineInherited == true) " · héritée du programme" else "" }
            ?: "Sans date d’échéance enregistrée"
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)
        .testTag("ambition-detail"), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        TextButton(onBack, Modifier.heightIn(min = 48.dp).testTag("ambition-detail-back")) { Text(backLabel) }
        canonicalContext?.program?.let { parent -> onOpenProgram?.let { open ->
            TextButton({ open(parent) }, Modifier.heightIn(min = 48.dp).testTag("ambition-parent-program")) {
                Text("Programme : ${parent.title}")
            }
        } }
        Surface(shape = RoundedCornerShape(32.dp), color = Color.Transparent) {
            HeroBackground(palette) {
                Column(Modifier.fillMaxWidth().padding(22.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("TON AMBITION · ${scene.statusFr.uppercase(Locale.FRENCH)}", style = SportType.overline, color = palette.onHeroMuted)
                    FitText(scene.titleFr, MaterialTheme.typography.headlineMedium, color = palette.onHero,
                        modifier = Modifier.testTag("ambition-detail-title"))
                    Text(destinationFr, style = MaterialTheme.typography.bodyLarge, color = palette.onHero,
                        modifier = Modifier.testTag("ambition-detail-destination"))
                    val priority = if (canonicalContext != null) canonicalContext.resolved.priority else
                        scene.goal.priority.takeUnless { requiresParentContext || firstReferences?.sourceCurrent == false }
                    priority?.let { value -> Text("Priorité : ${number(value)}" +
                        if (canonicalContext?.resolved?.priorityInherited == true) " · héritée du programme" else " · propre à l’ambition",
                        style = MaterialTheme.typography.bodyMedium, color = palette.onHero,
                        modifier = Modifier.testTag("ambition-detail-priority")) }
                    scene.targetFr?.let { Text(it, style = MaterialTheme.typography.bodyLarge, color = palette.onHero) }
                }
            }
        }
        Text("Ton programme relie cette ambition à tes prochaines séances.", style = MaterialTheme.typography.bodyLarge)
        firstReferences?.let { reading ->
            FirstProgramReferences2027(reading, programCurrent, onSession, onPlaceSession, onRefresh, onClarifyConditions,
                onChooseConditions = onChooseReferenceConditions, onOpenTest = onOpenReferenceTest,
                onRecordWeight = onRecordReferenceWeight)
        }
        if (programCurrent && firstReferences?.unknownLabels.orEmpty().isEmpty()) scene.cap.nextSession?.let { session ->
            Button({ onSession(session.candidate) }, Modifier.fillMaxWidth().heightIn(min = 48.dp)
                .testTag("ambition-detail-primary-session")) {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Voir ma prochaine séance", style = MaterialTheme.typography.labelLarge)
                    Text(session.titleFr, style = MaterialTheme.typography.titleMedium)
                    session.carriedFr?.let { Text(it) }
                }
            }
        }
        onAsk?.let { ask -> TextButton(ask, Modifier.heightIn(min = 48.dp).testTag("ambition-detail-ask")) { Text("Demander à l'IA") } }
        if (firstReferences?.actionable == false && firstReferences.unknownLabels.isEmpty()) firstReferences.noticeFr?.let { Text(it) }
        if (!programCurrent && firstReferences?.actionable != false && firstReferences?.unknownLabels.orEmpty().isEmpty()) {
            Text(if (refreshing) "Actualisation du programme à partir de ton journal…"
                else "Ton journal a changé. Actualise le programme pour voir les séances proposées.",
                Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            OutlinedButton(onRefresh, Modifier.fillMaxWidth().heightIn(min = 48.dp), enabled = !refreshing) {
                Text("Actualiser mon programme")
            }
        }
        // V1.1 : d'abord ce que la personne a demandé, en clair, puis sa prochaine séance. Le détail technique vient après.
        val today = java.time.LocalDate.now(ZoneId.of(zoneId))
        val sheet = remember(scene.goal, canonicalContext, today, zoneId) {
            canonicalContext?.sheet ?: if (requiresParentContext || firstReferences?.sourceCurrent == false) null else
                com.programmesport.programme.ProgramSheet.read(scene.goal, today, detailCatalog, ZoneId.of(zoneId))
        }
        if (sheet == null) Text("Lecture des valeurs actuelles héritées du programme…", Modifier.testTag("ambition-program-context-reading"))
        if (sheet != null && sheet.goals.isNotEmpty()) {
            SectionHeader("Ton programme")
            Column(Modifier.fillMaxWidth().testTag("ambition-detail-sheet"), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                // V1.1 : l'IA résume le programme (sur le téléphone), à partir de la fiche et des séances proposées.
                val programFacts = remember(sheet, scene.path.sessions) {
                    sheet.goals.map { com.programmesport.programme.ProgramSheet.lineFr(it) } +
                        scene.path.sessions.take(5).map { "Séance proposée : ${it.titleFr}" }
                }
                rememberScopedNarration(com.programmesport.FactNarrator.Scene.PROGRAM, programFacts, "Ton programme",goals=listOf(scene.goal))?.let {
                    Text(it, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.testTag("ambition-detail-ai-summary"))
                }
                sheet.goals.forEach { goal -> Text("• " + com.programmesport.programme.ProgramSheet.lineFr(goal), style = MaterialTheme.typography.bodyLarge) }
                if (referenceLines.isNotEmpty()) {
                    Text("Tes repères", style = MaterialTheme.typography.titleMedium)
                    referenceLines.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("ambition-detail-reference")) }
                }
                AmbitionProgress2027(progressReadings, progressSelectionMemory, onOpenProgressSource, onAskProgressSource)
                val measurementIds = firstReferences?.measurementSessions.orEmpty().map { it.candidate.id }.toSet()
                val otherSessions = scene.path.sessions.filterNot { it.candidate.id in measurementIds }
                if (programCurrent && otherSessions.isNotEmpty()) {
                    // Only actual candidate envelopes describe days. Choosing a slot is a separate reviewed action.
                    Text("Tes séances proposées", style = MaterialTheme.typography.titleMedium)
                    otherSessions.forEachIndexed { index, session ->
                        Column(Modifier.fillMaxWidth().testTag("ambition-detail-week-$index"), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(session.timingFr, style = MaterialTheme.typography.labelLarge)
                            OutlinedButton({ onSession(session.candidate) }, Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(session.titleFr) }
                            onPlaceSession?.let { place -> TextButton({ place(session.candidate) }, Modifier.heightIn(min = 48.dp)) { Text("Choisir un créneau") } }
                        }
                    }
                    Text("Ce sont des propositions calculées pour leurs enveloppes affichées. Aucune séance n'est ajoutée au planning avant le choix d'un créneau et sa confirmation.", style = MaterialTheme.typography.bodySmall)
                } else if (!programCurrent || scene.path.sessions.isEmpty()) Text(firstReferences?.noticeFr ?: "Les séances apparaissent dès que ton programme est calculé. Tu peux actualiser la proposition ci-dessous.",
                    style = MaterialTheme.typography.bodyMedium)
            }
        }
        TextButton({ detailsOpen = !detailsOpen }, Modifier.heightIn(min = 48.dp).testTag("ambition-detail-toggle-details")) {
            Text(if (detailsOpen) "Replier les détails du programme" else "Comprendre et ajuster mon programme")
        }
        if (detailsOpen) {
        SectionHeader("Ton avancée")
        Column(Modifier.fillMaxWidth().testTag("ambition-detail-cap"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            scene.cap.chapterTitleFr?.takeIf { programCurrent }?.let {
                Text("Chapitre proposé · $it", style = MaterialTheme.typography.titleMedium)
                Text(scene.cap.chapterPositionFr, style = MaterialTheme.typography.bodyMedium)
            }
            scene.cap.nextMilestoneFr?.takeIf { programCurrent }?.let {
                Text("Prochain jalon proposé", style = MaterialTheme.typography.labelLarge)
                Text(it)
            }
            Text(scene.cap.trajectoryFr, style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.testTag("ambition-detail-trajectory"))
            Text(scene.cap.gapFr, style = MaterialTheme.typography.bodyMedium)
            if (programCurrent) scene.cap.nextSession?.let { session ->
                OutlinedButton({ onSession(session.candidate) }, Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    .testTag("ambition-detail-next-session")) {
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(session.titleFr)
                        session.carriedFr?.let { Text(it, Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodyMedium) }
                        Text("Ouvrir l'aperçu", style = MaterialTheme.typography.labelMedium)
                    }
                }
                onPlaceSession?.let { place ->
                    TextButton({ place(session.candidate) }, Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        .testTag("ambition-detail-next-place")) { Text("Choisir un créneau pour cette séance") }
                }
                Text("Ces séances sont des propositions, pas des rendez-vous.", Modifier.testTag("ambition-detail-guarantee"))
            }
            OutlinedButton(onRefresh, Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("ambition-detail-refresh"),
                enabled = !refreshing) { Text(if (refreshing) "Lecture de ton journal…" else "Relire") }
            if (!programCurrent || scene.cap.nextSession == null)
                Text("Ces séances sont des propositions, pas des rendez-vous.", Modifier.testTag("ambition-detail-guarantee"))
            if (!programCurrent && !refreshing) Text(firstReferences?.noticeFr ?: "Ton journal a changé : je relis.",
                modifier = Modifier.testTag("ambition-detail-stale"))
        }
        scene.revision?.let { revision ->
            Text(revisionPresentationText(revision.statusFr), Modifier.testTag("ambition-detail-path-status"))
            revision.noticeFr?.let { Text(revisionPresentationText(it)) }
            onReviewPath?.let { review ->
                OutlinedButton(review, Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("ambition-detail-review-path")) {
                    Text(if (revision.held == null) "Revoir l'adoption du chemin" else "Comparer le chemin adopté aux faits actuels")
                }
            }
        }
        onClarifyConditions?.let { clarify ->
            OutlinedButton(clarify, Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("ambition-detail-clarify")) {
                Text("Préciser les conditions de cette ambition")
            }
        }
        SpaceTabs(Universe.TRAINING, listOf("chemin" to "Préparation", "preuves" to "Repères", "revisions" to "Historique"), tab, { tab = it })
        when (tab) {
            "chemin" -> {
                Column(Modifier.testTag("ambition-detail-path"), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    if (programCurrent) CoverageSeal2027(scene.seal, revisionPresentationText(scene.sealExplanationFr))
                    scene.sealProvenanceFr?.takeIf { programCurrent }?.let { Text(revisionPresentationText(it), style = MaterialTheme.typography.bodySmall) }
                    scene.sharedProjectSeal?.takeIf { programCurrent }?.let { shared ->
                        Text("Chemin commun · ${shared.labelFr}", style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.testTag("ambition-detail-shared-seal"))
                        if (scene.sealExplanationFr != "Ce verdict vaut pour toutes tes ambitions ensemble.")
                            Text("Ce verdict vaut pour toutes tes ambitions ensemble.")
                    }
                    if (programCurrent) {
                        scene.path.waitingFr?.takeUnless { it == scene.sealExplanationFr }?.let { Text(it) }
                        scene.path.chapters.forEach { chapter ->
                            DetailPanel("ambition-detail-chapter-${chapter.id}") {
                                Text(chapter.titleFr, style = MaterialTheme.typography.titleMedium)
                                if (chapter.conditional) Text("Étape proposée, sans durée annoncée.", style = MaterialTheme.typography.labelMedium)
                                chapter.entryCriteriaFr.forEach { Text("Pour entrer · $it") }
                                chapter.exitCriteriaFr.forEach { Text("Critère de passage · $it") }
                            }
                        }
                        if (scene.path.milestones.isNotEmpty()) SectionHeader("Les jalons proposés")
                        scene.path.milestones.forEach { milestone ->
                            Text(milestone.criterionFr, Modifier.testTag("ambition-detail-milestone-${milestone.id}"))
                            ProofSources(milestone.sources, onInspectSource)
                        }
                        if (scene.path.sessions.isNotEmpty()) {
                            SectionHeader("Les séances proposées")
                        } else Text("Aucune séance proposée pour le moment.", Modifier.testTag("ambition-detail-no-sessions"))
                        scene.path.sessions.forEach { session ->
                            OutlinedButton({ onSession(session.candidate) }, Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                .testTag("ambition-detail-session-${session.candidate.id}")) {
                                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(session.titleFr, style = MaterialTheme.typography.titleMedium)
                                    Text(session.timingFr, style = MaterialTheme.typography.bodyMedium)
                                    session.carriedFr?.let { Text(it, Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodyMedium) }
                                    Text("Ouvrir l'aperçu existant", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                            onPlaceSession?.let { place ->
                                TextButton({ place(session.candidate) }, Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                    .testTag("ambition-detail-place-${session.candidate.id}")) {
                                    Text("Choisir un créneau pour cette séance")
                                }
                            }
                            ProofSources(session.sources, onInspectSource)
                        }
                        if (scene.path.notPreparedFr.isNotEmpty()) SectionHeader("Ce que le chemin ne prépare pas")
                        scene.path.notPreparedFr.forEach { Text(it) }
                        scene.path.reasonsFr.forEach { Text(it) }
                    }
                    onOpenThread?.let { open ->
                        TextButton(open, Modifier.heightIn(min = 48.dp).testTag("ambition-detail-open-thread")) { Text("Ouvrir le Fil du temps") }
                    }
                }
            }
            "preuves" -> {
                Column(Modifier.testTag("ambition-detail-proofs"), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text("Les exigences et leurs preuves", style = MaterialTheme.typography.titleLarge)
                    if (programCurrent) {
                        scene.state.emptyFr?.let { Text(it) }
                        if (scene.proofs.isEmpty()) Text("Aucune preuve actuelle n'est fournie pour cette ambition.")
                        scene.proofs.forEach { proof -> DetailProof(proof, onInspectProof, onInspectSource) }
                        if (scene.demands.rows.isNotEmpty()) SectionHeader("Ce que l'ambition demande")
                        scene.demands.rows.forEach { demand ->
                            Column(Modifier.semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("${demand.labelFr} · ${demand.importanceFr}", style = MaterialTheme.typography.titleMedium)
                                Text(demand.demandFr)
                                HorizontalDivider()
                            }
                        }
                        Text(scene.demands.sourceFr, style = MaterialTheme.typography.bodySmall)
                        scene.state.restrictionsFr.forEach { Text(it, Modifier.testTag("ambition-detail-restriction")) }
                        scene.state.measurementsFr.forEach { Text(it) }
                    } else if (!refreshing) Text("Relire ton journal permet d'afficher les preuves.", Modifier.testTag("ambition-detail-proofs-unavailable"))
                }
            }
            "revisions" -> {
                Column(Modifier.testTag("ambition-detail-revisions"), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text("Ce qui a changé dans ton chemin", style = MaterialTheme.typography.titleLarge)
                    Text(revisionPresentationText(scene.revisionsNoticeFr), Modifier.testTag("ambition-detail-revision-notice"))
                    scene.revisions.forEach { revision ->
                        DetailPanel("ambition-detail-revision-${revision.at}") {
                            Text(DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.FRENCH)
                                .format(Instant.ofEpochMilli(revision.at).atZone(ZoneId.of(zoneId))), style = MaterialTheme.typography.labelLarge)
                            Text(revision.causeFr)
                            Text(revision.decisionFr)
                        }
                    }
                }
            }
        }
        if (programCurrent && scene.path.unknownsFr.isNotEmpty()) {
            SectionHeader("Ce que je ne sais pas")
            scene.path.unknownsFr.forEach { Text(it) }
        }
        }
        scene.savedNotesFr?.let { notes ->
            val receipt = AmbitionDisplayText.isAdoptionReceipt(scene.goal.notes)
            SectionHeader(scene.notesLabelFr)
            TextButton({ notesOpen = !notesOpen }, Modifier.heightIn(min = 48.dp).testTag("ambition-detail-toggle-notes")) {
                Text(if (receipt) { if (notesOpen) "Replier le reçu" else "Lire le reçu" }
                    else { if (notesOpen) "Replier tes notes" else "Lire tes notes" })
            }
            if (notesOpen) {
                Text(notes, Modifier.testTag("ambition-detail-saved-notes"))
                if (receipt) {
                    TextButton({ receiptSourceOpen = !receiptSourceOpen }, Modifier.heightIn(min = 48.dp)
                        .testTag("ambition-detail-toggle-receipt-source")) {
                        Text(if (receiptSourceOpen) "Replier la source technique" else "Consulter la source technique du reçu")
                    }
                    if (receiptSourceOpen) Text(requireNotNull(scene.goal.notes),
                        Modifier.testTag("ambition-detail-receipt-source"), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        revisionPresentationLimits(scene.limitsFr.filterNot { !programCurrent && it == "Ton journal a changé : je relis." })
            .forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
        SectionHeader("Agir sur cette ambition")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (onPrepareDeadline != null) OutlinedButton({ deadlineGoal = scene.goal },
                Modifier.heightIn(min = 48.dp).testTag("ambition-detail-deadline"),
                enabled = scene.canRequestPause && !refreshing) {
                Text(if (scene.goal.deadline == null) "Choisir une échéance" else "Modifier l'échéance")
            }
            OutlinedButton(onPreparePause, Modifier.heightIn(min = 48.dp).testTag("ambition-detail-pause"), enabled = scene.canRequestPause) {
                Text("Mettre en pause")
            }
            if (onPrepareAbandon != null) OutlinedButton(onPrepareAbandon,
                Modifier.heightIn(min = 48.dp).testTag("ambition-detail-abandon"), enabled = scene.canRequestAbandon) {
                Text("Abandonner cette ambition")
            }
        }
        action?.let { view ->
            Box(Modifier.testTag("ambition-detail-action")) {
                ActionCard2027(AmbitionDisplayText.action(view), onConfirmAction, onDismissAction, onUndoAction, confirmEnabled = !refreshing)
            }
        }
        Spacer(Modifier.height(16.dp))
    }
    deadlineGoal?.let { editing ->
        if (onPrepareDeadline != null) AmbitionDeadline2027(editing, zoneId, { deadlineGoal = null }, onPrepareDeadline)
    }
}

@Composable
private fun DetailPanel(tag: String, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(modifier.fillMaxWidth().testTag(tag), shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }
}

@Composable
private fun DetailProof(proof: ProofRow, inspect: ((String) -> Unit)?, onInspectSource: ((ProofSource) -> Unit)?) {
    val description = "${proof.labelFr}, ${proof.natureFr}. ${proof.valueFr.orEmpty()} ${proof.messageFr} ${proof.gapFr}. ${proof.sources.joinToString { it.labelFr }}"
    DetailPanel("ambition-detail-proof-${proof.id}", Modifier
        .then(if (inspect != null) Modifier.clickable { inspect(proof.id) } else Modifier)
        .semantics(mergeDescendants = true) {
            contentDescription = description
            if (inspect != null) customActions = listOf(CustomAccessibilityAction("Demander à propos de ${proof.labelFr}") { inspect(proof.id); true })
        }) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            NatureMark(proof.nature)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(proof.labelFr, style = MaterialTheme.typography.titleMedium)
                Text(proof.natureFr, style = MaterialTheme.typography.labelLarge)
            }
        }
        proof.valueFr?.let { Text(it, style = SportType.metric) }
        Text(proof.messageFr)
        Text(proof.gapFr)
        Text(proof.freshnessFr, style = MaterialTheme.typography.bodySmall)
        Text(proof.comparisonFr, style = MaterialTheme.typography.bodySmall)
        ProofSources(proof.sources, onInspectSource)
    }
}
