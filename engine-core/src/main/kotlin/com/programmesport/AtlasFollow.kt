package com.programmesport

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
 * La grille de [AtlasSpatial] répond la même chose que le balayage complet.
 */
object AtlasFollow {
    const val CORRIDOR_M = 25.0
    const val MAX_ACCURACY_M = 20.0
    private const val MAX_STEP_MS = 15_000L
    private const val BACK_NOISE_M = 15.0
    private const val AMBIGUITY_M = 30.0
    /** Au-delà, le point n'accuse pas un tronçon : il n'est simplement pas sur ce tracé. */
    private const val BESIDE_M = 100.0

    enum class LocateMode { INDEXED, EXHAUSTIVE }

    enum class Verdict { SAME_DIRECTION, REVERSED, NOT_THE_SAME, INSUFFICIENT }

    /** Ce qu'on peut dire d'une section, sans trancher quand la preuve manque. */
    enum class Passage { FOLLOWED, PARTIAL, REVERSED, UNKNOWN, INCOMPATIBLE }

    data class Doubt(val cause: GeoCause, val becauseFr: String, val knownFr: String)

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
        val passage: Passage,
        val becauseFr: String,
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
        val passage: Passage,
        val doubts: List<Doubt>,
    )

    fun compare(
        routePoints: List<GeoPoint>,
        recording: RecordingSummary,
        marks: List<OutingMark>,
        segments: List<AtlasSegmentEffort.Segment> = emptyList(),
        routeKey: String = recording.id,
        locateMode: LocateMode = LocateMode.INDEXED,
    ): Report {
        require(routePoints.size in 2..20_000 && routePoints.all { it.valid() }) { "Itinéraire refusé." }
        require(recording.samples.size <= 20_000) { "Trace trop longue pour une comparaison en mémoire." }
        val spatial = AtlasSpatial.build(routePoints)
        val routeM = spatial.segments.fold(0.0) { sum, segment -> sum + segment.length }
        val pauses = pauseRanges(marks)
        val interrupted = marks.any { it.kind == OutingMarkKind.INTERRUPT }
        val notes = mutableListOf<String>()
        val causes = mutableListOf<GeoCause>()
        val doubts = mutableListOf<Doubt>()
        if (interrupted) {
            causes += GeoCause.GAP_OR_DISCONTINUITY
            notes += "Interruption enregistrée : la suite n'est pas reconstruite."
            doubts += Doubt(
                GeoCause.GAP_OR_DISCONTINUITY,
                "Une interruption est marquée. Le trou n'est pas rempli.",
                "Les points acceptés avant l'interruption restent lisibles.",
            )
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
        val ambiguousOn = BooleanArray(segments.size)
        val besideOn = BooleanArray(segments.size)
        var proofs = 0
        var offCorridor = 0
        var ambiguousHits = 0
        var imprecise = 0
        var backward = 0
        var sparse = 0
        var shortChord = 0
        var pausesSeen = 0
        for ((index, sample) in recording.samples.withIndex()) {
            if (sample.use == SampleUse.PAUSED || inPause(sample.timeMs, pauses)) {
                notes += "Pause enregistrée : ce temps n'est pas du temps actif."
                pausesSeen += 1
                previous = null
                continue
            }
            if (sample.use != SampleUse.ACCEPTED) {
                if (sample.use == SampleUse.LOW_ACCURACY || sample.use == SampleUse.GAP || sample.use == SampleUse.JUMP) {
                    causes += GeoCause.GAP_OR_DISCONTINUITY
                    notes += "Échantillon ${sample.use.name.lowercase()} : pas une preuve de passage."
                    imprecise += 1
                }
                previous = null
                continue
            }
            val accuracy = sample.accuracyM
            if (accuracy == null || !accuracy.isFinite() || accuracy !in 0.0..MAX_ACCURACY_M) {
                causes += GeoCause.GAP_OR_DISCONTINUITY
                notes += "Précision absente ou supérieure à ${MAX_ACCURACY_M.toInt()} m : passage non prouvé."
                imprecise += 1
                previous = null
                continue
            }
            val here = GeoPoint(sample.lat, sample.lon)
            val hit = place(spatial, here, locateMode) ?: continue
            if (hit.lateral > CORRIDOR_M) {
                notes += "Point hors du corridor de ${CORRIDOR_M.toInt()} m : ce n'est pas le tracé."
                offCorridor += 1
                if (hit.lateral <= BESIDE_M) markSegment(segments, besideOn, hit.alongM)
                previous = null
                continue
            }
            if (hit.ambiguous) {
                causes += GeoCause.GAP_OR_DISCONTINUITY
                notes += "Aller-retour, boucle, croisement ou bifurcation dans le même corridor : la proximité ne dit pas quel sens est suivi."
                ambiguousHits += 1
                markSegment(segments, ambiguousOn, hit.alongM)
                previous = null
                continue
            }
            proofs += 1
            val prior = previous
            if (prior != null) {
                val dt = sample.timeMs - prior.timeMs
                if (dt < 0) {
                    backward += 1
                    causes += GeoCause.GAP_OR_DISCONTINUITY
                    notes += "Horodatage incohérent : l'échantillon est plus ancien que le précédent. Aucun mètre n'est ajouté pour ce pas."
                    continue
                }
                val routeAdvance = hit.alongM - prior.alongM
                val step = RouteMath.distance(prior.point, here)
                val timed = dt in 1..MAX_STEP_MS
                if (dt > MAX_STEP_MS) {
                    causes += GeoCause.GAP_OR_DISCONTINUITY
                    notes += "Trou de temps entre deux points acceptés : l'intervalle n'est pas rempli."
                    sparse += 1
                    activeKnown = false
                }
                when {
                    routeAdvance >= -BACK_NOISE_M && step + 40.0 < routeAdvance -> {
                        notes += "Corde trop courte pour prouver le tronçon intermédiaire. Rien n'est ajouté."
                        causes += GeoCause.GAP_OR_DISCONTINUITY
                        shortChord += 1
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
            previous = Hit(here, hit.alongM, sample.timeMs, index)
        }
        if (proofs < 2) {
            causes += GeoCause.GEOMETRY_INSUFFICIENT
            notes += "Moins de deux points précis sur le tracé : suivi indécidable."
        }
        if (ambiguousHits > 0) {
            doubts += Doubt(
                GeoCause.GAP_OR_DISCONTINUITY,
                "Plusieurs tronçons sont dans le corridor de ${CORRIDOR_M.toInt()} m, écartés de plus de ${AMBIGUITY_M.toInt()} m le long du tracé.",
                "Les points précis sont dans le corridor. Le sens et la branche ne sont pas tranchés. $ambiguousHits échantillon(s) laissés de côté.",
            )
        }
        if (sparse > 0) {
            doubts += Doubt(
                GeoCause.GAP_OR_DISCONTINUITY,
                "Échantillons trop rares : plus de ${MAX_STEP_MS / 1000} s entre deux points acceptés.",
                "Le temps actif de ces intervalles n'est pas publié. Les mètres ne sont comptés que si la corde couvre le tracé.",
            )
        }
        if (shortChord > 0) {
            doubts += Doubt(
                GeoCause.GAP_OR_DISCONTINUITY,
                "La corde entre deux points est trop courte pour le détour du tracé.",
                "Le détour n'est pas déclaré parcouru. Aucun point n'est inventé entre les deux échantillons.",
            )
        }
        if (backward > 0) {
            doubts += Doubt(
                GeoCause.GAP_OR_DISCONTINUITY,
                "Horodatage incohérent sur $backward pas.",
                "Ces pas ne contribuent ni aux mètres ni au temps actif.",
            )
        }
        if (pausesSeen > 0) {
            doubts += Doubt(
                GeoCause.GAP_OR_DISCONTINUITY,
                "Pause ou reprise : le temps arrêté n'est pas du temps de parcours.",
                "$pausesSeen échantillon(s) en pause. La trace reprend au point suivant accepté, sans combler le trou.",
            )
        }
        if (offCorridor > 0 && proofs < 2) {
            doubts += Doubt(
                GeoCause.GEOMETRY_INSUFFICIENT,
                "Les points précis restent hors du corridor de ${CORRIDOR_M.toInt()} m.",
                "$offCorridor point(s) écartés. Ce n'est pas une preuve d'un autre itinéraire nommé.",
            )
        }
        val segmentUses = if (segments.isEmpty()) emptyList() else segments.mapIndexed { i, segment ->
            val noProof = covered[i] <= 1.0 && reversedCovered[i] <= 1.0
            val passage = segmentPassage(segment.distanceM, covered[i], reversedCovered[i], ambiguousOn[i], besideOn[i])
            val because = when (passage) {
                Passage.FOLLOWED -> "Section parcourue dans le sens du tracé."
                Passage.PARTIAL -> "Section seulement en partie couverte par des points précis."
                Passage.REVERSED -> "Section parcourue à rebours. Ce n'est pas le sens prévu."
                Passage.INCOMPATIBLE -> "Des points précis sont à côté de la section, hors du corridor. Elle n'est pas suivie."
                Passage.UNKNOWN -> if (ambiguousOn[i]) {
                    "Section dans un corridor partagé. Le sens n'est pas décidé."
                } else {
                    "Section sans preuve de passage."
                }
            }
            SegmentUse(
                segmentId = AtlasContract.idOf(routeKey, segment),
                fromM = segment.fromM,
                toM = segment.toM,
                routeM = segment.distanceM,
                followedM = covered[i],
                reversedM = reversedCovered[i],
                activeSeconds = if (activeOn[i] > 0) (activeOn[i] / 1000).toInt() else if (noProof) null else 0,
                gradePercent = segment.meanGradePercent,
                causes = if (noProof) listOf(GeoCause.GEOMETRY_INSUFFICIENT) else emptyList(),
                passage = passage,
                becauseFr = because,
            )
        }
        val verdict = when {
            proofs < 2 || interrupted && followed < routeM * 0.5 -> Verdict.INSUFFICIENT
            reversed > followed && reversed > routeM * 0.5 -> Verdict.REVERSED
            routeM > 0.0 && followed >= routeM * 0.85 && reversed < routeM * 0.15 -> Verdict.SAME_DIRECTION
            else -> Verdict.NOT_THE_SAME
        }
        val passage = overallPassage(verdict, followed, reversed, proofs, offCorridor, imprecise, ambiguousHits)
        if (verdict == Verdict.REVERSED) notes += "Le parcours a été suivi à l'envers. Ce n'est pas le même sens."
        if (verdict == Verdict.NOT_THE_SAME) notes += "La trace et l'itinéraire ne décrivent pas le même chemin."
        if (passage == Passage.UNKNOWN && doubts.isEmpty()) {
            doubts += Doubt(
                GeoCause.GEOMETRY_INSUFFICIENT,
                "Pas assez de points précis, ou un corridor partagé.",
                "Aucun verdict de sens n'est forcé.",
            )
        }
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
            passage = passage,
            doubts = doubts.distinct(),
        )
    }

    private data class Hit(val point: GeoPoint, val alongM: Double, val timeMs: Long, val index: Int)

    private fun place(spatial: AtlasSpatial.Segments, point: GeoPoint, mode: LocateMode) =
        if (mode == LocateMode.EXHAUSTIVE) spatial.locateExhaustive(point, CORRIDOR_M, AMBIGUITY_M)
        else spatial.locate(point, CORRIDOR_M, AMBIGUITY_M)

    private fun overallPassage(
        verdict: Verdict,
        followed: Double,
        reversed: Double,
        proofs: Int,
        offCorridor: Int,
        imprecise: Int,
        ambiguousHits: Int,
    ): Passage = when (verdict) {
        Verdict.SAME_DIRECTION -> Passage.FOLLOWED
        Verdict.REVERSED -> Passage.REVERSED
        Verdict.NOT_THE_SAME -> if (followed > 1.0) Passage.PARTIAL else Passage.INCOMPATIBLE
        Verdict.INSUFFICIENT -> when {
            ambiguousHits > 0 && proofs < 2 -> Passage.UNKNOWN
            offCorridor >= 2 && imprecise == 0 && proofs < 2 -> Passage.INCOMPATIBLE
            followed > 1.0 && reversed > followed -> Passage.REVERSED
            followed > 1.0 -> Passage.PARTIAL
            else -> Passage.UNKNOWN
        }
    }

    private fun segmentPassage(
        routeM: Double,
        followed: Double,
        reversed: Double,
        ambiguous: Boolean,
        beside: Boolean,
    ): Passage = when {
        ambiguous && followed <= 1.0 && reversed <= 1.0 -> Passage.UNKNOWN
        routeM > 1.0 && followed >= routeM * 0.85 && reversed < routeM * 0.15 -> Passage.FOLLOWED
        reversed > followed && reversed > 1.0 -> Passage.REVERSED
        followed > 1.0 -> Passage.PARTIAL
        beside && followed <= 1.0 -> Passage.INCOMPATIBLE
        else -> Passage.UNKNOWN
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

    private fun markSegment(segments: List<AtlasSegmentEffort.Segment>, into: BooleanArray, along: Double) {
        for (i in segments.indices) {
            val segment = segments[i]
            if (along >= segment.fromM && along <= segment.toM) into[i] = true
        }
    }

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
        val span = maxOf(1.0, abs(to - from))
        for (i in segments.indices) {
            val segment = segments[i]
            val start = maxOf(minOf(from, to), segment.fromM)
            val end = minOf(maxOf(from, to), segment.toM)
            if (end > start) into[i] += (dt * ((end - start) / span)).toLong()
        }
    }
}
