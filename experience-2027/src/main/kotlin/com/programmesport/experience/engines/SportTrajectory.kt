package com.programmesport.experience.engines

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Suite du contrat candidat (ENGINES-FOR-EXPERIENCE-2027 §2.6), alignée sur ce que le moteur SPORT produit
 * réellement (`Coach.build` → `CoachTrajectory`, rapports de familles) : la **trajectoire** des prochaines
 * séances, les objectifs **en attente** d'un repère et les reprises. Mêmes règles : des causes et des
 * nombres, inconnu absent, les mots du moteur gardés seulement comme ses mots.
 */

/** Priorité de **programmation** : quel besoin passe d'abord. Jamais l'effort physique ([SessionIntensity]) : l'écran ne les fusionne pas. */
@Serializable
enum class SessionPriority { HIGH, MEDIUM, LOW }

/** Effort physique attendu, indicatif. */
@Serializable
enum class SessionIntensity { HARD, MODERATE, EASY }

/** Le créneau peut-il encore bouger ? Jamais une réservation ni un rendez-vous. */
@Serializable
enum class SlotStability {
    /** La prochaine : prête, à vérifier avant de commencer (forme, douleur, matériel). */
    READY,
    /** Dépend de ce qui sera fait d'ici là. */
    PROBABLE,
    /** Une piste lointaine. */
    FORECAST,
}

/** Phase d'un objectif selon son échéance (moteur actuel : `CoachPhase`, mêmes noms). */
@Serializable
enum class GoalPhase { CONTINUOUS, DEVELOPMENT, SPECIFIC, TAPER, FRESHNESS, EVENT_DAY, REVIEW }

/** Un objectif que la séance sert, avec sa priorité et son échéance. */
@Serializable
data class GoalLink(val goalId: String, val priority: SessionPriority? = null, val deadlineDays: Int? = null, val phase: GoalPhase? = null)

/** Où en est la reprise d'un objectif (moteur actuel : `GoalRecovery.stage`). */
@Serializable
enum class RecoveryStage { CONTINUITY, CAUTIOUS, PROGRESSIVE, RENEW_REFERENCES, BUILD_REFERENCE, UNKNOWN }

@Serializable
data class GoalRecoveryState(
    val goalId: String,
    val stage: RecoveryStage,
    val gapDays: Int? = null,
    /** Plafond de dose en % de la référence antérieure ; absent s'il n'y en a pas ou s'il est inconnu. */
    val volumePercent: Int? = null,
    val confirmedExposures: Int? = null,
    val exposuresNeeded: Int? = null,
    val blocksHardWork: Boolean = false,
    /** Les mots du moteur, montrés seulement si l'étape est inconnue. */
    val engineText: String? = null,
)

/** Pourquoi le moteur ne propose rien pour un objectif : un état **normal** d'attente, jamais une erreur. */
@Serializable
enum class BlockerKind { NO_GOAL, DEADLINE_PASSED, REST_CHOSEN, SESSION_LIVE, SPORT_PAUSED, PACE_MISSING, RED_FLAG, RESTRICTION, TEST_TOO_OLD, UNKNOWN }

@Serializable
data class Blocker(
    val kind: BlockerKind,
    /** Les mots du moteur, gardés tels quels : diagnostic, et seule phrase montrée quand la cause est inconnue. */
    val engineText: String? = null,
)

/** Un objectif sans séance proposée et ce qui manque : l'écran dit la marche à suivre. */
@Serializable
data class GoalPending(val goalId: String? = null, val blockers: List<Blocker>)

/** La trajectoire décidée : prochaines séances (révisables), objectifs en attente, reprises, signalements. */
@Serializable
data class TrajectoryDecision(
    val engine: String,
    val engineVersion: String,
    val decidedAt: Long,
    val inputsDigest: String? = null,
    val sessions: List<SessionDecision>,
    val pending: List<GoalPending> = emptyList(),
    val recovery: List<GoalRecoveryState> = emptyList(),
    /** Signalements encore en texte (transitoire, en attendant des causes structurées) : montrés comme les mots du moteur. */
    val engineNotes: List<String> = emptyList(),
    /** Propositions écartées : **diagnostic seulement**, jamais montré comme un échec. */
    val excludedCount: Int = 0,
) {
    companion object {
        private val json = Json { ignoreUnknownKeys = true; explicitNulls = false }
        fun parse(text: String): TrajectoryDecision = json.decodeFromString(serializer(), text)
        fun write(d: TrajectoryDecision): String = json.encodeToString(serializer(), d)
    }
}
