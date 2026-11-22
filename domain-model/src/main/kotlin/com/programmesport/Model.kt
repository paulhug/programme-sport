package com.programmesport

import java.util.Locale
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

object Codec {
    val json = Json {
        encodeDefaults = true
        ignoreUnknownKeys = false
    }
}

object Versions {
    const val ENGINE = "0.32.0"
    const val DB = 18
    const val PARAMS = "cdc-1.9.1-1"
}

@Serializable
enum class Origin {
    MEASURED,
    MANUAL,
    ASSISTANT,
    IMPORTED,
    ESTIMATED,
    CALCULATED,
}

@Serializable
enum class SourceDataDomain { HEALTH, USER_FILE }

@Serializable
data class Source(val origin: Origin, val name: String, val recordId: String? = null, val at: Long,
    /** Typed provenance, never inferred from a provider display name; null for legacy payloads. */
    val dataDomain: SourceDataDomain? = null)

@Serializable
enum class LoadKind {
    BODYWEIGHT,
    BAR_TOTAL,
    PAIR,
    OBJECT,
    MACHINE,
    ADDED_UNKNOWN_TARE,
    BODYWEIGHT_PLUS,
    BAND,
    EQUIPMENT_UNKNOWN,
}

@Serializable
data class Load(
    val kind: LoadKind,
    val kg: Double? = null,
    val equipment: String? = null,
    val tare: Double? = null,
    val band: String? = null,
) {
    fun valid() =
        when (kind) {
            LoadKind.BODYWEIGHT -> kg == null
            LoadKind.BAND -> !band.isNullOrBlank() && kg == null
            LoadKind.BAR_TOTAL ->
                kg != null && kg.isFinite() && tare != null && tare > 0 && kg >= tare
            LoadKind.ADDED_UNKNOWN_TARE -> kg != null && kg.isFinite() && kg >= 0 && tare == null
            LoadKind.EQUIPMENT_UNKNOWN -> kg == null && !equipment.isNullOrBlank() && tare == null && band == null
            else -> kg != null && kg.isFinite() && kg >= 0
        }

    fun label(): String {
        val n = kg?.let(::number) ?: "inconnu"
        return when (kind) {
            LoadKind.BODYWEIGHT -> "poids du corps"
            LoadKind.BAR_TOTAL -> "$n kg au total, barre comprise"
            LoadKind.PAIR -> "2 × $n kg ($n kg/main)"
            LoadKind.OBJECT -> "$n kg"
            LoadKind.MACHINE -> "$n kg affichés sur la machine"
            LoadKind.ADDED_UNKNOWN_TARE -> "$n kg ajoutés · tare inconnue"
            LoadKind.BODYWEIGHT_PLUS -> "poids du corps + $n kg"
            LoadKind.BAND -> "élastique ${band ?: "inconnu"}"
            LoadKind.EQUIPMENT_UNKNOWN -> "Charge inconnue · équipement ${equipment ?: "non identifié"} · à saisir après réalisation"
        }
    }
}

fun number(n: Double) =
    if (n % 1 == 0.0) n.toLong().toString()
    else String.format(Locale.FRANCE, "%.2f", n).trimEnd('0').trimEnd(',')

fun pace(s: Int) = "%d:%02d/km".format(Locale.ROOT, s / 60, s % 60)

/** La seule règle d'arrondi d'une allure mesurée : à la seconde la plus proche (audit G). */
fun pace(secondsPerKm: Double) = pace(kotlin.math.round(secondsPerKm).toInt())

