package com.programmesport

import kotlinx.serialization.Serializable

object BenchmarkDefinitions {
    val distances = listOf(5000.0, 10000.0, 15000.0, 21000.0, 30000.0, 42000.0, 21097.5, 42195.0)
    const val SHUTTLE_VERSION = "ps-leger20-8p5-nearest60-v1"
}

@Serializable
enum class BenchmarkMode {
    MAX_REPS,
    FIXED_REPS,
    HOLD,
    RUN_DISTANCE,
    RUN_TIME,
    SHUTTLE,
}

val BenchmarkMode.isRun: Boolean
    get() = this in setOf(BenchmarkMode.RUN_DISTANCE, BenchmarkMode.RUN_TIME, BenchmarkMode.SHUTTLE)

@Serializable
data class BenchmarkProtocol(
    val exercise: String,
    val mode: BenchmarkMode,
    val capSeconds: Int? = null,
    val minimumDays: Int,
    val windowDays: Int,
    val family: String,
    val conditionsHint: String,
    val distanceM: Double? = null,
)

@Serializable
data class BenchmarkConditions(
    val description: String,
    val bodyWeight: WeightContext? = null,
    val warmupDose: Int,
    val course: BenchmarkCourse? = null,
    val sound: Boolean = false,
    val audioVersion: String? = null,
    /** Contexte volontaire de navigation, conservé après interruption/restauration. Aucun score. */
    @OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
    @kotlinx.serialization.EncodeDefault(kotlinx.serialization.EncodeDefault.Mode.NEVER)
    val battery: BenchmarkBatteryContext? = null,
    /** Optional measured manual protocol context. Legacy/guided results keep their exact encoding. */
    @OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
    @kotlinx.serialization.EncodeDefault(kotlinx.serialization.EncodeDefault.Mode.NEVER)
    val manual: ManualProtocolConditions? = null,
)

/** Closed fields only; the D35 backend validates exact protocol/version and comparability. */
@Serializable
data class ManualProtocolConditions(
    val protocol: String,
    val axis: String? = null,
    val side: String? = null,
    val surface: String? = null,
    val terrain: String? = null,
    val modality: String? = null,
    val segmentId: String? = null,
    val ascentM: Double? = null,
    val weather: String? = null,
    /** Personal segment orientation, explicitly declared; never inferred from its name. */
    @OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
    @kotlinx.serialization.EncodeDefault(kotlinx.serialization.EncodeDefault.Mode.NEVER)
    val segmentDirection: String? = null,
    /** null is unknown, not a declaration that poles were absent. */
    @OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
    @kotlinx.serialization.EncodeDefault(kotlinx.serialization.EncodeDefault.Mode.NEVER)
    val poles: Boolean? = null,
    /** Actual chosen bag mass for a personal itinerary; absence remains unknown. */
    @OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
    @kotlinx.serialization.EncodeDefault(kotlinx.serialization.EncodeDefault.Mode.NEVER)
    val carriedKg: Double? = null,
    /** D35 manual pushup context: null remains unknown, never a maximum or inferred RIR. */
    @OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
    @kotlinx.serialization.EncodeDefault(kotlinx.serialization.EncodeDefault.Mode.NEVER)
    val variant: String? = null,
    @OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
    @kotlinx.serialization.EncodeDefault(kotlinx.serialization.EncodeDefault.Mode.NEVER)
    val amplitude: String? = null,
    @OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
    @kotlinx.serialization.EncodeDefault(kotlinx.serialization.EncodeDefault.Mode.NEVER)
    val margin: String? = null,
)

@Serializable
data class BenchmarkBatteryContext(val batteryId: String, val itemId: String)

@Serializable
data class BenchmarkCourse(
    val surface: String,
    val measured: Boolean,
    val flat: Boolean,
    val targetPace: Int,
    val easyPace: Int,
    val weather: String? = null,
    val elevationM: Double? = null,
)

@Serializable
enum class BenchmarkStage {
    WARMUP,
    READY,
    RUNNING,
    REVIEW,
    FINISHED,
    ABORTED,
}

@Serializable data class BenchmarkClock(val wall: Long, val mono: Long, val boot: String)

@Serializable
data class BenchmarkWarmup(
    val id: String,
    val exercise: String?,
    val label: String,
    val reps: Int? = null,
    val seconds: Int? = null,
    val specific: Boolean = false,
    val distanceM: Double? = null,
    val paceLow: Int? = null,
    val paceHigh: Int? = null,
)

@Serializable
data class BenchmarkWarmupFact(
    val step: String,
    val at: Long,
    val reps: Int? = null,
    val seconds: Int? = null,
    val easy: Boolean,
    val distanceM: Double? = null,
)

@Serializable
data class BenchmarkRun(
    val id: String,
    val protocol: TestProtocol,
    val conditions: BenchmarkConditions,
    val created: Long,
    val warmup: List<BenchmarkWarmup>,
    val reference: String,
    val stage: BenchmarkStage = BenchmarkStage.WARMUP,
    val warmupFacts: List<BenchmarkWarmupFact> = emptyList(),
    val warmupClock: BenchmarkClock,
    val stageClock: BenchmarkClock? = null,
    val warmupElapsedMs: Long? = null,
    val effortClock: BenchmarkClock? = null,
    val elapsedMs: Long? = null,
    val finished: Long? = null,
    val interrupted: Boolean = false,
    val clockReliable: Boolean = true,
    val interruptionReason: String? = null,
    val result: TestResult? = null,
    val actions: Set<String> = emptySet(),
    val scoreNote: String? = null,
    val corrections: List<String> = emptyList(),
    val audioClock: BenchmarkClock? = null,
    /** Observed STOP/INTERRUPT UTC+monotone clock; absent on legacy records. */
    @OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
    @kotlinx.serialization.EncodeDefault(kotlinx.serialization.EncodeDefault.Mode.NEVER)
    val effortEndClock: BenchmarkClock? = null,
)

@Serializable
enum class BenchmarkActionKind {
    WARMUP_DONE,
    UNDO_WARMUP,
    BEGIN,
    STOP,
    INTERRUPT,
    SAVE,
    DISCARD,
    CORRECT,
    AUDIO_STARTED,
    AUDIO_FAILED,
}

@Serializable
data class BenchmarkAction(
    val id: String,
    val run: String,
    val kind: BenchmarkActionKind,
    val clock: BenchmarkClock,
    val warmup: BenchmarkWarmupFact? = null,
    val value: Double? = null,
    val seconds: Double? = null,
    val reps60: Int? = null,
    val rpe: Double? = null,
    val respected: Boolean = false,
    val note: String? = null,
    val correctionReason: String? = null,
    val distanceM: Double? = null,
    val heartRate: Int? = null,
)
