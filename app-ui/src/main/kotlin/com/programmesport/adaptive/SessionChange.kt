package com.programmesport.adaptive

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.programmesport.Block
import com.programmesport.HumanDuration
import com.programmesport.OnDemandConsultation
import com.programmesport.OnDemandHostState
import com.programmesport.experience.training.*
import com.programmesport.OnDemandLocalFacts
import com.programmesport.Pack
import com.programmesport.Session
import com.programmesport.MultisportOnDemand
import com.programmesport.SessionFocus
import com.programmesport.RunSessionsOnDemand
import com.programmesport.SessionKind
import com.programmesport.SessionOnDemandBridge
import com.programmesport.Step
import com.programmesport.number
import com.programmesport.pace
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

internal const val SESSION_CHANGE_UNSUPPORTED =
    "Le moteur de séance à la demande ne propose pas cette discipline."

/** Libellé de repli quand aucun type de séance distinct n’est demandé. */
internal const val SESSION_CHANGE_TYPE = "Séance proposée par le moteur"

internal val sessionChangeShortcuts = listOf(20, 45, 60, 90)

internal data class SessionChangeSport(
    val id: String,
    val label: String,
    val kinds: List<SessionKind>,
    val enabled: Boolean,
    val disabledReason: String? = null,
)

/** Catalogue d'écran : les sports déjà connus de l'application, jamais une liste inventée. */
internal fun sessionChangeSports(catalog: Map<String, String> = sports): List<SessionChangeSport> =
    catalog.map { (id, label) ->
        val kinds = SessionKind.entries.filter { it.sport == id }
        if (kinds.isEmpty()) SessionChangeSport(id, label, emptyList(), false, SESSION_CHANGE_UNSUPPORTED)
        else SessionChangeSport(id, label, kinds, true)
    }

internal data class SessionChangeView(
    val consultation: OnDemandConsultation,
    val requestedMinutes: Int,
    val kind: SessionKind,
    val sessionEquipmentIds: Set<String>? = null,
    val focus: SessionFocus? = null,
    val runKind: RunSessionsOnDemand.Kind? = null,
    val multisportKind: MultisportOnDemand.MultisportSessionKind? = null,
    val confirmationProof: OnDemandTypedAdapter.SessionProof = OnDemandTypedAdapter.SessionProof(),
    val hyroxGoalFr: String? = null,
    val hyroxGoalId: String? = null,
) {
    val estimatedMinutes: Int? get() = consultation.proposal.plan?.estimatedMinutes
    val blockers: List<String> get() = consultation.proposal.blockers
    val notices: List<String> get() = consultation.proposal.notices
    val canAccept: Boolean get() = consultation.canAccept() && confirmationAllowed()
    fun confirmationNotes(): List<String> = buildList {
        if (consultation.proposal.request.kind == SessionKind.SWIM && confirmationProof.supervisedPool) add("Piscine surveillée confirmée pour cette séance seulement.")
        if (consultation.proposal.request.kind == SessionKind.BIKE && confirmationProof.indoorBike) add("Vélo d’intérieur confirmé pour cette séance seulement.")
    }
    fun confirmationAllowed(): Boolean = when (consultation.proposal.request.kind) {
        SessionKind.SWIM -> confirmationProof.supervisedPool
        SessionKind.BIKE -> confirmationProof.indoorBike
        else -> true
    }
}

internal fun onDemandFacts(state: Snapshot, declinedToday: Boolean) = OnDemandLocalFacts(
    activities = state.activities,
    goals = state.goals,
    programs = state.goalPrograms,
    pain = state.pain,
    storedEquipment = state.equipment,
    settings = state.settings,
    decisions = state.decisions,
    sessions = state.sessions,
    liveBenchmark = state.liveBenchmark != null,
    declinedToday = declinedToday,
    tests = state.tests,
)

/**
 * Consultation et acceptation en mémoire. Aucune de ces fonctions ne reçoit le journal.
 * L'écriture n'existe que dans [AppModel.startOnDemand], après « Commencer ».
 */