@Serializable
data class Equipment(
    val id: String,
    val name: String,
    val kind: LoadKind,
    val values: List<Double> = emptyList(),
    val tare: Double? = null,
    val bands: List<String> = emptyList(),
    val confirmed: Boolean = false,
    val source: String = "manuel",
    val minKg: Double? = null,
    val maxKg: Double? = null,
) {
    val canUseRange: Boolean
        get() = kind !in setOf(LoadKind.BODYWEIGHT, LoadKind.BAND)

    val hasRange: Boolean
        get() = minKg != null || maxKg != null

    fun valid(): Boolean =
        id.isNotBlank() &&
            name.isNotBlank() &&
            values.all { it.isFinite() && it >= 0 } &&
            (tare == null || tare.isFinite() && tare >= 0) &&
            (!hasRange ||
                (canUseRange &&
                    (kind != LoadKind.ADDED_UNKNOWN_TARE || tare == null) &&
                    (kind != LoadKind.BAR_TOTAL || tare != null && tare > 0 && minKg != null && minKg >= tare) &&
                    values.isEmpty() &&
                    minKg != null &&
                    maxKg != null &&
                    minKg.isFinite() &&
                    maxKg.isFinite() &&
                    minKg >= 0 &&
                    maxKg >= minKg))

    fun rangeLabel(): String? =
        if (hasRange && valid())
            "${number(minKg!!)} à ${number(maxKg!!)} kg " +
                when (kind) {
                    LoadKind.ADDED_UNKNOWN_TARE -> "ajoutés · tare inconnue"
                    LoadKind.PAIR -> "par main"
                    LoadKind.BAR_TOTAL -> "au total, barre comprise"
                    LoadKind.BODYWEIGHT_PLUS -> "de lest ajouté"
                    LoadKind.MACHINE -> "affichés"
                    else -> "par objet"
                }
        else null

    fun allows(l: Load) =
        valid() &&
            confirmed &&
            l.valid() &&
            l.kind == kind &&
            l.equipment == id &&
            when (kind) {
                LoadKind.BODYWEIGHT -> true
                LoadKind.BAND -> l.band in bands
                LoadKind.BAR_TOTAL -> l.tare == tare && acceptsKg(l.kg)
                LoadKind.MACHINE,
                LoadKind.ADDED_UNKNOWN_TARE ->
                    acceptsKg(l.kg)
                else -> acceptsKg(l.kg)
            }

    private fun acceptsKg(kg: Double?): Boolean =
        if (hasRange) kg != null && kg >= minKg!! && kg <= maxKg!! else kg in values
}

@Serializable
data class Technique(
    val setup: String,
    val execution: String,
    val breathing: String,
    val errors: String,
    val safety: String,
    val progression: String,
    val easier: String,
    val steps: List<String> = emptyList(),
    val checks: List<String> = emptyList(),
    val counting: String = "",
    val sources: List<GuideSource> = emptyList(),
)

@Serializable data class GuideSource(val title: String, val url: String)

@Serializable
data class Exercise(
    val id: String,
    val fr: String,
    val en: String,
    val aliases: List<String>,
    val type: String,
    val zones: Set<String>,
    val transfers: Map<String, Double>,
    val fatigue: Map<String, Double>,
    val direct: Set<String>,
    val technique: Technique,
    val equipment: List<String> = emptyList(),
    val unilateral: Boolean = false,
    val impact: Boolean = false,
    val overhead: Boolean = false,
    val version: String = "1.0.0",
    val families: Set<String> = emptySet(),
    val illustration: String = "",
    val level: String = "Progressif",
)

@Serializable
enum class Block {
    WARMUP,
    MAIN,
    CORE,
    MOBILITY,
    COOLDOWN,
}

@Serializable
data class DoseReference(
    val sets: Int,
    val reps: Int? = null,
    val seconds: Int? = null,
    val distanceM: Double? = null,
    val load: Load,
    val rest: Int,
    val tempo: String? = null,
    val rir: Int? = null,
)

@Serializable
data class PrescriptionAdjustment(
    val kind: String,
    val reason: String,
    val evidence: List<String>,
    val baseline: DoseReference,
    val episode: String? = null,
    val phase: Int? = null,
    val gapDays: Int? = null,
    val percent: Int? = null,
)

