package com.programmesport

import com.programmesport.outing.GpsSample
import com.programmesport.outing.OutingMark
import com.programmesport.outing.OutingMarkKind
import com.programmesport.outing.OutdoorKind
import com.programmesport.outing.RecordingSummary
import com.programmesport.outing.RecorderPhase
import com.programmesport.outing.SampleUse
import kotlin.math.abs

/**
 * Fantôme d'une sortie passée réelle.
 * Un écart de temps n'est annoncé que si les deux traces mesurent le même chemin.
 * Aucune position n'est inventée entre deux échantillons, ni au-delà du dernier point.
 * Aucun concurrent fictif. L'Experience dessine ; ce cadre ne contient que des indices mesurés ou un refus.
 */
object AtlasGhost {
    private const val NEAR_M = 20.0
    private const val BACK_M = 15.0

    enum class Kind {
        TIME_DELTA,
        DIFFERENT_PATH,
        ELEVATION_MISMATCH,
        UNMEASURED,
        GPS_INTERRUPT,
        RECORDED_EVENT,
    }

    /**
     * Lectures au dernier point mesuré. [futureInvented] est toujours faux.
     * L'écart global n'est publié que si toute la partie mesurée est comparable.
     */
    data class Scope(
        val globalDeltaSeconds: Int?,
        val currentFromM: Double?,
        val currentToM: Double?,
        val currentDeltaSeconds: Int?,
        val lastComparableFromM: Double?,
        val lastComparableToM: Double?,
        val lastComparableDeltaSeconds: Int?,
        val livePauseSeconds: Int?,
        val referencePauseSeconds: Int?,
        val movingDeltaSeconds: Int?,
        val interruptionFr: String?,
        val futureInvented: Boolean,
    ) {
        init {
            require(!futureInvented) { "Le fantôme n'invente pas de position future." }
        }
    }

    data class Frame(
        val liveId: String,
        val referenceId: String,
        val kind: Kind,
        val deltaSeconds: Int?,
        val estimated: Boolean,
        val atDistanceM: Double?,
        val lateralM: Double?,
        val liveSampleIndex: Int?,
        val referenceSampleIndex: Int?,
        val causes: List<GeoCause>,
        val messageFr: String,
        val scope: Scope,
    )

