package com.programmesport.experience.health

import com.programmesport.experience.chart.TimeGaps
import com.programmesport.healtharchive.HealthDashboardValue
import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Une série = une métrique, une unité, une source. Jamais de mélange entre producteurs. */
data class SeriesKey(val metric: String, val unit: String, val sourceKey: String) {
    companion object { fun of(v: HealthDashboardValue) = SeriesKey(v.metric, v.unit, v.sourceKey) }
}

data class TimeWindow(val from: Instant, val until: Instant) {
    init { require(from < until) { "HEALTH_WINDOW_EMPTY" } }
    val millis: Long get() = Duration.between(from, until).toMillis()
    fun contains(at: Instant) = at >= from && at < until
    fun fraction(at: Instant): Float = (Duration.between(from, at).toMillis().toDouble() / millis).toFloat()
    fun previous() = TimeWindow(from.minus(Duration.between(from, until)), from)
}

/** Une observation telle que l'écran la montre : valeur exacte, instant, source, et de quoi retrouver l'original. */
data class ObservationView(
    val id: String,
    val revision: String,
    val at: Instant,
    val value: BigDecimal,
    val valueFr: String,
    val atFr: String,
    val sourceFr: String,
    val providerRevised: Boolean? = null,
)

data class SeriesPoint(val obs: ObservationView, val x: Float, val y: Float, val segment: Int)

/** Niveau de détail d'une série dense : une plage min–max de vraies observations par tranche de temps. */
data class SeriesEnvelope(val segment: Int, val x0: Float, val x1: Float, val low: SeriesPoint, val high: SeriesPoint, val count: Int)

data class SeriesGap(val x0: Float, val x1: Float, val from: Instant, val until: Instant, val open: Boolean, val labelFr: String)

data class AxisTick(val position: Float, val labelFr: String)

data class SeriesStats(
    val count: Int,
    val daysObserved: Int,
    val min: ObservationView,
    val max: ObservationView,
    val latest: ObservationView,
    /** Moyenne descriptive non pondérée : un calcul, dit comme tel. */
    val mean: BigDecimal,
    val meanFr: String,
)

/** Plage habituelle : les 50 % centraux de vos observations précédentes (référence personnelle, pas un seuil médical). */
data class UsualRange(val low: BigDecimal, val high: BigDecimal, val y0: Float, val y1: Float, val basedOn: Int, val textFr: String)

data class SeriesScene(
    val key: SeriesKey,
    val spec: MetricSpec,
    val titleFr: String,
    val sourceFr: String,
    val window: TimeWindow,
    /** Vraies observations à tracer, dans l'ordre du temps (toutes, ou les extrêmes de chaque tranche si la série est dense). */
    val points: List<SeriesPoint>,
    val envelopes: List<SeriesEnvelope>,
    val dense: Boolean,
    val gaps: List<SeriesGap>,
    val yTicks: List<AxisTick>,
    val xTicks: List<AxisTick>,
    val yLow: BigDecimal,
    val yHigh: BigDecimal,
    /** Position de « maintenant » si la fenêtre déborde dans le futur (au-delà : ni absence ni donnée). */
    val nowX: Float?,
    val stats: SeriesStats?,
    val usual: UsualRange?,
    val gapSummaryFr: String?,
    val descriptionFr: String,
    val emptyFr: String?,
    /** Nombre d'observations exclues de l'affichage par l'échantillonnage (toujours lisibles dans le détail exact). */
    val sampledOut: Int,
)

/**
 * Compose la scène d'une série sur une fenêtre. Règles (HEALTH-2027 §2–3) : seules les observations
 * de la fenêtre et de la série demandée ; doublons d'identifiant ignorés ; lacunes (intérieures et
 * bords) coupées et dites ; série dense → plages min–max de vraies observations par tranche, jamais
 * de moyenne tracée comme mesure ; axes lisibles ; inspection toujours sur une observation réelle.
 */
class SeriesComposer(private val zone: ZoneId, private val budget: Int = 240) {
    init { require(budget >= 20) }