@Serializable
data class Step(
    val id: String,
    val exercise: String,
    val block: Block,
    val sets: Int,
    val reps: Int? = null,
    val seconds: Int? = null,
    val distanceM: Double? = null,
    val load: Load = Load(LoadKind.BODYWEIGHT),
    val rest: Int,
    val tempo: String? = null,
    val rir: Int? = null,
    val perSide: Boolean = false,
    val paceLow: Int? = null,
    val paceHigh: Int? = null,
    val instruction: String,
    val purpose: String,
    val hard: Boolean = false,
    val dependsOn: Set<String> = emptySet(),
    val adjustment: PrescriptionAdjustment? = null,
    val suggestion: SuggestionTrace? = null,
    val prepares: String? = null,
    /** Présentation acceptée, sans autorité sur les doses. Absente dans les anciennes sauvegardes. */
    val presentation: StepPresentation? = null,
) {
    fun label() =
        "$sets × " +
            listOfNotNull(
                    reps?.let { "$it répétitions" },
                    seconds?.let { HumanDuration.seconds(it.toLong(), HumanDuration.Precision.SECONDS) },
                    distanceM?.let { "${number(it)} m" },
                )
                .joinToString(" · ") +
            (if (perSide) " par côté" else "") +
            " · ${load.label()} · repos ${HumanDuration.seconds(rest.toLong(), HumanDuration.Precision.SPORT_REST)}" +
            (paceLow?.let { " · ${pace(it)} à ${pace(paceHigh?:it)}" } ?: "") +
            (tempo?.let { " · tempo $it" } ?: "") +
            (rir?.let { " · RIR cible $it" } ?: "")
}

/** Le témoin exercice/bloc empêche de réutiliser le titre après un remplacement d'exercice. */
@Serializable
data class StepPresentation(val exercise: String, val block: Block, val titleFr: String,
    val pace: StepPaceReference? = null)

@Serializable
enum class StepPaceOrigin { DECLARED_EASY_PACE, DEFAULT_PRUDENT_PACE, LEGER_TEST, COOPER_ESTIMATE }

/** Preuve fournie par le moteur, liée à la fenêtre exacte ; jamais déduite de sa valeur. */
@Serializable
data class StepPaceReference(val origin: StepPaceOrigin, val at: Long?, val low: Int, val high: Int)

@Serializable
data class Plan(
    val id: String,
    val name: String,
    val sport: String,
    val steps: List<Step>,
    val reasons: List<String> = emptyList(),
    val calibration: Boolean = false,
    val engine: String = Versions.ENGINE,
    val parameters: String = Versions.PARAMS,
    val pack: String = "1.0.0",
)

@Serializable
data class SetResult(
    val id: String,
    val step: String,
    val exercise: String,
    val block: Block,
    val ordinal: Int,
    val at: Long,
    val load: Load,
    val reps: Int? = null,
    val seconds: Int? = null,
    val distanceM: Double? = null,
    val rir: Int? = null,
    val rpe: Double? = null,
    val realRest: Int? = null,
    val techniqueOk: Boolean? = null,
    val context: String = "normal",
    val perSide: Boolean = false,
)

@Serializable
enum class Stage {
    WARMUP,
    WORK,
    REST,
    TRANSITION,
    PAUSED,
    COOLDOWN,
    COMPLETE,
    ABORTED,
}

@Serializable
data class Timer(
    val wall: Long,
    val mono: Long,
    val boot: String,
    val seconds: Int,
    val frozen: Int? = null,
    val clockIssue: SessionClockIssue? = null,
    val durationMillis: Long? = null,
    val frozenMillis: Long? = null,
)

@Serializable
data class Session(
    val id: String,
    val plan: Plan,
    val started: Long,
    val current: String?,
    val stage: Stage = Stage.WARMUP,
    val actual: List<SetResult> = emptyList(),
    val done: Set<String> = emptySet(),
    val pending: Set<String> = emptySet(),
    val skipped: Set<String> = emptySet(),
    val timer: Timer? = null,
    val previous: Stage? = null,
    val finished: Long? = null,
    val actions: Set<String> = emptySet(),
    val workTimer: Timer? = null,
    val resumeWorkTimer: Boolean = false,
    val corrections: List<SessionCorrection> = emptyList(),
    val planUndo: PlanEditUndo? = null,
    val retired: Set<String> = emptySet(),
    val plannedReference: Map<String, Int>? = null,
    val initialPlan: Plan? = null,
    val timelineActions: List<SessionActionStamp> = emptyList(),
    val interruptions: List<SessionInterruption> = emptyList(),
    // Monotonic facts belong to this journal snapshot, never to an Activity or preferences.
    val timing: SessionTiming? = null,
)

