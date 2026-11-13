@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.programmesport.adaptive

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import com.programmesport.chemin.c4.PathSessionCandidate
import com.programmesport.experience.actions.ActionPhase
import com.programmesport.experience.actions.ActionView
import com.programmesport.experience.ambition.AmbitionAtelierScene
import com.programmesport.experience.ambition.AmbitionDisplayText
import com.programmesport.programme.ProgramReferences
import com.programmesport.programme.ProgramSheet
import com.programmesport.programme.ProgramSheetAi
import java.time.LocalDate
import java.time.ZoneId

private val creationCatalog by lazy { com.programmesport.ContentPack.load().exercises }

/** Creation uses the same controller and reviewed write as the detailed editor. No UI owns a permit. */
@Composable
internal fun AmbitionCreation2027(
    scene: AmbitionAtelierScene,
    onPhrase: (String) -> Unit,
    onConfirm: () -> Unit,
    onClose: () -> Unit,
    onSession: (PathSessionCandidate) -> Unit,
    onPrepareAdoption: () -> Unit,
    action: ActionView?,
    onConfirmAction: () -> Unit,
    onDismissAction: () -> Unit,
    onUndoAction: () -> Unit,
    modelReading: Pair<String, String>?,
    noticeFr: String?,
    busy: Boolean,
    onAsk: (() -> Unit)?,
    onDetailedCreation: () -> Unit,
    answered: List<String>,
    onQuestionAnswered: (String) -> Unit,
    zoneId: String,
    pendingAnswer: MutableState<String>?,
    pendingAnswerQuestionId: MutableState<String?>?,
    modifier: Modifier = Modifier,
    localReadState: AmbitionLocalReadState = AmbitionLocalReadState.IDLE,
    onRetryLocalRead: (() -> Unit)? = null,
) {
    val clearInput = rememberClearInputFocus()
    val catalog = creationCatalog
    val today = LocalDate.now(ZoneId.of(zoneId))
    val rules = remember(scene.phrase, today) { ProgramSheet.parse(scene.phrase, today, catalog) }
    val sheet = remember(scene.phrase, modelReading, rules) {
        modelReading?.takeIf { it.first == scene.phrase }?.let {
            ProgramSheetAi.merge(scene.phrase, it.second, rules, catalog)
        } ?: rules
    }
    val writing = action?.phase == ActionPhase.WRITING
    // Keep the budget across phrase edits and optional answers, rather than showing three new
    // questions after every answer. Returning to another creation starts a new composition owner.
    val questionAnswerState: MutableState<String> = pendingAnswer ?: remember { mutableStateOf("") }
    var questionAnswer by questionAnswerState
    var details by rememberSaveable { mutableStateOf(false) }
    val question = remember(scene.phrase, sheet, answered) {
        if (answered.size >= 3) null else ProgramReferences.questions(scene.phrase, sheet)
            .firstOrNull { it.id !in answered }
    }
    val answerQuestionState: MutableState<String?> = pendingAnswerQuestionId ?: rememberSaveable { mutableStateOf<String?>(question?.id) }
    var answerQuestionId by answerQuestionState
    var reviewPendingAnswer by remember(scene.phrase, question?.id, questionAnswer) { mutableStateOf(false) }
    LaunchedEffect(question?.id) {
        if (answerQuestionId != question?.id) questionAnswer = ""
        answerQuestionId = question?.id
    }
    fun answer(id: String, sentence: String?) {
        clearInput()
        onQuestionAnswered(id)
        questionAnswer = ""
        if (!sentence.isNullOrBlank()) onPhrase(scene.phrase.trimEnd() + "\n" + sentence.trim())
    }
    val ready = scene.understanding.confirmed
    if (reviewPendingAnswer && !ready && question != null) {
        AlertDialog(
            onDismissRequest = { reviewPendingAnswer = false },
            title = { Text("Garder ton repère avant de continuer ?") },
            text = { Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(question.textFr)
                Text(questionAnswer)
                Text("Ce repère n'est pas encore dans ta phrase. Ajoute-le pour relire le programme avec ce niveau déclaré.",
                    Modifier.testTag("ambition-pending-answer-explanation"))
            } },
            confirmButton = { TextButton({
                reviewPendingAnswer = false
                answer(question.id, ProgramReferences.declaredAnswer(question, questionAnswer))
            }, enabled = !busy && !writing, modifier = Modifier.testTag("ambition-pending-answer-add")) {
                Text("Ajouter à ma phrase")
            } },
            dismissButton = { TextButton({
                reviewPendingAnswer = false
                questionAnswer = ""
                clearInput()
                onConfirm()
            }, enabled = !busy && !writing, modifier = Modifier.testTag("ambition-pending-answer-skip")) {
                Text("Continuer sans ce repère")
            } },
            modifier = Modifier.testTag("ambition-pending-answer-review"),
        )
    }
    BackHandler {
        when {
            writing -> Unit
            action?.phase == ActionPhase.PREPARED -> onDismissAction()
            ready && action?.phase != ActionPhase.DONE -> onPhrase(scene.phrase)
            else -> { clearInput(); onClose() }
        }
    }
    val scroll = rememberScrollState()
    // A new stage and its explicit review begin at the heading, even after answering far below it.
    LaunchedEffect(ready, action?.phase) { scroll.scrollTo(0) }
    val palette = universe(Universe.TRAINING)
    Column(modifier.fillMaxSize().imePadding().verticalScroll(scroll).padding(16.dp)
        .testTag("ambition-atelier").semantics { paneTitle = "Créer un programme"; isTraversalGroup = true }, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        TextButton({ clearInput(); onClose() }, Modifier.heightIn(min = 48.dp).testTag("ambition-close"), enabled = !writing) {
            Text("Garder le brouillon et fermer")
        }
        Surface(shape = RoundedCornerShape(32.dp)) {
            HeroBackground(palette) {
                Column(Modifier.fillMaxWidth().padding(22.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(if (ready) "2 · PROGRAMME" else "1 · AMBITION", style = SportType.overline, color = palette.onHeroMuted)
                    FitText(if (ready) "Voici ta préparation" else "Qu'est-ce que tu veux accomplir ?",
                        MaterialTheme.typography.headlineMedium, color = palette.onHero)
                    Text(if (ready) "Lis les séances proposées, puis choisis de garder ce programme."
                        else "Écris avec tes mots. Ton niveau peut être mesuré pendant les premières séances.",
                        style = MaterialTheme.typography.bodyLarge, color = palette.onHero)
                }
            }
        }
        noticeFr?.let { Text(it, Modifier.testTag("ambition-notice").semantics { liveRegion = LiveRegionMode.Polite }) }
        when (localReadState) {
            AmbitionLocalReadState.READING -> Text("Lecture locale facultative en cours. Tu peux déjà préparer le programme.",
                Modifier.testTag("ambition-model-reading"), style = MaterialTheme.typography.bodySmall)
            AmbitionLocalReadState.UNAVAILABLE -> {
                Text("Aucune lecture de modèle disponible. La préparation à partir de ta phrase reste utilisable.",
                    Modifier.testTag("ambition-model-unavailable").semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.bodySmall)
                onRetryLocalRead?.let { retry -> TextButton({ clearInput(); retry() },
                    Modifier.heightIn(min = 48.dp).testTag("ambition-model-retry"), enabled = !writing) { Text("Réessayer la lecture locale") } }
            }
            else -> Unit
        }

        if (!ready) {
            OutlinedTextField(scene.phrase, onPhrase, Modifier.fillMaxWidth().testTag("ambition-phrase"),
                enabled = !writing, label = { Text("Ton ambition") },
                placeholder = { Text("Ce que tu aimerais réussir, reprendre ou améliorer…") }, minLines = 3, maxLines = 6)
            scene.refusal?.let { refusal ->
                Text(refusal.titleFr, style = MaterialTheme.typography.titleMedium)
                Text(refusal.reasonFr)
                Text(refusal.safeWayFr)
                Text(refusal.sourceFr, style = MaterialTheme.typography.bodySmall)
            }
            Button({
                clearInput()
                if (question != null && answerQuestionId == question.id && questionAnswer.isNotBlank()) reviewPendingAnswer = true
                else onConfirm()
            }, Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("ambition-confirm-understanding"),
                enabled = scene.understanding.canConfirm && !busy && !writing) { Text("Voir mon programme") }
            Text("Les questions sont facultatives. Aucune ambition n'est enregistrée à cette étape.", style = MaterialTheme.typography.bodyMedium)
            if (sheet.goals.isNotEmpty()) {
                Text(if (modelReading?.first == scene.phrase) "Lecture de ta phrase" else "Ce que ta phrase indique",
                    style = MaterialTheme.typography.titleMedium)
                Column(Modifier.testTag("ambition-program-sheet"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    sheet.goals.forEach { Text(ProgramSheet.lineFr(it), style = MaterialTheme.typography.bodyLarge) }
                }
                val additions = ProgramSheetAi.additions(rules, sheet)
                if (additions.isNotEmpty()) OutlinedButton({
                    onPhrase(scene.phrase.trimEnd() + "\n" + additions.joinToString(" ; "))
                }, Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("ambition-ai-additions")) {
                    Text("Garder aussi cette interprétation dans ma phrase")
                }
            }
            if (scene.phrase.isNotBlank() && question != null && scene.refusal == null) {
                Surface(Modifier.fillMaxWidth().testTag("ambition-questions"), shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Un repère facultatif · ${answered.size + 1}/3", style = MaterialTheme.typography.labelLarge)
                        Text(question.textFr, style = MaterialTheme.typography.titleMedium)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            question.answers.forEach { (label, sentence) ->
                                OutlinedButton({ answer(question.id, sentence) }, Modifier.heightIn(min = 48.dp)) { Text(label) }
                            }
                        }
                        if (question.id != "experience") {
                            OutlinedTextField(questionAnswer, { questionAnswer = it }, Modifier.fillMaxWidth().testTag("ambition-question-answer"),
                                label = { Text("Ton repère, avec son unité") }, placeholder = { Text("Tu peux aussi le préciser dans ta phrase") }, maxLines = 3)
                            if (questionAnswer.isNotBlank()) TextButton({
                                answer(question.id, ProgramReferences.declaredAnswer(question, questionAnswer))
                            }, Modifier.heightIn(min = 48.dp)) { Text("Ajouter ce repère à ma phrase") }
                        }
                        TextButton({ answer(question.id, null) }, Modifier.heightIn(min = 48.dp)) { Text("Passer cette question") }
                    }
                }
            }
            TextButton({ clearInput(); onDetailedCreation() }, Modifier.heightIn(min = 48.dp).testTag("ambition-creation-advanced")) {
                Text("Gérer mes repères existants")
            }
        } else {
            Text("Ton programme proposé", Modifier.testTag("ambition-path-summary"), style = MaterialTheme.typography.titleLarge)
            Text(scene.phrase, style = MaterialTheme.typography.bodyLarge)
            // Optional model additions belong to the proposal only after the person keeps them in
            // the phrase. The P4 summary must describe this source, never an unaccepted reading.
            CreationProgramAxes2027(rules)
            TextButton({ onPhrase(scene.phrase) }, Modifier.heightIn(min = 48.dp), enabled = !writing && !busy) { Text("Modifier mon ambition") }
            if (busy) {
                LinearProgressIndicator(Modifier.fillMaxWidth().semantics { contentDescription = "Préparation du programme" })
                Text("Lecture de tes repères et préparation des séances…", Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            }
            if (action != null) Box(Modifier.testTag("ambition-adoption-action")) {
                ActionCard2027(AmbitionDisplayText.action(action), onConfirmAction, onDismissAction, onUndoAction,
                    confirmLabel = "Créer mon programme", confirmEnabled = scene.path.canRequestAdoption && !busy)
            }
            scene.path.waitingFr?.let { Text(it, Modifier.testTag("ambition-path-waiting")) }
            if (scene.path.sessions.isNotEmpty()) {
                Text("Tes premières séances", style = MaterialTheme.typography.titleLarge)
                Text("Les niveaux inconnus restent à mesurer ; aucun résultat n'est supposé.")
            }
            scene.path.sessions.forEach { session ->
                OutlinedButton({ onSession(session.candidate) }, Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    .testTag("ambition-session-${session.candidate.id}"), enabled = !writing && !busy) {
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(session.titleFr, style = MaterialTheme.typography.titleMedium)
                        Text(session.timingFr)
                        session.carriedFr?.let { Text(it) }
                        Text("Voir la séance", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
            scene.path.notPreparedFr.forEach { Text(it) }
            if (action == null && scene.path.canRequestAdoption) Button({ clearInput(); onPrepareAdoption() },
                Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("ambition-prepare-adoption"), enabled = !busy) {
                Text("Vérifier et créer mon programme")
            }
            if (!scene.path.canRequestAdoption && !busy) scene.path.reasonsFr.forEach { Text(it) }
            if (!scene.path.canRequestAdoption && !busy && action == null) {
                Button({ clearInput(); onDetailedCreation() }, Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    .testTag("ambition-creation-resolve")) { Text("Voir ce qui reste à préciser") }
            }
            Text("Tu verras les changements avant de confirmer. Les séances restent des propositions.",
                Modifier.testTag("ambition-atelier-guarantee"))
            TextButton({ details = !details }, Modifier.heightIn(min = 48.dp).testTag("ambition-creation-details")) {
                Text(if (details) "Replier les détails" else "Comprendre la proposition")
            }
            if (details) {
                CoverageSeal2027(scene.path.seal, scene.path.sealExplanationFr, scene.path.currentPreparationLabelFr)
                scene.path.unknownsFr.forEach { Text(it) }
                scene.path.limitsFr.forEach { Text(it) }
                scene.state.restrictionsFr.forEach { Text(it) }
                TextButton({ clearInput(); onDetailedCreation() }, Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("ambition-creation-advanced"), enabled = !writing && !busy) {
                    Text("Préciser les conditions et mes repères")
                }
            }
        }
        onAsk?.let { ask -> TextButton(ask, Modifier.heightIn(min = 48.dp), enabled = !writing) { Text("Demander à l'IA") } }
        Spacer(Modifier.height(16.dp))
    }
}