internal object SessionChange {
    fun consult(
        pack: Pack,
        facts: OnDemandLocalFacts,
        now: Long,
        kind: SessionKind,
        minutes: Int,
        bodyweightOnly: Boolean,
        sessionEquipmentIds: Set<String>? = null,
        excludedSports: Set<String> = emptySet(),
        focus: SessionFocus? = null,
        runKind: RunSessionsOnDemand.Kind? = null,
        multisportKind: MultisportOnDemand.MultisportSessionKind? = null,
    ): SessionChangeView {
        val request = SessionOnDemandBridge.request(kind, minutes, bodyweightOnly, excludedSports, now, gymSetup = sessionEquipmentIds != null && !bodyweightOnly, focus = focus, sessionEquipment = sessionEquipmentIds.orEmpty(), runKind = runKind, multisportKind = multisportKind)
        val local = facts.copy(sessionEquipmentIds = sessionEquipmentIds)
        val hyroxGoal = if (kind != SessionKind.HYROX) null else {
            val input = SessionOnDemandBridge.input(pack, local)
            val selected = com.programmesport.HyroxPrograms.eligibility(pack, input).goalId
            input.goals.singleOrNull { it.id == selected }
        }
        return SessionChangeView(
            SessionOnDemandBridge.propose(pack, facts.copy(sessionEquipmentIds = sessionEquipmentIds), now, request),
            minutes,
            kind,
            sessionEquipmentIds,
            focus,
            runKind,
            multisportKind,
            hyroxGoalFr = hyroxGoal?.name,
            hyroxGoalId = hyroxGoal?.id,
        ).let { view ->
            val proposal = view.consultation.proposal
            val offered = proposal.plan ?: return@let view
            view.copy(consultation = view.consultation.copy(proposal = proposal.copy(
                plan = offered.copy(plan = OnDemandWords.namedPlan(offered.plan, view.editorialRequest(), view.hyroxGoalFr, view.consultation.intents)))))
        }
    }

    fun accept(view: SessionChangeView, now: Long): SessionChangeView {
        if (!view.canAccept) return view
        val accepted = SessionOnDemandBridge.accept(view.consultation, now)
        val started = accepted.started ?: return view.copy(consultation = accepted)
        // Les titres acceptés suivent le même plan au journal, sans entrer dans la signature de dose.
        val named = started.copy(plan = OnDemandWords.namedPlan(started.plan, view.editorialRequest(), view.hyroxGoalFr, view.consultation.intents),
            initialPlan = started.initialPlan?.let { OnDemandWords.namedPlan(it, view.editorialRequest(), view.hyroxGoalFr, view.consultation.intents) })
        return view.copy(consultation = accepted.copy(started = named))
    }

    fun refuse(view: SessionChangeView): SessionChangeView =
        view.copy(consultation = SessionOnDemandBridge.refuse(view.consultation))

    /** Départ vierge déjà accepté. Null tant que l'utilisateur n'a pas accepté. */
    fun sessionToStart(view: SessionChangeView): Session? {
        if (view.consultation.hostState != OnDemandHostState.ACCEPTED) return null
        val started = view.consultation.started ?: return null
        return started.takeIf { onDemandStartAllowed(it) }
    }

    /** Noms du catalogue pour le matériel réellement porté par les étapes. */
    fun equipmentNames(pack: Pack, view: SessionChangeView): List<String> {
        val plan = view.consultation.proposal.plan?.plan ?: return emptyList()
        val names = pack.equipment.associate { it.id to it.name }
        return plan.steps.flatMap { step ->
            pack.exercises.find { it.id == step.exercise }?.equipment.orEmpty()
        }.distinct().map { id -> names[id] ?: id }
    }
}

/** Adaptation des énumérations, sans reconstruire ni interpréter une prescription. */
internal fun SessionChangeView.editorialRequest() = OnDemandRequest2027(
    OnDemandKind2027.valueOf(kind.name), requestedMinutes,
    runKind?.let { OnDemandRunKind2027.valueOf(it.name) },
    multisportKind?.let { OnDemandMultisportKind2027.valueOf(it.name) },
    focus?.let { OnDemandFocus2027.valueOf(it.name) },
)

internal fun onDemandStartAllowed(session: Session): Boolean =
    session.id.startsWith("on-demand-session-") &&
        session.plan.id.startsWith("on-demand-") &&
        session.finished == null &&
        session.actual.isEmpty() &&
        session.done.isEmpty()

internal data class SessionDemand(
    val kind: SessionKind,
    val minutes: Int,
    val bodyweightOnly: Boolean,
    val sessionEquipmentIds: Set<String>? = null,
    val excludedSports: Set<String> = emptySet(),
    val focus: SessionFocus? = null,
    val runKind: RunSessionsOnDemand.Kind? = null,
    val multisportKind: MultisportOnDemand.MultisportSessionKind? = null,
)

