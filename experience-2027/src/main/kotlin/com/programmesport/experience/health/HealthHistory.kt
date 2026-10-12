package com.programmesport.experience.health

import java.math.BigDecimal
import java.math.MathContext
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/**
 * L'histoire longue d'une mesure (recette Galaxy 0.46, WC-G46-HEALTH-02) : plusieurs années, à
 * plusieurs résolutions, sans « fenêtre trop dense » ni faux zéro. La plateforme (Work,
 * `readHealthSummary`) agrège par jour, mois ou année et par source ; ce moteur décide ce qu'il est
 * honnête d'en montrer, à quelle échelle, et comment descendre d'une année à ses mois, d'un mois à
 * ses jours.
 *
 * Règles : une source à la fois (jamais de moyenne entre producteurs) ; une période sans mesure est
 * un vide dit, pas un zéro ; une quantité par intervalle (pas, énergie) n'a de total qu'à partir de
 * totaux journaliers vérifiés — sinon seul le nombre d'intervalles reçus est montré.
 */
enum class HistoryResolution(val labelFr: String, val unitFr: String, val pluralFr: String) {
    DAY("Jours", "jour", "jours"), MONTH("Mois", "mois", "mois"), YEAR("Années", "année", "années");
}

/** Une case de la plateforme : une série (métrique, unité, source) sur une période. */
data class HistoryBucket(
    val series: SeriesKey,
    val sourceFr: String,
    val from: LocalDate,
    val through: LocalDate,
    /** Observations retenues (exclusions personnelles déjà retirées par la plateforme). */
    val count: Long,
    val sum: BigDecimal,
    val min: BigDecimal,
    val max: BigDecimal,
    val latest: BigDecimal,
    val latestAt: Instant,
    /** Quantités par intervalle : somme des totaux journaliers **vérifiés** et nombre de jours couverts, si la plateforme les fournit. */
    val verifiedTotal: BigDecimal? = null,
    val verifiedDays: Int? = null,
)

sealed interface HistoryRead {
    /** Lecture en cours : enregistrements parcourus (la plateforme ne connaît pas le total à l'avance). */
    data class Reading(val scanned: Long) : HistoryRead
    data class Ready(val buckets: List<HistoryBucket>) : HistoryRead
    /** Lecture abandonnée : l'archive a changé pendant la lecture, ou le reçu est absent. */
    data object Refused : HistoryRead
    /** Période trop dense à cette échelle. Ce n'est pas un refus de reçu. */
    data object TooDense : HistoryRead
}

data class HistoryInputs(
    val metric: String,
    val unit: String,
    val labelFr: String,
    val from: LocalDate,
    val through: LocalDate,
    val resolution: HistoryResolution,
    val read: HistoryRead,
    /** Source choisie (`SeriesKey.sourceKey`) ; null = celle qui a le plus de mesures. */
    val source: String? = null,
    val today: LocalDate,
    val zone: ZoneId = ZoneId.systemDefault(),
)

data class ResolutionChoice(val resolution: HistoryResolution, val enabled: Boolean, val recommended: Boolean, val whyNotFr: String?)

data class Crumb(val labelFr: String, val from: LocalDate, val through: LocalDate, val resolution: HistoryResolution)

data class SourceChip(val key: String, val labelFr: String, val count: Long, val selected: Boolean)

/** Une colonne de l'histoire : plage min–max et moyenne des mesures (positions 0–1), ou vide dit. */
data class HistoryColumn(
    val from: LocalDate,
    val through: LocalDate,
    val labelFr: String,
    val x0: Float,
    val x1: Float,
    /** null = aucune mesure sur la période (un vide, jamais un zéro). */
    val low: Float?,
    val high: Float?,
    val mid: Float?,
    val count: Long,
    /** « mars 2024 : moyenne des mesures 58 bpm, de 51 à 71 bpm, 412 mesures » */
    val detailFr: String,
    /** Descendre d'un cran (année → mois → jours) ; null au jour (la journée s'ouvre dans la vue Jour). */
    val drill: Crumb?,
)

