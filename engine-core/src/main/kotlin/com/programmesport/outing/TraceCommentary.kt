package com.programmesport.outing

import com.programmesport.GeoPoint
import com.programmesport.RouteMath
import kotlin.math.roundToInt

/**
 * IA-6 — le commentaire d'une sortie enregistrée, à partir de la trace mesurée seule. Les coupures (pause, reprise,
 * interruption, trou GPS) sont celles de [MeasuredTrace.legs] : aucune distance ni aucun temps ne les franchit.
 * Les faits produits ici sont la seule matière que l'IA peut commenter. Aucune écriture.
 */
object TraceCommentary {
    data class Split(val km: Int, val seconds: Long, val ascentM: Double?)

    data class Facts(
        val distanceM: Double,
        val movingSeconds: Long,
        val splits: List<Split>,
        /** Fraction finale (< 1 km), avec sa distance. */
        val tailM: Double,
        val tailSeconds: Long,
        val ascentM: Double?,
        val firstHalfPace: Double?,
        val secondHalfPace: Double?,
        val plannedM: Double?,
        val cuts: Int,
    )

    /** D+ avec une hystérésis de 3 m : le bruit d'altitude du GPS ne s'additionne pas. */
    fun ascent(elevations: List<Double>): Double? {
        if (elevations.size < 2) return null
        var total = 0.0; var anchor = elevations.first()
        for (e in elevations.drop(1)) {
            if (e - anchor >= 3) { total += e - anchor; anchor = e } else if (anchor - e >= 3) anchor = e
        }
        return total
    }

    fun facts(samples: List<GpsSample>, marks: List<OutingMark>, plannedM: Double?): Facts? {
        val legs = MeasuredTrace.legs(samples, marks).filter { it.size >= 2 }
        if (legs.isEmpty()) return null
        val splits = mutableListOf<Split>()
        var distance = 0.0; var seconds = 0L
        var splitStartDistance = 0.0; var splitStartSeconds = 0L; val splitElevations = mutableListOf<Double>()
        val halfPoints = mutableListOf<Pair<Double, Long>>() // (distance, seconds) cumulés, pour les deux moitiés
        var ascentTotal: Double? = null
        for (leg in legs) {
            leg.mapNotNull { it.elevationM }.takeIf { it.size >= 2 }?.let { ascentTotal = (ascentTotal ?: 0.0) + (ascent(it) ?: 0.0) }
            for ((a, b) in leg.zipWithNext()) {
                val d = RouteMath.distance(GeoPoint(a.lat, a.lon), GeoPoint(b.lat, b.lon))
                val t = ((b.timeMs - a.timeMs) / 1000).coerceAtLeast(0)
                distance += d; seconds += t
                b.elevationM?.let { splitElevations += it }
                halfPoints += distance to seconds
                while (distance - splitStartDistance >= 1000) {
                    // Le kilomètre se ferme au prorata du dernier pas : le temps est interpolé sur ce pas seulement.
                    val over = distance - splitStartDistance - 1000
                    val closeSeconds = seconds - if (d > 0) (t * over / d).roundToInt() else 0
                    splits += Split(splits.size + 1, closeSeconds - splitStartSeconds, ascent(splitElevations))
                    splitStartDistance += 1000; splitStartSeconds = closeSeconds; splitElevations.clear()
                }
            }
        }
        fun paceOf(d: Double, s: Long) = if (d < 200) null else s / (d / 1000)
        val half = distance / 2
        val mid = halfPoints.firstOrNull { it.first >= half }
        val first = mid?.let { paceOf(it.first, it.second) }
        val second = mid?.let { paceOf(distance - it.first, seconds - it.second) }
        return Facts(distance, seconds, splits, distance - splitStartDistance, seconds - splitStartSeconds, ascentTotal,
            first, second, plannedM, (legs.size - 1).coerceAtLeast(0))
    }

    fun pace(secondsPerKm: Double): String { val s = secondsPerKm.roundToInt(); return "${s / 60}:${"%02d".format(s % 60)}/km" }
    private fun duration(s: Long) = if (s >= 3600) "${s / 3600} h ${"%02d".format((s % 3600) / 60)}" else "${s / 60} min ${"%02d".format(s % 60)} s"
    private fun km(m: Double) = "%.2f".format(java.util.Locale.FRANCE, m / 1000)

    /** Les lignes de faits, telles que l'IA les reçoit (et telles qu'affichées si l'IA est absente). */
    fun linesFr(f: Facts): List<String> = buildList {
        add("Distance mesurée : ${km(f.distanceM)} km en ${duration(f.movingSeconds)} de déplacement" +
            (if (f.distanceM >= 200) ", allure moyenne ${pace(f.movingSeconds / (f.distanceM / 1000))}" else "") + ".")
        f.ascentM?.let { add("Dénivelé positif mesuré : ${it.roundToInt()} m (altitude GPS, à prendre comme un ordre de grandeur).") }
        if (f.splits.isNotEmpty()) {
            add("Allure par kilomètre : " + f.splits.joinToString(" ; ") { "km ${it.km} ${pace(it.seconds.toDouble())}" + (it.ascentM?.takeIf { a -> a >= 10 }?.let { a -> " (D+ ${a.roundToInt()} m)" } ?: "") } + ".")
            val fastest = f.splits.minBy { it.seconds }; val slowest = f.splits.maxBy { it.seconds }
            if (f.splits.size >= 3) add("Kilomètre le plus rapide : km ${fastest.km} (${pace(fastest.seconds.toDouble())}) ; le plus lent : km ${slowest.km} (${pace(slowest.seconds.toDouble())}).")
        }
        if (f.firstHalfPace != null && f.secondHalfPace != null) {
            val diff = (f.secondHalfPace - f.firstHalfPace).roundToInt()
            add("Première moitié ${pace(f.firstHalfPace)}, seconde moitié ${pace(f.secondHalfPace)} : " + when {
                diff <= -5 -> "seconde moitié plus rapide de ${-diff} s/km."
                diff >= 5 -> "seconde moitié plus lente de $diff s/km."
                else -> "allure régulière."
            })
        }
        f.plannedM?.let { add("Prévu : ${km(it)} km ; réalisé : ${km(f.distanceM)} km (${((f.distanceM / it) * 100).roundToInt()} %).") }
        if (f.cuts > 0) add("${f.cuts} coupure${if (f.cuts > 1) "s" else ""} (pause, interruption ou trou GPS) : ni distance ni temps n'y sont comptés.")
    }
}
