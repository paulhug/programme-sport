package com.programmesport

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.min

/**
 * Index spatial déterministe pour de longues traces.
 *
 * La grille ne mesure rien. La distance reste [RouteItinerary.segmentDistance]
 * ou [RouteMath.distance]. Elle sert seulement à ne pas oublier un candidat,
 * puis à ne pas relire toute la trace. À distance égale, le premier segment
 * ou le premier échantillon gagne, comme le balayage.
 *
 * Près de l'antiméridien, ou si la borne de recherche ne couvre pas le candidat
 * déjà vu, on retombe sur le balayage complet. Ce n'est pas une approximation.
 */
internal object AtlasSpatial {
    const val CELL_M = 80.0
    private const val COARSE = 16
    private const val SLACK_M = 30.0
    private const val METERS_PER_DEG = 111_195.0
    private const val DATELINE_DEG = 170.0
    private const val MAX_CELLS_PER_SEGMENT = 4_000
    private const val MAX_COARSE_RING = 500
    private const val MAX_FINE_RING = 8_000

    data class Segment(
        val index: Int,
        val a: GeoPoint,
        val b: GeoPoint,
        val fromM: Double,
        val length: Double,
    )

    data class Place(
        val alongM: Double,
        val lateral: Double,
        val ambiguous: Boolean,
        val segmentIndex: Int,
    )