internal fun SessionChangeView.matchesDemand(demand: SessionDemand): Boolean =
    kind == demand.kind &&
        multisportKind == demand.multisportKind && consultation.proposal.request.multisportKind == demand.multisportKind &&
        runKind == demand.runKind && consultation.proposal.request.runKind == demand.runKind &&
        requestedMinutes == demand.minutes &&
        consultation.proposal.request.kind == demand.kind &&
        consultation.proposal.request.minutes == demand.minutes &&
        consultation.proposal.request.bodyweightOnly == demand.bodyweightOnly &&
        sessionEquipmentIds == demand.sessionEquipmentIds &&
        focus == demand.focus && consultation.proposal.request.focus == demand.focus &&
        consultation.proposal.request.sessionEquipment == demand.sessionEquipmentIds.orEmpty() &&
        consultation.proposal.request.excludedSports == demand.excludedSports

/** Empreinte des faits qui invalident une proposition déjà affichée. */
internal fun sessionContextFingerprint(facts: OnDemandLocalFacts, bodyweightOnly: Boolean): String =
    buildString {
        append(if (bodyweightOnly) "bw" else "eq")
        append("|d").append(facts.declinedToday)
        append("|b").append(facts.liveBenchmark)
        append("|s")
        facts.sessions.filter { it.finished == null }.sortedBy { it.id }.forEach { append(it.id).append(',') }
        append("|t").append(facts.tests.sortedBy { it.id })
        append("|p")
        facts.pain.filter { it.status != "resolved" }.sortedBy { it.id }.forEach {
            append(it.id).append(':').append(it.zone).append(':').append(it.intensity)
                .append(':').append(it.rules.sorted().joinToString("+"))
                .append(':').append(it.redFlag).append(';')
        }
        append("|e")
        facts.storedEquipment.sortedBy { it.id }.forEach {
            append(it.id).append(if (it.confirmed) "=1" else "=0")
            append(':').append(it.values.joinToString(",")).append(';')
        }
    }

/**
 * Génération de consultation. Une réponse n'est affichée que si son jeton est encore
 * celui de la demande affichée. Une réponse plus ancienne ne remplace pas la plus récente.
 */
internal class SessionChangeController {
    var displayed by mutableStateOf<SessionChangeView?>(null)
    var error by mutableStateOf<String?>(null)
    var preparing by mutableStateOf(false)
    private var generation = 0
    private var demand: SessionDemand? = null

    fun begin(next: SessionDemand): Int {
        generation += 1
        demand = next
        displayed = null
        error = null
        preparing = true
        return generation
    }

    /** Changement de paramètres ou fermeture : l'ancienne proposition disparaît tout de suite. */
    fun invalidate() {
        generation += 1
        demand = null
        displayed = null
        error = null
        preparing = false
    }

    fun receive(token: Int, forDemand: SessionDemand, result: Result<SessionChangeView>) {
        if (token != generation || forDemand != demand) return
        preparing = false
        result.fold(
            onSuccess = {
                if (!it.matchesDemand(forDemand)) {
                    displayed = null
                    error = "La proposition reçue ne correspond pas à la demande. Relance la consultation."
                } else {
                    displayed = it
                    error = null
                }
            },
            onFailure = {
                displayed = null
                error = it.message?.take(220) ?: "Le calcul n'a pas abouti."
            },
        )
    }

    /** Le départ a été refusé. La proposition reste visible, mais elle ne peut plus être lancée. */
    fun reportStartRefusal(message: String) {
        error = message.take(220).ifBlank { "Le départ est refusé. Rien n'est écrit." }
    }

    fun canStart(current: SessionDemand): Boolean {
        val shown = displayed ?: return false
        if (preparing || error != null || demand != current) return false
        return shown.canAccept && shown.matchesDemand(current)
    }
}

internal class OnDemandStartGate {
    private val held = ConcurrentHashMap.newKeySet<String>()

    /** Vrai une seule fois, jusqu'à [release] après un échec. Un succès ne libère pas. */
    fun tryClaim(sessionId: String): Boolean = held.add(sessionId)

    fun release(sessionId: String) {
        held.remove(sessionId)
    }

