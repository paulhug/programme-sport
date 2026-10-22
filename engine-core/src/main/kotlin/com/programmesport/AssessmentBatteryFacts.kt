package com.programmesport

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Faits typés d'une batterie d'évaluation. Les phrases historiques restent dans
 * [BatteryCause.engineText]. Un code [BatteryCauseCode.UNKNOWN] n'est pas une
 * interprétation : la phrase est conservée telle quelle.
 */
enum class BatteryCauseCode {
    SESSION_OPEN,
    DISCIPLINE_PAUSED,
    RUN_REFERENCE_MISSING,
    EASY_PACE_MISSING,
    EASY_MARKER_MISSING,
    ACTIVE_PAIN,
    ACTIVE_RESTRICTION,
    RED_FLAG,
    EQUIPMENT_UNCONFIRMED,
    FAMILY_SPACING,
    QUALITY_RECOVERY,
    FATIGUE_OR_SPACING,
    DEADLINE_FRESHNESS,
    MAXIMALS_TOO_CLOSE,
    NO_GUIDANCE,
    EXERCISE_SHEET_MISSING,
    TECHNICAL_SHEET_MISSING,
    SPECIFIC_REFERENCE_MISSING,
    VERIFICATION_FAILED,
    UNKNOWN_PROTOCOL,
    UNKNOWN,
}

enum class TrialStanding {
    NOT_PERFORMED,
    DELETED,
    INVALIDATED,
    RECORDED,
}

enum class PreviousStanding {
    ABSENT,
    DELETED,
    INVALIDATED,
    COMPARABLE,
}

enum class ComparisonDirection {
    HIGHER_IS_BETTER,
    LOWER_IS_BETTER,
    UNKNOWN,
}

enum class PaceSource {
    DECLARED_EASY_PACE,
    NONE,
}

enum class RunReferenceKind {
    ABSENT,
    STALE,
    SHORT,
    UNUSABLE,
}

enum class MarkerGap {
    NO_GUIDANCE,
    NO_EXPOSURE,
    NOT_BODYWEIGHT,
    OUTSIDE_WINDOW,
    CONTEXT,
    WORK_REFERENCE,
    DOSE_UNKNOWN,
}

enum class WorkReferenceIssueCode {
    PRESCRIPTION_ABSENT,
    PRESCRIPTION_TARGET_ABSENT,
    CONTEXT,
    LOAD_OR_PRESCRIPTION,
    SETS_INCOMPLETE,
    TECHNIQUE,
    REST_LONGER,
    DOSE_INCOMPLETE,
    RIR_MISSING,
    MARGIN_SHORT,
    EFFORT,
}

data class WorkReferenceIssue(
    val code: WorkReferenceIssueCode,
    val message: String,
    val margin: Int? = null,
)

data class BatteryCause(
    val code: BatteryCauseCode,
    /** Phrase historique, inchangée. Vide seulement si le moteur n'en a pas produit. */
    val engineText: String,
    val facts: BatteryCauseFacts = BatteryCauseFacts(),
)

data class BatteryCauseFacts(
    val itemId: String? = null,
    val protocolId: String? = null,
    val disciplineId: String? = null,
    val availability: String? = null,
    val openSessionIds: List<String> = emptyList(),
    val minimumDistanceM: Double? = null,
    val observedDistanceM: Double? = null,
    val referenceAt: Long? = null,
    val referenceWindowMs: Long? = null,
    val referenceAgeMs: Long? = null,
    val runReferenceKind: RunReferenceKind? = null,
    val markerGap: MarkerGap? = null,
    val markerAt: Long? = null,
    val markerAgeMs: Long? = null,
    val markerWindowMs: Long? = null,
    val workIssues: List<WorkReferenceIssueCode> = emptyList(),
    val painIds: List<String> = emptyList(),
    val painZone: String? = null,
    val painSide: String? = null,
    val restrictionRule: String? = null,
    val equipmentIds: List<String> = emptyList(),
    val family: String? = null,
    val spacingDays: Int? = null,
    val previousAttemptAt: Long? = null,
    val previousProtocolId: String? = null,
    val previousProtocolIds: List<String> = emptyList(),
    val previousItemId: String? = null,
    val eligibleAt: Long? = null,
    val timeZoneId: String? = null,
    val minimumRestMinutes: Int? = null,
    val declaredRestMinutes: Int? = null,
    val elapsedMs: Long? = null,
    val qualityId: String? = null,
    val qualityIds: List<String> = emptyList(),
    val recoveryHours: Double? = null,
    val fatigue: Double? = null,
    val hardAt: Long? = null,
    val deadlineAt: Long? = null,
    val goalIds: List<String> = emptyList(),
    val exceptionType: String? = null,
    val easyPaceSecPerKm: Int? = null,
)