    class Segments internal constructor(
        val segments: List<Segment>,
        private val latStep: Double,
        private val lonStep: Double,
        private val fine: Map<Long, IntArray>,
        private val coarse: Map<Long, IntArray>,
        private val global: IntArray,
        private val forceExhaustive: Boolean,
        val occupiedFine: Int,
        private val fineLat0: Int = 1,
        private val fineLat1: Int = 0,
        private val fineLon0: Int = 1,
        private val fineLon1: Int = 0,
        private val coarseLat0: Int = 1,
        private val coarseLat1: Int = 0,
        private val coarseLon0: Int = 1,
        private val coarseLon1: Int = 0,
    ) {
        /** Taille figée de l'index, pas une mesure du tas JVM. */
        val bytesEstimate: Int =
            segments.size * 48 + occupiedFine * 28 + global.size * 4 + coarse.size * 28 + 128

        fun locate(point: GeoPoint, corridorM: Double, splitM: Double): Place? {
            if (forceExhaustive || abs(point.lon) >= DATELINE_DEG || abs(point.lat) > 80.0) {
                return locateExhaustive(point, corridorM, splitM)
            }
            val gathered = gather(point, corridorM) ?: return locateExhaustive(point, corridorM, splitM)
            return reduce(point, gathered, corridorM, splitM)
        }

        /** Référence : tous les segments, dans l'ordre, sans grille. */
        fun locateExhaustive(point: GeoPoint, corridorM: Double, splitM: Double): Place? {
            if (segments.isEmpty()) return null
            val all = IntArray(segments.size) { it }
            return reduce(point, all, corridorM, splitM)
        }

        private fun gather(point: GeoPoint, corridorM: Double): IntArray? {
            val upper = coarseUpper(point)
            val cap = if (upper.isFinite()) ceil(upper / CELL_M).toInt() + 6 else MAX_FINE_RING
            val qLat = cell(point.lat, latStep)
            val qLon = cell(point.lon, lonStep)
            val stamp = IntArray(segments.size)
            val out = ArrayList<Int>(64)
            var best = Double.POSITIVE_INFINITY
            fun add(index: Int) {
                if (stamp[index] != 0) return
                stamp[index] = 1
                out += index
                val lateral = lateralOf(point, segments[index])
                if (lateral < best) best = lateral
            }
            for (index in global) add(index)
            if (fine.isEmpty()) return out.toIntArray()
            val k0 = chebyshevStart(qLat, qLon, fineLat0, fineLat1, fineLon0, fineLon1)
            if (k0 > 0) {
                val spanLat = (fineLat1 - fineLat0 + 1).toLong()
                val spanLon = (fineLon1 - fineLon0 + 1).toLong()
                val area = spanLat * spanLon
                if (area > 0 && area <= 8L * k0) {
                    var lat = fineLat0
                    while (lat <= fineLat1) {
                        var lon = fineLon0
                        while (lon <= fineLon1) {
                            val bucket = fine[key(lat, lon)]
                            if (bucket != null) {
                                for (index in bucket) add(index)
                            }
                            lon++
                        }
                        lat++
                    }
                    return out.toIntArray()
                }
            }
            var k = k0
            var covered = false
            val limit = min(cap, MAX_FINE_RING)
            while (k <= limit) {
                val keys = ringKeys(qLat, qLon, k)
                for (id in keys) {
                    val bucket = fine[id] ?: continue
                    for (index in bucket) add(index)
                }
                val bound = outsideBound(point, qLat, qLon, k)
                val nearestProven = best <= bound
                val corridorProven = bound > corridorM
                if (nearestProven && (best > corridorM || corridorProven)) {
                    covered = true
                    break
                }
                k++
            }
            if (!covered) return null
            return out.toIntArray()
        }

        private fun coarseUpper(point: GeoPoint): Double {
            var best = Double.POSITIVE_INFINITY
            for (index in global) {
                val lateral = lateralOf(point, segments[index])
                if (lateral < best) best = lateral
            }
            if (coarse.isEmpty() || coarseLat0 > coarseLat1) return best
            val originLat = cell(point.lat, latStep * COARSE)
            val originLon = cell(point.lon, lonStep * COARSE)
            val start = chebyshevStart(originLat, originLon, coarseLat0, coarseLat1, coarseLon0, coarseLon1)
            if (start > MAX_COARSE_RING) return best
            for (k in start..MAX_COARSE_RING) {
                var hit = false
                for (id in ringKeys(originLat, originLon, k)) {
                    val bucket = coarse[id] ?: continue
                    hit = true
                    for (index in bucket) {
                        val lateral = lateralOf(point, segments[index])
                        if (lateral < best) best = lateral
                    }
                }
                if (hit) break
            }
            return best
        }

        private fun outsideBound(point: GeoPoint, qLat: Int, qLon: Int, k: Int): Double {
            val latFrom = (qLat - k) * latStep
            val latTo = (qLat + k + 1) * latStep
            val lonFrom = (qLon - k) * lonStep
            val lonTo = (qLon + k + 1) * lonStep
            val north = RouteMath.distance(point, GeoPoint(latTo.coerceIn(-85.0, 85.0), point.lon))
            val south = RouteMath.distance(point, GeoPoint(latFrom.coerceIn(-85.0, 85.0), point.lon))
            val east = RouteMath.distance(point, GeoPoint(point.lat, wrapLon(lonTo)))
            val west = RouteMath.distance(point, GeoPoint(point.lat, wrapLon(lonFrom)))
            return minOf(north, south, east, west) - SLACK_M
        }

        private fun reduce(point: GeoPoint, candidates: IntArray, corridorM: Double, splitM: Double): Place? {
            if (candidates.isEmpty()) return null
            val order = candidates.clone()
            java.util.Arrays.sort(order)
            var bestIndex = -1
            var bestLateral = Double.POSITIVE_INFINITY
            var bestAlong = 0.0
            var cursor = 0
            while (cursor < order.size) {
                val index = order[cursor]
                if (cursor == 0 || index != order[cursor - 1]) {
                    val segment = segments[index]
                    if (segment.length > 0.0) {
                        val (lateral, fraction) = RouteItinerary.segmentDistance(point, segment.a, segment.b)
                        if (bestIndex < 0 || lateral < bestLateral) {
                            bestIndex = index
                            bestLateral = lateral
                            bestAlong = segment.fromM + segment.length * fraction
                        }
                    }
                }
                cursor++
            }
            if (bestIndex < 0) return null
            if (bestLateral > corridorM) return Place(bestAlong, bestLateral, false, bestIndex)
            var ambiguous = false
            cursor = 0
            while (cursor < order.size && !ambiguous) {
                val index = order[cursor]
                if (cursor == 0 || index != order[cursor - 1]) {
                    val segment = segments[index]
                    if (segment.length > 0.0) {
                        val (lateral, fraction) = RouteItinerary.segmentDistance(point, segment.a, segment.b)
                        val along = segment.fromM + segment.length * fraction
                        if (lateral <= corridorM && abs(along - bestAlong) > splitM) ambiguous = true
                    }
                }
                cursor++
            }
            return Place(bestAlong, bestLateral, ambiguous, bestIndex)
        }
    }