    fun compose(
        key: SeriesKey,
        values: List<HealthDashboardValue>,
        window: TimeWindow,
        now: Instant,
        previous: List<HealthDashboardValue> = emptyList(),
        titleFr: String? = null,
        /** Premier instant de l'archive : avant lui, rien n'a jamais été reçu (ni lacune ni absence). */
        historyStart: Instant? = null,
    ): SeriesScene {
        val all = values.asSequence().filter { SeriesKey.of(it) == key && window.contains(it.at) }
            .distinctBy { it.id }.sortedWith(compareBy<HealthDashboardValue> { it.at }.thenBy { it.id }).toList()
        val first = all.firstOrNull() ?: values.firstOrNull { SeriesKey.of(it) == key }
        val spec = HealthCatalog.spec(key.metric, first?.family, first?.label)
        val title = titleFr ?: spec.shortFr
        val sourceFr = first?.source ?: "Source inconnue"
        val nowX = if (now < window.until) window.fraction(maxOf(now, window.from)) else null
        val xTicks = HealthAxes.timeTicks(window, zone)
        if (all.isEmpty()) {
            return SeriesScene(key, spec, title, sourceFr, window, emptyList(), emptyList(), false, emptyList(), emptyList(), xTicks,
                BigDecimal.ZERO, BigDecimal.ONE, nowX, null, null, null,
                "$title : aucune mesure enregistrée de cette source entre ${HealthAxes.day(window.from, zone)} et ${HealthAxes.day(window.until.minusMillis(1), zone)}.",
                "Aucune mesure enregistrée dans cette période.", 0)
        }
        fun view(v: HealthDashboardValue) = ObservationView(v.id, v.revision, v.at, v.value,
            HealthCatalog.format(v.value, v.unit, spec), HealthAxes.instant(v.at, zone), v.source, v.revisionInfo?.providerRevised)
        val views = all.map(::view)
        val stats = stats(views, all, spec)

        // Plage habituelle : seulement avec assez d'observations précédentes de la même série.
        val prior = previous.filter { SeriesKey.of(it) == key && it.at < window.from }.distinctBy { it.id }.map { it.value }.sorted()
        val usualValues = if (prior.size >= USUAL_MIN) quartiles(prior) else null

        var low = views.minOf { it.value }; var high = views.maxOf { it.value }
        usualValues?.let { (q1, q3) -> low = low.min(q1); high = high.max(q3) }
        val axis = HealthAxes.valueAxis(low, high, key.unit, spec)
        fun y(v: BigDecimal): Float = (BigDecimal.ONE - (v - axis.low).divide(axis.high - axis.low, MathContext.DECIMAL64)).toFloat()

        val times = all.map { it.at.toEpochMilli() }
        val segments = TimeGaps.segments(times)
        val threshold = TimeGaps.thresholdMillis(times)
        val points = views.mapIndexed { i, o -> SeriesPoint(o, window.fraction(o.at), y(o.value), segments[i]) }

        val gaps = buildList {
            TimeGaps.of(times).forEach { g ->
                add(SeriesGap(points[g.afterIndex].x, points[g.afterIndex + 1].x, Instant.ofEpochMilli(g.fromMillis), Instant.ofEpochMilli(g.untilMillis), false, g.labelFr))
            }
            if (threshold != null) {
                val leadFrom = maxOf(window.from, historyStart ?: window.from).coerceAtMost(all.first().at)
                val lead = Duration.between(leadFrom, all.first().at).toMillis()
                val short = Duration.between(window.from, window.until) <= Duration.ofHours(25)
                if (lead > threshold) add(0, SeriesGap(window.fraction(leadFrom), points.first().x, leadFrom, all.first().at, false,
                    if (short) "Aucune mesure avant ${HealthAxes.time(all.first().at, zone)}" else "Aucune mesure avant le ${HealthAxes.day(all.first().at, zone)}"))
                val end = minOf(now, window.until)
                val trail = Duration.between(all.last().at, end).toMillis()
                if (trail > threshold) add(SeriesGap(points.last().x, window.fraction(end), all.last().at, end, true,
                    "Aucune mesure depuis ${com.programmesport.HumanDuration.seconds(trail / 1000)}"))
            }
        }

        val dense = points.size > budget
        val envelopes = if (dense) envelopes(points) else emptyList()
        val drawn = if (dense) envelopes.flatMap { listOf(it.low, it.high) }.distinctBy { it.obs.id }.sortedBy { it.obs.at } else points

        val usual = usualValues?.let { (q1, q3) ->
            UsualRange(q1, q3, y(q3), y(q1), prior.size,
                "Plage habituelle : ${HealthCatalog.format(q1, key.unit, spec)} à ${HealthCatalog.format(q3, key.unit, spec)} — les 50 % centraux de vos ${prior.size} mesures précédentes. Une référence personnelle, pas une norme médicale.")
        }
        val interior = gaps.filter { !it.open }
        val gapSummary = TimeGaps.summaryFr(TimeGaps.of(times))
        val description = buildString {
            append("$title, $sourceFr : ")
            append(if (stats.count == 1) "une mesure" else "${stats.count} mesures")
            append(" entre ${HealthAxes.day(window.from, zone)} et ${HealthAxes.day(window.until.minusMillis(1), zone)}")
            if (stats.count > 1) append(", de ${stats.min.valueFr} à ${stats.max.valueFr}")
            append(". Dernière : ${stats.latest.valueFr}, ${stats.latest.atFr}.")
            gapSummary?.let { append(" $it") }
            gaps.firstOrNull { it.open }?.let { append(" ${it.labelFr}.") }
            usual?.let { append(" ${it.textFr}") }
        }
        return SeriesScene(key, spec, title, sourceFr, window, drawn, envelopes, dense, gaps, axis.ticks, xTicks, axis.low, axis.high,
            nowX, stats, usual, gapSummary ?: interior.takeIf { it.isNotEmpty() }?.first()?.labelFr, description,
            if (stats.count == 1) "Une seule mesure dans cette période : rien à relier." else null, points.size - drawn.size)
    }

