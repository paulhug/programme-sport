package com.programmesport

import com.programmesport.outing.GpsSample
import com.programmesport.outing.OutingMark
import com.programmesport.outing.OutingMarkKind
import com.programmesport.outing.RecordingSummary
import com.programmesport.outing.SampleUse
import kotlin.math.abs

/**
 * Compare un itinéraire déjà calculé à une trace Outdoor déjà enregistrée.
 * N'écrit pas de journal et ne crée pas de point.
 *
 * Un point proche n'est une preuve de passage que s'il est accepté, précis,
 * et que le pas réel n'est pas une corde plus courte que le tracé.
 * Le sens inverse n'est pas compté comme le sens prévu.
 */
object AtlasFollow {
    const val CORRIDOR_M = 25.0
    const val MAX_ACCURACY_M = 20.0
    private const val MAX_STEP_MS = 15_000L
    private const val BACK_NOISE_M = 15.0

    enum class Verdict { SAME_DIRECTION, REVERSED, NOT_THE_SAME, INSUFFICIENT }

    data class SegmentUse(
        val segmentId: String,
        val fromM: Double,
        val toM: Double,
        val routeM: Double,
        val followedM: Double,
        val reversedM: Double,
        val activeSeconds: Int?,
        val gradePercent: Double?,
        val causes: List<GeoCause>,
    )

    data class Report(
        val verdict: Verdict,
        val routeM: Double,
        val followedM: Double,
        val reversedM: Double,
        val activeSeconds: Int?,
        val segments: List<SegmentUse>,
        val causes: List<GeoCause>,
        val notes: List<String>,
        val syntheticGeometry: Boolean,
    )

