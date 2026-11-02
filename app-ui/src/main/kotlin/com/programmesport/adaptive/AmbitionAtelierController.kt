package com.programmesport.adaptive

import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.CheminProjector
import com.programmesport.chemin.c4.PathProject
import com.programmesport.chemin.c4.reception.PathStructureCritic
import com.programmesport.experience.actions.*
import com.programmesport.experience.ambition.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Owns only a creation draft. A restored draft never restores a permit or a reviewed prescription. */
internal class AmbitionAtelierController(
    private val scope: CoroutineScope,
    private val repo: Repository,
    private val pack: Pack,
    private val drafts: AmbitionDraftPersistence,
    private val onReceipt: (ActionReceipt) -> Unit,
    private val onError: (String) -> Unit,
) {
    private var phrase = ""
    private var confirmed = false
    private var step = AtelierStep.UNDERSTOOD
    private var project: PathProject? = null
    private var generation = 0L
    private var work: Job? = null
    private var persistence: Job? = null
    private var review: AmbitionReview? = null
    private val gateway = AssistantGateway()
    private val mutableScene = MutableStateFlow(scene())
    val presentation = mutableScene.asStateFlow()
    val action = MutableStateFlow<ActionView?>(null)
    val busy = MutableStateFlow(false)
    val adoptedGoalId = MutableStateFlow<String?>(null)

    init {
        val initial = generation
        scope.launch {
            try {
                val saved = withContext(Dispatchers.IO) { drafts.load() }
                if (generation != initial || saved == null) return@launch
                phrase = saved.phrase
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
        if (text.length > 4000) { onError("Garde une phrase de moins de 4 000 caractères."); return }
        generation++
        work?.cancel(); busy.value = false
        phrase = text; confirmed = false; step = AtelierStep.UNDERSTOOD; project = null
        review = null; action.value = null; adoptedGoalId.value = null
        publish(); persist()
    }

    fun confirmUnderstanding() {
        if (!AmbitionUnderstanding.understand(phrase).qualification.proceeds || phrase.isBlank()) return
        confirmed = true; step = AtelierStep.DEMANDS; publish(); persist(); compose()
    }

    fun showStep(value: AtelierStep) {
        if (action.value?.phase == ActionPhase.WRITING) return
        if (!confirmed && value != AtelierStep.UNDERSTOOD) return
        step = value; publish(); persist()
    }

    fun dismissReview() {
        if (action.value?.phase == ActionPhase.WRITING) return
        val previous = review
        review = null; action.value = null
        if (previous != null) scope.launch(Dispatchers.IO) { repo.cancelAmbitionReview(previous) }
    }

    fun prepareAdoption() {
        if (!confirmed || busy.value || action.value?.phase == ActionPhase.WRITING) return
        val token = ++generation
        work?.cancel(); busy.value = true; dismissReview()
        work = scope.launch {
            try {
                val prepared = withContext(Dispatchers.Default) {
                    val facts = repo.ambitionFacts(pack)
                    val current = CheminProjector.project(AmbitionUnderstanding.understand(phrase), facts)
                    val findings = PathStructureCritic.check(current, facts)
                    require(findings.isEmpty()) { "Le chemin ne peut pas être adopté : vérification incomplète." }
                    current to repo.prepareAmbition(current, 0, pack)
                }
                if (generation != token) return@launch
                project = prepared.first; review = prepared.second
                val r = prepared.second
                action.value = ActionPresentation.prepared(ActionFacts(r.capability, r.objectFr,
                    r.changes(java.time.ZoneId.of(factsZone())).map { ActionChange(it.labelFr, it.beforeFr, it.afterFr) }, r.keptFr)).copy(verbFr = "Adopter cette ambition")
                step = AtelierStep.PATH; publish(); persist()
            } catch (e: Exception) { failure(e, "L'aperçu de l'ambition n'est pas disponible.") }
            finally { if (generation == token) busy.value = false }
        }
    }

    /** Called only by the P4 Valider gesture, never by understanding or a model. */
    fun confirmAdoption() {
        val checked = review ?: return
        if (action.value?.phase != ActionPhase.PREPARED) return
        review = null
        action.value = action.value?.let(ActionPresentation::writing)
        scope.launch {
            try {
                val permit = gateway.approveReviewed(checked.request, false)
                val receipt = withContext(Dispatchers.IO) { repo.confirmAmbition(checked, gateway, permit) }
                adoptedGoalId.value = receipt.entity
                // Undo is owned by Repository and the existing application snackbar, not another UI timer.
                action.value = action.value?.let { ActionPresentation.done(it, receipt.message, 0) }
                onReceipt(receipt)
                // A post-commit draft cleanup failure must never be reported as a failed adoption.
                try {
                    persistence?.join()
                    withContext(Dispatchers.IO) { drafts.clear() }
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    onError("Ambition enregistrée ; le brouillon n'a pas pu être effacé.")
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                action.value = action.value?.let { ActionPresentation.refused(it, e.message ?: "Adoption refusée.") }
                failure(e, "L'ambition n'a pas été adoptée.")
            }
        }
    }

    private fun compose() {
        val token = ++generation
        work?.cancel(); busy.value = true
        work = scope.launch {
            try {
                val composed = withContext(Dispatchers.Default) {
                    val facts = repo.ambitionFacts(pack)
                    CheminProjector.project(AmbitionUnderstanding.understand(phrase), facts).also {
                        require(PathStructureCritic.check(it, facts).isEmpty()) { "La vérification du chemin a refusé cette proposition." }
                    }
                }
                if (generation == token) { project = composed; publish() }
            } catch (e: Exception) { failure(e, "Le chemin n'est pas disponible ; aucun programme n'a été ajouté.") }
            finally { if (generation == token) busy.value = false }
        }
    }

    private fun factsZone() = project?.capacities?.zoneId ?: "UTC"
    private fun scene() = AmbitionScenes.atelier(AmbitionUnderstanding.understand(phrase), project, step, confirmed)
    private fun publish() { mutableScene.value = scene() }
    private fun persist() {
        if (adoptedGoalId.value != null) return
        val saved = AmbitionDraft(phrase, step.name, confirmed)
        val previous = persistence
        // Sequential atomic writes; a cancelled filesystem operation must not overwrite a newer draft.
        persistence = scope.launch {
            previous?.join()
            try { withContext(Dispatchers.IO) { drafts.save(saved) } }
            catch (e: Exception) { failure(e, "Le brouillon n'a pas pu être conservé.") }
        }
    }
    private fun failure(error: Exception, fallback: String) {
        if (error is CancellationException) throw error
        onError(error.message?.take(220) ?: fallback)
    }
}
