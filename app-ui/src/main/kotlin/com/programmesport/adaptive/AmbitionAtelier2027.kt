@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.programmesport.adaptive

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.saveable.mapSaver
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import com.programmesport.AmbitionProtocolChoice
import com.programmesport.CapacityAnswer
import com.programmesport.CapacityNature
import com.programmesport.Codec
import com.programmesport.chemin.c4.PathSessionCandidate
import com.programmesport.experience.actions.ActionView
import com.programmesport.experience.ambition.*
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString

private val AmbitionGold = Color(0xFFE9B865)
private val AmbitionInstrument = Color(0xFF0C0810)

// Changing a canonical choice while its editor is hidden invalidates the old unsaved draft.
private fun conditionDraftKey(question: AmbitionProtocolQuestionScene): String =
    question.requirementId + "\n" + Codec.json.encodeToString(
        question.selected?.let { it.copy(conditions = it.conditions.toSortedMap()) })

private val ConditionDraftKeysSaver = mapSaver<MutableMap<String, String>>(
    save = { it },
    restore = { saved ->
        if (saved.values.any { it !is String }) null
        else saved.mapValues { (_, value) -> value as String }.toMutableMap()
    },
)

/** One progressive sheet; the host owns the encrypted draft, calculations and canonical P4 action. */
/** Catalogue d'exercices pour lire la fiche de programme ; chargé une fois, hors du fil de composition principal. */
private val programCatalog: List<com.programmesport.Exercise> by lazy { com.programmesport.ContentPack.load().exercises }

