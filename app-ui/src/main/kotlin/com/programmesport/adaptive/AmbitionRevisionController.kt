package com.programmesport.adaptive

import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.CheminProjector
import com.programmesport.chemin.c4.PathProject
import com.programmesport.chemin.c4.reception.PathStructureCritic
import com.programmesport.chemin.c6.AmbitionProtocols
import com.programmesport.chemin.c7.PathRevisionEngine
import com.programmesport.experience.actions.*
import com.programmesport.experience.ambition.AmbitionRevisionScene
import java.time.Clock
import java.time.ZoneId
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Ephemeral comparison/review owner. Reopening always reads the canonical held path and current facts. */
internal class AmbitionRevisionController(
    private val scope: CoroutineScope,
    private val repo: Repository,
    private val pack: Pack,
    private val render: (HeldPathRead, PathProject?, PathRevisionEngine.Assessment?) -> AmbitionRevisionScene,
    private val onReceipt: (ActionReceipt) -> Unit,
    private val onError: (String) -> Unit,
    clock: Clock = Clock.systemUTC(),
) {
    private val gateway = AssistantGateway(clock)
    private var generation = 0L
    private var work: Job? = null
    private var goalId: String? = null
    private var review: PathDecisionReview? = null
    private val mutableScene = MutableStateFlow<AmbitionRevisionScene?>(null)
    val presentation = mutableScene.asStateFlow()
    val action = MutableStateFlow<ActionView?>(null)
    val busy = MutableStateFlow(false)
    val errorFr = MutableStateFlow<String?>(null)
    val decidedGoalId = MutableStateFlow<String?>(null)

    fun open(id: String) {
        if (writing()) return
        dismissReview()
        val token = ++generation
        work?.cancel(); goalId = id; busy.value = true
        mutableScene.value = null; errorFr.value = null; decidedGoalId.value = null
        work = scope.launch {
            try {
                val scene = withContext(Dispatchers.Default) {
                    val read = repo.readAmbitionPath(id, pack)
                    val selections = AmbitionProtocols.selections(read.goal, read.facts)
                    val assessment = read.current?.let { held ->
                        PathRevisionEngine.assess(held, requireNotNull(read.before) {
                            "Les faits de référence du chemin adopté ne sont pas disponibles."
                        }, read.facts, selections, read.refusedProposalIds,
                            afterAmbitions = listOf(AmbitionUnderstanding.understand(read.goal.name)))
                    }
                    val proposed = if (read.current == null) CheminProjector.project(
                        AmbitionUnderstanding.understand(read.goal.name), read.facts, selections)
                    else assessment?.proposal?.recomposed ?: CheminProjector.project(
                        AmbitionUnderstanding.understand(read.goal.name), read.facts, selections)
                    if (proposed != null) require(PathStructureCritic.check(proposed, read.facts).isEmpty()) {
                        "Le nouveau chemin ne passe pas sa vérification ; aucune décision n'est préparée."
                    }
                    render(read, proposed, assessment)
                }
                if (token == generation) mutableScene.value = scene
            } catch (e: Exception) { fail(e, token, "La comparaison du chemin n'est pas disponible.") }
            finally { if (token == generation) busy.value = false }
        }
    }

    fun refresh() { goalId?.let(::open) }
    fun prepareAdoption() = prepare(PathDecision.ADOPT)
    fun prepareKeep() = prepare(PathDecision.KEEP_CURRENT)
    fun prepareReconfirmation() = prepare(PathDecision.RECONFIRM_CURRENT)

    private fun prepare(decision: PathDecision) {
        if (writing() || busy.value) return
        val id = goalId ?: return
        val scene = mutableScene.value ?: return
        val allowed = when (decision) {
            PathDecision.ADOPT -> scene.canPrepareAdoption
            PathDecision.KEEP_CURRENT -> scene.canPrepareKeep
            PathDecision.RECONFIRM_CURRENT -> scene.canPrepareReconfirmation
        }
        if (!allowed) return
        dismissReview()
        val token = ++generation
        work?.cancel(); busy.value = true; errorFr.value = null
        work = scope.launch {
            try {
                // The repository rereads facts, authenticates the proposal and freezes this particular decision.
                val checked = withContext(Dispatchers.Default) { repo.preparePathDecision(id, decision, pack) }
                if (token != generation) {
                    withContext(NonCancellable + Dispatchers.IO) { repo.cancelPathDecisionReview(checked) }
                    return@launch
                }
                review = checked
                val zone = runCatching { ZoneId.of(repo.ambitionFacts(pack).journal.input.settings.timeZoneId ?: java.time.ZoneId.systemDefault().id) }
                    .getOrDefault(ZoneId.of("UTC"))
                action.value = ActionPresentation.prepared(ActionFacts(checked.capability, checked.objectFr,
                    checked.changes(zone).map { ActionChange(it.labelFr, it.beforeFr, it.afterFr) }, checked.keptFr))
                    .copy(verbFr = when (decision) {
                        PathDecision.ADOPT -> "Adopter ce chemin"
                        PathDecision.KEEP_CURRENT -> "Garder le chemin adopté"
                        PathDecision.RECONFIRM_CURRENT -> "Confirmer le même chemin avec les faits relus"
                    })
            } catch (e: Exception) { fail(e, token, "Cette décision doit être relue avant validation.") }
            finally { if (token == generation) busy.value = false }
        }
    }

    /** Exactly one explicit P4 gesture; no permit survives cancellation, navigation or recreation. */
    fun confirm() {
        val checked = review ?: return
        if (action.value?.phase != ActionPhase.PREPARED) return
        review = null
        action.value = action.value?.let(ActionPresentation::writing)
        scope.launch {
            try {
                val permit = gateway.approveReviewed(checked.request, false)
                val receipt = withContext(Dispatchers.IO) { repo.confirmPathDecision(checked, gateway, permit, pack) }
                action.value = action.value?.let { ActionPresentation.done(it, receipt.message, 0) }
                decidedGoalId.value = receipt.entity
                try { onReceipt(receipt) }
                catch (callbackError: Exception) {
                    if (callbackError is CancellationException) throw callbackError
                    // The decision committed; a failed receipt display must never report a refusal.
                    try { onError("La décision est enregistrée ; son reçu n’a pas pu être affiché.") }
                    catch (presentationError: Exception) { if (presentationError is CancellationException) throw presentationError }
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                val reason = "La décision n'a pas été enregistrée."
                action.value = action.value?.let { ActionPresentation.refused(it, reason) }
                errorFr.value = reason; onError(reason)
            }
        }
    }

    fun dismissReview() {
        if (writing()) return
        val previous = review
        review = null; action.value = null
        if (previous != null) scope.launch(Dispatchers.IO) { repo.cancelPathDecisionReview(previous) }
    }

    fun close() {
        if (writing()) return
        ++generation; work?.cancel(); busy.value = false
        dismissReview(); goalId = null; mutableScene.value = null; errorFr.value = null; decidedGoalId.value = null
    }

    private fun writing() = action.value?.phase == ActionPhase.WRITING
    private fun fail(e: Exception, token: Long, fallback: String) {
        if (e is CancellationException) throw e
        if (token != generation) return
        val reason = fallback
        errorFr.value = reason; onError(reason)
    }
}