    fun isHeld(sessionId: String): Boolean = sessionId in held
}

private val BLOCK_LABELS = mapOf(
    Block.WARMUP to "Échauffement",
    Block.MAIN to "Principal",
    Block.CORE to "Gainage",
    Block.MOBILITY to "Mobilité",
    Block.COOLDOWN to "Retour au calme",
)

internal data class SessionPreviewStep(
    val id: String,
    val exerciseId: String,
    val nameFr: String,
    val nameMissing: Boolean,
    val purposeFr: String,
    val instructionFr: String,
    val lines: List<String>,
    val paceFr: String?,
)

internal data class SessionPreviewSection(
    val block: Block,
    val labelFr: String,
    val steps: List<SessionPreviewStep>,
)

internal data class SessionPreview(
    val title: String,
    val typeFr: String,
    val estimatedMinutes: Int,
    val requestedMinutes: Int,
    val sections: List<SessionPreviewSection>,
    val equipment: List<String>,
    val notices: List<String>,
    val adjustments: List<String>,
)

internal fun SessionChange.preview(pack: Pack, view: SessionChangeView): SessionPreview? {
    val offered = view.consultation.proposal.plan ?: return null
    val plan = offered.plan
    val exerciseNames = pack.exercises.associate { it.id to it.fr }
    val sections = mutableListOf<SessionPreviewSection>()
    plan.steps.forEach { step ->
        val label = BLOCK_LABELS[step.block] ?: step.block.name
        val last = sections.lastOrNull()
        val row = previewStep(step, exerciseNames, view.editorialRequest(), plan.steps)
        if (last != null && last.block == step.block) sections[sections.lastIndex] = last.copy(steps = last.steps + row)
        else sections += SessionPreviewSection(step.block, label, listOf(row))
    }
    return SessionPreview(
        title = OnDemandWords.sessionTitleFr(view.editorialRequest(), view.hyroxGoalFr),
        typeFr = "${view.runKind?.label ?: view.multisportKind?.label ?: view.focus?.label ?: SESSION_CHANGE_TYPE} · ${if(view.kind in setOf(SessionKind.WALK,SessionKind.RUCK,SessionKind.HYROX)) sportName(view.kind.sport) else view.kind.label}",
        estimatedMinutes = offered.estimatedMinutes,
        requestedMinutes = view.requestedMinutes,
        sections = sections,
        equipment = equipmentNames(pack, view),
        notices = view.notices,
        adjustments = offered.adjustments,
    )
}

private fun previewStep(step: Step, names: Map<String, String>, request: OnDemandRequest2027, steps: List<Step>): SessionPreviewStep {
    val known = names[step.exercise]
    val dose = listOfNotNull(
        step.reps?.let { "$it répétitions" },
        step.seconds?.let { HumanDuration.seconds(it.toLong(), HumanDuration.Precision.SECONDS) },
        step.distanceM?.let { "${number(it)} m" },
    )
    val doseText = if (dose.isEmpty()) "répétitions, durée et distance non indiquées" else dose.joinToString(" · ")
    val lines = mutableListOf(
        OnDemandWords.continuousDoseFr(step) ?: "${step.sets} ${if (step.sets > 1) "séries" else "série"} · $doseText${if (step.perSide) " par côté" else ""}",
        "Charge : ${step.load.label()}",
        "Repos : ${HumanDuration.seconds(step.rest.toLong(), HumanDuration.Precision.SPORT_REST)}",
    )
    step.tempo?.let { lines += "Tempo : $it" }
    step.rir?.let { lines += "RIR cible : $it" }
    val paceFr = when {
        step.paceLow != null -> paceBand(step.paceLow!!, step.paceHigh)
        step.exercise == "run" -> "Allure : non indiquée"
        else -> null
    }
    paceFr?.let { lines += it }
    return SessionPreviewStep(
        id = step.id,
        exerciseId = step.exercise,
        nameFr = OnDemandWords.stepTitleFr(request, step, steps, known),
        nameMissing = known == null,
        purposeFr = step.purpose.ifBlank { "Objectif non indiqué" },
        instructionFr = step.instruction.ifBlank { "Consigne non indiquée" },
        lines = lines,
        paceFr = paceFr,
    )
}