data class MarkerReading(
    val retained: ExerciseExposure?,
    val examined: ExerciseExposure?,
    val ageMs: Long?,
    val windowMs: Long,
    val gap: MarkerGap?,
    val issues: List<WorkReferenceIssue>,
    val repsKnown: Boolean?,
    val secondsKnown: Boolean?,
)

data class RunReferenceMiss(
    val kind: RunReferenceKind,
    val minimumDistanceM: Double,
    val windowMs: Long,
    val observedDistanceM: Double?,
    val observedAt: Long?,
    val ageMs: Long?,
)

data class TrialLoad(
    val kind: LoadKind?,
    /** Charge ajoutée. Null pour le poids du corps et lorsqu'elle est inconnue : jamais 0 inventé. */
    val addedKg: Double?,
    val known: Boolean,
)

data class TrialPace(
    val lowSecPerKm: Int?,
    val highSecPerKm: Int?,
    val source: PaceSource,
    val easyPaceSecPerKm: Int?,
)

data class TrialPreparation(
    val mode: BenchmarkMode?,
    val load: TrialLoad,
    val pace: TrialPace,
    val unit: String,
)

data class RecordedCoursePace(
    val targetSecPerKm: Int,
    val easySecPerKm: Int,
)

data class PreviousReading(
    val standing: PreviousStanding,
    val result: TestResult? = null,
    val sameVersion: Boolean? = null,
    val direction: ComparisonDirection = ComparisonDirection.UNKNOWN,
    /** Valeur courante moins valeur précédente, unité du protocole. Null si non comparable. */
    val delta: Double? = null,
    val standardized: Boolean? = null,
)

/**
 * Dernière mesure connue d'une épreuve dont la tête de journal est supprimée.
 * [usable] est faux : la valeur ne redevient pas un score. Null si la tombe
 * ne porte plus le nombre.
 */
data class RemovedTestFact(
    val id: String,
    val protocolId: String,
    val at: Long? = null,
    val value: Double? = null,
    val usable: Boolean = false,
)

data class TrialExplanation(
    val batteryId: String,
    val itemId: String,
    val protocolId: String,
    val standing: TrialStanding,
    val result: TestResult?,
    val unit: String,
    val direction: ComparisonDirection,
    val targetDelta: Double?,
    val previous: PreviousReading,
    val comparablePrevious: PreviousReading,
    val corrections: List<String>,
    val causes: List<BatteryCause>,
    val removed: RemovedTestFact?,
)

object BatteryTime {
    /** Date civile dans le fuseau demandé. Null si le fuseau n'est pas un identifiant IANA. */
    fun localDate(epochMs: Long, zoneId: String): LocalDate? =
        runCatching { Instant.ofEpochMilli(epochMs).atZone(ZoneId.of(zoneId)).toLocalDate() }.getOrNull()

    fun zoneOrNull(zoneId: String?): String? =
        zoneId?.takeIf { runCatching { ZoneId.of(it) }.isSuccess }
}

internal fun List<BatteryCause>.uniqueTexts(): List<BatteryCause> {
    val seen = linkedSetOf<String>()
    return filter { seen.add(it.engineText) }
}
