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

/** Décale l'échéance déclarée d'un objectif, en jours civils de 24 h. */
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
     * Horizon du planning daté. Hors 1..31, le planning de [SportPlanner] n'est
     * pas appelé : seule la trajectoire conditionnelle est produite.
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
)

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
)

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
