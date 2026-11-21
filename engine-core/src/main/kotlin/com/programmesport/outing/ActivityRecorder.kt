package com.programmesport.outing

import com.programmesport.GeoPoint
import java.time.Instant
import kotlinx.serialization.Serializable
import com.programmesport.RouteMath

@Serializable
enum class OutdoorKind { RUN, WALK, HIKE, TRAIL, BIKE, MTB, LONG_DISTANCE }

@Serializable
enum class SampleUse { ACCEPTED, STILL, PAUSED, INVALID, LOW_ACCURACY, OUT_OF_ORDER, DUPLICATE, JUMP, GAP }

@Serializable
data class GpsSample(
    val lat: Double,
    val lon: Double,
    val timeMs: Long,
    val accuracyM: Double?,
    val elevationM: Double?,
    val use: SampleUse,
) {
    override fun toString() = "GpsSample(timeMs=$timeMs, accuracyM=$accuracyM, use=$use, position=<masquée>)"
}

data class RecordingSummary(
    val id: String,
    val kind: OutdoorKind,
    val phase: RecorderPhase,
    val distanceM: Double,
    val movingMs: Long,
    val elapsedMs: Long,
    val averageSpeedMps: Double?,
    val instantSpeedMps: Double?,
    val paceSecondsPerKm: Double?,
    val ascentM: Double?,
    val descentM: Double?,
    val elevationPartial: Boolean,
    val samples: List<GpsSample>,
)

/** Immutable scalar reading for the live UI. The complete raw trace remains in [RecordingSummary]. */
data class RecordingMetrics(
    val id: String,
    val kind: OutdoorKind,
    val phase: RecorderPhase,
    val distanceM: Double,
    val movingMs: Long,
    val elapsedMs: Long,
    val averageSpeedMps: Double?,
    val instantSpeedMps: Double?,
    val paceSecondsPerKm: Double?,
    val ascentM: Double?,
    val descentM: Double?,
    val elevationPartial: Boolean,
    val acceptedSamples: Int,
    val rejectedSamples: Int,
    val hasGap: Boolean,
    val lastMeasureAt: Long?,
)

@Serializable
enum class RecorderPhase { IDLE, RECORDING, PAUSED, STOPPED }

/**
 * Règle unique de comptage du mouvement, partagée par l'enregistreur et par toute relecture de ses
 * échantillons étiquetés (reprise, commentaire de trace, adversaire).
 *
 * Le déplacement se mesure depuis une ancre, pas depuis le point précédent : à 1 ou 2 s de cadence, une
 * marche ou un footing avance de moins de [MIN_STEP_M] entre deux points, et comparer chaque pas isolé
 * à ce seuil effaçait toute la distance. Un point à moins de [MIN_STEP_M] de l'ancre reste STILL et
 * laisse l'ancre en place pendant [REST_WINDOW_MS] : le déplacement réel s'accumule, la dérive sur
 * place ne dépasse jamais le seuil. Au-delà de cette fenêtre (vitesse nette sous [MIN_SPEED_MPS]),
 * l'ancre suit le point : la dérive lente n'est pas comptée.
 */
class MovementAnchor {
    var anchor: GpsSample? = null
        private set
    fun clear() { anchor = null }
    fun start(sample: GpsSample) { anchor = sample }

    /** Vrai si ce point, mesuré depuis l'ancre, est un déplacement réel. Sans ancre : premier point d'un tronçon. */
    fun moving(point: GeoPoint, timeMs: Long, accuracyM: Double? = null): Boolean {
        val from = anchor ?: return true
        val seconds = (timeMs - from.timeMs) / 1000.0
        val step = RouteMath.distance(GeoPoint(from.lat, from.lon), GeoPoint(point.lat, point.lon))
        return step >= requiredStep(from.accuracyM, accuracyM) && seconds > 0 && step / seconds >= MIN_SPEED_MPS
    }

