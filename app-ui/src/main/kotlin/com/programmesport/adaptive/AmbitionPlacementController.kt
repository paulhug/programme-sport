package com.programmesport.adaptive

import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.*
import com.programmesport.chemin.c4.reception.PathStructureCritic
import com.programmesport.chemin.c6.AmbitionAdoption
import com.programmesport.chemin.c6.AmbitionProtocols
import com.programmesport.chemin.c6.PathPlacement
import com.programmesport.chemin.c7.HeldPathPlacement
import com.programmesport.experience.actions.*
import java.time.Clock
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

internal data class AmbitionPlacementState(
    val goal: Goal? = null,
    val project: PathProject? = null,
    val selectedCandidateId: String? = null,
    val result: PathPlacement.Result? = null,
    val action: ActionView? = null,
    val busy: Boolean = false,
    val reviewCurrent: Boolean = false,
    val errorFr: String? = null,
    val practiceAvailable: Boolean = false,
) {
    val candidate get() = project?.sessions?.singleOrNull { it.id == selectedCandidateId }
}

/** Read-only placement preparation, followed exclusively by the existing reviewed P4 transaction.
 * The host owns the ActionReceipt / eight-second JournalUndo snackbar. No scheduler or timer here.
 */
internal class AmbitionPlacementController(
    private val scope: CoroutineScope,
    private val repo: Repository,
    private val pack: Pack,
    private val onReceipt: (ActionReceipt) -> Unit,
    private val onError: (String) -> Unit,
    private val clock: Clock = Clock.systemUTC(),
) {
    private data class Loaded(val head: Entry, val goal: Goal, val facts: PathFacts,
        val project: PathProject, val allIds: List<String>, val p4Ids: List<String>,
        val allowedCandidateIds: Set<String>) {
        val displayedProject get() = project.copy(sessions = project.sessions.filter { it.id in allowedCandidateIds })
    }
    private data class Prepared(val loaded: Loaded, val result: PathPlacement.Result.Ready, val draft: ActionDraft)
    private class Refusal(val result: PathPlacement.Result.Rejected) : IllegalArgumentException(result.reasonsFr.joinToString(" "))
    private val mutableState = MutableStateFlow(AmbitionPlacementState())
    val state = mutableState.asStateFlow()
    private val gateway = AssistantGateway(clock)
    private var loaded: Loaded? = null
    private var prepared: Prepared? = null
    private var work: Job? = null
    private var generation = 0L
    private var latestIds: List<String>? = null
    private var closed = false
    private fun writing() = state.value.action?.phase == ActionPhase.WRITING
    private val watcher = scope.launch {
        try {
            repo.objectSearchRevisions(Journal.kinds).collect { revisions ->
                latestIds = revisions.sorted()
                val source = prepared?.loaded ?: loaded
                if (!writing() && source != null && latestIds != source.allIds) {
                    prepared = null; loaded = null
                    val refused = rejected(PathPlacement.Code.STALE_SNAPSHOT, "Le journal a changé : relire l’ambition et choisir à nouveau son créneau.")
                    mutableState.update { it.copy(reviewCurrent = false, result = refused,
                        action = it.action?.let { view -> ActionPresentation.refused(view, refused.reasonsFr.single()) },
                        errorFr = refused.reasonsFr.single(), practiceAvailable = false) }
                }
            }
        } catch (stopped: Exception) {
            // This watch is a best-effort staleness guard for its owner. An in-flight Room
            // emission may still deliver after the owner closed the database: the watch
            // stops with its owner instead of failing the owner's scope.
            if (stopped is CancellationException) throw stopped
        }
    }

    private fun rejected(code: PathPlacement.Code, reason: String) = PathPlacement.Result.Rejected(code, listOf(reason))
    private fun refuse(code: PathPlacement.Code, reason: String): Nothing = throw Refusal(rejected(code, reason))
    private suspend fun allIds() = repo.objectSearchRevisions(Journal.kinds).first().sorted()

    private suspend fun load(goalId: String): Loaded {
        val before = allIds()
        val held = repo.readAmbitionPath(goalId, pack)
        val facts = held.facts
        // This is P4's complete *current* identity list, including conversation heads.
        // The C6 hash and its conversation-free input are deliberately not substituted for it.
        val current = repo.current()
        val after = allIds()
        if (before != after || current.filterNot { it.kind in setOf("assistant_turn", "conversation_meta") }.map { it.id }.sorted() !=
            facts.journal.entries.filterNot { it.deleted }.map { it.id }.sorted())
            refuse(PathPlacement.Code.STALE_SNAPSHOT, "Le journal a changé pendant la lecture : recommencer.")
        val head = facts.journal.entries.singleOrNull { it.kind == "goal" && it.entity == goalId && !it.deleted }
            ?: refuse(PathPlacement.Code.INVALID_PROJECT, "Cette ambition n’est plus disponible.")
        val goal = Codec.json.decodeFromString<Goal>(head.payload)
        if (goal != held.goal) refuse(PathPlacement.Code.STALE_SNAPSHOT, "Le document adopté a changé pendant la lecture.")
        if (!AmbitionAdoption.isAmbition(goal) || goal.status !in setOf(GoalStatus.ACTIVE, GoalStatus.MAINTAIN) ||
            goal.metric != "free" || goal.target != null || goal.quality != null || goal.exerciseTarget != null)
            refuse(PathPlacement.Code.INVALID_PROJECT, "Relire cet objectif comme ambition libre avant de placer une séance.")
        val spec = AmbitionUnderstanding.understand(goal.name)
        if (!spec.qualification.proceeds) refuse(PathPlacement.Code.INVALID_PROJECT, "La compréhension de cette ambition doit être clarifiée.")
        val project = CheminProjector.project(spec, facts, AmbitionProtocols.selections(goal, facts))
        val findings = PathStructureCritic.check(project, facts)
        if (findings.isNotEmpty()) throw Refusal(PathPlacement.Result.Rejected(PathPlacement.Code.INVALID_PROJECT, findings.map { it.textFr }))
        val eligible = held.current?.let { document ->
            val review = HeldPathPlacement.review(document, requireNotNull(held.before), project, facts,
                requireNotNull(goal.heldPath).packFingerprint,
                canonicalHeld = goal.heldPath, canonicalReferenceEntries = held.canonicalReferenceEntries)
            if (review.candidates.isEmpty()) throw Refusal(PathPlacement.Result.Rejected(
                PathPlacement.Code.INVALID_PROJECT, review.reasonsFr + "Revois ou reconfirme le chemin depuis sa page avant de choisir une nouvelle séance."))
            review.candidates.map { it.id }.toSet()
        } ?: project.sessions.map { it.id }.toSet()
        return Loaded(head, goal, facts, project, after, current.map { it.id }.sorted(), eligible)
    }

    private fun begin(): Long {
        work?.cancel(); prepared = null
        val token = ++generation
        mutableState.update { it.copy(busy = true, reviewCurrent = false, result = null, action = null, errorFr = null) }
        return token
    }

    fun open(goalId: String, candidateId: String? = null): Job? {
        if (closed || writing()) return null
        val token = begin(); loaded = null
        mutableState.value = AmbitionPlacementState(busy = true)
        return scope.launch {
            try {
                val fresh = withContext(Dispatchers.Default) { load(goalId) }
                if (token != generation) return@launch
                if (latestIds?.let { it != fresh.allIds } == true)
                    refuse(PathPlacement.Code.STALE_SNAPSHOT, "Le journal a changé : relire l’ambition.")
                if (candidateId != null && candidateId !in fresh.allowedCandidateIds)
                    refuse(PathPlacement.Code.UNKNOWN_CANDIDATE, "Cette séance candidate n’est plus proposée.")
                loaded = fresh
                val practiceAvailable = fresh.project.requirements.any {
                    it.selection.capacityId in setOf("terrain.technical_descent", "terrain.night")
                } && fresh.project.sessions.singleOrNull { it.id == candidateId }?.let {
                    com.programmesport.chemin.c5.D37ExistingEasyOuting.fromCandidate(it, fresh.project, fresh.facts) != null
                } == true
                mutableState.value = AmbitionPlacementState(fresh.goal, fresh.displayedProject, candidateId,
                    practiceAvailable = practiceAvailable)
            } catch (e: Exception) { fail(e, token) }
            finally { finish(token) }
        }.also { work = it }
    }

    /** Called by the explicit date/time/zone selection gesture. No permit is issued here. */
    fun prepare(candidateId: String, civilDate: LocalDate, localTime: LocalTime, zoneId: String,
        offsetSeconds: Int? = null): Job? {
        if (closed || writing()) return null
        val displayed = loaded
        // Capture exactly what the selection gesture could see, before begin clears its review.
        // The filtered public list is distinct from the canonical project's private list.
        val displayedCandidate = state.value.project?.sessions?.singleOrNull { it.id == candidateId }
        val chosenAt = clock.millis()
        val token = begin()
        mutableState.update { it.copy(selectedCandidateId = candidateId) }
        return scope.launch {
            try {
                val source = displayed ?: refuse(PathPlacement.Code.STALE_SNAPSHOT, "Relire l’ambition avant de choisir un créneau.")
                if (candidateId !in source.allowedCandidateIds)
                    refuse(PathPlacement.Code.UNKNOWN_CANDIDATE, "Cette prescription n'est pas celle du chemin adopté ; revois la comparaison.")
                val selected = source.project.sessions.singleOrNull { it.id == candidateId }
                    ?: refuse(PathPlacement.Code.UNKNOWN_CANDIDATE, "Choisir une seule séance candidate proposée.")
                if (displayedCandidate != selected)
                    refuse(PathPlacement.Code.STALE_SNAPSHOT, "La séance affichée a changé : relire sa prescription et choisir à nouveau.")
                val fresh = withContext(Dispatchers.Default) { load(source.goal.id) }
                if (candidateId !in fresh.allowedCandidateIds || fresh.head.id != source.head.id || fresh.facts.canonicalRevision != source.facts.canonicalRevision ||
                    fresh.project.sessions.singleOrNull { it.id == candidateId } != selected)
                    refuse(PathPlacement.Code.STALE_SNAPSHOT, "Le projet ou sa prescription a changé : relire et choisir à nouveau.")
                val choice = PathPlacement.Choice(civilDate, localTime, zoneId, chosenAt, offsetSeconds)
                val result = PathPlacement.prepare(fresh.project, fresh.facts, candidateId, choice, fresh.p4Ids)
                if (result is PathPlacement.Result.Rejected) throw Refusal(result)
                val ready = result as PathPlacement.Result.Ready
                if (clock.millis() !in chosenAt until chosenAt + AmbitionAdoption.REVIEW_MILLIS)
                    refuse(PathPlacement.Code.STALE_CHOICE, "Le choix a expiré pendant la préparation : confirmer à nouveau date et heure.")
                val draft = withContext(Dispatchers.IO) {
                    repo.prepareAction(CapabilityValue.WeekPlan(ready.review.adoption), pack = pack,
                        practiceReview = ready.review).also {
                        if (allIds() != fresh.allIds) refuse(PathPlacement.Code.STALE_SNAPSHOT, "Le journal a changé pendant l’aperçu P4.")
                    }
                }
                if (token != generation) return@launch
                if (clock.millis() !in chosenAt until chosenAt + AmbitionAdoption.REVIEW_MILLIS)
                    refuse(PathPlacement.Code.STALE_CHOICE, "Le choix a expiré : confirmer à nouveau date et heure.")
                if (latestIds?.let { it != fresh.allIds } == true)
                    refuse(PathPlacement.Code.STALE_SNAPSHOT, "Le journal a changé : relire le créneau.")
                prepared = Prepared(fresh, ready, draft); loaded = fresh
                val chosenMoment = java.time.Instant.ofEpochMilli(ready.review.startAt).atZone(ZoneId.of(zoneId))
                val validOffsets = chosenMoment.zone.rules.getValidOffsets(chosenMoment.toLocalDateTime())
                val occurrence = if (ready.review.choice.offsetSeconds != null && validOffsets.size == 2)
                    if (ready.review.choice.offsetSeconds == validOffsets.first().totalSeconds) " (avant le changement d’heure)"
                    else " (après le changement d’heure)" else ""
                val zoneLabel = if (chosenMoment.zone.rules != ZoneId.systemDefault().rules) " · $zoneId" else ""
                val chosenCivil = chosenMoment.format(java.time.format.DateTimeFormatter.ofPattern("d MMMM yyyy à HH:mm", java.util.Locale.FRENCH)) + occurrence + zoneLabel
                val view = ActionPresentation.prepared(ActionFacts(draft.capability, selected.plan.name,
                    draft.changes(ZoneId.of(zoneId)).map { ActionChange(it.labelFr, it.beforeFr, it.afterFr) } +
                        ActionChange("Jour et heure", "Aucun créneau adopté", chosenCivil),
                    "La séance reste exactement celle proposée."))
                    .copy(verbFr = "Valider ce créneau")
                mutableState.value = AmbitionPlacementState(fresh.goal, fresh.displayedProject, candidateId, ready, view,
                    reviewCurrent = true)
            } catch (e: Exception) { fail(e, token) }
            finally { finish(token) }
        }.also { work = it }
    }

    /** Sole write entry point; the permit exists only after this separate UI validation gesture. */
    fun confirm(): Job? {
        if (closed || writing() || !state.value.reviewCurrent || state.value.action?.phase != ActionPhase.PREPARED) return null
        val checked = prepared ?: return null
        prepared = null
        val token = ++generation
        mutableState.update { it.copy(busy = true, reviewCurrent = false, action = it.action?.let(ActionPresentation::writing)) }
        return scope.launch {
            try {
                val receipt = withContext(Dispatchers.IO) {
                    if (clock.millis() !in checked.result.review.choice.chosenAt until
                        checked.result.review.choice.chosenAt + AmbitionAdoption.REVIEW_MILLIS)
                        refuse(PathPlacement.Code.STALE_CHOICE, "Le choix a expiré : confirmer à nouveau date et heure.")
                    if (allIds() != checked.loaded.allIds)
                        refuse(PathPlacement.Code.STALE_SNAPSHOT, "Le journal a changé : une nouvelle revue est nécessaire.")
                    require(repo.currentHead("goal", checked.loaded.goal.id) == checked.loaded.head) { "L’ambition a changé." }
                    val permit = gateway.approveReviewed(checked.draft.request, false)
                    repo.confirmAction(checked.draft, gateway, permit)
                }
                loaded = null
                mutableState.update { it.copy(busy = false, reviewCurrent = false,
                    action = it.action?.let { view -> ActionPresentation.done(view, receipt.message, 0) }) }
                try { onReceipt(receipt) }
                catch (callbackError: Exception) {
                    if (callbackError is CancellationException) throw callbackError
                    // The transaction committed: a host presentation failure cannot turn it into a refusal.
                    try { onError("La séance est enregistrée ; son reçu n’a pas pu être affiché.") }
                    catch (presentationError: Exception) { if (presentationError is CancellationException) throw presentationError }
                }
            } catch (e: Exception) { fail(e, token) }
            finally { finish(token) }
        }.also { work = it }
    }

    fun dismissReview() {
        if (closed || writing()) return
        ++generation; work?.cancel(); prepared = null
        mutableState.update { it.copy(result = null, action = null, reviewCurrent = false, busy = false, errorFr = null) }
    }

    /** Dismiss this placement surface; the host can open another ambition with this controller. */
    fun close() {
        if (writing()) return
        ++generation; work?.cancel(); prepared = null; loaded = null
        mutableState.value = AmbitionPlacementState()
    }

    /** Owner lifecycle cleanup. Closing an on-screen preview alone never cancels an active write. */
    fun dispose() {
        if (!writing()) close()
        closed = true; watcher.cancel()
    }

    private fun fail(error: Exception, token: Long) {
        if (error is CancellationException) throw error
        if (token != generation) return
        prepared = null
        val message = (error as? IllegalArgumentException)?.message?.take(500) ?: "Ce créneau n’a pas été enregistré. Relisez la proposition avant de réessayer."
        mutableState.update { it.copy(result = (error as? Refusal)?.result ?: it.result,
            action = it.action?.let { view -> ActionPresentation.refused(view, message) },
            busy = false, reviewCurrent = false, errorFr = message) }
        onError(message)
    }
    private fun finish(token: Long) {
        if (generation == token) mutableState.update { it.copy(busy = false) }
    }
}
