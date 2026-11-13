package com.programmesport

import kotlinx.serialization.Serializable

/**
 * Contrat du simulateur « Et si… ? » (Experience 2027, lot P6).
 *
 * Les types décrivent une lecture de planification. Ils ne portent ni VO2max,
 * ni FTP, ni chrono futur, ni gain de forme. Une échéance déplacée est une
 * date déclarée, pas un résultat de course.
 */

/** Instantané lu, jamais écrit. Les listes sont celles de l'appelant : le moteur n'y touche pas. */
data class UserTrajectoryFacts(
    val input: Input,
    val tests: List<TestResult> = emptyList(),
    val engagements: List<SportEngagement> = emptyList(),
    val declaredRides: List<BikeReferences.DeclaredRide> = emptyList(),
    val withoutEquipment: Boolean = false,
    /** Canonical planned activities constrain the calendar, never the realized training input. */
    val plannedActivities: List<Activity> = emptyList(),
)

/**
 * Modification hypothétique. Chaque hypothèse a un identifiant stable, choisi
 * par l'appelant, pour que le Fil du temps et les cartes d'action s'y réfèrent.
 */
sealed interface TrajectoryHypothesis {
    val id: String
    val label: String
}

/** Hypothèse vide : la trajectoire recalculée doit égaler la trajectoire actuelle. */
data class UnchangedHypothesis(
    override val id: String = "inchangee",
    override val label: String = "Hypothèse vide",
) : TrajectoryHypothesis

/** Suspend un engagement sur la copie. Le journal n'est pas modifié. */
data class SuspendEngagementHypothesis(
    override val id: String,
    override val label: String,
    val engagementId: String,
) : TrajectoryHypothesis

/** Décale l'échéance déclarée, en jours civils du fuseau de planification. */
data class ShiftDeadlineHypothesis(
    override val id: String,
    override val label: String,
    val goalId: String,
    val deltaDays: Long,
) : TrajectoryHypothesis

/** Remplace l'échéance déclarée. Une date passée reste une date passée, sans résultat déduit. */
data class SetDeadlineHypothesis(
    override val id: String,
    override val label: String,
    val goalId: String,
    val deadline: Long?,
) : TrajectoryHypothesis

/**
 * Restriction temporaire ajoutée sur la copie (douleur ou indisponibilité déclarée).
 * [durationDays] est lu avec la règle déjà présente : active tant que `until > instant`.
 * Aucune intensité n'est inventée si [intensity] est null.
 */
data class TemporaryRestrictionHypothesis(
    override val id: String,
    override val label: String,
    val zone: String,
    val side: String,
    val rules: Set<String>,
    val durationDays: Int,
    val redFlag: Boolean = false,
    val intensity: Int? = null,
) : TrajectoryHypothesis

/**
 * Remplace les budgets hebdomadaires déclarés. null ou carte vide : aucun budget.
 * La validation est celle de [WeeklyBudgets] (10 à 180 min, jours 1 à 7).
 * Un jour absent reste inconnu, jamais indisponible.
 */
data class ReplaceWeeklyMinutesHypothesis(
    override val id: String,
    override val label: String,
    val minutesByDay: Map<Int, Int>?,
) : TrajectoryHypothesis

/** Budget indicatif d'une séance, dans la plage déjà admise par [CoachPreferences] (5 à 360). */
data class SessionBudgetHypothesis(
    override val id: String,
    override val label: String,
    val coachMaxMinutes: Int,
) : TrajectoryHypothesis

/** Qualité préférée pour la prochaine séance compatible. Expire selon les règles déjà écrites. */
data class PreferredQualityHypothesis(
    override val id: String,
    override val label: String,
    val qualityId: String,
) : TrajectoryHypothesis

/** Objectifs suivis. null n'est pas représenté ici : une carte vide signifie aucun objectif suivi. */
data class FocusGoalsHypothesis(
    override val id: String,
    override val label: String,
    val goalIds: Set<String>,
) : TrajectoryHypothesis

/** Priorité déclarée, dans l'échelle déjà utilisée (0,5 à 1,5). */
data class DeclaredPriorityHypothesis(
    override val id: String,
    override val label: String,
    val goalId: String,
    val priority: Double,
) : TrajectoryHypothesis

