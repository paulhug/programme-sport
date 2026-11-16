package com.programmesport.outing

import com.programmesport.GeoPoint
import com.programmesport.RouteMath
import kotlinx.serialization.json.JsonPrimitive

/**
 * Lecture de la trace déjà enregistrée dans [OutingStore].
 * Les coupures sont celles de [RecordedGpx.write] : pause, reprise, interruption,
 * point refusé ou trou GPS. Aucun point n'est inventé, aucune droite ne franchit une coupure,
 * et cette lecture n'écrit ni le journal ni une activité.
 */
object MeasuredTrace {
    const val MAP_SOURCE = "measured"
    const val ANCHOR_SOURCE = "measured-anchor"

    enum class Status { DRAWN, NOT_DRAWABLE, UNAVAILABLE, UNREADABLE }
    enum class Pen { MOVE, LINE }

    data class Stroke(val pen: Pen, val lat: Double, val lon: Double)

    data class Reading(
        val outingId: String,
        val status: Status,
        /** Segments dessinables, chacun d'au moins deux positions retenues. Jamais reliés entre eux. */
        val segments: List<List<GeoPoint>>,
        /** Position retenue isolée, seulement quand aucune ligne n'est dessinable. */
        val anchors: List<GeoPoint>,
        val excluded: Int,
        /** Nul tant qu'aucune ligne n'est dessinable. Jamais une longueur inventée. */
        val drawnLengthM: Double?,
        val firstTimeMs: Long?,
        val lastTimeMs: Long?,
        val noticeFr: String,
    )

    fun unavailable(id: String) = Reading(
        id, Status.UNAVAILABLE, emptyList(), emptyList(), 0, null, null, null,
        "trace indisponible sur cet appareil",
    )

    fun unreadable(id: String) = Reading(
        id, Status.UNREADABLE, emptyList(), emptyList(), 0, null, null, null,
        "Trace illisible sur cet appareil : rien n'a été modifié.",
    )

    /** Même découpage que l'export GPX enregistré. Un segment d'un seul point reste une coupure, pas une ligne. */
    fun legs(samples: List<GpsSample>, marks: List<OutingMark>): List<List<GpsSample>> = legs(samples, marks, drawn = true)

    /**
     * Tronçons de COMPTAGE, tels que l'enregistreur les relit : seuls une pause, une interruption, un trou
     * de mesure ou un point pris en pause coupent. Un point écarté isolé (doublon, précision faible, saut)
     * ne coupe pas : l'enregistreur compte le déplacement jusqu'au point retenu suivant.
     */
    fun movementLegs(samples: List<GpsSample>, marks: List<OutingMark>): List<List<GpsSample>> = legs(samples, marks, drawn = false)

    private fun legs(samples: List<GpsSample>, marks: List<OutingMark>, drawn: Boolean): List<List<GpsSample>> {
        val breakIndex = HashSet<Int>(marks.size)
        val timed = ArrayList<Long>(4)
        for (mark in marks) {
            if (mark.kind !in BREAKS) continue
            val at = mark.afterSamples
            if (at != null) breakIndex.add(at) else timed.add(mark.timeMs)
        }
        if (timed.size > 1) timed.sort()
        val segments = mutableListOf<MutableList<GpsSample>>()
        var current: MutableList<GpsSample>? = null
        var previousTime = Long.MIN_VALUE
        for ((index, s) in samples.withIndex()) {
            if (index in breakIndex || timedHits(timed, previousTime, s.timeMs)) current = null
            previousTime = s.timeMs
            if (s.use !in setOf(SampleUse.ACCEPTED, SampleUse.STILL)) {
                if (drawn || s.use == SampleUse.GAP || s.use == SampleUse.PAUSED) current = null
                continue
            }
            val leg = current ?: mutableListOf<GpsSample>().also { segments += it; current = it }
            leg += s
        }
        return segments
    }

    private val BREAKS = setOf(OutingMarkKind.PAUSE, OutingMarkKind.RESUME, OutingMarkKind.INTERRUPT)

    /** Marque sans indice : elle coupe le pas dont l'intervalle de temps la contient. Intervalle inversé : aucune coupe. */
    private fun timedHits(sortedTimes: List<Long>, previous: Long, current: Long): Boolean {
        if (sortedTimes.isEmpty() || previous > current) return false
        val found = sortedTimes.binarySearch(previous)
        val first = if (found >= 0) found else -found - 1
        return first < sortedTimes.size && sortedTimes[first] <= current
    }

