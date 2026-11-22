package com.programmesport.outing

import com.programmesport.GeoPoint
import com.programmesport.RouteMath
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * IA-6 — le commentaire d'une sortie enregistrée, à partir de la trace mesurée seule. Les coupures (pause, reprise,
 * interruption, trou GPS) sont celles de [MeasuredTrace.movementLegs], donc de l'enregistreur : aucune distance ni aucun temps ne les franchit.
 * Les faits produits ici sont la seule matière que l'IA peut commenter. Aucune écriture.
 */
object TraceCommentary {
    data class Split(val km: Int, val seconds: Long, val ascentM: Double?,
        /** Exact admitted duration, retained until presentation; absent on legacy caller-built facts. */
        val measuredMs: Long? = null)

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
        /** Ephemeral precision, not a stored recording or a second counter. */
        val movingMs: Long? = null,
        val tailMs: Long? = null,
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
        val legs = MeasuredTrace.movementLegs(samples, marks).filter { it.size >= 2 }
        if (legs.isEmpty()) return null
        val splits = mutableListOf<Split>()
        var distance = 0.0; var movingMs = 0L
        var splitStartDistance = 0.0; var splitStartMs = 0L; val splitElevations = mutableListOf<Double>()
        val halfPoints = mutableListOf<Pair<Double, Long>>() // distance and admitted milliseconds
        var ascentTotal: Double? = null
        var admittedIntervals = 0
        for (leg in legs) {
            leg.mapNotNull { it.elevationM }.takeIf { it.size >= 2 }?.let { ascentTotal = (ascentTotal ?: 0.0) + (ascent(it) ?: 0.0) }
            val movement = MovementAnchor()
            for (b in leg) {
                // STILL is retained for drawing, but the recorder does not count its drift
                // or duration as movement. A rejected sample already broke this leg.
                // Same anchor rule as the recorder: an ACCEPTED sample counts from the anchor.
                val a = movement.advance(b) ?: continue
                if (b.timeMs <= a.timeMs) continue
                val dtMs = b.timeMs - a.timeMs
                if (dtMs <= 0L || movingMs > Long.MAX_VALUE - dtMs) continue
                val d = RouteMath.distance(GeoPoint(a.lat, a.lon), GeoPoint(b.lat, b.lon))
                if (!d.isFinite() || d <= 0.0 || !(distance + d).isFinite()) continue
                val stepStartMs = movingMs
                distance += d; movingMs += dtMs; admittedIntervals++
                b.elevationM?.let { splitElevations += it }
                halfPoints += distance to movingMs
                while (distance - splitStartDistance >= 1000) {
                    // Interpolate within this admitted step only, in milliseconds. Convert
                    // cumulative boundaries, so split seconds plus tail equal total seconds.
                    val over = distance - splitStartDistance - 1000
                    val closeMs = (movingMs - (dtMs * over / d).roundToLong()).coerceIn(stepStartMs,movingMs)
                    splits += Split(splits.size + 1, closeMs / 1000 - splitStartMs / 1000,
                        ascent(splitElevations), closeMs - splitStartMs)
                    splitStartDistance += 1000; splitStartMs = closeMs; splitElevations.clear()
                }
            }
        }
        if (admittedIntervals == 0) return null
        fun paceOf(d: Double, ms: Long) = if (d < 200 || ms <= 0L) null else ms / d // ms/m = seconds/km
        val half = distance / 2
        val mid = halfPoints.firstOrNull { it.first >= half }
        val first = mid?.let { paceOf(it.first, it.second) }
        val second = mid?.let { paceOf(distance - it.first, movingMs - it.second) }
        return Facts(distance, movingMs / 1000, splits, distance - splitStartDistance,
            movingMs / 1000 - splitStartMs / 1000, ascentTotal, first, second,
            plannedM?.takeIf {it.isFinite() && it > 0.0}, (legs.size - 1).coerceAtLeast(0),
            movingMs, movingMs - splitStartMs)
    }

    fun pace(secondsPerKm: Double): String {
        if (!secondsPerKm.isFinite() || secondsPerKm <= 0.0 || secondsPerKm >= Long.MAX_VALUE.toDouble()) return "allure inconnue"
        val s = secondsPerKm.roundToLong()
        if (s <= 0L) return "allure inconnue"
        return "${s / 60}:${"%02d".format(s % 60)}/km"
    }

    private fun duration(s: Long) = if (s >= 3600) "${s / 3600} h ${"%02d".format((s % 3600) / 60)}" else "${s / 60} min ${"%02d".format(s % 60)} s"
    private fun km(m: Double) = "%.2f".format(java.util.Locale.FRANCE, m / 1000)

    /** Les lignes de faits, telles que l'IA les reçoit (et telles qu'affichées si l'IA est absente). */
    fun linesFr(f: Facts): List<String> = buildList {
        val measuredMs = if (f.movingMs != null) f.movingMs.takeIf {it > 0L}
            else f.movingSeconds.takeIf {it > 0L && it <= Long.MAX_VALUE / 1000}?.times(1000)
        val timeWords = when {
            measuredMs == null -> " ; durée en déplacement inconnue"
            measuredMs < 1000L -> " ; durée en déplacement inférieure à une seconde"
            else -> " en ${duration(measuredMs / 1000)} de déplacement"
        }
        add("Distance mesurée : ${km(f.distanceM)} km" + timeWords +
            (if (f.distanceM >= 200) ", allure moyenne " + (measuredMs?.let {pace(it / f.distanceM)} ?: "inconnue") else "") + ".")
        f.ascentM?.let { add("Dénivelé positif mesuré : ${it.roundToInt()} m (altitude GPS, à prendre comme un ordre de grandeur).") }
        if (f.splits.isNotEmpty()) {
            fun splitPace(split: Split) = pace(split.measuredMs?.div(1000.0) ?: split.seconds.toDouble())
            add("Allure par kilomètre : " + f.splits.joinToString(" ; ") { "km ${it.km} ${splitPace(it)}" + (it.ascentM?.takeIf { a -> a >= 10 }?.let { a -> " (D+ ${a.roundToInt()} m)" } ?: "") } + ".")
            val timed = f.splits.filter {it.measuredMs?.let {ms -> ms > 0L} ?: (it.seconds > 0L)}
            val fastest = timed.minByOrNull {it.measuredMs?.div(1000.0) ?: it.seconds.toDouble()}
            val slowest = timed.maxByOrNull {it.measuredMs?.div(1000.0) ?: it.seconds.toDouble()}
            if (timed.size >= 3 && fastest != null && slowest != null) add("Kilomètre le plus rapide : km ${fastest.km} (${splitPace(fastest)}) ; le plus lent : km ${slowest.km} (${splitPace(slowest)}).")
        }
        if (f.firstHalfPace?.let {it.isFinite() && it > 0.0} == true && f.secondHalfPace?.let {it.isFinite() && it > 0.0} == true) {
            val diff = (f.secondHalfPace - f.firstHalfPace).roundToInt()
            add("Première moitié ${pace(f.firstHalfPace)}, seconde moitié ${pace(f.secondHalfPace)} : " + when {
                diff <= -5 -> "seconde moitié plus rapide de ${-diff} s/km."
                diff >= 5 -> "seconde moitié plus lente de $diff s/km."
                else -> "allure régulière."
            })
        }
        f.plannedM?.takeIf {it.isFinite() && it > 0.0}?.let { add("Prévu : ${km(it)} km ; réalisé : ${km(f.distanceM)} km (${((f.distanceM / it) * 100).roundToInt()} %).") }
        if (f.cuts > 0) add("${f.cuts} coupure${if (f.cuts > 1) "s" else ""} (pause, interruption ou trou GPS) : ni distance ni temps n'y sont comptés.")
    }
}