    fun compare(
        routePoints: List<GeoPoint>,
        recording: RecordingSummary,
        marks: List<OutingMark>,
        segments: List<AtlasSegmentEffort.Segment> = emptyList(),
        routeKey: String = recording.id,
    ): Report {
        require(routePoints.size in 2..20_000 && routePoints.all { it.valid() }) { "Itinéraire refusé." }
        require(recording.samples.size <= 20_000) { "Trace trop longue pour une comparaison en mémoire." }
        val edges = edges(routePoints)
        val routeM = edges.sumOf { it.length }
        val pauses = pauseRanges(marks)
        val interrupted = marks.any { it.kind == OutingMarkKind.INTERRUPT }
        val notes = mutableListOf<String>()
        val causes = mutableListOf<GeoCause>()
        if (interrupted) {
            causes += GeoCause.GAP_OR_DISCONTINUITY
            notes += "Interruption enregistrée : la suite n'est pas reconstruite."
        }
        var followed = 0.0
        var reversed = 0.0
        var activeMs = 0L
        var activeKnown = true
        var cursor = 0.0
        var reverseCursor = routeM
        var previous: Hit? = null
        val covered = DoubleArray(segments.size)
        val reversedCovered = DoubleArray(segments.size)
        val activeOn = LongArray(segments.size)
        var proofs = 0
        for ((index, sample) in recording.samples.withIndex()) {
            if (sample.use == SampleUse.PAUSED || inPause(sample.timeMs, pauses)) {
                notes += "Pause enregistrée : ce temps n'est pas du temps actif."
                previous = null
                continue
            }
            if (sample.use != SampleUse.ACCEPTED) {
                if (sample.use == SampleUse.LOW_ACCURACY || sample.use == SampleUse.GAP || sample.use == SampleUse.JUMP) {
                    causes += GeoCause.GAP_OR_DISCONTINUITY
                    notes += "Échantillon ${sample.use.name.lowercase()} : pas une preuve de passage."
                }
                previous = null
                continue
            }
            val accuracy = sample.accuracyM
            if (accuracy == null || !accuracy.isFinite() || accuracy !in 0.0..MAX_ACCURACY_M) {
                causes += GeoCause.GAP_OR_DISCONTINUITY
                notes += "Précision absente ou supérieure à ${MAX_ACCURACY_M.toInt()} m : passage non prouvé."
                previous = null
                continue
            }
            val hit = locate(GeoPoint(sample.lat, sample.lon), edges) ?: continue
            if (hit.lateral > CORRIDOR_M) {
                notes += "Point hors du corridor de ${CORRIDOR_M.toInt()} m : ce n'est pas le tracé."
                previous = null
                continue
            }
            if (hit.ambiguous) {
                causes += GeoCause.GAP_OR_DISCONTINUITY
                notes += "Aller-retour ou boucle sur le même corridor : la proximité ne dit pas quel sens est suivi."
                previous = null
                continue
            }
            proofs += 1
            val prior = previous
            if (prior != null) {
                val dt = sample.timeMs - prior.timeMs
                val routeAdvance = hit.alongM - prior.alongM
                val step = RouteMath.distance(prior.point, GeoPoint(sample.lat, sample.lon))
                val timed = dt in 1..MAX_STEP_MS
                if (dt > MAX_STEP_MS) {
                    causes += GeoCause.GAP_OR_DISCONTINUITY
                    notes += "Trou de temps entre deux points acceptés : l'intervalle n'est pas rempli."
                    activeKnown = false
                }
                when {
                    routeAdvance >= -BACK_NOISE_M && step + 40.0 < routeAdvance -> {
                        notes += "Corde trop courte pour prouver le tronçon intermédiaire. Rien n'est ajouté."
                        causes += GeoCause.GAP_OR_DISCONTINUITY
                    }
                    routeAdvance >= -BACK_NOISE_M -> {
                        val gained = maxOf(0.0, hit.alongM - cursor)
                        if (gained > 0.0 && step + 40.0 >= gained) {
                            paint(segments, covered, cursor, cursor + gained)
                            followed += gained
                            cursor = maxOf(cursor, hit.alongM)
                            if (hit.alongM + 20.0 < prior.alongM) {
                                notes += "Retour ou boucle : les mètres déjà comptés ne sont pas additionnés une seconde fois."
                            }
                        }
                            if (timed) {
                            activeMs += dt
                            paintTime(segments, activeOn, prior.alongM, hit.alongM, dt)
                        }
                    }
                    else -> {
                        val back = maxOf(0.0, reverseCursor - hit.alongM)
                        if (back > 0.0) {
                            paint(segments, reversedCovered, hit.alongM, hit.alongM + back)
                            reversed += back
                            reverseCursor = hit.alongM
                        }
                        notes += "Progression à rebours du tracé. Elle n'est pas comptée dans le sens prévu."
                        if (timed) activeKnown = false
                    }
                }
            }
            previous = Hit(GeoPoint(sample.lat, sample.lon), hit.alongM, sample.timeMs, index)
        }
        if (proofs < 2) {
            causes += GeoCause.GEOMETRY_INSUFFICIENT
            notes += "Moins de deux points précis sur le tracé : suivi indécidable."
        }
        val segmentUses = if (segments.isEmpty()) emptyList() else segments.mapIndexed { i, segment ->
            val grade = segment.meanGradePercent
            val noProof = covered[i] <= 1.0 && reversedCovered[i] <= 1.0
            SegmentUse(
                segmentId = AtlasContract.idOf(routeKey, segment),
                fromM = segment.fromM,
                toM = segment.toM,
                routeM = segment.distanceM,
                followedM = covered[i],
                reversedM = reversedCovered[i],
                activeSeconds = if (activeOn[i] > 0) (activeOn[i] / 1000).toInt() else if (noProof) null else 0,
                gradePercent = grade,
                causes = if (noProof) listOf(GeoCause.GEOMETRY_INSUFFICIENT) else emptyList(),
            )
        }
        val verdict = when {
            proofs < 2 || interrupted && followed < routeM * 0.5 -> Verdict.INSUFFICIENT
            reversed > followed && reversed > routeM * 0.5 -> Verdict.REVERSED
            routeM > 0.0 && followed >= routeM * 0.85 && reversed < routeM * 0.15 -> Verdict.SAME_DIRECTION
            else -> Verdict.NOT_THE_SAME
        }
        if (verdict == Verdict.REVERSED) notes += "Le parcours a été suivi à l'envers. Ce n'est pas le même sens."
        if (verdict == Verdict.NOT_THE_SAME) notes += "La trace et l'itinéraire ne décrivent pas le même chemin."
        return Report(
            verdict = verdict,
            routeM = routeM,
            followedM = followed,
            reversedM = reversed,
            activeSeconds = if (activeKnown && activeMs > 0) (activeMs / 1000).toInt() else null,
            segments = segmentUses,
            causes = causes.distinct(),
            notes = notes.distinct(),
            syntheticGeometry = false,
        )
    }