    fun read(store: OutingStore, id: String): Reading = try {
        val samples = store.readJournal(id)
        val marks = store.readMarks(id)
        if (store.metadata(id) == null && samples.isEmpty()) unavailable(id)
        else fromSamples(id, samples, marks)
    } catch (_: Exception) {
        unreadable(id)
    }

    fun fromSamples(id: String, samples: List<GpsSample>, marks: List<OutingMark>): Reading {
        val legs = legs(samples, marks)
        val drawable = legs.filter { it.size >= 2 }.map { leg -> leg.map { point(it) } }
        val retained = legs.sumOf { it.size }
        val excluded = samples.count { it.use !in setOf(SampleUse.ACCEPTED, SampleUse.STILL) }
        val times = legs.flatten()
        if (drawable.isEmpty()) {
            val anchors = legs.filter { it.size == 1 }.map { point(it.single()) }
            val notice = when (retained) {
                0 -> "Trace non dessinable : aucune position retenue."
                1 -> "Trace non dessinable : une seule position retenue."
                else -> "Trace non dessinable : positions isolées, sans segment."
            }
            return Reading(id, Status.NOT_DRAWABLE, emptyList(), anchors, excluded, null, times.firstOrNull()?.timeMs, times.lastOrNull()?.timeMs, notice)
        }
        var length = 0.0
        for (segment in drawable) {
            for (i in 1 until segment.size) length += RouteMath.distance(segment[i - 1], segment[i])
        }
        return Reading(
            id, Status.DRAWN, drawable, emptyList(), excluded, length,
            times.first().timeMs, times.last().timeMs, "Trace mesurée",
        )
    }

    /** Ordres de plume du rendu de secours. Un MOVE ouvre chaque segment : aucune LINE ne franchit une coupure. */
    fun strokes(segments: List<List<GeoPoint>>): List<Stroke> = segments.filter { it.size >= 2 }.flatMap { segment ->
        segment.mapIndexed { index, point -> Stroke(if (index == 0) Pen.MOVE else Pen.LINE, point.lat, point.lon) }
    }

    /** GeoJSON réellement posé sur la source MapLibre [MAP_SOURCE]. Une LineString par segment.
     * Cancellation belongs to the caller; the pure encoder only invokes its supplied checkpoint.
     * Coordinates are encoded incrementally, avoiding an uncancellable final JSON-tree traversal. */
    @JvmOverloads
    fun geoJson(segments: List<List<GeoPoint>>, checkActive: () -> Unit = {}): String {
        checkActive()
        val json = StringBuilder("{\"type\":\"FeatureCollection\",\"features\":[")
        var first = true
        for (segment in segments) {
            checkActive()
            if (segment.size < 2) {
                segment.forEach { checkActive() }
                continue
            }
            if (!first) json.append(',')
            first = false
            json.featurePrefix("LineString")
            json.append('[')
            for ((index, point) in segment.withIndex()) {
                checkActive()
                if (index > 0) json.append(',')
                json.coordinate(point)
            }
            json.append("]}}")
        }
        checkActive()
        return json.append("]}").toString()
    }

    /** Point isolé, jamais une ligne. Source [ANCHOR_SOURCE]. */
    @JvmOverloads
    fun anchorJson(anchors: List<GeoPoint>, checkActive: () -> Unit = {}): String {
        checkActive()
        val json = StringBuilder("{\"type\":\"FeatureCollection\",\"features\":[")
        var first = true
        for (point in anchors) {
            checkActive()
            if (!point.valid()) continue
            if (!first) json.append(',')
            first = false
            json.featurePrefix("Point")
            json.coordinate(point)
            json.append("}}")
        }
        checkActive()
        return json.append("]}").toString()
    }

    private fun StringBuilder.featurePrefix(kind: String) {
        append("{\"type\":\"Feature\",\"properties\":{\"layer\":")
        append(JsonPrimitive(MAP_SOURCE).toString())
        append("},\"geometry\":{\"type\":\"")
        append(kind)
        append("\",\"coordinates\":")
    }

    private fun StringBuilder.coordinate(point: GeoPoint) {
        append('[')
        append(JsonPrimitive(point.lon).toString())
        append(',')
        append(JsonPrimitive(point.lat).toString())
        append(']')
    }

    private fun point(sample: GpsSample): GeoPoint {
        val elevated = GeoPoint(sample.lat, sample.lon, sample.elevationM)
        return if (elevated.valid()) elevated else GeoPoint(sample.lat, sample.lon, null)
    }

}
