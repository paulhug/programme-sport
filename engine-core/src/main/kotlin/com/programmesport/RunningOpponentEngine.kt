package com.programmesport

import com.programmesport.outing.*
import kotlin.math.abs
import kotlin.math.roundToInt

/** An elapsed-time comparison, never an invented historical trajectory or instant speed. */
object RunningOpponentEngine {
    const val KIND = "running_opponent"
    data class Passage(val kilometre: Int, val measuredM: Double, val elapsedSeconds: Int)
    data class Reading(
        val message: String,
        val deltaSeconds: Int? = null,
        val targetPace: Int? = null,
        val passageM: Double? = null,
        val passages: List<Passage> = emptyList(),
    )
    fun valid(x: RunningOpponent) = x.recordingId.length in 1..100 &&
        if (x.referenceId != null) x.referenceId!!.length in 1..100 && x.referenceId != x.recordingId &&
            x.distanceM == null && x.targetSeconds == null
        else x.distanceM?.let { it.isFinite() && it in 100.0..100_000.0 } == true &&
            x.targetSeconds?.let { it in 60..86_400 && it * 1000.0 / x.distanceM!! in 120.0..3600.0 } == true

    private fun point(s: GpsSample) = GeoPoint(s.lat, s.lon)
    private fun usable(s: GpsSample) = s.use in setOf(SampleUse.ACCEPTED, SampleUse.STILL) &&
        s.accuracyM?.let { it.isFinite() && it in 0.0..20.0 } == true
    private fun complete(samples: List<GpsSample>) = samples.isNotEmpty() &&
        samples.all { it.use == SampleUse.PAUSED || usable(it) }
    /** Accepted edges only, with the same pause boundaries as the canonical recorder. */
    private fun distances(summary: RecordingSummary, marks: List<OutingMark>): List<Double>? {
        var distance = 0.0
        val values = summary.samples.mapIndexed { i, sample ->
            if (i > 0 && sample.use == SampleUse.ACCEPTED) {
                val previous = summary.samples[i-1]
                val boundary = marks.any { it.kind in setOf(OutingMarkKind.PAUSE, OutingMarkKind.RESUME, OutingMarkKind.INTERRUPT) &&
                    (it.afterSamples?.let { count -> count == i } ?: (it.timeMs in previous.timeMs..sample.timeMs)) }
                if (!boundary) distance += RouteMath.distance(point(previous), point(sample))
            }
            distance
        }
        // Refuse when the raw timeline cannot reproduce the canonical distance.
        return values.takeIf { abs(distance-summary.distanceM) <= .01 }
    }

