package com.programmesport.adaptive

import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.CheminProjector
import com.programmesport.chemin.c4.PathProject
import com.programmesport.chemin.c4.PathFacts
import com.programmesport.chemin.c4.reception.PathStructureCritic
import com.programmesport.chemin.c6.AmbitionProtocols
import com.programmesport.chemin.c6.AmbitionProtocolQuestion
import com.programmesport.experience.actions.*
import com.programmesport.experience.ambition.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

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
) {
    /** Dernière lecture du modèle : la phrase lue et sa réponse brute, fusionnée à l'écran par [com.programmesport.programme.ProgramSheetAi]. */
    val modelReading = MutableStateFlow<Pair<String, String>?>(null)
    private var modelJob: Job? = null
    private fun readLater(text: String) {
        modelJob?.cancel()
        val reader = readWithModel ?: return
        if (text.isBlank()) { modelReading.value = null; return }
        modelJob = ownerScope.launch {
            delay(1_500)
            val reply = runCatching { withTimeoutOrNull(45_000) { reader(text) } }.getOrNull()
            if (reply != null && phrase == text) modelReading.value = text to reply
        }
    }
    // Own all asynchronous draft work so reset can drain it before erasing the journal/store.
    private fun newOwnerScope() = CoroutineScope(scope.coroutineContext + SupervisorJob(scope.coroutineContext[Job]))
    private var ownerScope = newOwnerScope()
    private var phrase = ""
    private var confirmed = false
    private var step = AtelierStep.UNDERSTOOD
    private var project: PathProject? = null
    private var questions: List<AmbitionProtocolQuestion> = emptyList()
    val configuration = MutableStateFlow<AmbitionConfiguration?>(null)
    private var generation = 0L
    private var work: Job? = null
    private var persistence: Job? = null
    private var review: AmbitionReview? = null
    private var configurationReview: AmbitionConfigurationReview? = null
    val editingGoalId = MutableStateFlow<String?>(null)
    private var creationBeforeEdit: AmbitionDraft? = null
    private var openingGoal = false
    private data class Prepared(val project: PathProject, val adoption: AmbitionReview? = null,
        val configuration: AmbitionConfigurationReview? = null,
        val questions: List<AmbitionProtocolQuestion> = emptyList())
    private data class Composed(val project: PathProject?, val questions: List<AmbitionProtocolQuestion>, val noticeFr: String? = null)
    private val gateway = AssistantGateway()
    private val mutableScene = MutableStateFlow(scene())
    val presentation = mutableScene.asStateFlow()
    private val mutableClarifications = MutableStateFlow(AmbitionProtocolScenes.read(pack, mutableScene.value, emptyList()))
    val clarifications = mutableClarifications.asStateFlow()
    val action = MutableStateFlow<ActionView?>(null)
    val busy = MutableStateFlow(false)
    val notice = MutableStateFlow<String?>(null)
    val adoptedGoalId = MutableStateFlow<String?>(null)

    init {
        val initial = generation
        ownerScope.launch {
            try {
                val saved = withContext(Dispatchers.IO) { drafts.load() }
                if (generation != initial || saved == null) return@launch
                phrase = saved.phrase
                configuration.value = saved.configuration
                confirmed = saved.understandingConfirmed && AmbitionUnderstanding.understand(phrase).qualification.proceeds
                step = AtelierStep.entries.firstOrNull { it.name == saved.step } ?: AtelierStep.UNDERSTOOD
                publish()
                // Recompute using current facts. No previously displayed path is trusted after restart.
                if (confirmed) compose()
            } catch (e: Exception) { failure(e, "Le brouillon ne peut pas être relu ; aucune ambition n'a été créée.") }
        }
    }

    fun edit(text: String) {
        if (action.value?.phase == ActionPhase.WRITING) return
        if (editingGoalId.value != null) {
            onError("La phrase de l'ambition adoptée reste inchangée ; précise seulement son protocole et ses conditions.")
            return
        }
        if (text.length > 4000) { onError("Garde une phrase de moins de 4 000 caractères."); return }
        dismissReview()
        generation++
        work?.cancel(); busy.value = false
        editingGoalId.value = null; creationBeforeEdit = null
        phrase = text; configuration.value = null; notice.value = null
        confirmed = false; step = AtelierStep.UNDERSTOOD; project = null; questions = emptyList()
        review = null; action.value = null; adoptedGoalId.value = null
        publish(); persist(); readLater(text)
    }

    fun confirmUnderstanding() {
        if (busy.value || action.value?.phase == ActionPhase.WRITING) return
        if (!AmbitionUnderstanding.understand(phrase).qualification.proceeds || phrase.isBlank()) return
        confirmed = true; step = AtelierStep.DEMANDS; publish(); persist(); compose()
    }

    /** A chosen protocol is a declared comparison context, never a result or retained P4 permit. */
    fun updateProtocolChoice(choice: AmbitionProtocolChoice) {
        if (!confirmed || openingGoal || action.value?.phase == ActionPhase.WRITING) return
        dismissReview()
        try {
            val choices = configuration.value?.choices.orEmpty().filterNot { it.requirementId == choice.requirementId } + choice
            val selected = AmbitionProtocols.configure(phrase, pack, choices)
            // Keep only the typed draft here; the asynchronous projection resolves sources from fresh facts.
            project = null; questions = emptyList(); configuration.value = selected; notice.value = null
            publish(); persist(); compose()
        } catch (e: Exception) { failure(e, "Ces conditions doivent être relues avant de continuer.") }
    }

    /** Re-entering after a real test always rereads canonical facts instead of retaining a displayed result. */
    fun refresh() {
        if (!confirmed || action.value?.phase == ActionPhase.WRITING) return
        dismissReview(); project = null; questions = emptyList(); publish(); compose()
    }

    fun showStep(value: AtelierStep) {
        if (action.value?.phase == ActionPhase.WRITING) return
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
        if (action.value?.phase == ActionPhase.WRITING) return
        if (editingGoalId.value == null) creationBeforeEdit = if (adoptedGoalId.value == null)
            AmbitionDraft(phrase, step.name, confirmed, configuration.value) else null
        dismissReview()
        val token = ++generation
        work?.cancel(); busy.value = true
        editingGoalId.value = goalId; openingGoal = true
        phrase = ""; confirmed = false; configuration.value = null
        project = null; questions = emptyList(); publish()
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
                phrase = loaded.first.name; configuration.value = loaded.first.ambitionConfiguration
                confirmed = true; step = AtelierStep.KNOWN
                project = loaded.second.project; questions = loaded.second.questions; notice.value = loaded.second.noticeFr
                adoptedGoalId.value = null; publish()
            } catch (e: Exception) { failure(e, "Les conditions de cette ambition ne peuvent pas être relues.") }
            finally { if (generation == token) { busy.value = false; openingGoal = false } }
        }
    }

    /** Return to the prior creation draft; never convert an adopted goal into a second draft/permit. */
    fun closeEditor() {
        if (action.value?.phase == ActionPhase.WRITING) return
        dismissReview()
        ++generation; work?.cancel(); busy.value = false
        if (editingGoalId.value == null) return
        editingGoalId.value = null; openingGoal = false
        val saved = creationBeforeEdit
        creationBeforeEdit = null
        phrase = saved?.phrase.orEmpty(); configuration.value = saved?.configuration
        confirmed = saved?.understandingConfirmed == true
        step = AtelierStep.entries.firstOrNull { it.name == saved?.step } ?: AtelierStep.UNDERSTOOD
        project = null; questions = emptyList(); notice.value = null; adoptedGoalId.value = null; publish()
        if (confirmed) compose()
    }

    /** Called only after reset admission, before the canonical erasure. No old writer may outlive it. */
    suspend fun pauseForReset() {
        ++generation
        ownerScope.coroutineContext.job.cancelAndJoin()
        work = null; persistence = null
        busy.value = false; openingGoal = false
        review = null; configurationReview = null; action.value = null
    }

    /** The journal has been erased; clear presentation and the drained private draft without loading it. */
    suspend fun eraseAfterReset() {
        phrase = ""; confirmed = false; step = AtelierStep.UNDERSTOOD
        project = null; questions = emptyList(); configuration.value = null
        editingGoalId.value = null; creationBeforeEdit = null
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
            ++generation; work?.cancel(); busy.value = false
            phrase = ""; configuration.value = null; confirmed = false; step = AtelierStep.UNDERSTOOD
            project = null; questions = emptyList(); notice.value = null; creationBeforeEdit = null
            review = null; configurationReview = null; action.value = null
            publish()
            // Successful adoption already owns disk cleanup; consuming navigation writes nothing.
        }
        adoptedGoalId.value = null
    }

    fun prepareAdoption() {
        if (!confirmed || busy.value || action.value?.phase == ActionPhase.WRITING) return
        val token = ++generation
        val text = phrase
        val selected = configuration.value
        val existingGoal = editingGoalId.value
        work?.cancel(); busy.value = true; dismissReview()
        work = ownerScope.launch {
            try {
                val prepared = withContext(Dispatchers.Default) {
                    val facts = repo.ambitionFacts(pack)
                    val current = CheminProjector.project(AmbitionUnderstanding.understand(text), facts,
                        AmbitionProtocols.selections(text, facts, selected, setOfNotNull(existingGoal)))
                    val findings = PathStructureCritic.check(current, facts)
                    require(findings.isEmpty()) { "Le chemin ne peut pas être adopté : vérification incomplète." }
                    if (existingGoal == null) Prepared(current,
                        adoption = repo.prepareAmbition(current, 0, pack, configuration = selected),
                        questions = AmbitionProtocols.catalogue(facts, text, selected, setOfNotNull(existingGoal)))
                    else Prepared(current, configuration = repo.prepareAmbitionConfiguration(existingGoal, selected, pack),
                        questions = AmbitionProtocols.catalogue(facts, text, selected, setOfNotNull(existingGoal)))
                }
                if (generation != token) return@launch
                project = prepared.project; review = prepared.adoption; configurationReview = prepared.configuration; questions = prepared.questions
                val facts = prepared.adoption?.let { r -> ActionFacts(r.capability, r.objectFr,
                    r.changes(java.time.ZoneId.of(factsZone())).map { ActionChange(it.labelFr, it.beforeFr, it.afterFr) }, r.keptFr) }
                    ?: requireNotNull(prepared.configuration).let { r -> ActionFacts(r.capability, r.objectFr,
                        r.changes(java.time.ZoneId.of(factsZone())).map { ActionChange(it.labelFr, it.beforeFr, it.afterFr) }, r.keptFr) }
                action.value = ActionPresentation.prepared(facts).copy(verbFr = if (existingGoal == null)
                    "Adopter cette ambition" else "Mettre à jour les conditions")
                step = AtelierStep.PATH; publish(); persist()
            } catch (e: Exception) { failure(e, "L'aperçu de l'ambition n'est pas disponible.") }
            finally { if (generation == token) busy.value = false }
        }
    }

    /** Called only by the P4 Valider gesture, never by understanding or a model. */
    fun confirmAdoption() {
        val checked = review
        val checkedConfiguration = configurationReview
        if (checked == null && checkedConfiguration == null || action.value?.phase != ActionPhase.PREPARED) return
        review = null; configurationReview = null
        action.value = action.value?.let(ActionPresentation::writing)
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
        val token = ++generation
        val text = phrase
        val selected = configuration.value
        val existingGoal = editingGoalId.value
        work?.cancel(); busy.value = true
        work = ownerScope.launch {
            try {
                val composed = withContext(Dispatchers.Default) {
                    val facts = repo.ambitionFacts(pack)
                    readProjection(facts, text, selected, existingGoal)
                }
                if (generation == token) {
                    project = composed.project; questions = composed.questions; notice.value = composed.noticeFr; publish()
                }
            } catch (e: Exception) { failure(e, "Le chemin n'est pas disponible ; aucun programme n'a été ajouté.") }
            finally { if (generation == token) busy.value = false }
        }
    }

    private fun readProjection(facts: PathFacts, text: String, selected: AmbitionConfiguration?, existingGoal: String?): Composed {
        require(facts.canonicalRevision == com.programmesport.chemin.c6.AmbitionAdoption.revision(facts.journal.entries)) {
            "Le journal a changé : relis cette ambition."
        }
        val exclusions = setOfNotNull(existingGoal)
        // An exact persisted edit may read its own declaration. A creation or modified draft
        // never acquires that authority merely because another Goal has the same words.
        val canonicalGoal = facts.journal.input.goals.singleOrNull {
            it.id == existingGoal && it.name == text && it.ambitionConfiguration == selected
        }?.takeIf { goal ->
            val head = facts.journal.entries.singleOrNull {
                it.kind == "goal" && it.entity == goal.id && !it.deleted &&
                    it.at in 0..facts.at && it.recorded in 0..facts.at
            }
            head != null && runCatching { Codec.json.decodeFromString<Goal>(head.payload) }.getOrNull() == goal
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
        val current = CheminProjector.project(AmbitionUnderstanding.understand(text), facts, selections)
        require(PathStructureCritic.check(current, facts).isEmpty()) { "La vérification du chemin a refusé cette proposition." }
        return Composed(current, AmbitionProtocols.catalogue(facts, text, selected, exclusions))
    }

    private fun factsZone() = project?.capacities?.zoneId ?: "UTC"
    private fun scene() = AmbitionScenes.atelier(AmbitionUnderstanding.understand(phrase), project, step, confirmed,
        protocolNames = pack.tests.associate { it.id to it.name })
    private fun publish() {
        val current = scene()
        mutableScene.value = current
        mutableClarifications.value = AmbitionProtocolScenes.read(pack, current, questions, requestedEdit = editingGoalId.value != null)
    }
    private fun persist() {
        if (adoptedGoalId.value != null || editingGoalId.value != null) return
        val saved = AmbitionDraft(phrase, step.name, confirmed, configuration.value)
        val previous = persistence
        // Sequential atomic writes; a cancelled filesystem operation must not overwrite a newer draft.
        persistence = ownerScope.launch {
            previous?.join()
            try { withContext(Dispatchers.IO) { drafts.save(saved) } }
            catch (e: Exception) { failure(e, "Le brouillon n'a pas pu être conservé.") }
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