    class Points internal constructor(
        private val positions: List<GeoPoint>,
        private val origin: IntArray,
        private val latStep: Double,
        private val lonStep: Double,
        private val fine: Map<Long, IntArray>,
        private val forceExhaustive: Boolean,
        val occupiedFine: Int,
    ) {
        val bytesEstimate: Int = positions.size * 40 + occupiedFine * 28 + 64

        /** Premier échantillon dont la distance est minimale et inférieure ou égale à [maxM]. */
        fun nearestWithin(point: GeoPoint, maxM: Double): Int? {
            if (forceExhaustive || abs(point.lon) >= DATELINE_DEG || abs(point.lat) > 80.0) {
                return nearestExhaustive(point, maxM)
            }
            val gathered = gather(point, maxM) ?: return nearestExhaustive(point, maxM)
            return reduce(point, gathered, maxM)
        }

        fun nearestExhaustive(point: GeoPoint, maxM: Double): Int? {
            val all = IntArray(positions.size) { it }
            return reduce(point, all, maxM)
        }

        private fun gather(point: GeoPoint, maxM: Double): IntArray? {
            val qLat = cell(point.lat, latStep)
            val qLon = cell(point.lon, lonStep)
            val stamp = IntArray(positions.size)
            val out = ArrayList<Int>(32)
            var best = Double.POSITIVE_INFINITY
            fun add(index: Int) {
                if (stamp[index] != 0) return
                stamp[index] = 1
                out += index
                val gap = RouteMath.distance(point, positions[index])
                if (gap < best) best = gap
            }
            var k = 0
            var covered = false
            val cap = ceil(maxM / CELL_M).toInt() + 6
            while (k <= cap) {
                for (id in ringKeys(qLat, qLon, k)) {
                    val bucket = fine[id] ?: continue
                    for (index in bucket) add(index)
                }
                val bound = outside(point, qLat, qLon, k)
                if (bound > maxM && (best <= bound || best > maxM)) {
                    covered = true
                    break
                }
                k++
            }
            if (!covered) return null
            return out.toIntArray()
        }

        private fun outside(point: GeoPoint, qLat: Int, qLon: Int, k: Int): Double {
            val latTo = (qLat + k + 1) * latStep
            val latFrom = (qLat - k) * latStep
            val lonTo = (qLon + k + 1) * lonStep
            val lonFrom = (qLon - k) * lonStep
            return minOf(
                RouteMath.distance(point, GeoPoint(latTo.coerceIn(-85.0, 85.0), point.lon)),
                RouteMath.distance(point, GeoPoint(latFrom.coerceIn(-85.0, 85.0), point.lon)),
                RouteMath.distance(point, GeoPoint(point.lat, wrapLon(lonTo))),
                RouteMath.distance(point, GeoPoint(point.lat, wrapLon(lonFrom))),
            ) - SLACK_M
        }

        private fun reduce(point: GeoPoint, candidates: IntArray, maxM: Double): Int? {
            var bestOrigin = -1
            var bestGap = Double.POSITIVE_INFINITY
            val order = candidates.clone()
            java.util.Arrays.sort(order)
            var cursor = 0
            while (cursor < order.size) {
                val index = order[cursor]
                if (cursor == 0 || index != order[cursor - 1]) {
                    val gap = RouteMath.distance(point, positions[index])
                    if (gap <= maxM && gap < bestGap) {
                        bestGap = gap
                        bestOrigin = origin[index]
                    }
                }
                cursor++
            }
            return bestOrigin.takeIf { it >= 0 }
        }
    }