    fun read(
        intent: RunningOpponent, current: RecordingSummary, marks: List<OutingMark>,
        now: Long, reference: RecordingSummary? = null, referenceMarks: List<OutingMark> = emptyList(),
    ): Reading {
        if (!valid(intent) || current.id != intent.recordingId || current.kind != OutdoorKind.RUN)
            return Reading("Comparaison indisponible pour cet enregistrement.")
        val pace = intent.targetSeconds?.let { (it * 1000.0 / intent.distanceM!!).roundToInt() }
        fun unavailable(text: String) = Reading(text, targetPace = pace)
        if (current.phase == RecorderPhase.PAUSED) return unavailable("Comparaison suspendue pendant la pause ; le temps total continue de compter.")
        if (marks.any { it.kind == OutingMarkKind.INTERRUPT })
            return unavailable("Enregistrement interrompu : comparaison indisponible, sans reconstruction.")
        val start = marks.firstOrNull { it.kind == OutingMarkKind.START }?.timeMs
            ?: return unavailable("Heure de départ manquante.")
        val sample = current.samples.lastOrNull() ?: return unavailable("En attente de positions précises.")
        if (!usable(sample)) return unavailable("En attente d’une position précise après la pause.")
        val measuredUntil = if (current.phase == RecorderPhase.STOPPED)
            marks.lastOrNull { it.kind == OutingMarkKind.STOP }?.timeMs ?: now else now
        if (current.samples.size > 20_000 || !complete(current.samples) ||
            measuredUntil < sample.timeMs || measuredUntil - sample.timeMs > 10_000)
            return unavailable("Trace imprécise, interrompue ou position ancienne : aucun écart annoncé.")
        if (sample.timeMs < start) return unavailable("Horloge de position incohérente.")
        val elapsed = (sample.timeMs - start) / 1000.0
        val liveDistances = distances(current, marks) ?: return unavailable("Distance et chronologie ne concordent pas.")
        var nextKm = 1
        val passages = current.samples.mapIndexedNotNull { i, p ->
            if (liveDistances[i] >= nextKm * 1000.0) {
                val km = nextKm
                nextKm = (liveDistances[i] / 1000).toInt() + 1
                Passage(km, liveDistances[i], ((p.timeMs-start)/1000).toInt())
            } else null
        }
        if (intent.referenceId == null) {
            val distance = current.distanceM
            val targetDistance = requireNotNull(intent.distanceM)
            if (distance < 50) return unavailable("Attendez au moins 50 mètres mesurés.")
            if (distance > targetDistance) {
                val index = liveDistances.indexOfFirst { it >= targetDistance }
                val seconds = (current.samples[index].timeMs-start)/1000
                return Reading("Distance cible franchie : premier point disponible à ${number(liveDistances[index])} m, $seconds secondes écoulées. Le temps exact à la distance cible n’est pas interpolé.",
                    targetPace = pace, passageM = liveDistances[index], passages = passages)
            }
            val expected = intent.targetSeconds!! * distance / targetDistance
            val delta = (elapsed - expected).roundToInt()
            return Reading(words(delta) + " sur la cible régulière, au dernier point mesuré. Pauses comprises.",
                delta, pace, distance, passages)
        }
        val past = reference ?: return unavailable("Trace de référence absente ou supprimée.")
        if (past.id != intent.referenceId || past.kind != OutdoorKind.RUN || past.phase != RecorderPhase.STOPPED ||
            past.samples.size > 20_000 || !complete(past.samples) || referenceMarks.any { it.kind == OutingMarkKind.INTERRUPT })
            return unavailable("Performance antérieure incomplète ou imprécise : comparaison refusée.")
        val pastStart = referenceMarks.firstOrNull { it.kind == OutingMarkKind.START }?.timeMs
            ?: return unavailable("Départ de la performance antérieure manquant.")
        val cumulative = distances(past, referenceMarks) ?: return unavailable("Chronologie de référence non comparable.")
        // Match the whole measured prefix, in order. No shortcut or different course can earn a lead.
        var position = 0
        for ((i, p) in current.samples.withIndex()) {
            if (p.use == SampleUse.PAUSED) continue
            val liveDistance = liveDistances[i]
            val candidates = (position until past.samples.size).asSequence()
                .takeWhile { cumulative[it] <= liveDistance + 40 }
                .filter { usable(past.samples[it]) && abs(cumulative[it] - liveDistance) <= 40 &&
                    RouteMath.distance(point(p), point(past.samples[it])) <= 20 }
                .toList()
            if (candidates.isEmpty()) return unavailable("Écart de parcours ou données trop espacées : comparaison suspendue.")
            position = candidates.minBy { RouteMath.distance(point(p), point(past.samples[it])) }
            val altitude = p.elevationM
            val oldAltitude = past.samples[position].elevationM
            if (altitude != null && oldAltitude != null && abs(altitude - oldAltitude) > 20)
                return unavailable("Dénivelé différent ou altitude incertaine : comparaison suspendue.")
        }
        val matched = past.samples[position]
        if (current.distanceM < 50 || matched.timeMs < pastStart)
            return unavailable("Pas encore de passage comparable.")
        val delta = (elapsed - (matched.timeMs - pastStart) / 1000.0).roundToInt()
        return Reading("Écart estimé : " + words(delta) + " au point enregistré le plus proche (tolérance 20 m). Temps total, pauses comprises." +
            if (current.elevationPartial || past.elevationPartial) " Dénivelé non entièrement vérifié." else "",
            delta, passageM = cumulative[position], passages = passages)
    }
    private fun words(delta: Int) = when {
        delta < 0 -> "${-delta} secondes d’avance"
        delta > 0 -> "$delta secondes de retard"
        else -> "Même temps"
    }
}