    private class Edge(val a: GeoPoint, val b: GeoPoint, val fromM: Double, val length: Double)
    private data class Placed(val alongM: Double, val lateral: Double, val ambiguous: Boolean)
    private data class Hit(val point: GeoPoint, val alongM: Double, val timeMs: Long, val index: Int)

    private fun edges(points: List<GeoPoint>): List<Edge> {
        var along = 0.0
        return points.zipWithNext().map { (a, b) ->
            val length = RouteMath.distance(a, b)
            val edge = Edge(a, b, along, length)
            along += length
            edge
        }
    }

    private fun locate(point: GeoPoint, edges: List<Edge>): Placed? {
        var best: Placed? = null
        for (edge in edges) {
            if (edge.length <= 0.0) continue
            val (lateral, fraction) = RouteItinerary.segmentDistance(point, edge.a, edge.b)
            val along = edge.fromM + edge.length * fraction
            if (best == null || lateral < best.lateral) best = Placed(along, lateral, false)
        }
        return best?.copy(ambiguous = best.let { chosen ->
            edges.any { edge ->
                if (edge.length <= 0.0) return@any false
                val (lateral, fraction) = RouteItinerary.segmentDistance(point, edge.a, edge.b)
                lateral <= CORRIDOR_M && abs((edge.fromM + edge.length * fraction) - chosen.alongM) > 30.0
            }
        })
    }

    private fun pauseRanges(marks: List<OutingMark>): List<LongRange> {
        val ranges = mutableListOf<LongRange>()
        var opened: Long? = null
        for (mark in marks.sortedBy { it.timeMs }) {
            when (mark.kind) {
                OutingMarkKind.PAUSE -> if (opened == null) opened = mark.timeMs
                OutingMarkKind.RESUME, OutingMarkKind.STOP, OutingMarkKind.INTERRUPT -> {
                    val start = opened
                    if (start != null && mark.timeMs >= start) ranges += start..mark.timeMs
                    opened = null
                }
                else -> Unit
            }
        }
        return ranges
    }

    private fun inPause(timeMs: Long, ranges: List<LongRange>) = ranges.any { timeMs in it }

    private fun paint(segments: List<AtlasSegmentEffort.Segment>, into: DoubleArray, from: Double, to: Double) {
        if (to <= from) return
        for (i in segments.indices) {
            val segment = segments[i]
            val start = maxOf(from, segment.fromM)
            val end = minOf(to, segment.toM)
            if (end > start) into[i] += end - start
        }
    }

    private fun paintTime(segments: List<AtlasSegmentEffort.Segment>, into: LongArray, from: Double, to: Double, dt: Long) {
        if (segments.isEmpty() || dt <= 0) return
        val span = maxOf(1.0, kotlin.math.abs(to - from))
        for (i in segments.indices) {
            val segment = segments[i]
            val start = maxOf(minOf(from, to), segment.fromM)
            val end = minOf(maxOf(from, to), segment.toM)
            if (end > start) into[i] += (dt * ((end - start) / span)).toLong()
        }
    }
}