    fun build(points: List<GeoPoint>): Segments {
        val segments = ArrayList<Segment>(points.size)
        var along = 0.0
        for (i in 0 until points.size - 1) {
            val a = points[i]
            val b = points[i + 1]
            val length = RouteMath.distance(a, b)
            segments += Segment(i, a, b, along, length)
            along += length
        }
        val lat0 = if (points.isEmpty()) 0.0 else points.sumOf { it.lat } / points.size
        val cos0 = kotlin.math.cos(Math.toRadians(lat0)).coerceAtLeast(0.25)
        val latStep = CELL_M / METERS_PER_DEG
        val lonStep = CELL_M / (METERS_PER_DEG * cos0)
        val force = points.any { abs(it.lon) >= DATELINE_DEG }
        if (force || segments.isEmpty()) {
            return Segments(segments, latStep, lonStep, emptyMap(), emptyMap(), IntArray(0), force, 0)
        }
        val fineBuckets = HashMap<Long, MutableList<Int>>()
        val coarseBuckets = HashMap<Long, MutableList<Int>>()
        val global = ArrayList<Int>()
        var fineLat0 = Int.MAX_VALUE
        var fineLat1 = Int.MIN_VALUE
        var fineLon0 = Int.MAX_VALUE
        var fineLon1 = Int.MIN_VALUE
        var coarseLat0 = Int.MAX_VALUE
        var coarseLat1 = Int.MIN_VALUE
        var coarseLon0 = Int.MAX_VALUE
        var coarseLon1 = Int.MIN_VALUE
        for (segment in segments) {
            if (segment.length <= 0.0) continue
            if (abs(segment.a.lon - segment.b.lon) > 180.0) {
                global += segment.index
                continue
            }
            val latA = cell(minOf(segment.a.lat, segment.b.lat), latStep) - 1
            val latB = cell(maxOf(segment.a.lat, segment.b.lat), latStep) + 1
            val lonA = cell(minOf(segment.a.lon, segment.b.lon), lonStep) - 1
            val lonB = cell(maxOf(segment.a.lon, segment.b.lon), lonStep) + 1
            val span = (latB - latA + 1).toLong() * (lonB - lonA + 1).toLong()
            if (span > MAX_CELLS_PER_SEGMENT) {
                global += segment.index
                continue
            }
            for (lat in latA..latB) {
                for (lon in lonA..lonB) {
                    fineBuckets.getOrPut(key(lat, lon)) { ArrayList(1) }.add(segment.index)
                    if (lat < fineLat0) fineLat0 = lat
                    if (lat > fineLat1) fineLat1 = lat
                    if (lon < fineLon0) fineLon0 = lon
                    if (lon > fineLon1) fineLon1 = lon
                }
            }
            val cLatA = cell(minOf(segment.a.lat, segment.b.lat), latStep * COARSE) - 1
            val cLatB = cell(maxOf(segment.a.lat, segment.b.lat), latStep * COARSE) + 1
            val cLonA = cell(minOf(segment.a.lon, segment.b.lon), lonStep * COARSE) - 1
            val cLonB = cell(maxOf(segment.a.lon, segment.b.lon), lonStep * COARSE) + 1
            for (lat in cLatA..cLatB) {
                for (lon in cLonA..cLonB) {
                    coarseBuckets.getOrPut(key(lat, lon)) { ArrayList(1) }.add(segment.index)
                    if (lat < coarseLat0) coarseLat0 = lat
                    if (lat > coarseLat1) coarseLat1 = lat
                    if (lon < coarseLon0) coarseLon0 = lon
                    if (lon > coarseLon1) coarseLon1 = lon
                }
            }
        }
        return Segments(
            segments,
            latStep,
            lonStep,
            freeze(fineBuckets),
            freeze(coarseBuckets),
            global.toIntArray(),
            false,
            fineBuckets.size,
            fineLat0,
            fineLat1,
            fineLon0,
            fineLon1,
            coarseLat0,
            coarseLat1,
            coarseLon0,
            coarseLon1,
        )
    }