/**
 * Discipline de la séance complémentaire datée pour un objectif.
 * N'altère pas la trajectoire conditionnelle de [Coach.build] : seul
 * [SportPlanner.plan] reçoit le [SessionKind], via son paramètre déjà prévu.
 */
data class ComplementaryDisciplineHypothesis(
    override val id: String,
    override val label: String,
    val goalId: String,
    val kind: SessionKind,
) : TrajectoryHypothesis

/**
 * Ajoute un engagement récurrent sur la copie (natation, club).
 * Ce n'est pas une activité, ni une amélioration physiologique.
 */
data class AddRecurringEngagementHypothesis(
    override val id: String,
    override val label: String,
    val engagement: SportEngagement,
) : TrajectoryHypothesis

/** Marque une discipline indisponible (`availability` ≠ « active »), comme les moteurs le lisent déjà. */
data class PauseDisciplineHypothesis(
    override val id: String,
    override val label: String,
    val sportId: String,
) : TrajectoryHypothesis

/**
 * Semaine de voyage : sur la copie, les cours de l'intervalle sont annulés et
 * les fenêtres horaires sont occupées par une indisponibilité hypothétique.
 * Cette indisponibilité n'est pas une activité, ni une séance d'entraînement.
 */
data class TravelWeekHypothesis(
    override val id: String,
    override val label: String,
    val startAt: Long,
    val days: Int,
) : TrajectoryHypothesis

/**
 * Retire les dernières propositions de l'horizon conditionnel déjà classé par
 * [Coach.build]. Ce n'est pas un calendrier de semaine : les propositions
 * retirées ne reçoivent pas de date.
 */
data class FewerConditionalProposalsHypothesis(
    override val id: String,
    override val label: String,
    val drop: Int,
) : TrajectoryHypothesis

/**
 * Change le fuseau déclaré des réglages, sur la copie seulement.
 * Le fuseau de chaque engagement reste le sien : un cours du lundi soir n'est pas redaté.
 */
data class DeclareZoneHypothesis(
    override val id: String,
    override val label: String,
    val timeZoneId: String,
) : TrajectoryHypothesis

/** Contexte sans matériel, drapeau déjà lu par [Coach.build]. */
data class WithoutEquipmentHypothesis(
    override val id: String,
    override val label: String,
) : TrajectoryHypothesis

/** Plusieurs modifications appliquées dans l'ordre sur la même copie. */
data class BundleHypothesis(
    override val id: String,
    override val label: String,
    val parts: List<TrajectoryHypothesis>,
) : TrajectoryHypothesis

data class SimulationRequest(
    val facts: UserTrajectoryFacts,
    val hypotheses: List<TrajectoryHypothesis> = emptyList(),
    /** Instant injecté. Le moteur ne lit pas l'horloge système. */
    val now: Long,
    /**
     * Horizon du planning daté. De 1 à 31 jours, [SportPlanner] place aussi les
     * séances complémentaires. De 32 à 1096 jours, seules les occurrences
     * déclarées sont lues. Au-delà, rien n'est projeté.
     */
    val horizonDays: Int = 7,
)

enum class CalendarReading {
    /** Des engagements ont été lus. Les occurrences sont celles du planning. */
    DATED_COMMITMENTS,
    /** Aucun engagement : créneaux estimés depuis les fenêtres et les budgets déclarés. */
    ESTIMATED_FROM_WINDOWS,
    /** Pas d'horizon daté exploitable. Les séances du Coach restent conditionnelles. */
    NOT_A_CALENDAR,
    /**
     * Occurrences des engagements déclarés, au-delà de 31 jours.
     * Aucune séance complémentaire n'est calculée.
     */
    COMMITMENTS_ONLY,
    ;

    /**
     * Phrase stable pour [FutureArm.calendarFr](le contrat de Claude).
     * Un bras refusé n'utilise pas cette phrase : voir [SimulationArm.calendarPhraseFr].
     */
    val phraseFr: String
        get() = when (this) {
            DATED_COMMITMENTS -> "Engagements datés"
            ESTIMATED_FROM_WINDOWS -> "Estimé depuis les fenêtres déclarées"
            NOT_A_CALENDAR -> "Non calendaire : propositions sans date"
            COMMITMENTS_ONLY -> "Engagements datés au-delà de 31 jours, sans séance complémentaire"
        }
}

