package com.programmesport.experience.health

import com.programmesport.healtharchive.HealthDashboardValue
import java.math.BigDecimal
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Contexte simultané reçu (nuit, activité) : association temporelle, jamais une cause. */
data class ContextBand(val id: String, val labelFr: String, val sleep: Boolean, val start: Instant, val end: Instant, val x0: Float, val x1: Float)

data class DistributionBin(val low: BigDecimal, val high: BigDecimal, val count: Int, val share: Float, val labelFr: String)

/**
 * Répartition des **mesures** reçues (nombre d'observations par classe), pas du temps passé :
 * une source qui mesure plus souvent pendant l'effort ne doit pas faire croire à un temps d'effort.
 */
data class Distribution(val bins: List<DistributionBin>, val observations: Int, val captionFr: String, val descriptionFr: String)

/** Une mesure de tension : systolique et diastolique d'un même enregistrement, jamais appariées par proximité. */
data class PressurePair(val at: Instant, val atFr: String, val systolic: ObservationView, val diastolic: ObservationView, val x: Float, val ySys: Float, val yDia: Float)

data class PressureScene(val pairs: List<PressurePair>, val unpaired: List<ObservationView>, val yTicks: List<AxisTick>, val xTicks: List<AxisTick>,
    val sourceFr: String, val descriptionFr: String, val emptyFr: String?)

/** Une journée de fréquence cardiaque : courbe (lacunes coupées), contexte reçu, répartition des mesures. */
data class HeartDayScene(val series: SeriesScene, val context: List<ContextBand>, val distribution: Distribution?, val restingFr: String?)

class CardioComposer(private val zone: ZoneId) {
    private val TIME = DateTimeFormatter.ofPattern("HH:mm", Locale.FRENCH)

    fun heartDay(key: SeriesKey, values: List<HealthDashboardValue>, window: TimeWindow, now: Instant,
                 nights: List<SleepNightInput>, activities: List<ActivityEventInput>, resting: HealthDashboardValue? = null): HeartDayScene {
        val series = SeriesComposer(zone).compose(key, values, window, now, titleFr = "Fréquence cardiaque")
        fun band(id: String, label: String, sleep: Boolean, s: Instant, e: Instant): ContextBand? {
            if (e <= window.from || s >= window.until) return null
            val a = maxOf(s, window.from); val b = minOf(e, window.until)
            return ContextBand(id, "$label · ${TIME.format(s.atZone(zone))} → ${TIME.format(e.atZone(zone))}", sleep, s, e, window.fraction(a), window.fraction(b))
        }
        val context = (nights.mapNotNull { band(it.id, "Sommeil", true, it.start, it.end) } +
            activities.mapNotNull { band(it.id, it.titleFr, false, it.start, it.end) }).sortedBy { it.x0 }
        val own = values.filter { SeriesKey.of(it) == key && window.contains(it.at) }.distinctBy { it.id }
        val spec = HealthCatalog.spec(key.metric)
        return HeartDayScene(series, context, distribution(own.map { it.value }, BigDecimal.TEN, key.unit, spec),
            resting?.let { "Fréquence cardiaque au repos fournie : ${HealthCatalog.format(it.value, it.unit, HealthCatalog.spec(it.metric))} (${it.source}). Repos déclaré par la source, pas déduit de cette courbe." })
    }

    fun distribution(values: List<BigDecimal>, width: BigDecimal, unit: String, spec: MetricSpec): Distribution? {
        if (values.size < 20) return null
        val lo = values.min().divideToIntegralValue(width) * width
        val bins = values.groupBy { (it - lo).divideToIntegralValue(width).toInt() }.toSortedMap()
        val n = values.size
        val out = (bins.firstKey()..bins.lastKey()).map { i ->
            val low = lo + width * BigDecimal(i); val high = low + width
            val c = bins[i]?.size ?: 0
            DistributionBin(low, high, c, c.toFloat() / n, "${HealthCatalog.format(low, unit, spec).substringBefore(" ")} – ${HealthCatalog.format(high, unit, spec)} : $c mesure${if (c > 1) "s" else ""}")
        }
        val top = out.maxBy { it.count }
        return Distribution(out, n, "Nombre de mesures enregistrées par plage de ${width.toPlainString()} ${HealthCatalog.unitFr(unit) ?: ""}. Ce n'est pas un temps passé : la fréquence de mesure varie.".replace("  ", " "),
            "Répartition des $n mesures : la plage la plus fréquente est ${top.labelFr}.")
    }

    /** Tension : appariement strict par enregistrement (même révision, même instant). */
    fun pressure(values: List<HealthDashboardValue>, window: TimeWindow): PressureScene {
        val own = values.filter { it.metric == "systolic" || it.metric == "diastolic" }.filter { window.contains(it.at) }.distinctBy { it.id }
        val spec = HealthCatalog.spec("systolic")
        fun view(v: HealthDashboardValue) = ObservationView(v.id, v.revision, v.at, v.value, HealthCatalog.format(v.value, v.unit, spec),
            HealthAxes.instant(v.at, zone), v.source)
        val grouped = own.groupBy { it.revision to it.at }
        val pairs = grouped.values.mapNotNull { g ->
            val sys = g.singleOrNull { it.metric == "systolic" }; val dia = g.singleOrNull { it.metric == "diastolic" }
            if (sys != null && dia != null) sys to dia else null
        }
        val pairedIds = pairs.flatMap { listOf(it.first.id, it.second.id) }.toSet()
        val unpaired = own.filter { it.id !in pairedIds }.sortedBy { it.at }.map(::view)
        val source = own.firstOrNull()?.source ?: "Source inconnue"
        if (pairs.isEmpty()) return PressureScene(emptyList(), unpaired, emptyList(), HealthAxes.timeTicks(window, zone), source,
            if (unpaired.isEmpty()) "Tension : aucune mesure dans cette période." else "Tension : ${unpaired.size} valeurs sans leur paire dans le même enregistrement.",
            "Aucune mesure de tension complète dans cette période.")
        val axis = HealthAxes.valueAxis(pairs.minOf { it.second.value }, pairs.maxOf { it.first.value }, "mmHg", spec)
        fun y(v: BigDecimal) = 1f - (v.toFloat() - axis.low.toFloat()) / (axis.high.toFloat() - axis.low.toFloat())
        val out = pairs.sortedBy { it.first.at }.map { (s, d) -> PressurePair(s.at, HealthAxes.instant(s.at, zone), view(s), view(d), window.fraction(s.at), y(s.value), y(d.value)) }
        val last = out.last()
        return PressureScene(out, unpaired, axis.ticks, HealthAxes.timeTicks(window, zone), source,
            "Tension : ${out.size} mesure${if (out.size > 1) "s" else ""} complète${if (out.size > 1) "s" else ""}. Dernière : ${last.systolic.valueFr.substringBefore(" ")}/${last.diastolic.valueFr}, ${last.atFr}.", null)
    }
}