    fun points(samples: List<Pair<Int, GeoPoint>>): Points {
        val positions = samples.map { it.second }
        val origin = samples.map { it.first }.toIntArray()
        val lat0 = if (positions.isEmpty()) 0.0 else positions.sumOf { it.lat } / positions.size
        val cos0 = kotlin.math.cos(Math.toRadians(lat0)).coerceAtLeast(0.25)
        val latStep = CELL_M / METERS_PER_DEG
        val lonStep = CELL_M / (METERS_PER_DEG * cos0)
        val force = positions.any { abs(it.lon) >= DATELINE_DEG }
        if (force || positions.isEmpty()) {
            return Points(positions, origin, latStep, lonStep, emptyMap(), force, 0)
        }
        val fineBuckets = HashMap<Long, MutableList<Int>>()
        for (i in positions.indices) {
            val point = positions[i]
            val lat = cell(point.lat, latStep)
            val lon = cell(point.lon, lonStep)
            for (dLat in -1..1) {
                for (dLon in -1..1) {
                    fineBuckets.getOrPut(key(lat + dLat, lon + dLon)) { ArrayList(1) }.add(i)
                }
            }
        }
        return Points(positions, origin, latStep, lonStep, freeze(fineBuckets), false, fineBuckets.size)
    }

    private fun lateralOf(point: GeoPoint, segment: Segment): Double {
        if (segment.length <= 0.0) return Double.POSITIVE_INFINITY
        return RouteItinerary.segmentDistance(point, segment.a, segment.b).first
    }

    private fun freeze(buckets: Map<Long, MutableList<Int>>): Map<Long, IntArray> {
        val out = HashMap<Long, IntArray>(buckets.size)
        for ((id, values) in buckets) out[id] = values.toIntArray()
        return out
    }

    private fun cell(deg: Double, step: Double): Int = floor(deg / step).toInt()

    /** Première couronne qui touche le rectangle réellement indexé. L'intérieur, vide, n'est pas relu. */
    private fun chebyshevStart(qLat: Int, qLon: Int, lat0: Int, lat1: Int, lon0: Int, lon1: Int): Int {
        val dLat = if (qLat < lat0) lat0 - qLat else if (qLat > lat1) qLat - lat1 else 0
        val dLon = if (qLon < lon0) lon0 - qLon else if (qLon > lon1) qLon - lon1 else 0
        return maxOf(dLat, dLon)
    }

    private fun key(latCell: Int, lonCell: Int): Long =
        (latCell.toLong() shl 32) xor (lonCell.toLong() and 0xffffffffL)

    private fun wrapLon(lon: Double): Double {
        var value = lon
        while (value > 180.0) value -= 360.0
        while (value < -180.0) value += 360.0
        return value
    }

    private fun ringKeys(lat: Int, lon: Int, k: Int): List<Long> {
        if (k == 0) return listOf(key(lat, lon))
        val out = ArrayList<Long>(k * 8)
        val lat0 = lat - k
        val lat1 = lat + k
        val lon0 = lon - k
        val lon1 = lon + k
        for (column in lon0..lon1) {
            out += key(lat0, column)
            out += key(lat1, column)
        }
        for (row in lat0 + 1 until lat1) {
            out += key(row, lon0)
            out += key(row, lon1)
        }
        return out
    }
}