    fun frame(
        live: RecordingSummary,
        liveMarks: List<OutingMark>,
        reference: RecordingSummary,
        referenceMarks: List<OutingMark>,
        now: Long,
    ): Frame {
        val livePause = pauseSeconds(liveMarks)
        val referencePause = pauseSeconds(referenceMarks)
        if (liveMarks.any { it.kind == OutingMarkKind.INTERRUPT } || referenceMarks.any { it.kind == OutingMarkKind.INTERRUPT }) {
            return refuse(live, reference, Kind.GPS_INTERRUPT, GeoCause.GAP_OR_DISCONTINUITY,
                "Interruption GPS enregistrée. Le fantôme s'arrête, il ne reconstruit pas la trace.",
                livePause, referencePause,
                "Interruption. Aucune position n'est reconstruite après le trou.")
        }
        if (live.phase == RecorderPhase.PAUSED) {
            return refuse(live, reference, Kind.RECORDED_EVENT, GeoCause.GAP_OR_DISCONTINUITY,
                "Pause enregistrée. Aucun écart n'est estimé pendant qu'on est arrêté.",
                livePause, referencePause,
                "Pause en cours. L'écart reprendra au prochain point accepté, sans inventer le temps d'arrêt.")
        }
        val referenceLine = acceptedPoints(reference.samples)
        if (referenceLine.size < 2) {
            return refuse(live, reference, Kind.UNMEASURED, GeoCause.GEOMETRY_INSUFFICIENT,
                "La sortie passée n'a pas deux points acceptés. Pas de fantôme.",
                livePause, referencePause,
                "Référence insuffisante.")
        }
        val follow = AtlasFollow.compare(referenceLine, live, liveMarks, routeKey = reference.id)
        val aligned = align(live, liveMarks, reference, referenceMarks)
        if (follow.verdict != AtlasFollow.Verdict.SAME_DIRECTION) {
            val why = aligned.interruption
                ?: "Le suivi n'est pas le même sens sur tout le parcours. La dernière section comparable s'arrête au dernier point réellement apparié."
            return Frame(
                liveId = live.id,
                referenceId = reference.id,
                kind = Kind.DIFFERENT_PATH,
                deltaSeconds = null,
                estimated = false,
                atDistanceM = aligned.lastAlong ?: follow.followedM,
                lateralM = null,
                liveSampleIndex = aligned.lastLiveIndex,
                referenceSampleIndex = aligned.lastReferenceIndex,
                causes = (follow.causes + GeoCause.GAP_OR_DISCONTINUITY).distinct(),
                messageFr = "Parcours différent, incomplet, inversé ou raccourci. Aucun écart de temps global n'est annoncé. " +
                    follow.notes.firstOrNull().orEmpty(),
                scope = aligned.scope(null, livePause, referencePause, why),
            )
        }
        val matched = match(live, reference)
        if (aligned.reversed) {
            val why = aligned.interruption ?: "Trajet en sens inverse. Aucun avantage de temps n'est publié."
            return refuse(live, reference, Kind.DIFFERENT_PATH, GeoCause.GAP_OR_DISCONTINUITY, why, livePause, referencePause, why)
                .copy(
                    atDistanceM = aligned.lastAlong,
                    liveSampleIndex = aligned.lastLiveIndex,
                    referenceSampleIndex = aligned.lastReferenceIndex,
                    scope = aligned.scope(null, livePause, referencePause, why),
                )
        }
        val liveZ = matched?.live?.elevationM
        val oldZ = matched?.reference?.elevationM
        if (aligned.reliefBreak || (liveZ != null && oldZ != null && abs(liveZ - oldZ) > 20.0)) {
            val why = "Dénivelé différent de plus de 20 m au point comparé. L'écart de temps est suspendu."
            return Frame(
                liveId = live.id,
                referenceId = reference.id,
                kind = Kind.ELEVATION_MISMATCH,
                deltaSeconds = null,
                estimated = false,
                atDistanceM = matched?.alongM ?: aligned.lastAlong,
                lateralM = matched?.lateral,
                liveSampleIndex = matched?.liveIndex ?: aligned.lastLiveIndex,
                referenceSampleIndex = matched?.referenceIndex ?: aligned.lastReferenceIndex,
                causes = listOf(GeoCause.RELIEF_NOT_COMPARABLE),
                messageFr = why,
                scope = aligned.scope(null, livePause, referencePause, why),
            )
        }
        if (matched == null || !aligned.coveredAllUsable) {
            val why = aligned.interruption
                ?: "Même corridor, mais pas de paire d'échantillons assez proche pour un écart."
            return refuse(live, reference, Kind.UNMEASURED, GeoCause.GEOMETRY_INSUFFICIENT, why, livePause, referencePause, why)
                .copy(
                    atDistanceM = aligned.lastAlong,
                    liveSampleIndex = aligned.lastLiveIndex,
                    referenceSampleIndex = aligned.lastReferenceIndex,
                    scope = aligned.scope(null, livePause, referencePause, why),
                )
        }
        if (live.kind == OutdoorKind.RUN && reference.kind == OutdoorKind.RUN) {
            val opponent = RunningOpponentEngine.read(
                RunningOpponent(recordingId = live.id, referenceId = reference.id),
                live, liveMarks, now, reference, referenceMarks,
            )
            if (opponent.deltaSeconds == null) {
                val why = "Le moteur de duel existant ne confirme pas d'écart. ${opponent.message}"
                return refuse(live, reference, Kind.UNMEASURED, GeoCause.GEOMETRY_INSUFFICIENT, why, livePause, referencePause, why)
                    .copy(scope = aligned.scope(null, livePause, referencePause, why))
            }
            return published(live, reference, opponent.deltaSeconds, matched, aligned, livePause, referencePause,
                "Écart lu sur les deux enregistrements, au point mesuré le plus proche. ${opponent.message}")
        }
        val liveStart = liveMarks.firstOrNull { it.kind == OutingMarkKind.START }?.timeMs
        val refStart = referenceMarks.firstOrNull { it.kind == OutingMarkKind.START }?.timeMs
        if (liveStart == null || refStart == null) {
            return refuse(live, reference, Kind.UNMEASURED, GeoCause.GEOMETRY_INSUFFICIENT,
                "Heure de départ manquante. L'écart de temps n'est pas estimé.",
                livePause, referencePause, "Départ manquant.")
        }
        val delta = ((matched.live.timeMs - liveStart) - (matched.reference.timeMs - refStart)) / 1000
        return published(live, reference, delta.toInt(), matched, aligned, livePause, referencePause,
            "Écart entre deux heures enregistrées sur le même chemin. Pas une estimation.")
    }

    private fun published(
        live: RecordingSummary,
        reference: RecordingSummary,
        delta: Int,
        matched: PairHit,
        aligned: Alignment,
        livePause: Int?,
        referencePause: Int?,
        message: String,
    ) = Frame(
        liveId = live.id,
        referenceId = reference.id,
        kind = Kind.TIME_DELTA,
        deltaSeconds = delta,
        estimated = false,
        atDistanceM = matched.alongM,
        lateralM = matched.lateral,
        liveSampleIndex = matched.liveIndex,
        referenceSampleIndex = matched.referenceIndex,
        causes = emptyList(),
        messageFr = message,
        scope = aligned.scope(delta, livePause, referencePause, null),
    )