    private fun stats(views: List<ObservationView>, values: List<HealthDashboardValue>, spec: MetricSpec): SeriesStats {
        val sum = views.fold(BigDecimal.ZERO) { a, o -> a + o.value }
        val mean = sum.divide(BigDecimal(views.size), 6, RoundingMode.HALF_UP)
        return SeriesStats(views.size, values.map { it.at.atZone(zone).toLocalDate() }.distinct().size,
            views.minWith(compareBy<ObservationView> { it.value }.thenBy { it.at }), views.maxWith(compareBy<ObservationView> { it.value }.thenByDescending { it.at }),
            views.last(), mean, HealthCatalog.format(mean, values.first().unit, spec, calculated = true))
    }

    /** Tranches de temps égales, jamais à cheval sur une lacune ; chaque tranche garde ses vraies extrêmes. */
    private fun envelopes(points: List<SeriesPoint>): List<SeriesEnvelope> {
        val slices = budget / 2
        return points.groupBy { it.segment to (it.x * slices).toInt().coerceIn(0, slices - 1) }.map { (k, group) ->
            val low = group.minWith(compareBy<SeriesPoint> { it.obs.value }.thenBy { it.obs.at })
            val high = group.maxWith(compareBy<SeriesPoint> { it.obs.value }.thenBy { it.obs.at })
            SeriesEnvelope(k.first, group.first().x, group.last().x, low, high, group.size)
        }.sortedBy { it.x0 }
    }

    companion object {
        /** En dessous, une plage habituelle n'aurait pas de sens. */
        const val USUAL_MIN = 8

        fun quartiles(sorted: List<BigDecimal>): Pair<BigDecimal, BigDecimal> {
            fun q(p: Double): BigDecimal {
                val rank = p * sorted.lastIndex; val lo = rank.toInt(); val part = BigDecimal(rank - lo)
                return sorted[lo] + ((sorted.getOrNull(lo + 1) ?: sorted[lo]) - sorted[lo]) * part
            }
            return q(0.25) to q(0.75)
        }

        /** Observation réelle la plus proche d'une position (0..1) ; null si la série est vide. */
        fun inspect(scene: SeriesScene, fraction: Float): SeriesPoint? =
            scene.points.minByOrNull { kotlin.math.abs(it.x - fraction) }

        /** Observation précédente / suivante parmi celles tracées (équivalent accessible du glissé). */
        fun step(scene: SeriesScene, currentId: String?, delta: Int): SeriesPoint? {
            if (scene.points.isEmpty()) return null
            val i = scene.points.indexOfFirst { it.obs.id == currentId }
            if (i < 0) return if (delta >= 0) scene.points.last() else scene.points.first()
            return scene.points.getOrNull((i + delta).coerceIn(0, scene.points.lastIndex))
        }
    }
}