data class HistoryScene(
    val titleFr: String,
    val resolutions: List<ResolutionChoice>,
    val breadcrumb: List<Crumb>,
    val sources: List<SourceChip>,
    val columns: List<HistoryColumn>,
    val yTicks: List<AxisTick>,
    /** Ce que représente une colonne, dit une fois (« Plage des mesures et leur moyenne, par mois »). */
    val legendFr: String,
    /** Lecture, refus ou vide, en clair ; null quand les colonnes parlent d'elles-mêmes. */
    val statusFr: String?,
    val retry: Boolean,
    /** Couverture : « Mesures sur 41 mois des 60 de la période · 18 420 mesures ». */
    val coverageFr: String?,
    val summaryFr: String?,
    val descriptionFr: String,
)

object HealthHistory {
    private val FR = Locale.FRENCH
    private val MONTH = DateTimeFormatter.ofPattern("MMMM yyyy", FR)
    private val MONTH_SHORT = DateTimeFormatter.ofPattern("MMM", FR)
    private val DAY = DateTimeFormatter.ofPattern("d MMMM yyyy", FR)
    private val DAY_SHORT = DateTimeFormatter.ofPattern("d", FR)

    /** Colonnes au plus pour un écran : au-delà, la résolution plus large est proposée (jamais une fenêtre « trop dense »). */
    const val MAX_COLUMNS = 120

    fun periods(from: LocalDate, through: LocalDate, r: HistoryResolution): Long = when (r) {
        HistoryResolution.DAY -> ChronoUnit.DAYS.between(from, through) + 1
        HistoryResolution.MONTH -> ChronoUnit.MONTHS.between(YearMonth.from(from), YearMonth.from(through)) + 1
        HistoryResolution.YEAR -> (through.year - from.year + 1).toLong()
    }

    /** La résolution qui montre la période en entier sans écraser les colonnes. */
    fun recommended(from: LocalDate, through: LocalDate): HistoryResolution = when {
        periods(from, through, HistoryResolution.DAY) <= 62 -> HistoryResolution.DAY
        periods(from, through, HistoryResolution.MONTH) <= 36 -> HistoryResolution.MONTH
        else -> HistoryResolution.YEAR
    }

    private fun start(d: LocalDate, r: HistoryResolution) = when (r) {
        HistoryResolution.DAY -> d; HistoryResolution.MONTH -> d.withDayOfMonth(1); HistoryResolution.YEAR -> d.withDayOfYear(1)
    }
    private fun next(d: LocalDate, r: HistoryResolution) = when (r) {
        HistoryResolution.DAY -> d.plusDays(1); HistoryResolution.MONTH -> d.plusMonths(1); HistoryResolution.YEAR -> d.plusYears(1)
    }

    private fun label(d: LocalDate, r: HistoryResolution, long: Boolean) = when (r) {
        HistoryResolution.DAY -> if (long) DAY.format(d) else DAY_SHORT.format(d)
        HistoryResolution.MONTH -> if (long) MONTH.format(d) else MONTH_SHORT.format(d).removeSuffix(".")
        HistoryResolution.YEAR -> d.year.toString()
    }

    /** Le fil d'Ariane d'une période : tout l'historique, puis l'année, puis le mois. */
    fun breadcrumb(all: Crumb, from: LocalDate, through: LocalDate, r: HistoryResolution): List<Crumb> = buildList {
        add(all)
        if (r != HistoryResolution.YEAR && from.year == through.year && (from != all.from || through != all.through)) {
            val y = LocalDate.of(from.year, 1, 1)
            add(Crumb(from.year.toString(), maxOf(y, all.from), minOf(y.plusYears(1).minusDays(1), all.through), HistoryResolution.MONTH))
            if (r == HistoryResolution.DAY && YearMonth.from(from) == YearMonth.from(through)) {
                val m = from.withDayOfMonth(1)
                add(Crumb(MONTH.format(m), maxOf(m, all.from), minOf(m.plusMonths(1).minusDays(1), all.through), HistoryResolution.DAY))
            }
        }
    }

