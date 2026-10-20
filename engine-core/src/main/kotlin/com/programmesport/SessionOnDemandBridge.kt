package com.programmesport

/**
 * Raccord hôte de la séance à la demande.
 *
 * Transforme les faits locaux déjà détenus par l'application en [Input] et
 * [SessionOnDemandRequest], puis garde l'état de consultation. Le moteur reste
 * une fonction pure : ce raccord ne persiste rien, n'ajoute aucune activité et
 * ne modifie ni les objectifs ni la séance prévue.
 *
 * L'état ACCEPTED est un fait d'hôte. [SessionOnDemand.accept] ne change pas
 * la proposition d'origine, qui reste PROPOSED tant que l'hôte ne la refuse pas.
 *
 * Le placement du bouton « Changer ma séance », l'affichage des bloqueurs et
 * le rappel « rien à rattraper » restent à la conception de l'Experience.
 */
data class OnDemandLocalFacts(
    val activities: List<Activity> = emptyList(),
    val goals: List<Goal> = emptyList(),
    val programs: List<GoalProgram> = emptyList(),
    val pain: List<Pain> = emptyList(),
    val storedEquipment: List<Equipment> = emptyList(),
    val settings: Settings = Settings(),
    val decisions: List<Decision> = emptyList(),
    val sessions: List<Session> = emptyList(),
    /** Repère de benchmark ouvert, même sémantique que le modèle d'application. */
    val liveBenchmark: Boolean = false,
    /**
     * Bascule du jour, tenue par l'écran et absente du journal.
     * Le modèle d'application ne la met pas dans l'entrée du Coach : l'appelant
     * la fournit ici, sans l'enregistrer.
     */
    val declinedToday: Boolean = false,
    /** Explicit equipment available for this session only; null uses the profile. */
    val sessionEquipmentIds: Set<String>? = null,
    val tests: List<TestResult> = emptyList(),
)

enum class OnDemandHostState { PROPOSED, ACCEPTED, REFUSED }

data class OnDemandConsultation(
    val proposal: SessionOnDemandProposal,
    val hostState: OnDemandHostState,
    /** Point de départ seulement après une acceptation réelle. Jamais une activité. */
    val started: Session? = null,
    /** Intentions du même calcul que la proposition, non persistées par le pont. */
    val intents: Map<String, StepPrescriptions.Intent> = emptyMap(),
) {
    fun canAccept(): Boolean =
        hostState == OnDemandHostState.PROPOSED && proposal.acceptable()
}

object SessionOnDemandBridge {

    /**
     * Même sélection que l'entrée déjà utilisée par l'application :
     * activités observées seulement, objectifs d'entraînement résolus,
     * matériel du catalogue complété par ce qui est enregistré,
     * direct si une séance ou un benchmark est ouvert.
     */
    fun input(pack: Pack, facts: OnDemandLocalFacts): Input = Input(
        activities = facts.activities.filter { ActivityFacts.isTrainingInput(it) },
        goals = GoalPrograms.trainingGoals(facts.programs, facts.goals),
        pain = facts.pain,
        equipment = pack.equipment.map { catalog ->
            (facts.storedEquipment.find { it.id == catalog.id } ?: catalog).let { gear ->
                facts.sessionEquipmentIds?.let { selected ->
                    gear.copy(confirmed = catalog.id in selected)
                } ?: gear
            }
        },
        settings = facts.settings,
        decisions = facts.decisions,
        declined = facts.declinedToday,
        live = facts.sessions.any { it.finished == null } || facts.liveBenchmark,
        sessions = facts.sessions,
    )

    fun request(
        kind: SessionKind,
        minutes: Int?,
        bodyweightOnly: Boolean = false,
        excludedSports: Set<String> = emptySet(),
        at: Long,
        gymSetup: Boolean = false,
        focus: SessionFocus? = null,
        sessionEquipment: Set<String> = emptySet(),
        runKind: RunSessionsOnDemand.Kind? = null,
        multisportKind: MultisportOnDemand.MultisportSessionKind? = null,
    ) = SessionOnDemandRequest(kind = kind, minutes = minutes, bodyweightOnly = bodyweightOnly,
        excludedSports = excludedSports, at = at, gymSetup = gymSetup, focus = focus, sessionEquipment = sessionEquipment, runKind = runKind, multisportKind = multisportKind)

    /** Consulte le moteur. Ne copie pas la proposition dans le journal. */
    fun propose(
        pack: Pack,
        facts: OnDemandLocalFacts,
        now: Long,
        request: SessionOnDemandRequest,
    ): OnDemandConsultation {
        val explained = SessionOnDemand.proposeExplained(pack, input(pack, facts), now, request, facts.tests)
        return OnDemandConsultation(explained.proposal, OnDemandHostState.PROPOSED, intents = explained.intents)
    }

    /**
     * Accepte seulement une proposition encore PROPOSED, sans bloqueur.
     * Le départ de séance retourné a un réalisé vide. Les faits locaux
     * ne sont pas repris en paramètre : ils ne peuvent pas être écrits ici.
     */
    fun accept(consultation: OnDemandConsultation, now: Long): OnDemandConsultation {
        if (!consultation.canAccept()) return consultation
        val started = SessionOnDemand.accept(consultation.proposal, now) ?: return consultation
        return consultation.copy(hostState = OnDemandHostState.ACCEPTED, started = started)
    }

    /** Refuse la consultation. Le moteur ne reçoit aucun journal à mettre à jour. */
    fun refuse(consultation: OnDemandConsultation): OnDemandConsultation {
        if (consultation.hostState != OnDemandHostState.PROPOSED) return consultation
        return consultation.copy(
            proposal = SessionOnDemand.decline(consultation.proposal),
            hostState = OnDemandHostState.REFUSED,
            started = null,
        )
    }
}