    private data class PairHit(
        val live: GpsSample,
        val reference: GpsSample,
        val liveIndex: Int,
        val referenceIndex: Int,
        val alongM: Double,
        val lateral: Double,
    )

    private class Alignment(
        val coveredAllUsable: Boolean,
        val reversed: Boolean,
        val reliefBreak: Boolean,
        val interruption: String?,
        val lastAlong: Double?,
        val lastLiveIndex: Int?,
        val lastReferenceIndex: Int?,
        val fromM: Double?,
        val toM: Double?,
        val edgeFromM: Double?,
        val edgeToM: Double?,
        val lastDeltaSeconds: Int?,
        val usableCount: Int,
    ) {
        fun scope(globalDelta: Int?, livePause: Int?, referencePause: Int?, interruption: String?) = Scope(
            globalDeltaSeconds = globalDelta,
            currentFromM = edgeFromM,
            currentToM = edgeToM,
            currentDeltaSeconds = lastDeltaSeconds,
            lastComparableFromM = fromM,
            lastComparableToM = toM,
            lastComparableDeltaSeconds = lastDeltaSeconds,
            livePauseSeconds = livePause,
            referencePauseSeconds = referencePause,
            movingDeltaSeconds = moving(globalDelta, livePause, referencePause),
            interruptionFr = interruption,
            futureInvented = false,
        )
    }

    private fun moving(globalDelta: Int?, livePause: Int?, referencePause: Int?): Int? {
        if (globalDelta == null || livePause == null || referencePause == null) return null
        return globalDelta - (livePause - referencePause)
    }

    private fun align(
        live: RecordingSummary,
        liveMarks: List<OutingMark>,
        reference: RecordingSummary,
        referenceMarks: List<OutingMark>,
    ): Alignment {
        val past = reference.samples.mapIndexedNotNull { index, sample ->
            if (usable(sample)) index to sample else null
        }
        if (past.size < 2) {
            return Alignment(false, false, false, "Référence sans deux points acceptés.", null, null, null, null, null, null, null, null, 0)
        }
        val index = AtlasSpatial.points(past.map { it.first to GeoPoint(it.second.lat, it.second.lon) })
        var along = 0.0
        val alongOf = DoubleArray(reference.samples.size)
        val edgeFrom = DoubleArray(reference.samples.size)
        var previous: GpsSample? = null
        for ((sampleIndex, sample) in past) {
            val before = previous
            edgeFrom[sampleIndex] = along
            if (before != null) along += RouteMath.distance(point(before), point(sample))
            alongOf[sampleIndex] = along
            previous = sample
        }
        val liveStart = liveMarks.firstOrNull { it.kind == OutingMarkKind.START }?.timeMs
        val refStart = referenceMarks.firstOrNull { it.kind == OutingMarkKind.START }?.timeMs
        val usableLive = live.samples.withIndex().filter { usable(it.value) }
        var last: PairHit? = null
        var fromM: Double? = null
        var reversed = false
        var relief = false
        var interruption: String? = null
        var previousTime = Long.MIN_VALUE
        var covered = true
        var lastDelta: Int? = null
        for ((liveIndex, sample) in usableLive) {
            if (sample.timeMs < previousTime) {
                interruption = "Horodatage incohérent sur la trace en cours. Le fantôme s'arrête avant ce point."
                covered = false
                break
            }
            previousTime = sample.timeMs
            val chosen = index.nearestWithin(point(sample), NEAR_M)
            if (chosen == null) {
                interruption = "La trace quitte la sortie de référence, ou les points sont trop espacés. Dernière section comparable conservée, sans prolongement."
                covered = false
                break
            }
            val old = reference.samples[chosen]
            val gap = RouteMath.distance(point(sample), point(old))
            val at = alongOf[chosen]
            if (last != null && at + BACK_M < last.alongM) {
                reversed = true
                interruption = "Le passage repart en sens inverse. Aucun avantage n'est compté sur ce retour."
                covered = false
                break
            }
            if (last != null) {
                val step = RouteMath.distance(point(last.live), point(sample))
                val advance = at - last.alongM
                if (advance > step + 40.0) {
                    interruption = "La corde entre deux points saute une partie du parcours. Boucle raccourcie ou détour non comparé. Aucune position future n'est ajoutée."
                    covered = false
                    break
                }
            }
            val liveZ = sample.elevationM
            val oldZ = old.elevationM
            if (liveZ != null && oldZ != null && abs(liveZ - oldZ) > 20.0) {
                relief = true
                interruption = "Le relief diverge de plus de 20 m. La comparaison s'arrête avant ce point."
                covered = false
                break
            }
            if (fromM == null) fromM = at
            lastDelta = if (liveStart != null && refStart != null && sample.timeMs >= liveStart && old.timeMs >= refStart) {
                (((sample.timeMs - liveStart) - (old.timeMs - refStart)) / 1000).toInt()
            } else {
                null
            }
            last = PairHit(sample, old, liveIndex, chosen, at, gap)
        }
        if (usableLive.isEmpty()) {
            covered = false
            interruption = "Aucun point précis sur la trace en cours."
        }
        val edge = last?.let { hit -> edgeFrom[hit.referenceIndex] to hit.alongM }
        return Alignment(
            coveredAllUsable = covered && usableLive.isNotEmpty(),
            reversed = reversed,
            reliefBreak = relief,
            interruption = interruption,
            lastAlong = last?.alongM,
            lastLiveIndex = last?.liveIndex,
            lastReferenceIndex = last?.referenceIndex,
            fromM = fromM,
            toM = last?.alongM,
            edgeFromM = edge?.first,
            edgeToM = edge?.second,
            lastDeltaSeconds = lastDelta,
            usableCount = usableLive.size,
        )
    }