/** Axes : graduations lisibles en français, temps selon la longueur de la fenêtre, valeurs « rondes ». */
object HealthAxes {
    private val DAY = DateTimeFormatter.ofPattern("d MMM", Locale.FRENCH)
    private val DAY_YEAR = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.FRENCH)
    private val INSTANT = DateTimeFormatter.ofPattern("d MMM yyyy 'à' HH:mm", Locale.FRENCH)
    private val HOUR = DateTimeFormatter.ofPattern("HH 'h'", Locale.FRENCH)
    private val MINUTE = DateTimeFormatter.ofPattern("HH:mm", Locale.FRENCH)
    private val WEEKDAY = DateTimeFormatter.ofPattern("EEE d", Locale.FRENCH)
    private val MONTH = DateTimeFormatter.ofPattern("MMM", Locale.FRENCH)
    private val YEAR = DateTimeFormatter.ofPattern("yyyy", Locale.FRENCH)

    fun day(at: Instant, zone: ZoneId): String = DAY_YEAR.format(at.atZone(zone))
    fun time(at: Instant, zone: ZoneId): String = String.format(Locale.FRENCH, "%02d:%02d", at.atZone(zone).hour, at.atZone(zone).minute)
    fun shortDay(at: Instant, zone: ZoneId): String = DAY.format(at.atZone(zone))
    fun instant(at: Instant, zone: ZoneId): String = INSTANT.format(at.atZone(zone))

    data class ValueAxis(val low: BigDecimal, val high: BigDecimal, val ticks: List<AxisTick>)

    fun valueAxis(min: BigDecimal, max: BigDecimal, unit: String, spec: MetricSpec): ValueAxis {
        var lo = min.toDouble(); var hi = max.toDouble()
        if (hi - lo < 1e-9) { val pad = maxOf(kotlin.math.abs(hi) * 0.05, if (unit == "s") 1800.0 else 1.0); lo -= pad; hi += pad }
        // Padding is display-only; a duration axis cannot create negative elapsed time.
        if (unit == "s") lo = maxOf(0.0, lo)
        val step = if (unit == "s") niceDurationStep((hi - lo) / 4) else niceStep((hi - lo) / 4)
        val low = kotlin.math.floor(lo / step) * step
        val high = kotlin.math.ceil(hi / step) * step
        val ticks = generateSequence(low) { it + step }.takeWhile { it <= high + step * 1e-6 }.map { v ->
            AxisTick((1.0 - (v - low) / (high - low)).toFloat(),
                if (unit == "s" && kotlin.math.abs(v) < 1e-9) "0 h"
                else HealthCatalog.format(BigDecimal(v).setScale(6, RoundingMode.HALF_UP), unit, spec).let { if (unit == "s") it else it.substringBefore(" ") })
        }.toList()
        return ValueAxis(BigDecimal(low), BigDecimal(high), ticks)
    }

    private fun niceStep(raw: Double): Double {
        if (raw <= 0) return 1.0
        val exp = kotlin.math.floor(kotlin.math.log10(raw)); val base = Math.pow(10.0, exp); val f = raw / base
        return base * when { f <= 1 -> 1.0; f <= 2 -> 2.0; f <= 5 -> 5.0; else -> 10.0 }
    }

    private fun niceDurationStep(raw: Double): Double = listOf(300.0, 600.0, 900.0, 1800.0, 3600.0, 7200.0, 10800.0, 21600.0).firstOrNull { it >= raw } ?: (kotlin.math.ceil(raw / 3600) * 3600)

    fun timeTicks(window: TimeWindow, zone: ZoneId): List<AxisTick> {
        val hours = window.millis / 3_600_000.0
        val start = window.from.atZone(zone)
        val (first, step, fmt) = when {
            hours <= 26 -> {
                // Une séance de 40 min ou un zoom de 15 min ont leurs repères : le pas suit la fenêtre.
                val minutes = when { hours <= .5 -> 5L; hours <= 1.5 -> 15L; hours <= 3 -> 30L; hours <= 7 -> 60L; hours <= 14 -> 180L; else -> 360L }
                val hour = start.truncatedTo(java.time.temporal.ChronoUnit.HOURS)
                val aligned = if (minutes >= 60) hour.withHour(hour.hour - hour.hour % (minutes / 60).toInt()) else hour
                val first = generateSequence(aligned) { it.plusMinutes(minutes) }.first { !it.toInstant().isBefore(window.from) }
                Triple(first, { z: java.time.ZonedDateTime -> z.plusMinutes(minutes) }, if (minutes < 60) MINUTE else HOUR)
            }
            hours <= 24 * 8 -> Triple(start.toLocalDate().plusDays(1).atStartOfDay(zone), { z: java.time.ZonedDateTime -> z.plusDays(1) }, WEEKDAY)
            hours <= 24 * 62 -> Triple(start.toLocalDate().plusDays(((8 - start.dayOfWeek.value) % 7).toLong()).atStartOfDay(zone), { z: java.time.ZonedDateTime -> z.plusWeeks(1) }, DAY)
            hours <= 24 * 400 -> Triple(start.toLocalDate().withDayOfMonth(1).plusMonths(1).atStartOfDay(zone), { z: java.time.ZonedDateTime -> z.plusMonths(1) }, MONTH)
            else -> Triple(start.toLocalDate().withDayOfYear(1).plusYears(1).atStartOfDay(zone), { z: java.time.ZonedDateTime -> z.plusYears(1) }, YEAR)
        }
        return generateSequence(first, step).takeWhile { it.toInstant() < window.until }
            .filter { it.toInstant() >= window.from }.take(12)
            .map { AxisTick(window.fraction(it.toInstant()), fmt.format(it).trimEnd('.')) }.toList()
    }
}