/** User actions are context evidence. A missing action is not proof of a missing effort. */
@Serializable data class SessionActionStamp(val id: String,val kind: ActionKind,val at: Long,
    val step: String?,val result: SetResult?=null,val prescriptionAfter: Plan?=null)
@Serializable enum class SessionInterruptionKind { TOILETS, WATER, MACHINE_WAIT, DISCUSSION, TRAVEL, OTHER }
@Serializable data class SessionInterruption(val id: String,val at: Long,val kind: SessionInterruptionKind)

@Serializable
data class SessionCorrection(
    val action: String,
    val kind: String,
    val at: Long,
    val target: String? = null,
)

@Serializable
enum class ActionKind {
    VALIDATE,
    READY,
    EXTEND,
    PAUSE,
    RESUME,
    OCCUPIED,
    RETURN,
    SKIP,
    ABORT,
    FINISH,
    START_TIMER,
    PAUSE_TIMER,
    RESET_TIMER,
    UNDO_LAST,
    RESET_STEP,
    RESET_SESSION,
    EDIT_RESULT,
    EDIT_PLAN,
    UNDO_PLAN_EDIT,
}

@Serializable
data class Action(
    val id: String,
    val session: String,
    val kind: ActionKind,
    val at: Long,
    val mono: Long,
    val boot: String,
    val result: SetResult? = null,
    val target: String? = null,
    val edit: PlanEdit? = null,
)

@Serializable
data class Activity(
    val id: String,
    val sport: String,
    val at: Long,
    val zone: String,
    val duration: Long? = null,
    val distanceM: Double? = null,
    val rpe: Double? = null,
    val carriedKg: Double? = null,
    val sources: List<Source>,
    val sets: List<SetResult> = emptyList(),
    val planned: Map<String, Int> = emptyMap(),
    val context: String = "normal",
    val notes: String? = null,
    val targets: List<Step> = emptyList(),
    val state: ActivityState = ActivityState.COMPLETED,
    val corrected: Boolean = false,
    val fieldSources: Map<String, Source> = emptyMap(),
    val rawObservationIds: Set<String> = emptySet(),
    val reviewState: ReviewState = ReviewState.VERIFIED,
    val conflicts: Map<String, List<Double>> = emptyMap(),
    /**
     * SPORT 50 — durée d'EFFORT effectivement mesurée (secondes), pauses et
     * interruptions exclues, fournie par la source d'enregistrement (intervalles
     * GPS de déplacement mesurés, ou mesure temps réel). Null = non documenté :
     * le moteur retombe sur [duration] selon les règles d'admission par
     * discipline (com.programmesport.ActiveDuration) — jamais une invention.
     */
    val activeDuration: Long? = null,
    /**
     * SPORT 50 — continuité d'effort documentée par la source. PAR_DEFAULT :
     * non documenté (comportement historique) ; CONTINUOUS : la source atteste
     * un effort sans interruption notable ; PAUSES_DECLARED : pauses
     * volontaires (la durée active mesurée est requise pour une référence de
     * continuité) ; DATA_GAPS : périodes sans données — l'effort continu ne
     * peut PAS être conclu.
     */
    val effortContinuity: EffortContinuity = EffortContinuity.PAR_DEFAULT,
    /** Voluntary confirmation of one original course occurrence; absent in historical/imported activities. */
    @OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
    @kotlinx.serialization.EncodeDefault(kotlinx.serialization.EncodeDefault.Mode.NEVER)
    val course: ActivityCourseRef? = null,
)

/** Identity in the existing journal, not a second calendar: original midnight in the course's zone. */
@Serializable
data class ActivityCourseRef(val engagementId: String, val occurrenceDay: Long)

@Serializable
enum class ActivityState { PLANNED, PROPOSED, STARTED, COMPLETED, PARTIAL, ABANDONED, CANCELLED }

