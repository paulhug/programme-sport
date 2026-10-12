package com.programmesport.experience.engines

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Contrat **candidat** entre les moteurs SPORT (programmation, prescription, progression — futur apport
 * Mistral) et l'Experience (ENGINES-FOR-EXPERIENCE-2027). Il ne décide rien : il dit ce qu'un moteur doit
 * exposer pour que l'Experience **explique** chaque décision — la dose, d'où elle vient, sur quels faits,
 * avec quelle confiance, ce qui la changerait et ce qu'il faudra noter après la séance.
 *
 * Règles : des **causes structurées et des nombres**, jamais seulement une phrase (l'Experience écrit le
 * français, dans le même ton partout) ; une valeur inconnue est **absente**, jamais zéro ; chaque décision
 * est datée, versionnée et rattachée aux faits qui l'appuient. À adopter, adapter ou remplacer par le
 * propriétaire du moteur ; l'Experience s'y branche par un adaptateur.
 */
@Serializable
enum class DecisionCause {
    /** Progression prévue par le bloc : la dose monte. */
    PROGRESSION,
    /** Dose gardée (cible d'effort pas encore atteinte, consolidation). */
    HOLD,
    /** Dose baissée après un effort plus dur que prévu ou une performance en recul. */
    REDUCTION,
    /** Reprise après une interruption : une fraction de la dose antérieure, par étapes. */
    RETURN_AFTER_GAP,
    /** Retour à la dose de référence après une reprise réussie. */
    RESTORE,
    /** Semaine allégée prévue. */
    DELOAD,
    /** Forme du jour basse (sommeil, fatigue déclarée…) : la décision le dit, sans diagnostic. */
    READINESS_LOW,
    /** Protection d'une zone douloureuse déclarée. */
    PAIN_PROTECTION,
    /** Matériel disponible. */
    EQUIPMENT,
    /** Temps disponible. */
    TIME_AVAILABLE,
    /** Priorité d'un objectif. */
    GOAL_PRIORITY,
    /** Un test est dû. */
    TEST_DUE,
    /** Première exposition : une dose d'étalonnage. */
    CALIBRATION,
    /** Exercice remplacé. */
    SUBSTITUTION,
    /** Le moteur n'a pas dit pourquoi : l'Experience le dit telle quelle. */
    UNKNOWN,
}

@Serializable
enum class EvidenceKind { ACTIVITY, SET, TEST, HEALTH_DAY, GOAL, PAIN_REPORT, NOTE,
    /** Un fait du journal dont le moteur ne dit pas la nature (moteur actuel : identifiants seuls). */
    UNSPECIFIED }

/** Un fait qui appuie une décision (identifiant dans le journal) ; jamais une valeur recopiée sans sa source. */
@Serializable
data class EvidenceRef(val kind: EvidenceKind, val id: String, val at: Long? = null)

/** Une dose : chaque champ inconnu est absent. */
@Serializable
data class Dose(
    val sets: Int,
    val reps: Int? = null,
    val seconds: Int? = null,
    val distanceM: Double? = null,
    /** Charge totale (barre comprise) en kg ; absente pour le poids du corps. */
    val loadKg: Double? = null,
    val perSide: Boolean = false,
    val restSeconds: Int? = null,
    /** Répétitions en réserve visées (fourchette). */
    val rirLow: Int? = null,
    val rirHigh: Int? = null,
)

@Serializable
enum class StopKind { PAIN, TECHNIQUE_LOSS, RIR_BELOW, SPEED_LOSS }

/** Quand arrêter une série ou l'exercice (la consigne de sécurité du moteur, en données). */
@Serializable
data class StopRule(val kind: StopKind, val threshold: Int? = null)

/** La décision d'un moteur pour un exercice de la séance. */
@Serializable
data class DoseDecision(
    val stepId: String,
    val exerciseId: String,
    /** La référence (dernière fois, ou dose antérieure à une interruption), datée ; absente à la première fois. */
    val baseline: Dose? = null,
    val baselineAt: Long? = null,
    val target: Dose,
    val cause: DecisionCause,
    /** Fraction de la référence visée (reprise), en %. */
    val percent: Int? = null,
    /** Étape d'une progression ou d'une reprise : 2 sur 3. */
    val step: Int? = null,
    val steps: Int? = null,
    /** Jours d'interruption pris en compte. */
    val gapDays: Int? = null,
    /** Exercice remplacé (SUBSTITUTION). */
    val replaces: String? = null,
    val evidence: List<EvidenceRef> = emptyList(),
    val stopRules: List<StopRule> = emptyList(),
)

@Serializable
enum class BlockPhase { CALIBRATION, ACCUMULATION, INTENSIFICATION, DELOAD, TEST, RETURN, MAINTENANCE }

/** Où en est un exercice ou une qualité dans sa progression. */
@Serializable
data class ProgressionState(
    /** Identifiant d'exercice ou de qualité. */
    val subject: String,
    val phase: BlockPhase,
    val week: Int? = null,
    val weeks: Int? = null,
    /** Date depuis laquelle la performance stagne, si le moteur le détecte (avec ses faits). */
    val plateauSince: Long? = null,
    val plateauEvidence: List<EvidenceRef> = emptyList(),
)

@Serializable
enum class FeedbackKind { RIR_PER_SET, SESSION_EFFORT, PAIN, TECHNIQUE, TIME_ACTUALLY_AVAILABLE }

/** Ce que le moteur a besoin de savoir après la séance — l'Experience ne demande que cela. */
@Serializable
data class FeedbackRequest(val kind: FeedbackKind, val stepId: String? = null, val required: Boolean = false)

@Serializable
enum class TriggerKind { RIR_BELOW, PAIN_REPORTED, SESSION_MISSED, TECHNIQUE_LOST, TEST_RESULT }

/** Ce qui changerait la décision : « si la réserve tombe sous 1, la charge baisse ». */
@Serializable
data class ChangeTrigger(val kind: TriggerKind, val stepId: String? = null, val threshold: Int? = null, val effect: DecisionCause)

@Serializable
enum class ConfidenceLevel { LOW, MEDIUM, HIGH }

/** La décision d'un moteur pour une séance prévue. */
@Serializable
data class SessionDecision(
    val planId: String,
    val engine: String,
    val engineVersion: String,
    val decidedAt: Long,
    /** Empreinte des données d'entrée : si elle ne correspond plus, la décision est périmée et l'écran le dit. */
    val inputsDigest: String? = null,
    val confidence: ConfidenceLevel? = null,
    /** Ce qui limite la confiance (peu de séances, interruption…). */
    val confidenceLimitedBy: List<DecisionCause> = emptyList(),
    val doses: List<DoseDecision>,
    val progression: List<ProgressionState> = emptyList(),
    val feedback: List<FeedbackRequest> = emptyList(),
    val wouldChange: List<ChangeTrigger> = emptyList(),
    /** Priorité de **programmation** (jamais l'effort), effort attendu, stabilité du créneau (jamais un rendez-vous) : voir SportTrajectory. */
    val priority: SessionPriority? = null,
    val intensity: SessionIntensity? = null,
    val stability: SlotStability? = null,
    /** Séance de repères : elle mesure, elle ne prouve aucune capacité actuelle. */
    val calibration: Boolean = false,
    val estimatedMinutes: Int? = null,
    val goals: List<GoalLink> = emptyList(),
) {
    companion object {
        private val json = Json { ignoreUnknownKeys = true; explicitNulls = false }
        fun parse(text: String): SessionDecision = json.decodeFromString(serializer(), text)
        fun write(d: SessionDecision): String = json.encodeToString(serializer(), d)
    }
}
