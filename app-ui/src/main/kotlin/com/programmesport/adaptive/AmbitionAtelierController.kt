package com.programmesport.adaptive

import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.CheminProjector
import com.programmesport.chemin.c4.PathProject
import com.programmesport.chemin.c4.PathFacts
import com.programmesport.chemin.c4.reception.PathStructureCritic
import com.programmesport.programme.ProgramPreparationCoverage
import com.programmesport.chemin.c6.AmbitionProtocols
import com.programmesport.chemin.c6.AmbitionProtocolQuestion
import com.programmesport.experience.actions.*
import com.programmesport.experience.ambition.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

internal enum class AmbitionLocalReadState { IDLE, READING, READY, UNAVAILABLE }

/** Owns a creation draft or transient condition edits. Restoration never restores a permit or reviewed prescription. */
internal class AmbitionAtelierController(
    private val scope: CoroutineScope,
    private val repo: Repository,
    private val pack: Pack,
    private val drafts: AmbitionDraftPersistence,
    private val onReceipt: (ActionReceipt) -> Unit,
    private val onError: (String) -> Unit,
    /** V1.1 : lecture de la phrase par le modèle du téléphone (gratuit, hors ligne) ; null = pas de modèle. */
    private val readWithModel: (suspend (String) -> String?)? = null,
    private val modelDebounceMillis: Long = 1_500,
    private val modelTimeoutMillis: Long = 45_000,
) {
    /** Dernière lecture du modèle : la phrase lue et sa réponse brute, fusionnée à l'écran par [com.programmesport.programme.ProgramSheetAi]. */
    val modelReading = MutableStateFlow<Pair<String, String>?>(null)
    val modelState = MutableStateFlow(AmbitionLocalReadState.IDLE)
    private var modelJob: Job? = null
    private var modelGeneration = 0L
    private var interactive = true
    private fun invalidateModel() {
        modelGeneration++
        modelJob?.cancel(); modelJob = null
        modelReading.value = null; modelState.value = AmbitionLocalReadState.IDLE
    }
    private fun readLater(text: String) {
        invalidateModel()
        val reader = readWithModel ?: return
        if (!interactive || !ownerScope.isActive || editingGoalId.value != null || text.isBlank()) return
        val owner = modelGeneration
        modelState.value = AmbitionLocalReadState.READING
        modelJob = ownerScope.launch {
            try {
                delay(modelDebounceMillis)
                val reply = withTimeoutOrNull(modelTimeoutMillis) { reader(text) }
                ensureActive()
                if (!interactive || modelGeneration != owner || phrase != text || editingGoalId.value != null) return@launch
                if (reply.isNullOrBlank()) modelState.value = AmbitionLocalReadState.UNAVAILABLE
                else {
                    modelReading.value = text to reply
                    modelState.value = AmbitionLocalReadState.READY
                }
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                if (interactive && modelGeneration == owner && phrase == text && editingGoalId.value == null)
                    modelState.value = AmbitionLocalReadState.UNAVAILABLE
                // Optional model failures never invalidate a deterministic path or expose model diagnostics.
            }
        }
    }
    fun retryModelRead() {
        if (interactive && editingGoalId.value == null && action.value?.phase !in setOf(ActionPhase.WRITING, ActionPhase.DONE)) readLater(phrase)
    }
    // Own all asynchronous draft work so reset can drain it before erasing the journal/store.
    private fun newOwnerScope() = CoroutineScope(scope.coroutineContext + SupervisorJob(scope.coroutineContext[Job]))
    private var ownerScope = newOwnerScope()
    private var phrase = ""
    private var confirmed = false
    private var step = AtelierStep.UNDERSTOOD
    private var project: PathProject? = null
    private var preparation: ProgramPreparationCoverage.Reading? = null
    private var questions: List<AmbitionProtocolQuestion> = emptyList()
    val configuration = MutableStateFlow<AmbitionConfiguration?>(null)
    private var generation = 0L
    private var work: Job? = null
    private var persistence: Job? = null
    private var persistenceTicket = 0L
    private var restorationPending = true
    private var openCreationAfterRestore = false
    private var pendingEditorGoalId: String? = null
    private var restoreJob: Job? = null
    private var review: AmbitionReview? = null
    private var configurationReview: AmbitionConfigurationReview? = null
    val editingGoalId = MutableStateFlow<String?>(null)
    private var creationBeforeEdit: AmbitionDraft? = null
    private var editingSourceGoal: Goal? = null
    private var openingGoal = false
    private data class Prepared(val project: PathProject?, val adoption: AmbitionReview? = null,
        val configuration: AmbitionConfigurationReview? = null,
        val questions: List<AmbitionProtocolQuestion> = emptyList(),
        val preparation: ProgramPreparationCoverage.Reading? = null)
    private data class Composed(val project: PathProject?, val questions: List<AmbitionProtocolQuestion>, val noticeFr: String? = null,
        val preparation: ProgramPreparationCoverage.Reading? = null)
    private val gateway = AssistantGateway()
    private val mutableScene = MutableStateFlow(scene())
    val presentation = mutableScene.asStateFlow()
    private val mutableClarifications = MutableStateFlow(AmbitionProtocolScenes.read(pack, mutableScene.value, emptyList()))
    val clarifications = mutableClarifications.asStateFlow()
    val action = MutableStateFlow<ActionView?>(null)
    val busy = MutableStateFlow(false)
    val notice = MutableStateFlow<String?>(null)
    val adoptedGoalId = MutableStateFlow<String?>(null)
    private val mutableCreationInputReady = MutableStateFlow(false)
    val creationInputReady = mutableCreationInputReady.asStateFlow()
    private fun canAcceptCreationInput() = ownerScope.isActive && !restorationPending && !openingGoal && editingGoalId.value == null &&
        interactive && adoptedGoalId.value == null && action.value?.phase !in setOf(ActionPhase.WRITING, ActionPhase.DONE)
    private fun publishCreationInputReady() { mutableCreationInputReady.value = canAcceptCreationInput() }

    /** Explicit handoff only: the host first reviews replacement of a different non-empty draft. */
    fun acceptAssistantPhrase(expectedPhrase: String, incoming: String): Boolean {
        if (!mutableCreationInputReady.value || !canAcceptCreationInput() || phrase != expectedPhrase || incoming.isBlank() || incoming.length > 4000) return false
        edit(incoming)
        return phrase == incoming && canAcceptCreationInput()
    }

    init {
        require(modelDebounceMillis >= 0 && modelTimeoutMillis > 0)
        restoreDraft()
    }

    private fun restoreDraft() {
        if (!restorationPending || !interactive) return
        val initial = generation
        restoreJob?.cancel()
        restoreJob = ownerScope.launch {
            try {
                val saved = withContext(Dispatchers.IO) { drafts.load() }
                ensureActive()
                if (generation != initial || !interactive) return@launch
                restorationPending = false
                val openAsPhrase = openCreationAfterRestore
                openCreationAfterRestore = false
                if (saved == null) {
                    val requested = pendingEditorGoalId; pendingEditorGoalId = null
                    if (requested != null) openGoal(requested) else publishCreationInputReady()
                    return@launch
                }
                phrase = saved.phrase
                configuration.value = saved.configuration
                confirmed = !openAsPhrase && saved.understandingConfirmed && AmbitionUnderstanding.understand(phrase).qualification.proceeds
                step = if (openAsPhrase) AtelierStep.UNDERSTOOD else AtelierStep.entries.firstOrNull { it.name == saved.step } ?: AtelierStep.UNDERSTOOD
                publish()
                val requested = pendingEditorGoalId; pendingEditorGoalId = null
                if (requested != null) openGoal(requested)
                else if (openAsPhrase) { persist(); readLater(phrase) } else if (confirmed) compose()
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                if (generation == initial && interactive) {
                    restorationPending = false; pendingEditorGoalId = null; openingGoal = false; busy.value = false
                    failure(e, "Le brouillon ne peut pas être relu ; aucune ambition n'a été créée.")
                }
            }
        }
    }

    /** Called by the lock host. Keep draft values, cancel optional calculations and invalidate unsigned review. */
    fun setInteractive(value: Boolean) {
        if (interactive == value) return
        interactive = value
        if (!value) {
            invalidateModel()
            ++generation; work?.cancel(); restoreJob?.cancel(); busy.value = false; openingGoal = false
            if (action.value?.phase != ActionPhase.WRITING) dismissReview()
            project = null; preparation = null; questions = emptyList(); publish()
        } else if (adoptedGoalId.value == null && action.value?.phase != ActionPhase.WRITING) {
            when {
                restorationPending -> restoreDraft()
                editingGoalId.value != null && editingSourceGoal != null -> refresh()
                editingGoalId.value != null -> openGoal(requireNotNull(editingGoalId.value))
                confirmed -> { compose(); readLater(phrase) }
                else -> readLater(phrase)
            }
        }
        publishCreationInputReady()
    }

    fun edit(text: String) {
        if (!interactive || action.value?.phase == ActionPhase.WRITING) return
        if (editingGoalId.value != null) {
            onError("La phrase de l'ambition adoptée reste inchangée ; précise seulement son protocole et ses conditions.")
            return
        }
        if (text.length > 4000) { onError("Garde une phrase de moins de 4 000 caractères."); return }
        if (text == phrase && confirmed && adoptedGoalId.value == null) { returnToPhrase(); return }
        openCreationAfterRestore = false; pendingEditorGoalId = null
        restorationPending = false; restoreJob?.cancel()
        dismissReview()
        generation++
        work?.cancel(); busy.value = false
        editingGoalId.value = null; editingSourceGoal = null; creationBeforeEdit = null
        phrase = text; configuration.value = null; notice.value = null
        confirmed = false; step = AtelierStep.UNDERSTOOD; project = null; preparation = null; questions = emptyList()
        review = null; action.value = null; adoptedGoalId.value = null
        publish(); persist(); readLater(text)
    }

    /** A navigation command is not a text edit. In-flight restoration and explicit conditions retain their owner. */
    fun openCreation() {
        if (!interactive || action.value?.phase == ActionPhase.WRITING) return
        pendingEditorGoalId = null
        if (restorationPending) { openingGoal = false; busy.value = false }
        if (editingGoalId.value != null) closeEditor()
        if (restorationPending) {
            openCreationAfterRestore = true
            if (restoreJob?.isActive != true) restoreDraft()
            return
        }
        adoptedGoalId.value?.let { consumeAdoptionNavigation(it) }
        if (confirmed) returnToPhrase()
        if (modelState.value == AmbitionLocalReadState.IDLE) readLater(phrase)
    }

    private fun returnToPhrase() {
        dismissReview()
        ++generation; work?.cancel(); busy.value = false
        confirmed = false; step = AtelierStep.UNDERSTOOD; project = null; preparation = null; questions = emptyList(); notice.value = null
        publish(); persist()
    }

    fun confirmUnderstanding() {
        if (!interactive || busy.value || adoptedGoalId.value != null || action.value?.phase in setOf(ActionPhase.WRITING, ActionPhase.DONE)) return
        if (!AmbitionUnderstanding.understand(phrase).qualification.proceeds || phrase.isBlank()) return
        confirmed = true; step = AtelierStep.DEMANDS; publish(); persist(); compose()
    }

    /** A chosen protocol is a declared comparison context, never a result or retained P4 permit. */
    fun updateProtocolChoice(choice: AmbitionProtocolChoice) {
        if (!interactive || !confirmed || openingGoal || adoptedGoalId.value != null || action.value?.phase in setOf(ActionPhase.WRITING, ActionPhase.DONE)) return
        dismissReview()
        try {
            val choices = configuration.value?.choices.orEmpty().filterNot { it.requirementId == choice.requirementId } + choice
            val selected = AmbitionProtocols.configure(phrase, pack, choices)
            // Keep only the typed draft here; the asynchronous projection resolves sources from fresh facts.
            project = null; preparation = null; questions = emptyList(); configuration.value = selected; notice.value = null
            publish(); persist(); compose()
        } catch (e: Exception) { failure(e, "Ces conditions doivent être relues avant de continuer.") }
    }

    /** Re-entering after a real test always rereads canonical facts instead of retaining a displayed result. */
    fun refresh() {
        if (!interactive || !confirmed || adoptedGoalId.value != null || action.value?.phase in setOf(ActionPhase.WRITING, ActionPhase.DONE)) return
        dismissReview(); project = null; preparation = null; questions = emptyList(); publish(); compose()
    }

    fun showStep(value: AtelierStep) {
        if (!interactive || action.value?.phase == ActionPhase.WRITING) return
        if (!confirmed && value != AtelierStep.UNDERSTOOD) return
        step = value; publish(); persist()
    }

    fun dismissReview() {
        if (action.value?.phase == ActionPhase.WRITING) return
        val previous = review
        val previousConfiguration = configurationReview
        review = null; configurationReview = null; action.value = null
        if (previous != null) ownerScope.launch(Dispatchers.IO) { repo.cancelAmbitionReview(previous) }
        if (previousConfiguration != null) ownerScope.launch(Dispatchers.IO) { repo.cancelAmbitionConfigurationReview(previousConfiguration) }
    }

    /** Existing goals keep their exact phrase/status/target. Only declared protocol context can change. */
    fun openGoal(goalId: String) {
        if (!interactive || action.value?.phase == ActionPhase.WRITING) return
        if (restorationPending) {
            pendingEditorGoalId = goalId; openingGoal = true; busy.value = true; publishCreationInputReady()
            restoreDraft()
            return
        }
        if (editingGoalId.value == goalId && editingSourceGoal != null) { refresh(); return }
        restorationPending = false; restoreJob?.cancel(); invalidateModel()
        editingSourceGoal = null
        if (editingGoalId.value == null) creationBeforeEdit = if (adoptedGoalId.value == null)
            AmbitionDraft(phrase, step.name, confirmed, configuration.value) else null
        adoptedGoalId.value = null
        dismissReview()
        val token = ++generation
        work?.cancel(); busy.value = true
        editingGoalId.value = goalId; openingGoal = true
        phrase = ""; confirmed = false; configuration.value = null; notice.value = null
        project = null; preparation = null; questions = emptyList(); publish()
        work = ownerScope.launch {
            try {
                val loaded = withContext(Dispatchers.Default) {
                    val facts = repo.ambitionFacts(pack)
                    val head = facts.journal.entries.singleOrNull { it.kind == "goal" && it.entity == goalId && !it.deleted }
                    val goal = Codec.json.decodeFromString<Goal>(requireNotNull(head) { "Cette ambition n'est plus disponible." }.payload)
                    require(com.programmesport.chemin.c6.AmbitionAdoption.isAmbition(goal)) { "Cet objectif n'est pas une ambition adoptée." }
                    goal to readProjection(facts, goal.name, goal.ambitionConfiguration, goal.id)
                }
                if (generation != token) return@launch
                editingGoalId.value = loaded.first.id
                editingSourceGoal = loaded.first
                phrase = loaded.first.name; configuration.value = loaded.first.ambitionConfiguration
                confirmed = true; step = AtelierStep.KNOWN
                project = loaded.second.project; preparation = loaded.second.preparation; questions = loaded.second.questions; notice.value = loaded.second.noticeFr
                adoptedGoalId.value = null; publish()
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                if (generation == token && interactive) failure(e, "Les conditions de cette ambition ne peuvent pas être relues.")
            }
            finally { if (generation == token) { busy.value = false; openingGoal = false } }
        }
    }

    /** Return to the prior creation draft; never convert an adopted goal into a second draft/permit. */
    fun closeEditor() {
        if (action.value?.phase == ActionPhase.WRITING) return
        dismissReview(); invalidateModel()
        // Closing a not-yet-loaded creation does not turn an unknown saved draft into an empty edit.
        if (restorationPending && editingGoalId.value == null) { pendingEditorGoalId = null; openingGoal = false; busy.value = false; return }
        ++generation; work?.cancel(); busy.value = false
        if (editingGoalId.value == null) return
        editingGoalId.value = null; editingSourceGoal = null; openingGoal = false
        val saved = creationBeforeEdit
        creationBeforeEdit = null
        phrase = saved?.phrase.orEmpty(); configuration.value = saved?.configuration
        confirmed = saved?.understandingConfirmed == true
        step = AtelierStep.entries.firstOrNull { it.name == saved?.step } ?: AtelierStep.UNDERSTOOD
        project = null; preparation = null; questions = emptyList(); notice.value = null; adoptedGoalId.value = null; publish()
        if (confirmed) compose()
    }

    /** Called only after reset admission, before the canonical erasure. No old writer may outlive it. */
    suspend fun pauseForReset() {
        invalidateModel(); restorationPending = false; openCreationAfterRestore = false; pendingEditorGoalId = null
        ++generation
        ownerScope.coroutineContext.job.cancelAndJoin()
        work = null; persistence = null
        busy.value = false; openingGoal = false
        review = null; configurationReview = null; action.value = null
    }

    /** The journal has been erased; clear presentation and the drained private draft without loading it. */
    suspend fun eraseAfterReset() {
        phrase = ""; confirmed = false; step = AtelierStep.UNDERSTOOD
        project = null; preparation = null; questions = emptyList(); configuration.value = null
        editingGoalId.value = null; editingSourceGoal = null; creationBeforeEdit = null
        review = null; configurationReview = null; action.value = null
        adoptedGoalId.value = null; notice.value = null
        publish()
        withContext(Dispatchers.IO) { drafts.clear() }
    }

    /** Also resumes editing if the canonical erasure failed; no previous asynchronous work is restored. */
    fun resumeAfterReset() {
        ownerScope = newOwnerScope()
    }

    /** Consume navigation once. A committed creation is no longer a resumable draft. */
    fun consumeAdoptionNavigation(goalId: String) {
        if (adoptedGoalId.value != goalId) return
        if (editingGoalId.value != null) {
            // An existing-goal edit may have suspended a different creation draft.
            closeEditor()
        } else {
            ++generation; work?.cancel(); invalidateModel(); busy.value = false
            phrase = ""; configuration.value = null; confirmed = false; step = AtelierStep.UNDERSTOOD
            project = null; preparation = null; questions = emptyList(); notice.value = null; creationBeforeEdit = null
            review = null; configurationReview = null; action.value = null
            publish()
            // Successful adoption already owns disk cleanup; consuming navigation writes nothing.
        }
        adoptedGoalId.value = null
    }

    fun prepareAdoption() {
        if (!interactive || !confirmed || busy.value || adoptedGoalId.value != null || action.value?.phase in setOf(ActionPhase.WRITING, ActionPhase.DONE)) return
        val token = ++generation
        val text = phrase
        val selected = configuration.value
        val existingGoal = editingGoalId.value
        val expectedGoal = editingSourceGoal
        work?.cancel(); busy.value = true; dismissReview()
        work = ownerScope.launch {
            var produced: Prepared? = null
            var published = false
            try {
                val prepared = withContext(Dispatchers.Default) {
                    val facts = repo.ambitionFacts(pack)
                    requireCurrentEditorSource(facts, existingGoal, expectedGoal)
                    val projection = readProjection(facts, text, selected, existingGoal)
                    val current = projection.project
                    (if (existingGoal == null) Prepared(requireNotNull(current) { "Relis les conditions avant de créer ce programme." },
                        adoption = repo.prepareAmbition(requireNotNull(current), 0, pack, configuration = selected),
                        questions = projection.questions, preparation = projection.preparation)
                    else Prepared(current, configuration = repo.prepareAmbitionConfiguration(existingGoal, selected, pack, expectedGoal = requireNotNull(expectedGoal)),
                        questions = projection.questions, preparation = projection.preparation))
                    .also { produced = it }
                }
                ensureActive()
                if (generation != token) return@launch
                project = prepared.project; preparation = prepared.preparation; review = prepared.adoption; configurationReview = prepared.configuration; questions = prepared.questions
                val facts = prepared.adoption?.let { r -> ActionFacts(r.capability, r.objectFr,
                    r.changes(java.time.ZoneId.of(factsZone())).map { ActionChange(it.labelFr, it.beforeFr, it.afterFr) }, r.keptFr) }
                    ?: requireNotNull(prepared.configuration).let { r -> ActionFacts(r.capability, r.objectFr,
                        r.changes(java.time.ZoneId.of(factsZone())).map { ActionChange(it.labelFr, it.beforeFr, it.afterFr) }, r.keptFr) }
                action.value = ActionPresentation.prepared(facts).copy(verbFr = if (existingGoal == null)
                    "Créer ce programme" else "Mettre à jour les conditions")
                published = true
                step = AtelierStep.PATH; publish(); persist()
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                if (generation == token && interactive) failure(e, editorFailure(e, "L'aperçu de l'ambition n'est pas disponible."))
            }
            finally {
                if (!published) produced?.let { abandoned ->
                    // A completed preparation can race cancellation at withContext's return boundary.
                    // Retire that unsigned lease even when its result was never allowed onto the screen.
                    withContext(NonCancellable + Dispatchers.IO) {
                        abandoned.adoption?.let { repo.cancelAmbitionReview(it) }
                        abandoned.configuration?.let { repo.cancelAmbitionConfigurationReview(it) }
                    }
                }
                if (generation == token) busy.value = false
            }
        }
    }

    /** Called only by the P4 Valider gesture, never by understanding or a model. */
    fun confirmAdoption() {
        val checked = review
        val checkedConfiguration = configurationReview
        if (!interactive || checked == null && checkedConfiguration == null || action.value?.phase != ActionPhase.PREPARED || adoptedGoalId.value != null) return
        review = null; configurationReview = null
        action.value = action.value?.let(ActionPresentation::writing)
        publishCreationInputReady()
        ownerScope.launch {
            try {
                val permit = gateway.approveReviewed(checked?.request ?: requireNotNull(checkedConfiguration).request, false)
                val receipt = withContext(Dispatchers.IO) {
                    if (checked != null) repo.confirmAmbition(checked, gateway, permit, pack)
                    else repo.confirmAmbitionConfiguration(requireNotNull(checkedConfiguration), gateway, permit, pack)
                }
                // Retire only the adopted creation's persistence lease. Queue cleanup before
                // publishing DONE/navigation, so a newly editable draft is saved AFTER it.
                val cleanup = if (checked != null) {
                    val previous = persistence
                    ownerScope.launch(start = CoroutineStart.LAZY) {
                        try {
                            previous?.join()
                            withContext(Dispatchers.IO) { drafts.clear() }
                        } catch (e: Exception) {
                            if (e is CancellationException) throw e
                            committedNotice("Ambition enregistrée ; le brouillon n'a pas pu être effacé.")
                        }
                    }.also { persistence = it; it.start() }
                } else null
                adoptedGoalId.value = receipt.entity
                // Undo is owned by Repository and the existing application snackbar, not another UI timer.
                action.value = action.value?.let { ActionPresentation.done(it, receipt.message, 0) }
                try { onReceipt(receipt) }
                catch (callbackError: Exception) {
                    if (callbackError is CancellationException) throw callbackError
                    // A committed adoption stays DONE even when its UI receipt cannot be shown.
                    committedNotice("Ambition enregistrée ; son reçu n’a pas pu être affiché.")
                }
                cleanup?.join()
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                action.value = action.value?.let { ActionPresentation.refused(it, e.message ?: "Adoption refusée.") }
                failure(e, "L'ambition n'a pas été adoptée.")
            }
        }
    }

    private fun compose() {
        if (!interactive || !ownerScope.isActive) return
        val token = ++generation
        val text = phrase
        val selected = configuration.value
        val existingGoal = editingGoalId.value
        val expectedGoal = editingSourceGoal
        work?.cancel(); busy.value = true
        work = ownerScope.launch {
            try {
                val composed = withContext(Dispatchers.Default) {
                    val facts = repo.ambitionFacts(pack)
                    requireCurrentEditorSource(facts, existingGoal, expectedGoal)
                    readProjection(facts, text, selected, existingGoal)
                }
                if (generation == token && interactive) {
                    project = composed.project; preparation = composed.preparation; questions = composed.questions; notice.value = composed.noticeFr; publish()
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                if (generation == token && interactive) failure(e, editorFailure(e, "Le chemin n'est pas disponible ; aucun programme n'a été ajouté."))
            }
            finally { if (generation == token) busy.value = false }
        }
    }

    private fun projectCurrentContext(facts: PathFacts, text: String, selections: Map<String, CapacitySelection>, goalId: String?): PathProject {
        if (goalId == null) return CheminProjector.project(AmbitionUnderstanding.understand(text), facts, selections)
        val zone = java.time.ZoneId.of(facts.journal.input.settings.timeZoneId ?: java.time.ZoneId.systemDefault().id)
        val canonical = com.programmesport.programme.CanonicalProgramContext.read(goalId, facts, zone)
        require(canonical.view.sourceGoal.name == text) { "La phrase de cette ambition a changé." }
        require(canonical.view.trainingEnabled) { "Cette ambition ou son programme est en pause ; aucune nouvelle prescription." }
        return com.programmesport.programme.CanonicalProgramContext.decorate(
            CheminProjector.project(com.programmesport.programme.CanonicalProgramContext.understand(canonical.view.effectiveGoal, zone), facts, selections), canonical.view)
    }

    private class EditorSourceChanged : IllegalArgumentException()
    private fun requireCurrentEditorSource(facts: PathFacts, goalId: String?, expected: Goal?) {
        if (goalId == null) return
        val current = facts.journal.entries.singleOrNull { it.kind == "goal" && it.entity == goalId && !it.deleted }
            ?.let { runCatching { Codec.json.decodeFromString<Goal>(it.payload) }.getOrNull() }
        if (expected == null || current != expected) throw EditorSourceChanged()
    }
    private fun editorFailure(error: Exception, fallback: String) = if (error is EditorSourceChanged)
        "Cette ambition a changé depuis l’ouverture. Tes choix restent dans ce brouillon ; ferme puis rouvre sa fiche pour relire la version actuelle avant toute confirmation."
        else fallback

    private fun readProjection(facts: PathFacts, text: String, selected: AmbitionConfiguration?, existingGoal: String?): Composed {
        require(facts.canonicalRevision == com.programmesport.chemin.c6.AmbitionAdoption.revision(facts.journal.entries)) {
            "Le journal a changé : relis cette ambition."
        }
        val exclusions = setOfNotNull(existingGoal)
        // An exact persisted edit may read its own declaration. A creation or modified draft
        // never acquires that authority merely because another Goal has the same words.
        val canonicalGoal = facts.journal.entries.singleOrNull {
            it.kind == "goal" && it.entity == existingGoal && !it.deleted &&
                it.at in 0..facts.at && it.recorded in 0..facts.at
        }?.let { runCatching { Codec.json.decodeFromString<Goal>(it.payload) }.getOrNull() }
            ?.takeIf { it.id == existingGoal && it.name == text && it.ambitionConfiguration == selected }
        if (existingGoal != null) {
            val zone = java.time.ZoneId.of(facts.journal.input.settings.timeZoneId ?: java.time.ZoneId.systemDefault().id)
            val canonical = com.programmesport.programme.CanonicalProgramContext.read(existingGoal, facts, zone)
            if (!canonical.view.trainingEnabled) return Composed(null,
                AmbitionProtocols.catalogue(facts, text, selected, exclusions),
                "Cette ambition ou son programme est en pause. Les conditions restent modifiables avec confirmation ; aucune nouvelle séance n’est proposée.",
                preparation = ProgramPreparationCoverage.read(canonical, null, facts))
        }
        val selections = try {
            if (canonicalGoal != null) AmbitionProtocols.selections(canonicalGoal, facts)
            else AmbitionProtocols.selections(text, facts, selected, exclusions)
        }
        catch (e: IllegalArgumentException) {
            if (selected == null) throw e
            // Fresh inventory is only for explicit repair. NEVER compose with legacy defaults here.
            return Composed(null, AmbitionProtocols.catalogue(facts, text, null, exclusions),
                (e.message ?: "Les choix conservés doivent être relus.") + " Aucun chemin actuel n'est affiché ; choisis à nouveau les conditions avant la revue.")
        }
        val current = projectCurrentContext(facts, text, selections, existingGoal)
        require(PathStructureCritic.check(current, facts).isEmpty()) { "La vérification du chemin a refusé cette proposition." }
        val coverage = existingGoal?.let { goalId ->
            val zone = java.time.ZoneId.of(facts.journal.input.settings.timeZoneId ?: java.time.ZoneId.systemDefault().id)
            ProgramPreparationCoverage.read(com.programmesport.programme.CanonicalProgramContext.read(goalId, facts, zone), current, facts)
        }
        return Composed(current, AmbitionProtocols.catalogue(facts, text, selected, exclusions), preparation = coverage)
    }

    private fun factsZone() = project?.capacities?.zoneId ?: "UTC"
    private fun scene(): AmbitionAtelierScene {
        val current = preparation?.takeIf { it.goalId == editingGoalId.value && it.project == project }
        val spec = current?.ambition ?: project?.ambitions?.singleOrNull()?.takeIf { it.phrase == phrase }
            ?: AmbitionUnderstanding.understand(phrase)
        return AmbitionScenes.atelier(spec, project, step, confirmed,
            protocolNames = pack.tests.associate { it.id to it.name }, preparation = current)
    }
    private fun publish() {
        // The scene is published BEFORE readiness: an observer released by creationInputReady
        // (another thread) must read the restored phrase, never the previous empty scene.
        val current = scene()
        mutableScene.value = current
        mutableClarifications.value = AmbitionProtocolScenes.read(pack, current, questions, requestedEdit = editingGoalId.value != null)
        publishCreationInputReady()
    }
    private fun persist() {
        if (adoptedGoalId.value != null || editingGoalId.value != null) return
        val saved = AmbitionDraft(phrase, step.name, confirmed, configuration.value)
        val ticket = ++persistenceTicket
        val previous = persistence
        // Sequential atomic writes; a cancelled filesystem operation must not overwrite a newer draft.
        persistence = ownerScope.launch {
            previous?.join()
            try { withContext(Dispatchers.IO) { drafts.save(saved) } }
            catch (e: Exception) {
                if (e is CancellationException) throw e
                if (ticket == persistenceTicket && interactive) failure(e, "Le brouillon n'a pas pu être conservé.")
            }
        }
    }
    /** Presentation failure cannot turn a committed journal transaction into a refused adoption. */
    private fun committedNotice(message: String) {
        try { onError(message) }
        catch (presentationError: Exception) { if (presentationError is CancellationException) throw presentationError }
    }
    private fun failure(error: Exception, fallback: String) {
        if (error is CancellationException) throw error
        // Filesystem/crypto diagnostics can contain private paths or payloads.
        notice.value = fallback
        onError(fallback)
    }
}