    /**
     * Recette S21+ : téléphone immobile, précision de 30 à 60 m, 18 m comptés en 1 min 20. Le pas exigé suit la précision
     * annoncée (la moitié de la plus mauvaise des deux), jamais moins de [MIN_STEP_M] : un bon signal ne change rien.
     */
    private fun requiredStep(a: Double?, b: Double?): Double =
        maxOf(MIN_STEP_M, 0.5 * maxOf(a ?: 0.0, b ?: 0.0))

    /** Avance avec un échantillon retenu. Rend l'origine de l'intervalle compté pour un ACCEPTED, sinon null. */
    fun advance(sample: GpsSample): GpsSample? {
        val from = anchor
        if (from == null) { anchor = sample; return null }
        if (sample.use == SampleUse.ACCEPTED) { anchor = sample; return from }
        val elapsed = sample.timeMs - from.timeMs
        val step = RouteMath.distance(GeoPoint(from.lat, from.lon), GeoPoint(sample.lat, sample.lon))
        if (step >= MIN_STEP_M || elapsed !in 0..REST_WINDOW_MS) anchor = sample
        return null
    }

    companion object {
        const val MIN_STEP_M = 3.0
        const val MIN_SPEED_MPS = 0.4
        /** MIN_STEP_M / MIN_SPEED_MPS : au-delà, la vitesse nette est sous le seuil de mouvement. */
        const val REST_WINDOW_MS = 7_500L
    }
}

/**
 * Enregistrement volontaire. Aucune position n'est demandée tant que [start] n'a pas été appelé.
 * Les échantillons refusés restent dans la trace brute. Ils ne comptent pas dans la distance.
 * Les heures sont des instants : un changement de fuseau ne change pas la durée.
 */
class ActivityRecorder(val id: String, val kind: OutdoorKind) {
    var phase: RecorderPhase = RecorderPhase.IDLE
        private set
    private val samples = ArrayList<GpsSample>()
    private var acceptedSamples = 0
    private var hasGap = false
    private var lastMeasureAt: Long? = null
    val sampleCount: Int get() = samples.size
    private var distanceM = 0.0
    private var movingMs = 0L
    private var elapsedMs = 0L
    private var ascent = 0.0
    private var descent = 0.0
    private var climbPairs = 0
    /** Palier d'altitude retenu : le bruit vertical du GPS (quelques mètres) ne s'additionne plus en dénivelé. */
    private var climbReference: Double? = null
    private var missingClimb = 0
    /** Dernier échantillon retenu : ordre, doublon, trou et saut se lisent d'un point au suivant. */
    private var lastAccepted: GpsSample? = null
    /** Origine du prochain intervalle compté ; voir [MovementAnchor]. */
    private val movement = MovementAnchor()
    private var lastInstantSpeed: Double? = null
    private var startedMs: Long? = null
    private var stoppedMs: Long? = null
    private var breakAnchor = false
    private val pauses = ArrayList<LongRange>()
    private var pauseOpenedAt: Long? = null

    fun start(at: Instant) {
        check(phase == RecorderPhase.IDLE)
        phase = RecorderPhase.RECORDING
        startedMs = at.toEpochMilli()
    }

    fun pause(at: Instant) {
        check(phase == RecorderPhase.RECORDING)
        phase = RecorderPhase.PAUSED
        pauseOpenedAt = at.toEpochMilli()
    }

    fun resume(at: Instant) {
        check(phase == RecorderPhase.PAUSED)
        val opened = pauseOpenedAt
        if (opened != null) pauses += opened..at.toEpochMilli()
        pauseOpenedAt = null
        phase = RecorderPhase.RECORDING
        lastAccepted = null
        movement.clear()
        breakAnchor = true
    }

    /** A measured-source interruption is not a user pause. The next real fix can only anchor a new leg. */
    fun breakContinuity() {
        check(phase==RecorderPhase.RECORDING)
        lastAccepted=null;movement.clear();breakAnchor=true;lastInstantSpeed=null
    }