/** SPORT 50 — continuité d'effort documentée par la source d'enregistrement. */
@Serializable
enum class EffortContinuity {
    /** Non documenté : le moteur applique les règles d'admission historiques. */
    PAR_DEFAULT,
    /** La source atteste un effort continu (sans interruption notable). */
    CONTINUOUS,
    /** Pauses volontaires déclarées : la durée active mesurée est requise pour une référence. */
    PAUSES_DECLARED,
    /** Périodes sans données : aucun effort continu ne peut être conclu. */
    DATA_GAPS,
}


@Serializable
enum class ReviewState { VERIFIED, TO_REVIEW }

@Serializable
data class RawActivityObservation(
    val id: String,
    val activity: Activity,
    val device: String? = null,
    val application: String? = null,
    val relay: String? = null,
    val receivedAt: Long,
)

@Serializable
data class Observation(
    val id: String,
    val metric: String,
    val value: Double,
    val unit: String,
    val at: Long,
    val zone: String,
    val source: Source,
    val context: String? = null,
)

@Serializable
enum class GoalStatus {
    ACTIVE,
    MAINTAIN,
    PAUSED,
    COMPLETE,
    ABANDONED,
    ARCHIVED,
}

@Serializable
enum class GoalProgramStatus { ACTIVE, PAUSED, COMPLETE, ARCHIVED }

@Serializable
data class GoalProgram(
    val id: String,
    val title: String,
    val description: String? = null,
    val status: GoalProgramStatus = GoalProgramStatus.ACTIVE,
    val defaultPriority: Double? = null,
    val defaultDeadline: Long? = null,
    val created: Long,
    val modified: Long,
    val goalOrder: List<String> = emptyList(),
)

@Serializable
data class Goal(
    val id: String,
    val name: String,
    val quality: String?,
    val metric: String,
    val target: Double?,
    val unit: String,
    val priority: Double,
    val deadline: Long?,
    val status: GoalStatus,
    val created: Long,
    val modified: Long,
    val baseline: Double? = null,
    val baselineAt: Long? = null,
    val notes: String? = null,
    val exerciseTarget: ExerciseGoalSpec? = null,
    val lowerIsBetter: Boolean? = null,
    val programId: String? = null,
    val inheritProgramPriority: Boolean = false,
    val inheritProgramDeadline: Boolean = false,
    /** Optional declared protocol context; absent in old Goal JSON and never read from notes. */
    @OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
    @kotlinx.serialization.EncodeDefault(kotlinx.serialization.EncodeDefault.Mode.NEVER)
    val ambitionConfiguration: AmbitionConfiguration? = null,
    /** Voluntarily adopted historical path; never inferred from notes or automatically recomposed. */
    @OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
    @kotlinx.serialization.EncodeDefault(kotlinx.serialization.EncodeDefault.Mode.NEVER)
    val heldPath: HeldAmbitionPath? = null,
)

@Serializable
data class Pain(
    val id: String,
    val zone: String,
    val side: String,
    val intensity: Int?,
    val at: Long,
    val context: String,
    val rules: Set<String>,
    val status: String = "active",
    val note: String? = null,
    val redFlag: Boolean = false,
    val until: Long? = null,
    val bodyView: String? = null,
    val perceivedKind: String? = null,
    val trigger: String? = null,
    val medicalAdvice: String? = null,
    val reviewAt: Long? = null,
)