enum class GoalOutlook {
    COVERED,
    NOT_COVERED_NOW,
    INCOMPLETE,
    /** Échéance passée : l'objectif est conservé, aucun résultat n'est déduit. */
    DEADLINE_TO_REVIEW,
    UNKNOWN,
}

data class SimulatedWeek(
    /** Lundi ISO, dans le fuseau de planification. */
    val weekStart: String,
    val committedSessions: Int,
    val committedMinutes: Int,
    val proposedSessions: Int,
    val proposedMinutes: Int,
    val cancelledSessions: Int,
)

data class SimulatedGoal(
    val goalId: String,
    val name: String,
    val outlook: GoalOutlook,
    val phase: String?,
    val phaseLabel: String?,
    val daysToDeadline: Long?,
    val coverage: String?,
    val compatiblePlans: Int?,
    val blockers: List<String>,
)

data class SimulatedConstraint(
    val code: String,
    /** true : la contrainte est respectée par le plan produit. false : elle est active et non tenue, ou elle bloque. null : donnée insuffisante. */
    val respected: Boolean?,
    val text: String,
    val source: String,
)

data class SimulationProvenance(
    val coach: String = "Coach.build",
    val periodization: String = "CoachPeriodization.review, appelé par Coach.build",
    val budgets: String = "WeeklyBudgets.availability, StructuredAvailability.filterByToday, SportPlanner.plan",
    val planner: String = "SportPlanner.plan",
) {
    /** Une ligne pour `FutureArm.provenanceFr`. Les notes du bras n'y sont pas mêlées. */
    val lineFr: String
        get() = listOf(coach, periodization, budgets, planner).joinToString(" · ")
}

data class SimulationArm(
    val hypothesisId: String,
    val label: String,
    val accepted: Boolean,
    val refusal: String?,
    val trajectory: CoachTrajectory?,
    val planning: SportPlanner.Plan?,
    val calendar: CalendarReading,
    val calendarReason: String,
    val weeks: List<SimulatedWeek>,
    val conditionalSessionCount: Int,
    val conditionalMinutes: Int,
    val horizonCommittedSessions: Int,
    val horizonCommittedMinutes: Int,
    val horizonProposedSessions: Int,
    val horizonProposedMinutes: Int,
    val cancelledTrainingSessions: Int,
    val unavailabilityBlocks: Int,
    /** Somme des minutes hebdomadaires déclarées. null si aucun budget valide. Ce n'est pas un volume réalisé. */
    val declaredMinutesSum: Int?,
    val goals: List<SimulatedGoal>,
    val constraints: List<SimulatedConstraint>,
    /**
     * Second instant de planification, uniquement pour une restriction à durée
     * déclarée : l'historique est le même, la restriction est échue. Pas une
     * progression physiologique.
     */
    val afterRestriction: SimulationArm?,
    val notes: List<String>,
    val provenance: SimulationProvenance = SimulationProvenance(),
    /** Engagements, occurrences, indisponibilités, propositions sans date, zones inconnues, échéances. */
    val horizonReading: LongHorizonReading = LongHorizonReading.empty,
    /** Exact declared day distribution already validated by WeeklyBudgets, never observed training. */
    val declaredMinutesByDay: Map<Int, Int>? = null,
) {
    /**
     * Phrase à recopier dans `FutureArm.calendarFr`.
     * Un refus ne reprend pas « non calendaire » : aucun calendrier n'a été calculé.
     */
    val calendarPhraseFr: String
        get() = if (accepted) calendar.phraseFr else "Hypothèse refusée : aucun calendrier calculé."

    /**
     * Phrase à recopier dans `FutureArm.refusedFr`.
     * Null tant que le bras est calculé. Un écart partiel n'est pas un refus.
     */
    val refusedFr: String?
        get() = if (accepted) null else refusal

    /**
     * Écart de calendrier qui laisse une trajectoire partielle (propositions sans date,
     * ou engagements au-delà de 31 jours). Ne pas le copier dans `FutureArm.refusedFr` :
     * le contrat de Claude ne dessine alors aucune trajectoire.
     */
    val calendarGapFr: String?
        get() = when {
            !accepted -> null
            calendar == CalendarReading.NOT_A_CALENDAR || calendar == CalendarReading.COMMITMENTS_ONLY -> calendarReason
            else -> null
        }

    /**
     * Paires (nom affiché, minutes) des propositions de [Coach.build], dans l'ordre du classement.
     * Les doublons de nom sont conservés. Aucune date n'est associée.
     */
    fun conditionalPairs(): List<Pair<String, Int>> =
        trajectory?.sessions.orEmpty().map { it.plan.name to it.estimatedMinutes }

    /**
     * Paires (nom d'objectif, statut) pour `FutureArm.goalsFr`.
     * Le statut du Coach est recopié tel quel. S'il manque, la phrase dit l'absence :
     * ce n'est pas une paraphrase de [GoalOutlook].
     */
    fun goalsFr(): List<Pair<String, String>> = goals.map { goal ->
        goal.name to (goal.coverage ?: COVERAGE_ABSENT_FR)
    }

    companion object {
        const val COVERAGE_ABSENT_FR = "Couverture absente du calcul Coach.build."
    }
}