    fun stop(at: Instant): RecordingSummary {
        check(phase == RecorderPhase.RECORDING || phase == RecorderPhase.PAUSED)
        if (phase == RecorderPhase.PAUSED) resume(at)
        phase = RecorderPhase.STOPPED
        stoppedMs = at.toEpochMilli()
        val start = startedMs ?: at.toEpochMilli()
        elapsedMs = at.toEpochMilli() - start
        return summary()
    }

    fun accept(lat: Double, lon: Double, time: Instant, accuracyM: Double?, elevationM: Double?): GpsSample {
        check(phase == RecorderPhase.RECORDING || phase == RecorderPhase.PAUSED)
        val point = GeoPoint(lat, lon, elevationM)
        val use = classify(point, time.toEpochMilli(), accuracyM)
        val sample = GpsSample(lat, lon, time.toEpochMilli(), accuracyM, elevationM, use)
        remember(sample)
        startedMs?.let { elapsedMs = time.toEpochMilli() - it }
        when (use) {
            SampleUse.GAP -> breakAnchor = true
            SampleUse.ACCEPTED, SampleUse.STILL -> {
                if (breakAnchor) {
                    lastAccepted = sample
                    movement.start(sample)
                    breakAnchor = false
                    lastInstantSpeed = null
                } else apply(sample, use)
            }
            else -> Unit
        }
        return sample
    }

    fun metrics(): RecordingMetrics {
        val movingM = distanceM
        val speed = if (movingMs > 0) movingM / (movingMs / 1000.0) else null
        val pace = if (kind == OutdoorKind.BIKE || kind == OutdoorKind.MTB || kind == OutdoorKind.LONG_DISTANCE || movingM < 50.0 || movingMs <= 0) {
            null
        } else movingMs / 1000.0 / (movingM / 1000.0)
        return RecordingMetrics(
            id, kind, phase, distanceM, movingMs, elapsedMs, speed, lastInstantSpeed, pace,
            if (climbPairs == 0) null else ascent,
            if (climbPairs == 0) null else descent,
            missingClimb > 0,
            acceptedSamples, samples.size - acceptedSamples, hasGap, lastMeasureAt,
        )
    }

    fun summary(): RecordingSummary = metrics().let {
        RecordingSummary(it.id, it.kind, it.phase, it.distanceM, it.movingMs, it.elapsedMs,
            it.averageSpeedMps, it.instantSpeedMps, it.paceSecondsPerKm, it.ascentM, it.descentM,
            it.elevationPartial, samples.toList())
    }

    private fun remember(sample: GpsSample) {
        samples += sample
        if (sample.use == SampleUse.ACCEPTED || sample.use == SampleUse.STILL) {
            acceptedSamples++
            lastMeasureAt = sample.timeMs
        }
        if (sample.use == SampleUse.GAP) hasGap = true
    }

    fun restore(saved: List<GpsSample>, savedPhase: RecorderPhase = RecorderPhase.RECORDING, marks: List<OutingMark> = emptyList()) {
        check(phase == RecorderPhase.IDLE || phase == RecorderPhase.RECORDING)
        if (phase == RecorderPhase.IDLE) {
            phase = RecorderPhase.RECORDING
            startedMs = marks.firstOrNull { it.kind == OutingMarkKind.START }?.timeMs ?: saved.firstOrNull()?.timeMs
        }
        var previousTime = Long.MIN_VALUE
        saved.forEachIndexed { index, sample ->
            if (marks.any { it.kind in setOf(OutingMarkKind.PAUSE, OutingMarkKind.RESUME, OutingMarkKind.INTERRUPT) && (it.afterSamples?.let {count->count==index} ?: (it.timeMs >= previousTime && it.timeMs <= sample.timeMs)) }) {
                breakAnchor = true
            }
            previousTime = sample.timeMs
            remember(sample)
            when (sample.use) {
                SampleUse.GAP, SampleUse.PAUSED -> {
                    breakAnchor = true
                    lastInstantSpeed = null
                }
                SampleUse.ACCEPTED, SampleUse.STILL -> {
                    if (breakAnchor || lastAccepted == null) {
                        lastAccepted = sample
                        movement.start(sample)
                        breakAnchor = false
                        lastInstantSpeed = null
                    } else apply(sample, sample.use)
                }
                else -> Unit
            }
        }
        val first = saved.firstOrNull()?.timeMs
        val last = saved.lastOrNull()?.timeMs
        if (first != null && last != null && last >= first) elapsedMs = last - first
        phase = savedPhase
        if (savedPhase == RecorderPhase.PAUSED) {
            pauseOpenedAt = marks.lastOrNull { it.kind == OutingMarkKind.PAUSE }?.timeMs
        }
    }

