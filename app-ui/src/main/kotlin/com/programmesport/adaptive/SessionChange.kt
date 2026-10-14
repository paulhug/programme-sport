package com.programmesport.adaptive

import com.programmesport.OnDemandConsultation
import com.programmesport.OnDemandHostState
import com.programmesport.OnDemandLocalFacts
import com.programmesport.Pack
import com.programmesport.Session
import com.programmesport.SessionKind
import com.programmesport.SessionOnDemandBridge

internal const val SESSION_CHANGE_UNSUPPORTED =
    "Le moteur de séance à la demande ne propose pas cette discipline."

/** Un seul type par discipline du moteur. Pas de découpage haut / bas / full body. */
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
) {
    val estimatedMinutes: Int? get() = consultation.proposal.plan?.estimatedMinutes
    val blockers: List<String> get() = consultation.proposal.blockers
    val notices: List<String> get() = consultation.proposal.notices
    val canAccept: Boolean get() = consultation.canAccept()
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
    ): SessionChangeView {
        val request = SessionOnDemandBridge.request(kind, minutes, bodyweightOnly, emptySet(), now)
        return SessionChangeView(
            SessionOnDemandBridge.propose(pack, facts, now, request),
            minutes,
            kind,
        )
    }

    fun accept(view: SessionChangeView, now: Long): SessionChangeView =
        view.copy(consultation = SessionOnDemandBridge.accept(view.consultation, now))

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

internal fun onDemandStartAllowed(session: Session): Boolean =
    session.id.startsWith("on-demand-session-") &&
        session.plan.id.startsWith("on-demand-") &&
        session.finished == null &&
        session.actual.isEmpty() &&
        session.done.isEmpty()
