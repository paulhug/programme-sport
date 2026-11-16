package com.programmesport.adaptive

import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.*
import com.programmesport.chemin.c5.*
import com.programmesport.chemin.c6.*
import com.programmesport.experience.actions.*
import java.time.Clock
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

internal enum class D37PracticeKind { TECHNICAL_DESCENT, NIGHT }
internal data class D37PracticeState(val goal: Goal? = null, val project: PathProject? = null,
    val candidateId: String? = null, val kinds: Set<D37PracticeKind> = emptySet(), val report: D37PracticeReport? = null,
    val clockResult: PathPlacement.Result? = null, val action: ActionView? = null,
    val busy: Boolean = false, val errorFr: String? = null) {
    val candidate get() = project?.sessions?.singleOrNull { it.id == candidateId }
}

/** Changes only voluntary canonical conditions through the existing reviewed P4 configuration write.
 * A saved choice must be reread/recomposed by C6/C7 before the existing placement flow can add a session.
 * Both live protection and canonical-selection adapters are supplied by their owner, never inferred here.
 */
internal class D37PracticeController(private val scope: CoroutineScope, private val repo: Repository,
    private val pack: Pack, private val selections: (Goal, PathFacts) -> Map<String, CapacitySelection>,
    private val readProtection: suspend (PathFacts) -> D37PracticeRuntime?,
    private val onReceipt: (ActionReceipt) -> Unit, private val onSaved: (String) -> Unit,
    private val clock: Clock = Clock.systemUTC()) {
    private data class Loaded(val head: Entry, val goal: Goal, val facts: PathFacts, val project: PathProject,
        val p4Ids: List<String>, val identities: List<String>)
    private data class Prepared(val source: Loaded, val candidateId: String, val review: AmbitionConfigurationReview,
        val report: D37PracticeReport, val replay: (Loaded) -> D37PracticeReport)
    private val mutable = MutableStateFlow(D37PracticeState())
    val state: StateFlow<D37PracticeState> = mutable.asStateFlow()
    private val gateway = AssistantGateway(clock)
    private var loaded: Loaded? = null
    private var prepared: Prepared? = null
    private var work: Job? = null
    private var generation = 0L
    private var closed = false
    private val watcher = scope.launch {
        try {
            repo.objectSearchRevisions(Journal.kinds).collect { ids ->
                val old = prepared?.source ?: loaded
                if (!writing() && old != null && old.identities != ids.sorted()) invalidate("Le journal a changé : relis la sortie et ses conditions.")
            }
        } catch (stopped: Exception) {
            // Same rule as the placement watcher: an in-flight Room emission may deliver
            // after the owner closed the database — the watch stops with its owner.
            if (stopped is CancellationException) throw stopped
        }
    }
    private fun writing() = state.value.action?.phase == ActionPhase.WRITING
    private suspend fun read(goalId: String): Loaded {
        val before = repo.objectSearchRevisions(Journal.kinds).first().sorted()
        val canonical = repo.ambitionFacts(pack)
        val protection = readProtection(canonical)
        // Protection is checked after the snapshot was read. Do not forge its check clock to match an older at.
        val facts = canonical.copy(at = clock.millis(), practiceRuntime = protection)
        val current = repo.current().map { it.id }.sorted()
        val after = repo.objectSearchRevisions(Journal.kinds).first().sorted()
        require(before == after && facts.canonicalRevision == repo.ambitionRevision()) { "Le journal a changé pendant la lecture." }
        val head = facts.journal.entries.singleOrNull { it.kind == "goal" && it.entity == goalId && !it.deleted }
            ?: error("Cette ambition n'est plus disponible.")
        val goal = Codec.json.decodeFromString<Goal>(head.payload)
        require(AmbitionAdoption.isAmbition(goal) && Coach.active(goal)) { "Relis une ambition active avant de choisir une pratique." }
        val project = CheminProjector.project(AmbitionUnderstanding.understand(goal.name), facts, selections(goal, facts))
        return Loaded(head, goal, facts, project, current, after)
    }
    private fun kinds(goal: Goal): Set<D37PracticeKind> {
        val capacities = CheminProjector.requirements(listOf(AmbitionUnderstanding.understand(goal.name)), pack).map { it.selection.capacityId }
        return buildSet {
            if ("terrain.technical_descent" in capacities) add(D37PracticeKind.TECHNICAL_DESCENT)
            if ("terrain.night" in capacities) add(D37PracticeKind.NIGHT)
        }
    }
    fun open(goalId: String, candidateId: String): Job? {
        if (closed || writing()) return null
        invalidate(); val token = generation
        mutable.value = D37PracticeState(busy = true)
        return scope.launch {
            try {
                val fresh = withContext(Dispatchers.Default) { read(goalId) }
                val candidate = fresh.project.sessions.singleOrNull { it.id == candidateId }
                    ?: error("Cette sortie n'est plus proposée.")
                require(D37ExistingEasyOuting.fromCandidate(candidate, fresh.project, fresh.facts) != null) {
                    "Cette pratique demande une sortie facile déjà proposée. Aucun footing de remplacement n'est créé."
                }
                if (token != generation) return@launch
                loaded = fresh
                mutable.value = D37PracticeState(fresh.goal, fresh.project, candidateId, kinds(fresh.goal))
            } catch (e: Exception) { failed(e, token) }
            finally { if (token == generation) mutable.update { it.copy(busy = false) } }
        }.also { work = it }
    }

    /** Pure existing P4 clock validation, before any practice conditions or configuration write. */
    fun chooseTime(choice: PathPlacement.Choice): Job? {
        if (closed || writing()) return null
        val source = loaded ?: return null
        val candidateId = state.value.candidateId ?: return null
        invalidate(); val token = generation
        mutable.update { it.copy(busy = true) }
        return scope.launch {
            try {
                val fresh = withContext(Dispatchers.Default) { read(source.goal.id) }
                require(fresh.head.id == source.head.id && fresh.facts.canonicalRevision == source.facts.canonicalRevision) { "Relis la sortie : le journal a changé." }
                val result = PathPlacement.prepare(fresh.project, fresh.facts, candidateId, choice, fresh.p4Ids)
                if (token != generation) return@launch
                loaded = fresh
                mutable.update { it.copy(clockResult = result, errorFr = (result as? PathPlacement.Result.Rejected)?.reasonsFr?.joinToString(" ")) }
            } catch (e: Exception) { failed(e, token) }
            finally { if (token == generation) mutable.update { it.copy(busy = false) } }
        }.also { work = it }
    }

    fun prepareNight(choice: PathPlacement.Choice, input: D37NightInput): Job? = prepare(D37PracticeKind.NIGHT, choice) { fresh, candidate, base, start ->
        val request = NightRehearsal.Request(start, choice.zoneId, input.routeId, input.nightOf, true,
            input.checklist, input.fatigue, fresh.goal.deadline?.let {
                java.time.Instant.ofEpochMilli(it).atZone(java.time.ZoneId.of(choice.zoneId)).toLocalDate() }, fresh.facts.practiceRuntime?.sleep)
        requireNotNull(fresh.facts.practiceRuntime) { "Relis les protections avant de préparer une sortie de nuit." }
            .refusal(fresh.facts)?.let { error(it) }
        val report = RunSessionsOnDemand.nightRehearsal(base, fresh.facts.journal, fresh.facts.at, request)
        report to D37PracticeDeclaration.nightChoice(requirement(fresh.goal, "terrain.night"), candidate, request, fresh.facts.at)
    }
    fun prepareDescent(choice: PathPlacement.Choice, input: D37TechnicalDescentInput): Job? = prepare(D37PracticeKind.TECHNICAL_DESCENT, choice) { fresh, candidate, base, start ->
        val request = TechnicalDescent.Request(start, choice.zoneId, input.segmentStepId, input.routeId,
            true, true, true, input.stage, true, input.poles)
        val report = RunSessionsOnDemand.technicalDescent(base, fresh.facts.journal, fresh.facts.at, request)
        report to D37PracticeDeclaration.technicalChoice(requirement(fresh.goal, "terrain.technical_descent"), candidate, request, fresh.facts.at)
    }
    private fun requirement(goal: Goal, capacity: String) = CheminProjector.requirements(
        listOf(AmbitionUnderstanding.understand(goal.name)), pack).single { it.selection.capacityId == capacity }.id

    private fun prepare(kind: D37PracticeKind, choice: PathPlacement.Choice,
        transform: (Loaded, PathSessionCandidate, D37ExistingEasyOuting, Long) -> Pair<D37PracticeReport, AmbitionProtocolChoice>): Job? {
        if (closed || writing()) return null
        val displayed = loaded ?: return null
        val candidateId = state.value.candidateId ?: return null
        if (kind !in state.value.kinds) return null
        invalidate(keepClock = true); val token = generation
        mutable.update { it.copy(busy = true, report = null, action = null, errorFr = null) }
        return scope.launch {
            try {
                val fresh = withContext(Dispatchers.Default) { read(displayed.goal.id) }
                require(fresh.head.id == displayed.head.id && fresh.facts.canonicalRevision == displayed.facts.canonicalRevision) {
                    "L'ambition ou le journal a changé : relis la sortie."
                }
                val candidate = fresh.project.sessions.single { it.id == candidateId }
                require(candidate == displayed.project.sessions.single { it.id == candidateId }) { "La sortie a changé." }
                val existing = requireNotNull(D37ExistingEasyOuting.fromCandidate(candidate, fresh.project, fresh.facts)) { "La sortie n'est plus facile et inchangée." }
                val clockResult = PathPlacement.prepare(fresh.project, fresh.facts, candidateId, choice, fresh.p4Ids)
                if (clockResult !is PathPlacement.Result.Ready) {
                    mutable.update { it.copy(clockResult = clockResult, errorFr = (clockResult as PathPlacement.Result.Rejected).reasonsFr.joinToString(" ")) }
                    return@launch
                }
                val (report, selected) = transform(fresh, candidate, existing, clockResult.review.startAt)
                require(report.applied) { report.blockers.joinToString(" ") }
                val config = AmbitionProtocols.configurePractice(fresh.goal,
                    fresh.goal.heldPath?.let(HeldPathCodec::readProject), fresh.facts, selected)
                val review = withContext(Dispatchers.IO) { repo.prepareAmbitionConfiguration(fresh.goal.id, config, pack) }
                if (token != generation) { repo.cancelAmbitionConfigurationReview(review); return@launch }
                loaded = fresh
                prepared = Prepared(fresh, candidateId, review, report) { latest ->
                    val same = latest.project.sessions.single { it.id == candidateId }
                    val base = requireNotNull(D37ExistingEasyOuting.fromCandidate(same, latest.project, latest.facts))
                    transform(latest, same, base, clockResult.review.startAt).first
                }
                mutable.update { it.copy(report = report, clockResult = clockResult, action = ActionPresentation.prepared(
                    ActionFacts(review.capability, review.objectFr, review.changes(java.time.ZoneId.of(choice.zoneId))
                        .map { c -> ActionChange(c.labelFr, c.beforeFr, c.afterFr) }, review.keptFr)).copy(verbFr = "Conserver ces conditions")) }
            } catch (e: Exception) { failed(e, token) }
            finally { if (token == generation) mutable.update { it.copy(busy = false) } }
        }.also { work = it }
    }

    /** P4 gesture for conditions only. No session, dose, placement permit or write authority is retained. */
    fun confirm(): Job? {
        if (closed || writing() || state.value.action?.phase != ActionPhase.PREPARED) return null
        val checked = prepared ?: return null
        prepared = null; val token = ++generation
        mutable.update { it.copy(busy = true, action = it.action?.let(ActionPresentation::writing)) }
        return scope.launch {
            var committed: ActionReceipt? = null
            try {
                val fresh = withContext(Dispatchers.Default) { read(checked.source.goal.id) }
                require(fresh.head.id == checked.source.head.id && fresh.facts.canonicalRevision == checked.source.facts.canonicalRevision &&
                    fresh.facts.practiceRuntime?.source(fresh.facts) == checked.source.facts.practiceRuntime?.source(checked.source.facts)) {
                    "Le journal ou les protections ont changé : relis les conditions."
                }
                val replay = checked.replay(fresh)
                require(replay.applied && replay.plan == checked.report.plan) { replay.blockers.joinToString(" ").ifBlank { "La pratique a changé." } }
                val permit = gateway.approveReviewed(checked.review.request, false)
                val receipt = withContext(Dispatchers.IO) { repo.confirmAmbitionConfiguration(checked.review, gateway, permit, pack) }
                committed = receipt
                // This write has replaced our source head. Drop that obsolete snapshot before
                // leaving WRITING, so its own Room emission cannot cancel DONE or onSaved.
                loaded = null
                mutable.update { it.copy(action = it.action?.let { view -> ActionPresentation.done(view, receipt.message, 0) }, busy = false) }
                onReceipt(receipt)
                // Read the actual appended head. Never synthesize the event identity used by C3/C4.
                withContext(Dispatchers.Default) { read(receipt.entity) }
                onSaved(receipt.entity)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                if (committed != null) mutable.update { it.copy(errorFr = "Conditions conservées ; rouvre l'ambition pour relire le chemin.") }
                else failed(e, token)
            }
            finally { if (token == generation) mutable.update { it.copy(busy = false) } }
        }.also { work = it }
    }
    fun discardReview() = invalidate(keepClock = true)
    fun invalidate(reason: String? = null, keepClock: Boolean = false) {
        if (writing()) return
        ++generation; work?.cancel(); work = null
        val old = prepared; prepared = null
        if (old != null) scope.launch(Dispatchers.IO) { repo.cancelAmbitionConfigurationReview(old.review) }
        mutable.update { it.copy(action = null, report = null, clockResult = if (keepClock) it.clockResult else null, busy = false, errorFr = reason) }
    }
    private fun failed(e: Exception, token: Long) {
        if (e is CancellationException) throw e
        if (token == generation) mutable.update { it.copy(action = null, errorFr = e.message ?: "La pratique n'est pas disponible.") }
    }
    /** Closing the surface drops its draft/review but permits another explicit open gesture. */
    fun close() {
        if (closed || writing()) return
        invalidate(); loaded = null; mutable.value = D37PracticeState()
    }
    fun dispose() {
        if (closed) return
        if (!writing()) close()
        closed = true; watcher.cancel()
    }
}
