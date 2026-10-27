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
 * Aucune position n'est inventée entre deux échantillons. Aucun concurrent fictif.
 * L'Experience dessine ; ce cadre ne contient que des indices mesurés ou un refus.
 */
object AtlasGhost {
    enum class Kind {
        TIME_DELTA,
        DIFFERENT_PATH,
        ELEVATION_MISMATCH,
        UNMEASURED,
        GPS_INTERRUPT,
        RECORDED_EVENT,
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
    )

    fun frame(
        live: RecordingSummary,
        liveMarks: List<OutingMark>,
        reference: RecordingSummary,
        referenceMarks: List<OutingMark>,
        now: Long,
    ): Frame {
        if (liveMarks.any { it.kind == OutingMarkKind.INTERRUPT } || referenceMarks.any { it.kind == OutingMarkKind.INTERRUPT }) {
            return refuse(live, reference, Kind.GPS_INTERRUPT, GeoCause.GAP_OR_DISCONTINUITY,
                "Interruption GPS enregistrée. Le fantôme s'arrête, il ne reconstruit pas la trace.")
        }
        if (live.phase == RecorderPhase.PAUSED) {
            return refuse(live, reference, Kind.RECORDED_EVENT, GeoCause.GAP_OR_DISCONTINUITY,
                "Pause enregistrée. Aucun écart n'est estimé pendant qu'on est arrêté.")
        }
        val referenceLine = acceptedPoints(reference.samples)
        if (referenceLine.size < 2) {
            return refuse(live, reference, Kind.UNMEASURED, GeoCause.GEOMETRY_INSUFFICIENT,
                "La sortie passée n'a pas deux points acceptés. Pas de fantôme.")
        }
        val follow = AtlasFollow.compare(referenceLine, live, liveMarks, routeKey = reference.id)
        if (follow.verdict != AtlasFollow.Verdict.SAME_DIRECTION) {
            val kind = if (follow.verdict == AtlasFollow.Verdict.REVERSED) Kind.DIFFERENT_PATH else Kind.DIFFERENT_PATH
            return Frame(
                liveId = live.id,
                referenceId = reference.id,
                kind = kind,
                deltaSeconds = null,
                estimated = false,
                atDistanceM = follow.followedM,
                lateralM = null,
                liveSampleIndex = null,
                referenceSampleIndex = null,
                causes = (follow.causes + GeoCause.GAP_OR_DISCONTINUITY).distinct(),
                messageFr = "Parcours différent ou incomplet. Aucun écart de temps n'est annoncé. " +
                    follow.notes.firstOrNull().orEmpty(),
            )
        }
        val matched = match(live, reference)
        if (matched == null) {
            return refuse(live, reference, Kind.UNMEASURED, GeoCause.GEOMETRY_INSUFFICIENT,
                "Même corridor, mais pas de paire d'échantillons assez proche pour un écart.")
        }
        val liveZ = matched.live.elevationM
        val oldZ = matched.reference.elevationM
        if (liveZ != null && oldZ != null && abs(liveZ - oldZ) > 20.0) {
            return Frame(
                liveId = live.id,
                referenceId = reference.id,
                kind = Kind.ELEVATION_MISMATCH,
                deltaSeconds = null,
                estimated = false,
                atDistanceM = matched.alongM,
                lateralM = matched.lateral,
                liveSampleIndex = matched.liveIndex,
                referenceSampleIndex = matched.referenceIndex,
                causes = listOf(GeoCause.RELIEF_NOT_COMPARABLE),
                messageFr = "Dénivelé différent de plus de 20 m au point le plus proche. L'écart de temps est suspendu.",
            )
        }
        if (live.kind == OutdoorKind.RUN && reference.kind == OutdoorKind.RUN) {
            val opponent = RunningOpponentEngine.read(
                RunningOpponent(recordingId = live.id, referenceId = reference.id),
                live, liveMarks, now, reference, referenceMarks,
            )
            if (opponent.deltaSeconds == null) {
                return refuse(live, reference, Kind.UNMEASURED, GeoCause.GEOMETRY_INSUFFICIENT,
                    "Le moteur de duel existant ne confirme pas d'écart. ${opponent.message}")
            }
            return Frame(
                liveId = live.id,
                referenceId = reference.id,
                kind = Kind.TIME_DELTA,
                deltaSeconds = opponent.deltaSeconds,
                estimated = false,
                atDistanceM = opponent.passageM,
                lateralM = matched.lateral,
                liveSampleIndex = matched.liveIndex,
                referenceSampleIndex = matched.referenceIndex,
                causes = emptyList(),
                messageFr = "Écart lu sur les deux enregistrements, au point mesuré le plus proche. ${opponent.message}",
            )
        }
        val liveStart = liveMarks.firstOrNull { it.kind == OutingMarkKind.START }?.timeMs
        val refStart = referenceMarks.firstOrNull { it.kind == OutingMarkKind.START }?.timeMs
        if (liveStart == null || refStart == null) {
            return refuse(live, reference, Kind.UNMEASURED, GeoCause.GEOMETRY_INSUFFICIENT,
                "Heure de départ manquante. L'écart de temps n'est pas estimé.")
        }
        val delta = ((matched.live.timeMs - liveStart) - (matched.reference.timeMs - refStart)) / 1000
        return Frame(
            liveId = live.id,
            referenceId = reference.id,
            kind = Kind.TIME_DELTA,
            deltaSeconds = delta.toInt(),
            estimated = false,
            atDistanceM = matched.alongM,
            lateralM = matched.lateral,
            liveSampleIndex = matched.liveIndex,
            referenceSampleIndex = matched.referenceIndex,
            causes = emptyList(),
            messageFr = "Écart entre deux heures enregistrées sur le même chemin. Pas une estimation.",
        )
    }