    private fun match(live: RecordingSummary, reference: RecordingSummary): PairHit? {
        val past = reference.samples.mapIndexedNotNull { index, sample ->
            if (usable(sample)) index to sample else null
        }
        if (past.size < 2) return null
        val index = AtlasSpatial.points(past.map { it.first to point(it.second) })
        var along = 0.0
        val alongOf = DoubleArray(reference.samples.size)
        var previous: GpsSample? = null
        for ((sampleIndex, sample) in past) {
            val before = previous
            if (before != null) along += RouteMath.distance(point(before), point(sample))
            alongOf[sampleIndex] = along
            previous = sample
        }
        var best: PairHit? = null
        for ((liveIndex, sample) in live.samples.withIndex()) {
            if (!usable(sample)) continue
            val here = point(sample)
            val chosenIndex = index.nearestWithin(here, NEAR_M) ?: return null
            val old = reference.samples[chosenIndex]
            val lateral = RouteMath.distance(here, point(old))
            best = PairHit(sample, old, liveIndex, chosenIndex, alongOf[chosenIndex], lateral)
        }
        return best
    }

    private fun usable(sample: GpsSample) =
        sample.use == SampleUse.ACCEPTED && sample.accuracyM?.let { it.isFinite() && it in 0.0..AtlasFollow.MAX_ACCURACY_M } == true

    private fun acceptedPoints(samples: List<GpsSample>) =
        samples.filter(::usable).map { GeoPoint(it.lat, it.lon, it.elevationM) }

    private fun point(sample: GpsSample) = GeoPoint(sample.lat, sample.lon, sample.elevationM)

    private fun pauseSeconds(marks: List<OutingMark>): Int? {
        var opened: Long? = null
        var sum = 0L
        for (mark in marks.sortedBy { it.timeMs }) {
            when (mark.kind) {
                OutingMarkKind.PAUSE -> if (opened == null) opened = mark.timeMs
                OutingMarkKind.RESUME, OutingMarkKind.STOP, OutingMarkKind.INTERRUPT -> {
                    val start = opened
                    if (start != null && mark.timeMs >= start) sum += mark.timeMs - start
                    opened = null
                }
                else -> Unit
            }
        }
        if (opened != null) return null
        return (sum / 1000).toInt()
    }

    private fun refuse(
        live: RecordingSummary,
        reference: RecordingSummary,
        kind: Kind,
        cause: GeoCause,
        message: String,
        livePause: Int?,
        referencePause: Int?,
        interruption: String,
    ) = Frame(
        liveId = live.id,
        referenceId = reference.id,
        kind = kind,
        deltaSeconds = null,
        estimated = false,
        atDistanceM = null,
        lateralM = null,
        liveSampleIndex = null,
        referenceSampleIndex = null,
        causes = listOf(cause),
        messageFr = message,
        scope = Scope(
            globalDeltaSeconds = null,
            currentFromM = null,
            currentToM = null,
            currentDeltaSeconds = null,
            lastComparableFromM = null,
            lastComparableToM = null,
            lastComparableDeltaSeconds = null,
            livePauseSeconds = livePause,
            referencePauseSeconds = referencePause,
            movingDeltaSeconds = null,
            interruptionFr = interruption,
            futureInvented = false,
        ),
    )
}
