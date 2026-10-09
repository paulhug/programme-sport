package com.programmesport.experience.progress

import com.programmesport.experience.chart.TimeGaps
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow

/**
 * Graphe-instrument de progression : chaque point est un fait daté et sourcé, lisible exactement.
 *
 * Vérité : une ligne ne relie que des points **comparables**, jamais à travers une lacune (la lacune
 * est dessinée et dite) ; un point non comparable reste visible, creux, hors série, avec sa raison ;
 * une valeur calculée ou estimée est marquée comme telle ; aucune courbe lissée, aucun point
 * interpolé, aucun zéro inventé.
 *
 * Lacune (doctrine DATAVIZ-TRUTH « lacune ≠ pente ») : intervalle supérieur à 3 × la cadence
 * médiane de la série ([TimeGaps]), avec un plancher de [ProgressCharts.FLOOR_DAYS] jours (une
 * semaine sans séance n'est pas une lacune d'entraînement) et [ProgressCharts.DEFAULT_GAP_DAYS]
 * jours tant que la cadence ne peut pas être établie (moins de trois points). Un test passé toutes
 * les cinq semaines reste ainsi une série reliée ; trois mois d'arrêt dans une course hebdomadaire
 * sont une lacune.
 */
enum class PointKind(val labelFr: String) { MEASURED("mesuré"), CALCULATED("calculé"), ESTIMATED("estimé") }

data class ChartPoint(
    val id: String,
    val at: Instant,
    val value: Double,
    val valueFr: String,
    val whenFr: String,
    /** Ce qui rend ce point différent (« distance différente », « contexte allégé »…). */
    val noteFr: String? = null,
    val comparable: Boolean = true,
    val kind: PointKind = PointKind.MEASURED,
) {
    val readingFr: String get() = listOfNotNull("$whenFr : $valueFr", kind.takeIf { it != PointKind.MEASURED }?.labelFr, noteFr).joinToString(" · ")
}

/** [segment] : trait de la série comparable auquel le point appartient ; `null` pour un point creux (hors série, jamais relié). */
data class PlacedPoint(val point: ChartPoint, val x: Float, val y: Float, val segment: Int?)
data class ChartGap(val x0: Float, val x1: Float, val labelFr: String)
data class ChartTick(val position: Float, val labelFr: String)

data class ProgressChartScene(
    val points: List<PlacedPoint>,
    val gaps: List<ChartGap>,
    val xTicks: List<ChartTick>,
    val yTicks: List<ChartTick>,
    val targetY: Float?,
    val targetFr: String?,
    val lowerIsBetter: Boolean,
    /** Résumé lu par TalkBack : nombre de points, premier, dernier, extrêmes. */
    val descriptionFr: String,
    val axisNoteFr: String?,
)

object ProgressCharts {
    const val FLOOR_DAYS = 14L
    const val DEFAULT_GAP_DAYS = 42L
    private const val DAY_MS = 86_400_000L

    /** Seuil de lacune de la série, en millisecondes. */
    fun gapMillis(times: List<Long>): Double =
        maxOf(TimeGaps.thresholdMillis(times.sorted()) ?: (DEFAULT_GAP_DAYS * DAY_MS).toDouble(), (FLOOR_DAYS * DAY_MS).toDouble())
    private val DAY = DateTimeFormatter.ofPattern("d MMM", Locale.FRANCE)
    private val MONTH = DateTimeFormatter.ofPattern("MMM yyyy", Locale.FRANCE)