    private data class PairHit(
        val live: GpsSample,
        val reference: GpsSample,
        val liveIndex: Int,
        val referenceIndex: Int,
        val alongM: Double,
        val lateral: Double,
    )

    private fun match(live: RecordingSummary, reference: RecordingSummary): PairHit? {
        val past = reference.samples.mapIndexedNotNull { index, sample ->
            if (usable(sample)) index to sample else null
        }
        if (past.size < 2) return null
        var along = 0.0
        val alongOf = DoubleArray(reference.samples.size)
        var previous: GpsSample? = null
        for ((index, sample) in past) {
            val before = previous
            if (before != null) along += RouteMath.distance(point(before), point(sample))
            alongOf[index] = along
            previous = sample
        }
        var best: PairHit? = null
        for ((liveIndex, sample) in live.samples.withIndex()) {
            if (!usable(sample)) continue
            val here = point(sample)
            var chosen: Pair<Int, GpsSample>? = null
            var lateral = Double.MAX_VALUE
            for ((index, old) in past) {
                val gap = RouteMath.distance(here, point(old))
                if (gap <= 20.0 && gap < lateral) {
                    lateral = gap
                    chosen = index to old
                }
            }
            val hit = chosen ?: return null
            best = PairHit(sample, hit.second, liveIndex, hit.first, alongOf[hit.first], lateral)
        }
        return best
    }

    private fun usable(sample: GpsSample) =
        sample.use == SampleUse.ACCEPTED && sample.accuracyM?.let { it.isFinite() && it in 0.0..AtlasFollow.MAX_ACCURACY_M } == true

    private fun acceptedPoints(samples: List<GpsSample>) =
        samples.filter(::usable).map { GeoPoint(it.lat, it.lon, it.elevationM) }

    private fun point(sample: GpsSample) = GeoPoint(sample.lat, sample.lon, sample.elevationM)

    private fun refuse(
        live: RecordingSummary,
        reference: RecordingSummary,
        kind: Kind,
        cause: GeoCause,
        message: String,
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
    )
}