    fun scene(input: HistoryInputs, all: Crumb = Crumb("Tout l'historique", input.from, input.through, recommended(input.from, input.through))): HistoryScene {
        val spec = HealthCatalog.spec(input.metric, label = input.labelFr)
        val r = input.resolution
        val resolutions = HistoryResolution.entries.map { res ->
            val n = periods(input.from, input.through, res)
            ResolutionChoice(res, n <= MAX_COLUMNS, res == recommended(input.from, input.through),
                if (n <= MAX_COLUMNS) null else "$n ${res.pluralFr} : choisissez d'abord une période plus courte")
        }
        val crumbs = breadcrumb(all, input.from, input.through, r)
        val interval = spec.nature == MetricNature.INTERVAL_QUANTITY
        val legend = when {
            interval -> "Moyenne par jour des totaux journaliers vérifiés, par ${r.unitFr}"
            else -> "Plage des mesures (minimum à maximum) et leur moyenne, par ${r.unitFr}"
        }
        fun empty(status: String?, retry: Boolean = false) = HistoryScene(spec.shortFr, resolutions, crumbs, emptyList(), emptyList(), emptyList(), legend,
            status, retry, null, null, listOfNotNull(spec.shortFr, status).joinToString(". "))
        val buckets = when (val read = input.read) {
            is HistoryRead.Reading -> return empty("Lecture de l'archive : ${grouped(read.scanned)} enregistrements parcourus…")
            HistoryRead.Refused -> return empty("Lecture interrompue : l'archive a changé pendant la lecture. Réessayez.", retry = true)
            HistoryRead.TooDense -> return empty("Cette période est trop dense à cette échelle. Réessayez, ou choisissez une échelle plus large.", retry = true)
            is HistoryRead.Ready -> read.buckets.filter { it.series.metric == input.metric && it.series.unit == input.unit }
        }
        if (buckets.isEmpty()) return empty("Aucune mesure de cette donnée sur la période. Ce n'est pas une valeur nulle : rien n'a été reçu.")
        val bySource = buckets.groupBy { it.series.sourceKey }
        val chosen = input.source?.takeIf { it in bySource } ?: bySource.maxBy { (_, list) -> list.sumOf { it.count } }.key
        val sources = bySource.map { (key, list) -> SourceChip(key, list.first().sourceFr, list.sumOf { it.count }, key == chosen) }.sortedByDescending { it.count }
        val mine = bySource.getValue(chosen).associateBy { start(it.from, r) }

        // Valeur affichée d'une case : moyenne des mesures, ou moyenne journalière des totaux vérifiés.
        fun mean(b: HistoryBucket): BigDecimal? = when {
            interval -> b.verifiedTotal?.takeIf { (b.verifiedDays ?: 0) > 0 }?.divide(BigDecimal(b.verifiedDays!!), MathContext.DECIMAL64)
            b.count > 0 -> b.sum.divide(BigDecimal(b.count), MathContext.DECIMAL64)
            else -> null
        }
        val values = mine.values.flatMap { b -> if (interval) listOfNotNull(mean(b)) else listOfNotNull(b.min, b.max) }
        // Une quantité part de zéro (une barre) ; une mesure a l'échelle de ses valeurs (une plage).
        val lo = if (interval) values.minOrNull()?.let { BigDecimal.ZERO } else values.minOrNull()
        val hi = values.maxOrNull()
        val axis = if (lo != null && hi != null) HealthAxes.valueAxis(lo, hi, input.unit, spec) else null
        /** Hauteur depuis le bas (0–1) ; les graduations de l'axe, elles, sont données depuis le haut. */
        fun y(v: BigDecimal): Float = axis?.let { a -> ((v - a.low).toDouble() / (a.high - a.low).toDouble().coerceAtLeast(1e-9)).toFloat().coerceIn(0f, 1f) } ?: .5f
        fun fmt(v: BigDecimal, calculated: Boolean = false) = HealthCatalog.format(v, input.unit, spec, calculated)

        val total = periods(input.from, input.through, r).toInt()
        val columns = mutableListOf<HistoryColumn>()
        var d = start(input.from, r)
        var i = 0
        while (!d.isAfter(input.through) && i < MAX_COLUMNS) {
            val b = mine[d]
            val periodEnd = minOf(next(d, r).minusDays(1), input.through)
            val from = maxOf(d, input.from)
            val m = b?.let(::mean)
            val detail = when {
                b == null -> "${label(d, r, true)} : aucune mesure de cette source"
                interval && m == null -> "${label(d, r, true)} : ${grouped(b.count)} intervalles reçus ; total non vérifié à cette échelle — ouvrez la période pour les totaux journaliers"
                interval -> "${label(d, r, true)} : ${fmt(m!!, true)} par jour en moyenne sur ${b.verifiedDays} jour${if (b.verifiedDays!! > 1) "s" else ""} vérifiés, total ${fmt(b.verifiedTotal!!)}"
                else -> "${label(d, r, true)} : moyenne des mesures ${fmt(m!!, true)}, de ${fmt(b.min)} à ${fmt(b.max)}, ${grouped(b.count)} mesure${if (b.count > 1) "s" else ""}"
            }
            val drill = when (r) {
                HistoryResolution.YEAR -> Crumb(d.year.toString(), from, periodEnd, HistoryResolution.MONTH)
                HistoryResolution.MONTH -> Crumb(MONTH.format(d), from, periodEnd, HistoryResolution.DAY)
                HistoryResolution.DAY -> null
            }
            columns += HistoryColumn(from, periodEnd, label(d, r, false), i.toFloat() / total, (i + 1).toFloat() / total,
                low = if (b == null || interval) null else y(b.min),
                high = if (b == null) null else if (interval) m?.let(::y) else y(b.max),
                mid = m?.let(::y), count = b?.count ?: 0, detailFr = detail, drill = drill.takeIf { b != null })
            d = next(d, r); i++
        }
        val withData = columns.count { it.count > 0 }
        val count = mine.values.sumOf { it.count }
        val coverage = "Mesures sur $withData ${if (withData > 1) r.pluralFr else r.unitFr} des $total de la période · ${grouped(count)} mesure${if (count > 1) "s" else ""}" +
            (if (sources.size > 1) " · ${sources.size} sources, montrées séparément" else "")
        val means = mine.values.mapNotNull { b -> mean(b)?.let { b to it } }
        val summary = if (means.size < 2) null else {
            val (lowB, lowV) = means.minBy { it.second }
            val (highB, highV) = means.maxBy { it.second }
            val latest = mine.values.maxBy { it.latestAt }
            "${if (interval) "Moyenne journalière" else "Moyenne des mesures"} la ${spec.lowerWordFr} : ${fmt(lowV, true)} (${label(lowB.from, r, true)}) ; " +
                "la ${spec.higherWordFr} : ${fmt(highV, true)} (${label(highB.from, r, true)}). Dernière mesure : ${fmt(latest.latest)} le ${DAY.format(latest.latestAt.atZone(input.zone).toLocalDate())}."
        }
        return HistoryScene(spec.shortFr, resolutions, crumbs, sources, columns, axis?.ticks.orEmpty(), legend, null, false, coverage, summary,
            listOfNotNull("${spec.shortFr}, ${sources.first { it.selected }.labelFr}, par ${r.unitFr}", coverage, summary).joinToString(". "))
    }

    private fun grouped(n: Long): String = if (n < 10_000) n.toString() else n.toString().reversed().chunked(3).joinToString(" ").reversed()
}