enum class PlanSubject { CONDITIONAL_SESSION, COMMITTED_OCCURRENCE, COMPLEMENTARY_PROPOSAL, UNAVAILABILITY }

enum class PlanDeltaKind { ADDED, REMOVED, MOVED, CANCELLED, REORDERED, MINUTES, DISCIPLINE }

data class PlanDelta(
    val subject: PlanSubject,
    val kind: PlanDeltaKind,
    val id: String,
    val before: String?,
    val after: String?,
    val source: String,
    val explanation: String,
)

data class GoalDelta(
    val goalId: String,
    val name: String,
    val outlookBefore: GoalOutlook,
    val outlookAfter: GoalOutlook,
    val phaseBefore: String?,
    val phaseAfter: String?,
    val daysBefore: Long?,
    val daysAfter: Long?,
    val coverageBefore: String?,
    val coverageAfter: String?,
    val source: String,
)

data class ConstraintDelta(
    val code: String,
    val respectedBefore: Boolean?,
    val respectedAfter: Boolean?,
    val textBefore: String?,
    val textAfter: String?,
    val source: String,
)

data class WeekDelta(
    val weekStart: String,
    val committedSessionsBefore: Int,
    val committedSessionsAfter: Int,
    val committedMinutesBefore: Int,
    val committedMinutesAfter: Int,
    val proposedSessionsBefore: Int,
    val proposedSessionsAfter: Int,
    val proposedMinutesBefore: Int,
    val proposedMinutesAfter: Int,
)

data class ArbitrationDelta(
    val firstGoalId: String,
    val secondGoalId: String,
    val kindBefore: String?,
    val kindAfter: String?,
    val leaderBefore: String?,
    val leaderAfter: String?,
    val reasonBefore: String?,
    val reasonAfter: String?,
    val source: String,
)

data class TrajectoryComparison(
    val beforeId: String,
    val afterId: String,
    val refused: String?,
    val deltas: List<PlanDelta>,
    val goals: List<GoalDelta>,
    val constraints: List<ConstraintDelta>,
    val weeks: List<WeekDelta>,
    val arbitrations: List<ArbitrationDelta>,
    val conditionalSessionsBefore: Int,
    val conditionalSessionsAfter: Int,
    val conditionalMinutesBefore: Int,
    val conditionalMinutesAfter: Int,
    val committedSessionsBefore: Int,
    val committedSessionsAfter: Int,
    val committedMinutesBefore: Int,
    val committedMinutesAfter: Int,
    val proposedSessionsBefore: Int,
    val proposedSessionsAfter: Int,
    val proposedMinutesBefore: Int,
    val proposedMinutesAfter: Int,
    val declaredMinutesBefore: Int?,
    val declaredMinutesAfter: Int?,
)

/**
 * Brouillon explicite pour une future carte d'action (lot P4).
 * [persisted] est toujours faux : ce module n'écrit rien.
 */
data class TrajectoryActionDraft(
    val hypothesisId: String,
    val state: String,
    val persisted: Boolean,
    val summary: String,
)

data class SimulationReport(
    val now: Long,
    val zoneId: String,
    val horizonDays: Int,
    val baseline: SimulationArm,
    val arms: List<SimulationArm>,
    val comparisons: List<TrajectoryComparison>,
    val drafts: List<TrajectoryActionDraft>,
    val limits: List<String>,
    /** Baseline vers chaque hypothèse. Codes structurés, pas seulement des phrases. */
    val causes: List<CausalComparison> = emptyList(),
)