@Serializable
data class Settings(
    val theme: String = "system",
    /** Presentation choices, preserved in the encrypted journal and portable backups. */
    val homeSections: List<String> = listOf("week", "session", "recent", "trajectory"),
    val easyPace: Int? = null,
    val keepScreen: Boolean = true,
    val haptics: Boolean = true,
    /** Vibrations du guidage Outdoor (poche, écran éteint), indépendantes de la voix. Décision du propriétaire du 18/10/2026. */
    val guidanceVibration: Boolean = true,
    val availability: Map<String, String> = emptyMap(),
    val windows: List<String> = listOf("15:00", "23:00"),
    val departure: GeoPoint? = null,
    val departureLabel: String? = null,
    val coachMaxMinutes: Int? = null,
    val coachPreferredPlan: String? = null,
    val coachPreferredQuality: String? = null,
    val coachPreferenceAt: Long? = null,
    /** null keeps the legacy behaviour (all active goals); an explicit set may contain several goals. */
    val coachGoalIds: Set<String>? = null,
    /** Presentation only. Never changes computation, safety or source retention. */
    val interfaceLevel: String = "advanced",
    /** User choice to use the local model at all. The deterministic engine is always the
     *  source of truth regardless of this value; turning it off simply stops every attempt to
     *  start Gemma, for a device where it only produces ENGINE_PROCESS_LOST/TIMEOUT. */
    val localAssistantEnabled: Boolean = true,
    /** Read-only local summaries, only for an explicit health question. Never raw database/GPS. */
    val assistantHealthAccess: Boolean = true,
    /** Whether the engine badge ("Gemma local · 4,2 s" / "Repli déterministe · …") shows inline
     *  under every reply. False by default since cycle 0.36: shown by default in 0.35, it was
     *  reported back as still being the normal user experience rather than the secondary,
     *  beta-only detail it was meant to become. Mechanism unchanged — Settings > Diagnostics
     *  bêta still turns it on, and it stays reachable under "Détail" either way — only the
     *  out-of-the-box default moved. */
    val assistantDiagnosticsVisible: Boolean = false,
    /** Which [InferenceBudget] the local model runs under. Hard-coded until cycle 0.37, which
     *  left no way to tell "this model is too large for this phone" apart from "our budgets make
     *  it too large" — the question the 0.36 recette actually asked. */
    val inferenceBudgetId: String = "equilibre",
    /** Developer-grade diagnostics: engines, fallback reasons, memory, runtime, logs, raw
     *  measurements. Separate from [assistantDiagnosticsVisible], which only governs the inline
     *  badge: the recette asked for two distinct levels, not one dial with two names. */
    val developerDiagnosticsEnabled: Boolean = false,
    /**
     * Le processeur du modèle local : « auto » (GPU essayé puis vérifié par une vraie
     * génération, processeur central sinon), « cpu » ou « gpu ». Réglé dans Paramètres →
     * Assistant / IA.
     */
    val assistantBackend: String = "auto",
    /** Fuseau de planification ; null conserve le repli UTC des anciennes archives. */
    val timeZoneId: String? = null,
    val guidanceVoice: Boolean = true,
    val guidanceTurns: Boolean = true,
    val guidanceWaypoints: Boolean = true,
    /**
     * Budgets hebdomadaires déclarés, facultatifs. Clé = jour ISO 1 (lundi) … 7 (dimanche),
     * valeur = minutes de 10 à 180. null ou carte vide = aucun budget. Un jour absent est
     * inconnu : jamais 0, jamais « indisponible ». Les sauvegardes antérieures sans ce champ
     * se relisent avec null.
     */
    val weeklyMinutes: Map<Int, Int>? = null,
    /**
     * « Ce que l'assistant doit savoir de moi », déclaré par la personne (matériel, préférences, contraintes, ton).
     * Accord du propriétaire, 19/11. Vide par défaut : les journaux et sauvegardes antérieurs se relisent sans migration.
     * Transmis seulement aux modèles (local ou en ligne), jamais aux journaux, rapports ou notifications. 1 000 caractères au plus.
     */
    val assistantAboutMe: String = "",
) {
    companion object { const val ABOUT_ME_MAX = 1_000 }
}

@Serializable
data class Quality(
    val id: String,
    val name: String,
    val hc: Double,
    val hf: Double,
    val softDays: Double,
    val hardHours: Double,
)

@Serializable
data class QualityState(
    val id: String,
    val coverage: Double = 0.0,
    val fatigue: Double = 0.0,
    val last: Long? = null,
    val directAt: Long? = null,
    val hardAt: Long? = null,
    val opportunities: Int = 0,
    val urgency: Double = 1.0,
)

@Serializable
data class SportTransfer(
    val id: String,
    val qualities: Map<String, Double>,
    val fatigue: Map<String, Double>,
    val direct: Set<String>,
)

