package com.programmesport.outing

import com.programmesport.GeoPoint
import com.programmesport.RouteMath
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToLong

/**
 * « Comparer ma dernière sortie à la précédente sur le même parcours » : calcul pur sur deux traces mesurées, sans
 * écriture et sans rien rendre qui ressemble à une position. Les temps sont les temps ACTIFS de [TraceCommentary]
 * (mêmes tronçons et même règle que l'enregistreur). Seuls des durées, des distances et des numéros de kilomètre sortent.
 */
object TraceComparison {
    const val SAME_ROUTE_RADIUS_M = 50.0
    const val SAME_ROUTE_SHARE = 0.8
    private const val THIN_STEP_M = 10.0

    /** Une sortie lue : ses échantillons et ses marques, tels que le magasin les rend. */
    class Outing(val title: String?, val startMs: Long, val samples: List<GpsSample>, val marks: List<OutingMark>)

    data class KmGap(val km: Int, val gapSeconds: Long)
    data class KmPace(val km: Int, val seconds: Long)

    data class Result(
        val latestFacts: TraceCommentary.Facts,
        val previousFacts: TraceCommentary.Facts,
        /** Dernière − précédente, en secondes de déplacement : négatif = plus rapide. */
        val totalGapSeconds: Long,
        val fastestKm: KmPace?,
        val slowestKm: KmPace?,
        /** Le kilomètre où l'écart avec la précédente est le plus favorable / le plus défavorable (km communs entiers). */
        val bestGap: KmGap?,
        val worstGap: KmGap?,
    )

    /**
     * Vrai si, dans les deux sens, au moins [share] des points d'une trace sont à moins de [radiusM] d'un point de
     * l'autre. Les points sont éclaircis à 10 m : la couverture reste celle de la trace, le calcul reste léger.
     */
    fun sameRoute(a: List<GeoPoint>, b: List<GeoPoint>, radiusM: Double = SAME_ROUTE_RADIUS_M, share: Double = SAME_ROUTE_SHARE): Boolean {
        val pa = thin(a.filter { it.valid() })
        val pb = thin(b.filter { it.valid() })
        if (pa.size < 5 || pb.size < 5) return false
        return covered(pa, pb, radiusM) >= share && covered(pb, pa, radiusM) >= share
    }

    /** Part des points de [from] qui ont un point de [to] à moins de [radiusM]. */
    private fun covered(from: List<GeoPoint>, to: List<GeoPoint>, radiusM: Double): Double {
        val lat0 = to.first().lat
        val kx = 111_320.0 * cos(Math.toRadians(lat0)).coerceAtLeast(0.01)
        val ky = 110_540.0
        fun cx(p: GeoPoint) = floor(p.lon * kx / radiusM).toLong()
        fun cy(p: GeoPoint) = floor(p.lat * ky / radiusM).toLong()
        val grid = HashMap<Pair<Long, Long>, MutableList<GeoPoint>>()
        for (p in to) grid.getOrPut(cx(p) to cy(p)) { mutableListOf() } += p
        var near = 0
        for (p in from) {
            val x = cx(p); val y = cy(p)
            var found = false
            loop@ for (dx in -1L..1L) for (dy in -1L..1L) {
                val cell = grid[(x + dx) to (y + dy)] ?: continue
                for (q in cell) if (RouteMath.distance(p, q) <= radiusM) { found = true; break@loop }
            }
            if (found) near++
        }
        return near.toDouble() / from.size
    }

    private fun thin(points: List<GeoPoint>): List<GeoPoint> {
        if (points.isEmpty()) return points
        val kept = ArrayList<GeoPoint>()
        kept += points.first()
        for (p in points) if (RouteMath.distance(kept.last(), p) >= THIN_STEP_M) kept += p
        return kept
    }

    /** Les points des tronçons mesurés, dans l'ordre : ce que la carte et le comptage appellent la trace. */
    fun points(samples: List<GpsSample>, marks: List<OutingMark>): List<GeoPoint> =
        MeasuredTrace.movementLegs(samples, marks).flatten().map { GeoPoint(it.lat, it.lon) }

    private fun splitMs(s: TraceCommentary.Split) = s.measuredMs ?: (s.seconds * 1000)

    /** Null si l'une des deux traces n'a aucun tronçon mesurable. */
    fun compare(latest: Outing, previous: Outing): Result? {
        val a = TraceCommentary.facts(latest.samples, latest.marks, null) ?: return null
        val b = TraceCommentary.facts(previous.samples, previous.marks, null) ?: return null
        val timed = a.splits.filter { splitMs(it) > 0L }
        val fastest = timed.minByOrNull { splitMs(it) }?.let { KmPace(it.km, (splitMs(it) / 1000.0).roundToLong()) }
        val slowest = timed.maxByOrNull { splitMs(it) }?.let { KmPace(it.km, (splitMs(it) / 1000.0).roundToLong()) }
        val gaps = a.splits.zip(b.splits).map { (x, y) -> KmGap(x.km, ((splitMs(x) - splitMs(y)) / 1000.0).roundToLong()) }
        return Result(a, b, a.movingSeconds - b.movingSeconds, fastest.takeIf { timed.size >= 2 }, slowest.takeIf { timed.size >= 2 },
            gaps.minByOrNull { it.gapSeconds }, gaps.maxByOrNull { it.gapSeconds })
    }

    private fun duration(seconds: Long): String {
        val s = abs(seconds)
        return if (s >= 3600) "${s / 3600} h ${"%02d".format((s % 3600) / 60)} min ${"%02d".format(s % 60)} s"
        else if (s >= 60) "${s / 60} min ${"%02d".format(s % 60)} s" else "$s s"
    }
    private fun km(m: Double) = "%.2f".format(java.util.Locale.FRANCE, m / 1000)

    /** Les lignes remises au modèle : durées, distances et numéros de kilomètre, jamais une position. */
    fun linesFr(r: Result, latestLabel: String, previousLabel: String): List<String> = buildList {
        add("Dernière sortie ($latestLabel) : ${km(r.latestFacts.distanceM)} km en ${duration(r.latestFacts.movingSeconds)} de déplacement.")
        add("Sortie précédente sur le même parcours ($previousLabel) : ${km(r.previousFacts.distanceM)} km en ${duration(r.previousFacts.movingSeconds)} de déplacement.")
        val total = r.totalGapSeconds
        add(when {
            total < 0 -> "Écart total : ${duration(total)} plus rapide que la précédente."
            total > 0 -> "Écart total : ${duration(total)} plus lente que la précédente."
            else -> "Écart total : aucun, même temps de déplacement."
        })
        if (r.fastestKm != null && r.slowestKm != null)
            add("Kilomètre le plus rapide de la dernière sortie : km ${r.fastestKm.km} (${TraceCommentary.pace(r.fastestKm.seconds.toDouble())}). " +
                "Le plus lent : km ${r.slowestKm.km} (${TraceCommentary.pace(r.slowestKm.seconds.toDouble())}).")
        val best = r.bestGap; val worst = r.worstGap
        if (best != null && worst != null && (best.km != worst.km || best.gapSeconds != worst.gapSeconds)) {
            fun sign(s: Long) = if (s > 0) "+" else if (s < 0) "−" else ""
            add("Écart par kilomètre : le plus gagné au km ${best.km} (${sign(best.gapSeconds)}${abs(best.gapSeconds)} s), " +
                "le plus perdu au km ${worst.km} (${sign(worst.gapSeconds)}${abs(worst.gapSeconds)} s).")
        }
    }
}