@Serializable
data class TrajectorySimulationDigest(
    val now: Long,
    val zoneId: String,
    val horizonDays: Int,
    val baseline: ArmDigest,
    val arms: List<ArmDigest>,
    val comparisons: List<ComparisonDigest>,
    val drafts: List<DraftDigest>,
    val limits: List<String>,
    val causes: List<CauseDigest> = emptyList(),
)

@Serializable
data class CauseDigest(
    val beforeId: String,
    val afterId: String,
    val declared: List<String>,
    val effects: List<String>,
    val unchanged: List<String>,
)

@Serializable
data class ArmDigest(
    val hypothesisId: String,
    val label: String,
    val accepted: Boolean,
    val refusal: String?,
    val calendar: String,
    val calendarReason: String,
    val conditionalSessionCount: Int,
    val conditionalMinutes: Int,
    val horizonCommittedSessions: Int,
    val horizonCommittedMinutes: Int,
    val horizonProposedSessions: Int,
    val horizonProposedMinutes: Int,
    val cancelledTrainingSessions: Int,
    val unavailabilityBlocks: Int,
    val declaredMinutesSum: Int?,
    val goals: List<GoalDigest>,
    val constraints: List<ConstraintDigest>,
    val notes: List<String>,
    val afterRestriction: ArmDigest? = null,
)

@Serializable
data class GoalDigest(
    val goalId: String,
    val name: String,
    val outlook: String,
    val phase: String?,
    val daysToDeadline: Long?,
    val coverage: String?,
    val blockers: List<String>,
)

@Serializable
data class ConstraintDigest(val code: String, val respected: Boolean?, val text: String, val source: String)

@Serializable
data class ComparisonDigest(
    val beforeId: String,
    val afterId: String,
    val refused: String?,
    val explanations: List<String>,
    val conditionalSessionsBefore: Int,
    val conditionalSessionsAfter: Int,
    val conditionalMinutesBefore: Int,
    val conditionalMinutesAfter: Int,
    val committedSessionsBefore: Int,
    val committedSessionsAfter: Int,
    val committedMinutesBefore: Int,
    val committedMinutesAfter: Int,
    val proposedMinutesBefore: Int,
    val proposedMinutesAfter: Int,
    val declaredMinutesBefore: Int?,
    val declaredMinutesAfter: Int?,
)

@Serializable
data class DraftDigest(val hypothesisId: String, val state: String, val persisted: Boolean, val summary: String)

/**
 * Nature de ce que le Fil peut recevoir. Une proposition conditionnelle n'a pas de jour.
 * `FutureArm.dated` ne reprend que les durées d'entraînement déjà datées.
 * Le reste (échéance, restriction, indisponibilité, budget, horizon) reste ici.
 */
enum class FilItemKind {
    DATED_ENGAGEMENT,
    DATED_COMPLEMENTARY,
    CONDITIONAL_PROPOSAL,
    GOAL_DATE,
    TEMPORARY_RESTRICTION,
    UNAVAILABILITY,
    AVAILABILITY,
    UNKNOWN_HORIZON,
}

/**
 * Les catégories ne se mélangent pas. Une valeur porte exactement un de ces statuts.
 */
enum class ValueStanding {
    /** Conséquence directe d'une donnée déclarée (engagement, échéance, budget, restriction). */
    DECLARED_CONSEQUENCE,
    /** Résultat exact de Coach.build, CoachPeriodization ou SportPlanner. */
    EXACT_CALCULATION,
    /** Proposition de Coach.build, sans date. */
    CONDITIONAL_PROPOSAL,
    /** Créneau estimé depuis des fenêtres ou des budgets, pas un engagement tenu. */
    ESTIMATE,
    /** La donnée nécessaire n'est pas là. */
    MISSING,
    /** Le calcul demandé n'a pas de résultat honnête. */
    NOT_CALCULABLE,
}