@Composable
internal fun AmbitionAtelier2027(
    scene: AmbitionAtelierScene,
    onPhrase: (String) -> Unit,
    onConfirm: () -> Unit,
    onStage: (AtelierStep) -> Unit,
    onClose: () -> Unit,
    onSession: (PathSessionCandidate) -> Unit,
    onPrepareAdoption: () -> Unit,
    action: ActionView? = null,
    onConfirmAction: () -> Unit = {},
    onDismissAction: () -> Unit = {},
    onUndoAction: () -> Unit = {},
    onOpenThread: (() -> Unit)? = null,
    onQuestionAnswer: ((String, CapacityAnswer) -> Unit)? = null,
    modifier: Modifier = Modifier,
    clarification: AmbitionClarificationScene? = null,
    onConfigurationChange: ((AmbitionProtocolChoice) -> Unit)? = null,
    onOpenTest: ((String) -> Unit)? = null,
    phraseEditable: Boolean = true,
    prepareLabelFr: String = "Vérifier et créer mon programme",
    noticeFr: String? = null,
    closeLabelFr: String = "Garder le brouillon et fermer",
    onInspectSource: ((ProofSource) -> Unit)? = null,
    sourceManagement: (@Composable () -> Unit)? = null,
    compactCreation: Boolean = false,

    /** V1.1 : lecture du modèle du téléphone pour cette phrase (phrase lue, réponse brute) ; complète la fiche. */
    modelReading: Pair<String, String>? = null,
    creationBusy: Boolean = false,
    creationZoneId: String = "UTC",
    onAsk: (() -> Unit)? = null,
    creationQuestionIds: List<String>? = null,
    onCreationQuestionAnswered: ((String) -> Unit)? = null,
    pendingCreationAnswer: MutableState<String>? = null,
    pendingCreationQuestionId: MutableState<String?>? = null,
    onAdvancedExerciseGoal: (() -> Unit)? = null,
    localReadState: AmbitionLocalReadState = AmbitionLocalReadState.IDLE,
    onRetryLocalRead: (() -> Unit)? = null,
    focusedRequirementId: String? = null,
    /** Host count of real openings; null keeps the historical « every new composition is a new opening ». */
    openingId: Int? = null,
) {
    var detailedCreation by rememberSaveable { mutableStateOf(compactCreation && scene.currentStep == AtelierStep.KNOWN) }
    var answeredCreationQuestions by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var handledOpening by rememberSaveable { mutableStateOf<Int?>(null) }
    var handledStage by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(compactCreation, phraseEditable, scene.currentStep, scene.understanding.confirmed, openingId) {
        // A new Create opening / explicit return to the phrase cannot be redirected by an older
        // restored advanced tab. Manually opening advanced conditions keeps its current owner.
        // An Activity recreation of the SAME opening (same host opening, same stage) is neither:
        // it keeps the restored detailed view and its unsubmitted drafts.
        val stage = "$compactCreation|$phraseEditable|${scene.currentStep}|${scene.understanding.confirmed}"
        val transition = openingId == null || handledOpening != openingId || handledStage != stage
        handledOpening = openingId; handledStage = stage
        if (transition && compactCreation && phraseEditable && !scene.understanding.confirmed && scene.currentStep == AtelierStep.UNDERSTOOD)
            detailedCreation = false
    }
    if (compactCreation && phraseEditable && !detailedCreation) {
        AmbitionCreation2027(scene, onPhrase, onConfirm, onClose, onSession, onPrepareAdoption,
            action, onConfirmAction, onDismissAction, onUndoAction, modelReading, noticeFr,
            creationBusy, onAsk, { detailedCreation = true; onStage(AtelierStep.KNOWN) },
            creationQuestionIds ?: answeredCreationQuestions,
            { id -> if (onCreationQuestionAnswered != null) onCreationQuestionAnswered(id)
                else answeredCreationQuestions = answeredCreationQuestions + id }, creationZoneId,
            pendingCreationAnswer, pendingCreationQuestionId, modifier, localReadState, onRetryLocalRead)
        return
    }
    BackHandler(onBack = onClose)
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    val phraseFocus = remember { FocusRequester() }
    // A different step hides the editor, not the person's unsubmitted input.
    // A new phrase owns a different set of drafts; no condition is applied by navigation.
    val (conditionDrafts, savedConditionKeys) = key(scene.phrase) {
        rememberSaveableStateHolder() to rememberSaveable(saver = ConditionDraftKeysSaver) { mutableMapOf<String, String>() }
    }
    val currentConditionKeys = (clarification?.questions.orEmpty() + clarification?.editableQuestions.orEmpty() +
        clarification?.selections.orEmpty()).distinctBy { it.requirementId }
        .associate { it.requirementId to conditionDraftKey(it) }
    SideEffect {
        // Observe canonical changes even while PATH hides the forms. Forgetting the old state also
        // prevents A -> B -> A from reviving an input draft that belonged to the earlier choice.
        savedConditionKeys.filter { (id, previous) -> currentConditionKeys[id] != previous }
            .values.forEach(conditionDrafts::removeState)
        savedConditionKeys.clear()
        savedConditionKeys.putAll(currentConditionKeys)
    }
    var creationDetails by rememberSaveable(scene.phrase) { mutableStateOf(false) }
    val showDetails = !compactCreation || detailedCreation || creationDetails
    var editingConfiguration by rememberSaveable(scene.phrase) { mutableStateOf<String?>(null) }
    LaunchedEffect(focusedRequirementId, scene.phrase) {
        if (focusedRequirementId != null) editingConfiguration = focusedRequirementId
    }
    val editingQuestion = (clarification?.editableQuestions.orEmpty() + clarification?.selections.orEmpty())
        .distinctBy { it.requirementId }.singleOrNull { it.requirementId == editingConfiguration }
    val targetedQuestion = editingQuestion?.takeIf { it.requirementId == focusedRequirementId }
    val clarificationRows = if (onConfigurationChange != null)
        (listOfNotNull(editingQuestion) + clarification?.questions.orEmpty()
            .filterNot { it.requirementId == editingQuestion?.requirementId }).take(3) else emptyList()
    fun editPhrase() { if (!phraseEditable) return; scope.launch { scroll.scrollTo(0); phraseFocus.requestFocus() } }
    @Composable fun Steps() {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.testTag("ambition-steps")) {
            scene.steps.forEach { step ->
                FilterChip(scene.currentStep == step, {
                    if (compactCreation && step in listOf(AtelierStep.DEMANDS, AtelierStep.KNOWN)) creationDetails = true
                    onStage(step)
                }, { Text(atelierStepLabel(step)) },
                    Modifier.heightIn(min = 48.dp).testTag("ambition-step-${step.name.lowercase()}").semantics {
                        stateDescription = when {
                            step == scene.currentStep -> "Étape ouverte"
                            scene.understanding.confirmed && step == AtelierStep.UNDERSTOOD -> "Compréhension confirmée"
                            scene.understanding.confirmed -> "Étape disponible"
                            else -> "Étape à lire"
                        }
                    }, enabled = scene.understanding.confirmed || step == AtelierStep.UNDERSTOOD,
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = AmbitionGold, selectedLabelColor = AmbitionInstrument))
            }
        }
    }
    Column(modifier.fillMaxSize().verticalScroll(scroll).padding(16.dp).testTag("ambition-atelier"),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        FitText("Ton ambition", MaterialTheme.typography.headlineMedium)
        if (compactCreation && detailedCreation) TextButton({ detailedCreation = false }, Modifier.heightIn(min = 48.dp)) {
            Text("Retour à mon programme")
        }
        if (compactCreation && detailedCreation) onAdvancedExerciseGoal?.let { open ->
            TextButton(open, Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("ambition-advanced-exercise-goal")) {
                Text("Définir un objectif précis par exercice")
            }
        }
        TextButton(onClose, Modifier.heightIn(min = 48.dp).testTag("ambition-close")) { Text(closeLabelFr) }
        if (phraseEditable) Text("Une phrase pour commencer. Tu peux corriger ce que j'ai compris.", style = MaterialTheme.typography.bodyLarge)
        noticeFr?.let { Text(it, Modifier.testTag("ambition-notice").semantics { liveRegion = LiveRegionMode.Polite }) }
        OutlinedTextField(scene.phrase, onPhrase, Modifier.fillMaxWidth().focusRequester(phraseFocus).testTag("ambition-phrase"),
            label = { Text("Ton ambition") }, placeholder = { Text("Ce que tu aimerais accomplir…") }, minLines = 2, readOnly = !phraseEditable,
            )
        if (!compactCreation) sourceManagement?.invoke()
        if (!compactCreation) Steps()
        scene.refusal?.let { refusal ->
            AmbitionBlock("ambition-refusal") {
                Text(refusal.titleFr, style = MaterialTheme.typography.titleLarge)
                Text(refusal.reasonFr)
                Text("Une voie plus sûre", style = MaterialTheme.typography.titleMedium)
                Text(refusal.safeWayFr)
                Text(refusal.sourceFr, style = MaterialTheme.typography.bodySmall)
            }
        }
        scene.steps.filter { showDetails || it == AtelierStep.UNDERSTOOD || it == AtelierStep.PATH }.forEach { step ->
            val open = if (compactCreation && (step == AtelierStep.UNDERSTOOD || step == AtelierStep.PATH)) true
                else scene.currentStep == step
            val summary = when (step) {
                AtelierStep.UNDERSTOOD -> scene.understanding.titleFr
                AtelierStep.DEMANDS -> "Les capacités demandées par cette ambition"
                AtelierStep.KNOWN -> "Les preuves connues et les inconnues"
                AtelierStep.PATH -> scene.path.currentPreparationLabelFr ?: "Le programme reste à composer"
            }
            Column(Modifier.fillMaxWidth().testTag("ambition-section-${step.name.lowercase()}"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    .clickable(enabled = scene.understanding.confirmed || step == AtelierStep.UNDERSTOOD) { onStage(step) }
                    .semantics(mergeDescendants = true) {
                        heading()
                        if (scene.understanding.confirmed || step == AtelierStep.UNDERSTOOD)
                            customActions = listOf(CustomAccessibilityAction("Ouvrir ${atelierStepLabel(step)}") { onStage(step); true })
                    }.padding(vertical = 8.dp)) {
                    Text(atelierStepLabel(step), style = MaterialTheme.typography.titleLarge)
                    if (!open) Text(summary, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (open) when (step) {
                    AtelierStep.UNDERSTOOD -> {
                        Text("Voici ce que j'ai compris.", style = MaterialTheme.typography.bodyLarge)
                        // V1.1 : la fiche lisible — chaque objectif, son départ, sa cible et un avis de réalisme.
                        val rulesSheet = remember(scene.phrase) { com.programmesport.programme.ProgramSheet.parse(scene.phrase, java.time.LocalDate.now(), programCatalog) }
                        val sheet = remember(scene.phrase, modelReading) {
                            modelReading?.takeIf { it.first == scene.phrase }?.let { com.programmesport.programme.ProgramSheetAi.merge(scene.phrase, it.second, rulesSheet, programCatalog) } ?: rulesSheet
                        }
                        // V1.1 : ce que l'IA a compris en plus rejoint la phrase sur un geste, pour que les séances en tiennent compte.
                        val aiAdditions = remember(rulesSheet, sheet) { com.programmesport.programme.ProgramSheetAi.additions(rulesSheet, sheet) }
                        if (phraseEditable && aiAdditions.isNotEmpty()) OutlinedButton({ onPhrase(scene.phrase.trimEnd() + "\n" + aiAdditions.joinToString(" ; ")) },
                            Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("ambition-ai-additions")) { Text("Ajouter à ma phrase ce que l'IA a compris") }
                        if (sheet.goals.isNotEmpty()) Column(Modifier.fillMaxWidth().testTag("ambition-program-sheet"), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(sheet.summaryFr().lineSequence().first(), style = MaterialTheme.typography.titleMedium)
                            sheet.goals.forEach { goal -> Text("• " + com.programmesport.programme.ProgramSheet.lineFr(goal), style = MaterialTheme.typography.bodyLarge) }
                        }
                        // V1.1 : quelques questions légères pour personnaliser ; chaque réponse complète la phrase, visible et modifiable.
                        val questions = remember(scene.phrase, sheet) { com.programmesport.programme.ProgramReferences.questions(scene.phrase, sheet) }
                        if (phraseEditable && !compactCreation && questions.isNotEmpty()) Column(Modifier.fillMaxWidth().testTag("ambition-questions"), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Pour personnaliser (facultatif)", style = MaterialTheme.typography.titleSmall)
                            questions.take(3).forEach { q ->
                                Text(q.textFr, style = MaterialTheme.typography.bodyMedium)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    q.answers.forEach { (label, sentence) ->
                                        OutlinedButton({ onPhrase(scene.phrase.trimEnd() + "\n" + sentence) }, Modifier.heightIn(min = 48.dp)) { Text(label) }
                                    }
                                    if (q.id != "experience") TextButton({ editPhrase() }, Modifier.heightIn(min = 48.dp)) { Text("Je l'indique") }
                                }
                            }
                        }
                        if (sheet.goals.isEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("Résultat" to scene.understanding.outcomeFr, "Échéance" to scene.understanding.horizonFr,
                                "Cible" to (scene.understanding.targetFr ?: "À préciser si utile")).forEach { (label, value) ->
                                OutlinedButton({ editPhrase() }, enabled = phraseEditable, modifier = Modifier.heightIn(min = 48.dp).semantics {
                                    contentDescription = if (phraseEditable) "$label : $value. Corriger dans ta phrase." else "$label : $value. Phrase de l’ambition conservée."
                                }) { Column { Text(label, style = MaterialTheme.typography.labelMedium); Text(value) } }
                            }
                        }
                        scene.understanding.toClarifyFr.forEach { Text("À préciser · $it", modifier = Modifier.testTag("ambition-clarification")) }
                        if (sheet.goals.isEmpty() && scene.understanding.magnitudesFr.isNotEmpty()) {
                            Text("Les grandeurs que tu as dites", style = MaterialTheme.typography.titleSmall)
                            scene.understanding.magnitudesFr.forEach { Text(it, style = SportType.metric) }
                        }
                        if (phraseEditable) TextButton({ editPhrase() }, Modifier.heightIn(min = 48.dp)) { Text("Corriger ma phrase") }
                        Button(onConfirm, enabled = scene.understanding.canConfirm,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("ambition-confirm-understanding")) {
                            Text(scene.understanding.confirmLabelFr)
                        }
                        AtelierGuarantee()
                    }
                    AtelierStep.DEMANDS -> {
                        Text("Ce que ce défi demande.", style = MaterialTheme.typography.bodyLarge)
                        if (scene.demands.rows.isEmpty()) Text("Les exigences restent à préciser avec tes mots.")
                        scene.demands.rows.forEach { row ->
                            val ruleInk = universe(Universe.TRAINING).accent
                            val ruleWidth = when (row.importanceFr) { "Déterminante" -> 4.dp; "Importante" -> 2.dp; else -> 1.dp }
                            Column(Modifier.fillMaxWidth().drawBehind { drawLine(ruleInk, Offset.Zero, Offset(0f, size.height), ruleWidth.toPx()) }
                                .padding(start = 12.dp).semantics(mergeDescendants = true) {
                                contentDescription = "${row.labelFr}, ${row.importanceFr}. ${row.demandFr}"
                            }.testTag("ambition-demand-${row.id}"), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(row.importanceFr, style = SportType.overline, color = MaterialTheme.colorScheme.primary)
                                Text(row.labelFr, style = MaterialTheme.typography.titleMedium)
                                Text(row.demandFr)
                                HorizontalDivider()
                            }
                        }
                        Text(scene.demands.sourceFr, style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("ambition-demand-source"))
                        OutlinedButton({ onStage(AtelierStep.KNOWN) }, Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Lire ce que tu connais de moi") }
                        AtelierGuarantee()
                    }
                    AtelierStep.KNOWN -> {
                        Text("Où tu en es.", style = MaterialTheme.typography.bodyLarge)
                        if (targetedQuestion != null && onConfigurationChange != null) {
                            conditionDrafts.SaveableStateProvider(conditionDraftKey(targetedQuestion)) {
                                AmbitionProtocolQuestion2027(targetedQuestion, onConfigurationChange, onOpenTest,
                                    Modifier.testTag("first-reference-targeted-editor"))
                            }
                        } else if (focusedRequirementId != null && scene.understanding.confirmed && !creationBusy && clarification != null &&
                            clarification.editableQuestions.none { it.requirementId == focusedRequirementId }) {
                            Text("Ce repère n’a plus de choix de protocole disponible dans cette lecture. Aucun choix n’a été appliqué.")
                        }
                        scene.state.emptyFr?.let { Text(it, Modifier.testTag("ambition-state-empty")) }
                        scene.state.rows.forEach { proof ->
                            AmbitionBlock("ambition-proof-${proof.id}", "${proof.labelFr}, ${proof.natureFr}. ${proof.valueFr.orEmpty()} ${proof.messageFr} ${proof.gapFr}. ${proof.sources.joinToString { it.labelFr }}") {
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    NatureMark(proof.nature)
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
                            clarification?.selections?.singleOrNull { it.requirementId == proof.id }?.let { answer ->
                                val declared = answer.declarations.singleOrNull { it.reference == answer.selected?.declarationRef }
                                val protocol = answer.options.singleOrNull { it.protocol.id == answer.selected?.protocolId &&
                                    it.protocol.version == answer.selected?.protocolVersion }
                                val configured = answer.configurationForm?.takeIf {
                                    answer.selected?.conditions?.get("scope_id") == it.scope }
                                if (editingConfiguration != proof.id) {
                                    if (declared != null) {
                                        Text("Déclaration choisie · ${declared.labelFr}", Modifier.testTag("ambition-declaration-selected-${proof.id}"))
                                        if (declared.detailFr.isNotBlank()) Text(declared.detailFr)
                                        Text(declared.recordedAtFr, style = MaterialTheme.typography.bodySmall)
                                    } else if (protocol != null) Text("Test choisi · ${protocol.labelFr ?: protocol.protocol.name}",
                                        Modifier.testTag("ambition-protocol-selected-${proof.id}"))
                                    else if (configured != null) {
                                        Text("Conditions déclarées · ${configured.labelFr}",
                                            Modifier.testTag("ambition-configuration-selected-${proof.id}"))
                                        configured.fields.forEach { field ->
                                            val raw = answer.selected?.conditions?.get(field.key)
                                            val readable = field.options.singleOrNull { it.value == raw }?.labelFr
                                                ?: raw?.takeIf(String::isNotBlank) ?: "inconnue"
                                            Text("${field.labelFr} : $readable", style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                    if (declared != null || protocol != null || configured != null) TextButton({ editingConfiguration = proof.id },
                                        Modifier.heightIn(min = 48.dp).testTag(when {
                                            declared != null -> "ambition-declaration-edit-${proof.id}"
                                            configured != null -> "ambition-configuration-edit-${proof.id}"
                                            else -> "ambition-protocol-edit-${proof.id}"
                                        })) { Text("Modifier ce choix") }
                                } else TextButton({ editingConfiguration = null }, Modifier.heightIn(min = 48.dp)
                                    .testTag("ambition-protocol-edit-close-${proof.id}")) { Text("Terminer le choix") }
                            }
                            if (onConfigurationChange != null) clarificationRows
                                .filter { it.requirementId == proof.id && it.requirementId != targetedQuestion?.requirementId }.forEach { question ->
                                    conditionDrafts.SaveableStateProvider(conditionDraftKey(question)) {
                                        AmbitionProtocolQuestion2027(question, onConfigurationChange, onOpenTest)
                                    }
                                }
                        }
                        if (onConfigurationChange != null) clarificationRows
                            .filter { question -> question.requirementId != targetedQuestion?.requirementId && scene.state.rows.none { it.id == question.requirementId } }.forEach { question ->
                                conditionDrafts.SaveableStateProvider(conditionDraftKey(question)) {
                                    AmbitionProtocolQuestion2027(question, onConfigurationChange, onOpenTest)
                                }
                            }
                        if (clarification?.moreQuestions == true) Text("D’autres précisions pourront être reprises plus tard.")
                        scene.state.questions.take((3 - clarificationRows.size).coerceAtLeast(0)).forEach { question ->
                            AmbitionBlock("ambition-question-${question.id}") {
                                Text(question.promptFr, style = MaterialTheme.typography.titleMedium)
                                var details by rememberSaveable(question.id) { mutableStateOf(false) }
                                TextButton({ details = !details }, Modifier.heightIn(min = 48.dp)) { Text("Pourquoi je te le demande") }
                                if (details) { Text(question.whyFr); Text(question.consequenceFr) }
                                if (onQuestionAnswer != null) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    question.answers.forEach { answer ->
                                        OutlinedButton({ onQuestionAnswer(question.id, answer) }, Modifier.heightIn(min = 48.dp)) {
                                            Text(when (answer) { CapacityAnswer.I_DO_NOT_KNOW -> "Je ne sais pas"; CapacityAnswer.MEASURE_INSTEAD -> "Le mesurer plutôt"; CapacityAnswer.ANSWERED -> "Préciser ma réponse" })
                                        }
                                    }
                                } else Text("Tu peux garder cette capacité inconnue ou préciser ta phrase.")
                            }
                        }
                        scene.state.restrictionsFr.forEach { Text(it, Modifier.testTag("ambition-restriction")) }
                        scene.state.measurementsFr.forEach { Text(it) }
                        OutlinedButton({ onStage(AtelierStep.PATH) }, Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Voir mon programme") }
                        AtelierGuarantee()
                    }
                    AtelierStep.PATH -> {
                        Box(Modifier.testTag("ambition-path-summary")) {
                            CoverageSeal2027(scene.path.seal, scene.path.sealExplanationFr, scene.path.currentPreparationLabelFr)
                        }
                        scene.path.componentPreparation.forEachIndexed { index, row ->
                            AmbitionBlock("ambition-component-preparation-$index") {
                                Text(row.goal.labelFr, style = MaterialTheme.typography.titleMedium)
                                Text(when (row.state) {
                                    com.programmesport.programme.ProgramPreparationCoverage.State.EXERCISE_PREPARATION -> "Exercice proposé"
                                    com.programmesport.programme.ProgramPreparationCoverage.State.GENERAL_PREPARATION -> "Préparation générale"
                                    com.programmesport.programme.ProgramPreparationCoverage.State.NO_CURRENT_PREPARATION -> "Pas de séance actuelle"
                                }, style = MaterialTheme.typography.labelMedium)
                                Text(row.explanationFr)
                                Text(row.limitationFr, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        if (showDetails) scene.path.sealProvenanceFr?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                        scene.path.waitingFr?.takeUnless { it == scene.path.sealExplanationFr }?.let { Text(it, Modifier.testTag("ambition-path-waiting")) }
                        if (showDetails) scene.path.coverage.forEach { coverage ->
                            Text("${coverage.labelFr} · ${coverage.methodLabelFr}", style = MaterialTheme.typography.titleSmall)
                            coverage.reasonsFr.forEach { Text(it) }
                        }
                        if (showDetails && scene.path.chapters.isNotEmpty()) Text("Les chapitres conditionnels", style = MaterialTheme.typography.titleMedium)
                        if (showDetails) scene.path.chapters.forEach { chapter ->
                            AmbitionBlock("ambition-chapter-${chapter.id}") {
                                Text(chapter.titleFr, style = MaterialTheme.typography.titleMedium)
                                if (chapter.conditional) Text("Étape proposée, sans durée annoncée.", style = MaterialTheme.typography.labelMedium)
                                chapter.entryCriteriaFr.forEach { Text("Pour entrer · $it") }
                                chapter.exitCriteriaFr.forEach { Text("Pour passer ce chapitre · $it") }
                            }
                        }
                        if (showDetails) scene.path.milestones.forEach { milestone ->
                            Text(milestone.criterionFr, Modifier.testTag("ambition-milestone-${milestone.id}")); ProofSources(milestone.sources, onInspectSource)
                        }
                        if (scene.path.sessions.isNotEmpty()) {
                            Text("Les premières séances proposées", style = MaterialTheme.typography.titleMedium)
                        }
                        scene.path.sessions.forEach { session ->
                            OutlinedButton({ onSession(session.candidate) }, Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                .testTag("ambition-session-${session.candidate.id}")) {
                                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(session.titleFr, style = MaterialTheme.typography.titleMedium)
                                    Text(session.timingFr, style = MaterialTheme.typography.bodyMedium)
                                    session.carriedFr?.let { Text(it, Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodyMedium) }
                                    Text("Ouvrir l'aperçu de séance", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                            if (showDetails) ProofSources(session.sources, onInspectSource)
                        }
                        if (onOpenThread != null) TextButton(onOpenThread, Modifier.heightIn(min = 48.dp).testTag("ambition-open-thread")) { Text("Ouvrir le Fil du temps") }
                        if (scene.path.notPreparedFr.isNotEmpty()) Text("Ce que le programme ne prépare pas", style = MaterialTheme.typography.titleMedium)
                        scene.path.notPreparedFr.forEach { Text(it) }
                        if (showDetails || !scene.path.canRequestAdoption) scene.path.reasonsFr.forEach { Text(it) }
                        if (showDetails && scene.path.unknownsFr.isNotEmpty()) Text("Ce que je ne sais pas", style = MaterialTheme.typography.titleMedium)
                        if (showDetails) scene.path.unknownsFr.forEach { Text(it) }
                        scene.path.limitsFr.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
                        if (action != null) {
                            Box(Modifier.testTag("ambition-adoption-action")) {
                                ActionCard2027(AmbitionDisplayText.action(action), onConfirmAction, onDismissAction, onUndoAction,
                                    confirmEnabled = scene.path.canRequestAdoption)
                            }
                        } else if (scene.path.canRequestAdoption) {
                            Button(onPrepareAdoption, Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("ambition-prepare-adoption")) { Text(prepareLabelFr) }
                        }
                        AtelierGuarantee()
                    }
                }
                HorizontalDivider()
            }
        }
        if (compactCreation) TextButton({ creationDetails = !creationDetails },
            Modifier.heightIn(min = 48.dp).testTag("ambition-creation-details")) {
            Text(if (creationDetails) "Replier les détails" else "Exigences, preuves et détails")
        }
        if (compactCreation) { Steps(); sourceManagement?.invoke() }
        Spacer(Modifier.height(16.dp))
    }
}

private fun atelierStepLabel(step: AtelierStep): String = when (step) {
    AtelierStep.UNDERSTOOD -> "Ton ambition"
    AtelierStep.DEMANDS -> "Ce que tu prépares"
    AtelierStep.KNOWN -> "Tes repères"
    AtelierStep.PATH -> "Ton programme"
}

@Composable
private fun AtelierGuarantee() {
    Text("Tes mots restent la référence. Rien n'est adopté sans ta validation.", Modifier.testTag("ambition-atelier-guarantee"))
}

@Composable
private fun AmbitionBlock(tag: String, description: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(MaterialTheme.colorScheme.surfaceContainerLow)
        .padding(18.dp).testTag(tag).semantics(mergeDescendants = description != null) { if (description != null) contentDescription = description }, verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
}

@Composable
internal fun ProofSources(sources: List<ProofSource>, onInspectSource: ((ProofSource) -> Unit)? = null) {
    sources.forEach { source ->
        if (onInspectSource == null) Text(source.labelFr, style = MaterialTheme.typography.bodySmall)
        else TextButton({ onInspectSource(source) }, Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .testTag("ambition-source-${source.kind}-${source.id}")) {
            Text("Consulter la source · ${source.labelFr}")
        }
    }
}

@Composable
internal fun NatureMark(nature: CapacityNature) {
    val ink = MaterialTheme.colorScheme.onSurface
    Canvas(Modifier.size(48.dp).clearAndSetSemantics { }) {
        val r = size.minDimension / 3
        val stroke = Stroke(2.dp.toPx(), pathEffect = if (nature == CapacityNature.UNKNOWN) PathEffect.dashPathEffect(floatArrayOf(6f, 6f)) else null)
        drawCircle(ink, r, style = stroke)
        when (nature) {
            CapacityNature.MEASUREMENT -> drawCircle(AmbitionGold, r - 3.dp.toPx())
            CapacityNature.ESTIMATION -> for (i in -2..2) { val y = center.y + i * r / 3; val half = kotlin.math.sqrt((r * r - (y - center.y) * (y - center.y)).coerceAtLeast(0f)); drawLine(ink, Offset(center.x - half, y), Offset(center.x + half, y), 2.dp.toPx()) }
            else -> Unit
        }
    }
}

@Composable
internal fun CoverageSeal2027(seal: CoverageSeal?, explanation: String, labelFr: String? = null) {
    val caption = labelFr ?: seal?.labelFr ?: "Programme à préciser"
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(AmbitionInstrument).padding(18.dp)
        .semantics(mergeDescendants = true) { contentDescription = "${caption}. $explanation" }
        .testTag("ambition-coverage-seal"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Canvas(Modifier.size(56.dp).clearAndSetSemantics { }) {
            val r = size.minDimension / 3
            val stroke = Stroke(2.dp.toPx())
            drawCircle(AmbitionGold, r, style = stroke)
            when (seal) {
                CoverageSeal.BUILT -> drawCircle(AmbitionGold, r)
                CoverageSeal.ADAPTED -> clipRect(right = center.x) { drawCircle(AmbitionGold, r) }
                CoverageSeal.ACCOMPANIED -> drawCircle(AmbitionGold, r - 5.dp.toPx(), style = stroke)
                CoverageSeal.OUT_OF_SCOPE, CoverageSeal.REFUSED -> drawLine(AmbitionGold, Offset(center.x - r, center.y + r), Offset(center.x + r, center.y - r), 2.dp.toPx())
                null -> Unit
            }
        }
        Text(caption, style = MaterialTheme.typography.titleLarge, color = Color.White)
        Text(explanation, style = MaterialTheme.typography.bodyLarge, color = Color.White)
    }
}