    private fun classify(point: GeoPoint, timeMs: Long, accuracyM: Double?): SampleUse {
        if (!point.valid()) return SampleUse.INVALID
        if (phase == RecorderPhase.PAUSED) return SampleUse.PAUSED
        if (accuracyM != null && (!accuracyM.isFinite() || accuracyM !in 0.0..40.0)) return SampleUse.LOW_ACCURACY
        if(startedMs?.let {timeMs<it}==true)return SampleUse.OUT_OF_ORDER
        if (breakAnchor) return if(lastMeasureAt?.let {timeMs<it}==true) SampleUse.OUT_OF_ORDER else SampleUse.ACCEPTED
        val previous = lastAccepted ?: return SampleUse.ACCEPTED
        if (timeMs < previous.timeMs) return SampleUse.OUT_OF_ORDER
        val dt = (timeMs - previous.timeMs) / 1000.0
        val step = RouteMath.distance(GeoPoint(previous.lat, previous.lon), GeoPoint(point.lat, point.lon))
        if (dt <= 2.0 && step < 1.0) return SampleUse.DUPLICATE
        if (dt > 30.0) return SampleUse.GAP
        if (dt > 0 && step / dt > capMps(kind)) return SampleUse.JUMP
        // Le mouvement se juge depuis l'ancre, pas sur ce seul pas : voir MovementAnchor.
        return if (movement.moving(point, timeMs, accuracyM)) SampleUse.ACCEPTED else SampleUse.STILL
    }

    private fun apply(sample: GpsSample, use: SampleUse) {
        lastAccepted = sample
        val previous = movement.advance(sample)
        if (previous == null || use == SampleUse.STILL) {
            lastInstantSpeed = null
            return
        }
        val dtMs = sample.timeMs - previous.timeMs
        val dt = dtMs / 1000.0
        val step = RouteMath.distance(GeoPoint(previous.lat, previous.lon), GeoPoint(sample.lat, sample.lon))
        distanceM += step
        movingMs += dtMs
        val speed = if (dt > 0) step / dt else null
        lastInstantSpeed = if (
            speed != null && sample.accuracyM != null && sample.accuracyM <= 15.0 && dt in 1.0..8.0 && speed <= capMps(kind)
        ) speed else null
        val ea = previous.elevationM
        val eb = sample.elevationM
        if (ea == null || eb == null) missingClimb += 1
        else {
            // Recette S21+ (montre de référence) : 100 m comptés pour 11 m réels sur du plat. Une variation ne compte
            // qu'une fois dépassé ELEVATION_STEP_M depuis le dernier palier retenu (hystérésis, comme les montres GPS).
            val reference = climbReference ?: ea
            val d = eb - reference
            if (kotlin.math.abs(d) >= ELEVATION_STEP_M) {
                if (d > 0) ascent += d else descent -= d
                climbReference = eb
            } else climbReference = reference
            climbPairs += 1
        }
    }

    companion object {
        /** Seuil d'hystérésis du dénivelé GPS, en mètres. */
        const val ELEVATION_STEP_M = 5.0
        fun capMps(kind: OutdoorKind): Double = when (kind) {
            OutdoorKind.WALK -> 3.0
            OutdoorKind.HIKE -> 4.0
            OutdoorKind.RUN, OutdoorKind.TRAIL -> 12.0
            OutdoorKind.MTB -> 20.0
            OutdoorKind.BIKE, OutdoorKind.LONG_DISTANCE -> 28.0
        }
    }
}