data class FilItem(
    val id: String,
    val kind: FilItemKind,
    val standing: ValueStanding,
    /** Null : aucune date civile. Ne jamais remplir ce champ pour une proposition du Coach. */
    val day: java.time.LocalDate?,
    val sport: String?,
    val labelFr: String,
    /** Null si la valeur n'est pas une durée. Une fourchette inventée est interdite : low = high quand le chiffre est ponctuel. */
    val low: Double?,
    val high: Double?,
    val unit: String?,
    val methodFr: String,
    val limitsFr: String,
    val origin: String,
    /**
     * Vrai seulement pour une durée d'entraînement déjà datée (engagement non annulé,
     * ou séance complémentaire). Ces items sont la source de `FutureArm.dated`.
     * Une échéance, une restriction, une indisponibilité ou une annulation reste hors de cette liste.
     */
    val ghostOnFil: Boolean,
    /** Instant déjà calculé par SportPlanner. Null si l'item n'a pas d'instant. */
    val at: Long? = null,
    /** Identifiant d'engagement, pour un `PlannedRef`. Null sinon. */
    val engagementId: String? = null,
    /** Identifiant de plan, pour un `ProposalRef` ou pour distinguer deux propositions de même nom. */
    val planId: String? = null,
)

data class SimulationTimeline(
    val hypothesisId: String,
    val zoneId: String,
    val items: List<FilItem>,
)

data class DifferenceStatement(
    val beforeId: String,
    val afterId: String,
    val standing: ValueStanding,
    val topic: String,
    val text: String,
    val origin: String,
)

data class ExposureChange(
    val qualityId: String,
    val conditionalBefore: Int,
    val conditionalAfter: Int,
    val standing: ValueStanding,
    val text: String,
)

data class AvailabilityReading(
    val engagementsUnchanged: Boolean,
    val unchangedEngagementIds: List<String>,
    val incompatibleSlots: List<String>,
    val presentableConditionalPlanIds: List<String>,
    val exposures: List<ExposureChange>,
    val preferenceFr: String?,
    val statements: List<DifferenceStatement>,
)

data class DisciplineAdditionReading(
    val addedEngagementId: String,
    val committedMinutesBefore: Int,
    val committedMinutesAfter: Int,
    val proposedMinutesBefore: Int,
    val proposedMinutesAfter: Int,
    val conflicts: List<String>,
    val statements: List<DifferenceStatement>,
)

data class DeadlineReading(
    val goalId: String,
    val phaseBefore: String?,
    val phaseAfter: String?,
    val daysBefore: Long?,
    val daysAfter: Long?,
    val statements: List<DifferenceStatement>,
)

data class RestrictionReading(
    val removedConditionalPlanIds: List<String>,
    val remainingConditionalPlanIds: List<String>,
    val respected: Boolean?,
    val notCalculable: List<String>,
    val statements: List<DifferenceStatement>,
)

data class CompetitionReading(
    val goalIds: List<String>,
    val arbitrations: List<String>,
    val blockers: List<String>,
    val statements: List<DifferenceStatement>,
)

/**
 * Brouillon de carte d'action. [persisted] est toujours faux.
 * Si [factsFingerprint] ne correspond plus, l'adoption future doit recalculer.
 */
enum class FactSource {
    INSTANT,
    HORIZON,
    SETTINGS,
    GOALS,
    PAIN,
    ENGAGEMENTS,
    ACTIVITIES,
    /** Texte libre du journal. Le simulateur ne le lit pas pour calculer une trajectoire. */
    ACTIVITY_NOTES,
    TESTS,
    EQUIPMENT,
    DECISIONS,
    DECLARED_RIDES,
    WITHOUT_EQUIPMENT,
}

data class SourceDependency(
    val source: FactSource,
    val fingerprint: String,
    /** Faux : une modification est distinguée, elle n'explique pas l'écart, et elle n'autorise pas l'ancien résultat. */
    val readByEngine: Boolean,
)

data class TrajectoryAdoptionCard(
    val hypothesisId: String,
    val changedParameters: List<String>,
    val originState: String,
    val recalculatedState: String,
    val proposedDifferences: List<String>,
    val preconditions: List<String>,
    val factsFingerprint: String,
    val persisted: Boolean,
    val sources: List<SourceDependency> = emptyList(),
    val refusalReason: String? = null,
)

data class AdoptionVerification(
    val matches: Boolean,
    val reason: String,
    val changedSources: List<FactSource> = emptyList(),
    val relevantChanges: List<FactSource> = emptyList(),
    val irrelevantChanges: List<FactSource> = emptyList(),
)