    fun scene(
        input: List<ChartPoint>,
        format: (Double) -> String,
        zone: ZoneId,
        lowerIsBetter: Boolean = false,
        target: Double? = null,
    ): ProgressChartScene? {
        val points = input.sortedWith(compareBy<ChartPoint> { it.at }.thenBy { it.id })
        if (points.isEmpty()) return null
        val first = points.first().at
        val last = points.last().at
        val span = Duration.between(first, last).toMillis().coerceAtLeast(1)
        fun x(at: Instant) = if (points.size == 1) .5f else (Duration.between(first, at).toMillis().toDouble() / span).toFloat()
        val values = points.map { it.value } + listOfNotNull(target)
        var lo = values.min(); var hi = values.max()
        if (hi - lo < 1e-9) { lo -= maxOf(abs(lo) * .1, 1.0); hi += maxOf(abs(hi) * .1, 1.0) }
        val pad = (hi - lo) * .08
        lo -= pad; hi += pad
        // « Mieux » vers le haut : pour un temps ou une allure, l'axe est inversé, et c'est dit.
        fun y(v: Double): Float = ((v - lo) / (hi - lo)).toFloat().let { if (lowerIsBetter) it else 1f - it }
        // La série comparable se relie par-dessus un point creux (qui reste visible, hors série), jamais à travers
        // une lacune entre deux points comparables. Une période sans aucune mesure est dessinée et dite.
        val gap = gapMillis(points.map { it.at.toEpochMilli() })
        fun apart(a: Instant, b: Instant) = Duration.between(a, b).toMillis() > gap
        var segment = 0
        var previous: ChartPoint? = null
        var lastComparable: ChartPoint? = null
        val gaps = ArrayList<ChartGap>()
        val placed = points.map { p ->
            val prev = previous
            if (prev != null && apart(prev.at, p.at)) gaps += ChartGap(x(prev.at), x(p.at), "${Duration.between(prev.at, p.at).toDays()} jours sans mesure")
            previous = p
            val line = if (!p.comparable) null else {
                val before = lastComparable
                if (before == null || apart(before.at, p.at)) segment++
                lastComparable = p
                segment
            }
            PlacedPoint(p, x(p.at), y(p.value), line)
        }
        val wide = Duration.between(first, last).toDays() > 300
        val xTicks = (if (points.size == 1) listOf(first) else List(4) { i -> first.plusMillis(span * i / 3) })
            .map { ChartTick(x(it), (if (wide) MONTH else DAY).format(it.atZone(zone))) }.distinctBy { it.labelFr }
        val step = nice((hi - lo) / 3)
        val yTicks = generateSequence(ceil(lo / step) * step) { it + step }.takeWhile { it <= hi + 1e-9 }.take(6)
            .map { ChartTick(y(it), format(it)) }.toList()
        val best = if (lowerIsBetter) points.minBy { it.value } else points.maxBy { it.value }
        val description = buildString {
            append("${points.size} point${if (points.size > 1) "s" else ""}, du ${points.first().whenFr} au ${points.last().whenFr}. ")
            append("Dernier : ${points.last().valueFr}. Meilleur : ${best.valueFr} (${best.whenFr}).")
            val hollow = points.count { !it.comparable }
            if (hollow > 0) append(" $hollow non comparable${if (hollow > 1) "s" else ""}.")
            if (gaps.isNotEmpty()) append(" ${gaps.size} période${if (gaps.size > 1) "s" else ""} sans mesure.")
        }
        return ProgressChartScene(placed, gaps, xTicks, yTicks, target?.let(::y), target?.let { "cible ${format(it)}" }, lowerIsBetter, description,
            if (lowerIsBetter) "Axe inversé : plus haut = plus rapide ou plus court." else null)
    }

    /** Le point le plus proche horizontalement d'une position de toucher (0..1). */
    fun nearest(scene: ProgressChartScene, fraction: Float): PlacedPoint? = scene.points.minByOrNull { abs(it.x - fraction) }

    /** Point précédent ou suivant (actions TalkBack). */
    fun step(scene: ProgressChartScene, currentId: String?, delta: Int): PlacedPoint? {
        val i = scene.points.indexOfFirst { it.point.id == currentId }
        val target = if (i < 0) (if (delta < 0) scene.points.lastIndex else 0) else i + delta
        return scene.points.getOrNull(target)
    }

    private fun nice(raw: Double): Double {
        if (raw <= 0 || !raw.isFinite()) return 1.0
        val e = 10.0.pow(floor(log10(raw)))
        val f = raw / e
        return e * when { f <= 1 -> 1.0; f <= 2 -> 2.0; f <= 2.5 -> 2.5; f <= 5 -> 5.0; else -> 10.0 }
    }
}