internal fun paceBand(low: Int, high: Int?): String {
    fun one(seconds: Int): String {
        if (seconds <= 0) return "${pace(seconds)} (vitesse non indiquée)"
        val kmh = 3600.0 / seconds
        val speed = String.format(Locale.FRANCE, "%.1f", kmh)
        return "${pace(seconds)} ($speed km/h)"
    }
    val text = if (high == null || high == low) one(low) else "${one(low)} à ${one(high)}"
    return "Allure : $text"
}

/**
 * Refus avant toute écriture. Rejoue la même demande sur les faits courants,
 * à l'instant [Session.started] : une douleur, un matériel ou une séance ouverte
 * apparus depuis la consultation, ou une restriction devenue périmée, rendent
 * le départ impossible.
 */
internal fun SessionChange.startRefusal(
    pack: Pack,
    facts: OnDemandLocalFacts,
    view: SessionChangeView,
    session: Session,
    bodyweightOnly: Boolean,
): String? {
    if (!view.confirmationAllowed()) return "Confirme les conditions ponctuelles de cette séance. Rien n’est écrit."
    if (!onDemandStartAllowed(session)) {
        return "Cette proposition n'est pas un départ de séance à la demande encore vierge."
    }
    if (facts.sessions.any { it.finished == null } || facts.liveBenchmark) {
        return "Une séance ou un repère est déjà en cours. Le départ est refusé, rien n'est écrit."
    }
    if (view.consultation.proposal.request.bodyweightOnly != bodyweightOnly) {
        return "Le réglage sans matériel a changé depuis la consultation. Relance la consultation. Rien n'est écrit."
    }
    val request = view.consultation.proposal.request
    if (view.kind == SessionKind.HYROX && com.programmesport.HyroxPrograms.eligibility(pack,
            SessionOnDemandBridge.input(pack, facts.copy(sessionEquipmentIds = view.sessionEquipmentIds))).goalId != view.hyroxGoalId) {
        return "L’objectif de cette séance a changé. Consulte la nouvelle proposition ; rien n’est écrit."
    }
    // L'instant du départ, pas l'heure de la consultation : une restriction échue
    // ou un fait daté après la consultation doit être visible pour le moteur.
    val fresh = SessionOnDemandBridge.propose(pack, facts.copy(sessionEquipmentIds = view.sessionEquipmentIds), session.started, request)
    if (fresh.proposal.blockers.isNotEmpty() || fresh.proposal.plan == null) {
        val why = fresh.proposal.blockers.joinToString("\n").ifBlank { "La demande n'a plus de séance acceptable." }
        return "Le contexte a changé. $why Rien n'est écrit."
    }
    val proposed = OnDemandWords.namedPlan(fresh.proposal.plan!!.plan, view.editorialRequest(), view.hyroxGoalFr, fresh.intents)
    if (!samePrescription(proposed, session.plan)) {
        return "Le contexte a changé depuis la consultation (douleur, matériel ou restrictions). La proposition n'est plus celle qui est affichée. Relance la consultation. Rien n'est écrit."
    }
    return null
}

private fun samePrescription(fresh: com.programmesport.Plan, accepted: com.programmesport.Plan): Boolean =
    fresh.steps.map(::doseSignature) == accepted.steps.map(::doseSignature)

private fun doseSignature(step: Step): List<Any?> = listOf(
    step.exercise, step.block, step.sets, step.reps, step.seconds, step.distanceM,
    step.load, step.rest, step.paceLow, step.paceHigh, step.perSide, step.instruction, step.purpose, step.presentation?.pace,
)

/**
 * Réclame le départ, revérifie le contexte, puis seulement appelle [write].
 * Un second appel pour la même séance ne rappelle pas [write].
 * Un refus de contexte non plus. Un échec de [write] libère la réclamation.
 */
internal suspend fun SessionChange.guardedWrite(
    gate: OnDemandStartGate,
    pack: Pack,
    facts: OnDemandLocalFacts,
    view: SessionChangeView,
    session: Session,
    bodyweightOnly: Boolean,
    write: suspend () -> Unit,
): String? {
    if (!gate.tryClaim(session.id)) {
        return "Cette proposition est déjà engagée ou un démarrage est en cours."
    }
    val reason = startRefusal(pack, facts, view, session, bodyweightOnly)
    if (reason != null) {
        gate.release(session.id)
        return reason
    }
    try {
        write()
    } catch (thrown: Throwable) {
        gate.release(session.id)
        throw thrown
    }
    return null
}