@Serializable
data class Decision(
    val id: String,
    val at: Long,
    val chosen: String?,
    val reasons: List<String>,
    val excluded: Map<String, List<String>> = emptyMap(),
    val missed: Set<String> = emptySet(),
    val evidence: List<String> = emptyList(),
    val engine: String = Versions.ENGINE,
    val parameters: String = Versions.PARAMS,
    val pack: String = "1.0.0",
    val applied: Boolean = false,
    val deferredPlan: String? = null,
)

@Serializable
data class TestProtocol(
    val id: String,
    val name: String,
    val metric: String,
    val unit: String,
    val instruction: String,
    val warmup: String,
    val version: String = "1.0.0",
    val audioRequired: Boolean = false,
    val guided: BenchmarkProtocol? = null,
)

@Serializable
data class TestResult(
    val id: String,
    val protocol: String,
    val value: Double,
    val at: Long,
    val warmupDone: Boolean,
    val respected: Boolean,
    val audio: String? = null,
    val context: String? = null,
    val version: String = "1.0.0",
    val attempt: String? = null,
    val conditions: BenchmarkConditions? = null,
    val seconds: Double? = null,
    val reps60: Int? = null,
    val rpe: Double? = null,
    val deviations: List<String> = emptyList(),
    val distanceM: Double? = null,
    val heartRate: Int? = null,
    val lowerIsBetter: Boolean = false,
    val shuttle: ShuttleScore? = null,
)

@Serializable data class ShuttleScore(val stage: Int, val shuttle: Int, val total: Int)

@Serializable
data class Policy(
    val version: String = Versions.PARAMS,
    val capCoverage: Double = 1.25,
    val capFatigue: Double = 2.0,
    val urgent: Double = 1.0,
    val maxFatigue: Double = 1.0,
    val antiStarvation: Int = 3,
    val minProjectionPoints: Int = 6,
    val minProjectionDays: Int = 28,
    val maxProjectionDays: Int = 180,
    val maxLoadJump: Double = 0.10,
)

@Serializable
data class GlossaryTerm(
    val id: String,
    val term: String,
    val category: String,
    val definition: String,
    val example: String,
    val aliases: List<String> = emptyList(),
    val exercises: List<String> = emptyList(),
)

@Serializable
data class Pack(
    val id: String,
    val version: String,
    val schema: Int,
    val exercises: List<Exercise>,
    val templates: List<Plan>,
    val qualities: List<Quality>,
    val sports: List<SportTransfer>,
    val equipment: List<Equipment>,
    val tests: List<TestProtocol>,
    val references: List<String>,
    val policy: Policy = Policy(),
    val glossary: List<GlossaryTerm> = emptyList(),
)

@Serializable
data class Entry(
    val id: String,
    val entity: String,
    val kind: String,
    val at: Long,
    val recorded: Long,
    val zone: String,
    val payload: String,
    val supersedes: String? = null,
    val deleted: Boolean = false,
    val source: String = "manual",
    val sourceId: String? = null,
    val schema: Int = Versions.DB,
)

@Serializable data class Backup(val schema: Int, val at: Long, val entries: List<Entry>)

@Serializable
data class WeightContext(
    val kg: Double,
    val observedAt: Long,
    val estimated: Boolean,
    val confidence: String,
)

@Serializable
data class Point(
    val at: Long,
    val value: Double,
    val context: String = "normal",
    val observed: Boolean = true,
)

@Serializable
data class Forecast(val prudent: Int, val central: Int, val favorable: Int, val explanation: String)

/**
 * Le fuseau civil de la personne : celui déclaré s'il est valide, sinon celui de l'appareil.
 * Une seule règle pour Aujourd'hui, le widget, l'assistant, le dépôt et le Chemin (audit C) ;
 * jamais d'UTC implicite tant que le planning n'a pas écrit `timeZoneId`.
 */
fun Settings.civilZone(device: java.time.ZoneId = java.time.ZoneId.systemDefault()): java.time.ZoneId =
    timeZoneId?.let { runCatching { java.time.ZoneId.of(it) }.getOrNull() } ?: device
