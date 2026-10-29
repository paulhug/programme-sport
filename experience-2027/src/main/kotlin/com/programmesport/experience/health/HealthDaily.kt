package com.programmesport.experience.health

import com.programmesport.healtharchive.HealthDashboardValue
import com.programmesport.healtharchive.HealthMetricDayAggregate
import com.programmesport.healtharchive.HealthIntervalTotal
import com.programmesport.healtharchive.HealthIntervalTotals
import com.programmesport.healtharchive.HealthMetricRange
import com.programmesport.healtharchive.HealthQuantityIssue
import com.programmesport.healtharchive.HealthSeriesId
import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/** Ce que représente la valeur d'un jour : jamais ambigu entre mesure et calcul. */
enum class DayValueKind(val captionFr: String) {
    OBSERVED("mesure du jour"),
    LATEST_OF_DAY("dernière mesure du jour"),
    SUM_OF_INTERVALS("somme des intervalles reçus · calcul"),
    RECEIVED_UNVERIFIED("somme des valeurs reçues · total non vérifié"),
    MEAN_OF_DAY("moyenne des mesures du jour · calcul"),
}

sealed interface DaySlot {
    val day: LocalDate
    val x0: Float
    val x1: Float

    data class Present(
        override val day: LocalDate, override val x0: Float, override val x1: Float,
        val dayFr: String,
        val value: BigDecimal, val valueFr: String, val kind: DayValueKind,
        /** Nombre de mesures ou d'intervalles reçus ce jour-là. */
        val count: Long,
        /** Quantité du jour en cours, ou lecture incomplète : la valeur n'est pas celle d'une journée entière. */
        val partial: Boolean,
        val y: Float,
        /** Observation à ouvrir pour la preuve (dernière du jour, ou extrême pour un agrégat). */
        val evidenceId: String,
        val evidenceRevision: String,
        val quantity: HealthIntervalTotal? = null,
        val quantityNoteFr: String? = null,
    ) : DaySlot

    /** Aucune mesure reçue ce jour-là : un emplacement vide, jamais une barre à zéro. */
    data class Absent(override val day: LocalDate, override val x0: Float, override val x1: Float, val dayFr: String) : DaySlot

    /** Jour pas encore arrivé dans la fenêtre : ni donnée ni absence. */
    data class Future(override val day: LocalDate, override val x0: Float, override val x1: Float) : DaySlot

    /** Jour antérieur à tout enregistrement de l'archive : rien n'a jamais été reçu, ce n'est pas une absence. */
    data class BeforeHistory(override val day: LocalDate, override val x0: Float, override val x1: Float) : DaySlot
}

data class DailyStats(val daysWithValue: Int, val daysAbsent: Int, val mean: BigDecimal, val meanFr: String,
    val lowest: DaySlot.Present, val highest: DaySlot.Present)

data class DailyScene(
    val key: SeriesKey,
    val spec: MetricSpec,
    val titleFr: String,
    val sourceFr: String,
    val from: LocalDate,
    val through: LocalDate,
    val slots: List<DaySlot>,
    /** Barres depuis zéro (quantités) ou points sur une échelle min–max (valeurs quotidiennes). */
    val bars: Boolean,
    val yTicks: List<AxisTick>,
    val stats: DailyStats?,
    val usual: UsualRange?,
    val unusual: Unusual.Statement?,
    val captionFr: String,
    val descriptionFr: String,
    /** Une valeur est-elle attendue chaque jour ? Sinon (pesée, tension), un jour vide n'est pas marqué comme manque. */
    val expectsDaily: Boolean = true,
)

/**
 * Valeurs par jour civil (fuseau de l'utilisateur, changements d'heure compris) : somme des
 * intervalles reçus pour une quantité, dernière mesure sinon. Le jour en cours est partiel ; un jour
 * sans mesure est absent ; le futur n'est rien.
 */
class DailyComposer(private val zone: ZoneId) {
    private val DAY = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.FRENCH)

    fun fromValues(key: SeriesKey, values: List<HealthDashboardValue>, from: LocalDate, through: LocalDate, now: Instant,
                   previous: List<HealthDashboardValue> = emptyList(), titleFr: String? = null, historyStart: LocalDate? = null,
                   intervalObservations: List<HealthDashboardValue> = values, factWindow: HealthMetricRange? = null): DailyScene {
        val own = values.filter { SeriesKey.of(it) == key }.distinctBy { it.id }
        val first = own.firstOrNull()
        val spec = HealthCatalog.spec(key.metric, first?.family, first?.label)
        val byDay = (own + previous.filter { SeriesKey.of(it) == key }).distinctBy { it.id }.groupBy { it.at.atZone(zone).toLocalDate() }
        val figures = byDay.mapValues { (_, list) ->
            val sorted = list.sortedWith(compareBy<HealthDashboardValue> { it.at }.thenBy { it.id })
            if (spec.summable) {
                val day = sorted.last().at.atZone(zone).toLocalDate()
                val a = day.atStartOfDay(zone).toInstant(); val b = day.plusDays(1).atStartOfDay(zone).toInstant()
                val proof = HealthIntervalTotals.day(intervalObservations, day, zone,
                    complete = factWindow?.let { a >= it.from && b <= it.until } == true).firstOrNull { it.series == HealthSeriesId(key.metric,key.unit,key.sourceKey) }
                DayFigure(proof?.verifiedTotal ?: sorted.fold(BigDecimal.ZERO) { a, v -> a + v.value },
                    if (proof?.verifiedTotal != null) DayValueKind.SUM_OF_INTERVALS else DayValueKind.RECEIVED_UNVERIFIED,
                    sorted.size.toLong(), sorted.last(), proof)
            }
            else DayFigure(sorted.last().value, if (sorted.size == 1) DayValueKind.OBSERVED else DayValueKind.LATEST_OF_DAY, sorted.size.toLong(), sorted.last())
        }
        val days = figures.filterKeys { it in from..through }
        val prior = if (spec.summable) figures.toSortedMap().filterKeys { it < from }.values.filter { it.quantity?.verifiedTotal != null }.map { it.value }
            else dayFigures(previous.filter { SeriesKey.of(it) == key && it.at.atZone(zone).toLocalDate() < from }.distinctBy { it.id }, spec)
        return build(key, spec, titleFr ?: spec.shortFr, first?.source ?: "Source inconnue", first?.unit ?: key.unit, from, through, now, days, prior, limited = false, historyStart)
    }

    /** Agrégats journaliers de Work (flux sur les mesures fines) : moyenne ou somme, toujours un calcul. */
    fun fromAggregates(key: SeriesKey, aggregates: List<HealthMetricDayAggregate>, from: LocalDate, through: LocalDate, now: Instant,
                       limited: Boolean = false, previous: List<HealthMetricDayAggregate> = emptyList(), titleFr: String? = null,
                       historyStart: LocalDate? = null, dailyValuesLatest: Boolean = false, emptySourceFr: String? = null): DailyScene {
        val first = aggregates.firstOrNull()?.latest
        val spec = HealthCatalog.spec(key.metric, first?.family, first?.label)
        // Un jour d'une seule mesure n'est pas un calcul : c'est cette mesure.
        fun figure(a: HealthMetricDayAggregate) = when {
            dailyValuesLatest && spec.nature == MetricNature.DAILY_VALUE -> DayFigure(a.latest.value,
                if(a.count==1L) DayValueKind.OBSERVED else DayValueKind.LATEST_OF_DAY,a.count,a.latest)
            spec.summable -> DayFigure(a.quantity?.verifiedTotal ?: a.sum,
                if(a.quantity?.verifiedTotal!=null) DayValueKind.SUM_OF_INTERVALS else DayValueKind.RECEIVED_UNVERIFIED, a.count, a.latest,a.quantity)
            a.count == 1L -> DayFigure(a.latest.value, DayValueKind.OBSERVED, 1, a.latest)
            else -> DayFigure(a.mean, DayValueKind.MEAN_OF_DAY, a.count, a.latest)
        }
        val days = aggregates.filter { it.day in from..through }.associate { it.day to figure(it) }
        val prior = previous.filter { it.day < from && (!spec.summable || it.quantity?.verifiedTotal!=null) }.sortedBy { it.day }.map { figure(it).value }
        return build(key, spec, titleFr ?: spec.shortFr, first?.source ?: emptySourceFr ?: "Source inconnue", first?.unit ?: key.unit, from, through, now, days, prior, limited, historyStart)
    }

    private data class DayFigure(val value: BigDecimal, val kind: DayValueKind, val count: Long, val evidence: HealthDashboardValue,
                                 val quantity: HealthIntervalTotal? = null)

    private fun dayFigures(values: List<HealthDashboardValue>, spec: MetricSpec): List<BigDecimal> =
        values.groupBy { it.at.atZone(zone).toLocalDate() }.toSortedMap().values.map { list ->
            if (spec.summable) list.fold(BigDecimal.ZERO) { a, v -> a + v.value } else list.maxWith(compareBy<HealthDashboardValue> { it.at }.thenBy { it.id }).value
        }

    private fun build(key: SeriesKey, spec: MetricSpec, title: String, source: String, unit: String, from: LocalDate, through: LocalDate,
                      now: Instant, days: Map<LocalDate, DayFigure>, prior: List<BigDecimal>, limited: Boolean, historyStart: LocalDate?): DailyScene {
        require(!through.isBefore(from)) { "HEALTH_DAYS_EMPTY" }
        val today = now.atZone(zone).toLocalDate()
        val total = ChronoUnit.DAYS.between(from, through).toInt() + 1
        val calculated = spec.summable || days.values.any { it.kind == DayValueKind.MEAN_OF_DAY }
        val bars = spec.summable
        val present = days.values.map { it.value }
        val usualValues = if (prior.size >= SeriesComposer.USUAL_MIN) SeriesComposer.quartiles(prior.sorted()) else null
        var lo = if (bars) BigDecimal.ZERO else (present + listOfNotNull(usualValues?.first)).minOrNull() ?: BigDecimal.ZERO
        var hi = (present + listOfNotNull(usualValues?.second)).maxOrNull() ?: BigDecimal.ONE
        if (bars && hi.signum() == 0) hi = BigDecimal.ONE
        val axis = HealthAxes.valueAxis(lo, hi, unit, spec)
        lo = axis.low; hi = axis.high
        fun y(v: BigDecimal) = (BigDecimal.ONE - (v - lo).divide(hi - lo, MathContext.DECIMAL64)).toFloat()
        val slots = (0 until total).map { i ->
            val day = from.plusDays(i.toLong()); val x0 = i.toFloat() / total; val x1 = (i + 1f) / total
            val f = days[day]
            when {
                // Seule une quantité cumulée est incomplète le jour même ; une valeur quotidienne fournie (FC au repos) est entière.
                f != null -> DaySlot.Present(day, x0, x1, DAY.format(day), f.value, HealthCatalog.format(f.value, unit, spec, calculated = f.kind != DayValueKind.OBSERVED && f.kind != DayValueKind.LATEST_OF_DAY),
                    f.kind, f.count, partial = (spec.summable && (day == today || f.quantity?.verifiedTotal == null)) || limited,
                    y = y(f.value), evidenceId = f.evidence.id, evidenceRevision = f.evidence.revision, quantity = f.quantity,
                    quantityNoteFr = if (f.kind != DayValueKind.RECEIVED_UNVERIFIED) null else
                        if (f.quantity?.issues?.any { it in setOf(HealthQuantityIssue.OVERLAP,HealthQuantityIssue.DUPLICATE_INTERVAL) } == true)
                            "intervalles reçus qui se recouvrent : total non vérifié"
                        else "Somme des valeurs reçues : total non vérifié.")
                day > today -> DaySlot.Future(day, x0, x1)
                historyStart != null && day < historyStart -> DaySlot.BeforeHistory(day, x0, x1)
                else -> DaySlot.Absent(day, x0, x1, DAY.format(day))
            }
        }
        val presentSlots = slots.filterIsInstance<DaySlot.Present>()
        // Le jour en cours n'entre ni dans les statistiques ni dans la phrase « inhabituel » d'une quantité (journée incomplète).
        val complete = presentSlots.filter { !(it.partial && spec.summable) }
        val stats = complete.takeIf { it.isNotEmpty() }?.let { list ->
            val mean = list.fold(BigDecimal.ZERO) { a, s -> a + s.value }.divide(BigDecimal(list.size), 6, RoundingMode.HALF_UP)
            DailyStats(list.size, slots.count { it is DaySlot.Absent }, mean, HealthCatalog.format(mean, unit, spec, calculated = true),
                list.minWith(compareBy<DaySlot.Present> { it.value }.thenBy { it.day }), list.maxWith(compareBy<DaySlot.Present> { it.value }.thenByDescending { it.day }))
        }
        val usual = usualValues?.let { (q1, q3) ->
            UsualRange(q1, q3, y(q3), y(q1), prior.size,
                "Plage habituelle : ${HealthCatalog.format(q1, unit, spec, calculated)} à ${HealthCatalog.format(q3, unit, spec, calculated)} — les 50 % centraux de vos ${prior.size} jours précédents. Une référence personnelle, pas une norme.")
        }
        val latestComplete = complete.lastOrNull()
        val unusual = latestComplete?.let { last ->
            val before = prior + complete.filter { it.day < last.day }.map { it.value }
            Unusual.of(last.value, before, spec, if (spec.summable) "jours" else "mesures")?.let { it.copy(subjectFr = DAY.format(last.day)) }
        }
        val caption = when {
            spec.summable -> "Chaque barre : ${if (days.values.any { it.kind == DayValueKind.RECEIVED_UNVERIFIED }) DayValueKind.RECEIVED_UNVERIFIED.captionFr else DayValueKind.SUM_OF_INTERVALS.captionFr}. Un jour vide n'a rien reçu ; ce n'est pas zéro." +
                (if (days.values.any { it.kind == DayValueKind.RECEIVED_UNVERIFIED }) " Les sommes non vérifiées restent des valeurs reçues, exclues des comparaisons de totaux journaliers." else "")
            calculated -> "Chaque point : ${DayValueKind.MEAN_OF_DAY.captionFr}."
            else -> "Chaque point : la dernière mesure reçue ce jour-là."
        } + (historyStart?.takeIf { it > from }?.let { " Avant le ${DAY.format(it)}, l'archive ne contient rien : ce n'est pas une absence." } ?: "")
        val absent = slots.count { it is DaySlot.Absent }
        val description = buildString {
            append("$title, $source, du ${DAY.format(from)} au ${DAY.format(through)} : ")
            append(if (presentSlots.isEmpty()) "aucun jour avec mesure" else "${presentSlots.size} jours avec mesure")
            if (absent > 0) append(", $absent sans mesure")
            append(".")
            stats?.let { append(" De ${it.lowest.valueFr} (${DAY.format(it.lowest.day)}) à ${it.highest.valueFr} (${DAY.format(it.highest.day)}).") }
            presentSlots.lastOrNull()?.takeIf { it.partial && it.day == today }?.let { append(" Aujourd'hui, en cours : ${it.valueFr}.") }
            presentSlots.mapNotNull { it.quantityNoteFr }.distinct().forEach { append(" $it") }
            if (limited) append(" Lecture limitée : valeurs partielles.")
            unusual?.let { append(" ${it.textFr}") }
        }
        return DailyScene(key, spec, title, source, from, through, slots, bars, axis.ticks, stats, usual, unusual, caption, description,
            expectsDaily = spec.nature in setOf(MetricNature.DAILY_VALUE, MetricNature.INTERVAL_QUANTITY, MetricNature.SAMPLES))
    }
}

/**
 * « Inhabituel pour vous » : seulement quand c'est démontrable par un comptage simple sur vos propres
 * mesures précédentes (au moins [MIN] valeurs, les [WINDOW] plus récentes). La phrase donne le compte ;
 * elle ne dit ni cause, ni gravité, ni norme.
 */
object Unusual {
    const val MIN = 10
    const val WINDOW = 30

    data class Statement(val direction: Int, val beyond: Int, val of: Int, val textFr: String, val subjectFr: String? = null)

    fun of(latest: BigDecimal, previous: List<BigDecimal>, spec: MetricSpec, nounFr: String = "mesures"): Statement? {
        val recent = previous.takeLast(WINDOW)
        if (recent.size < MIN) return null
        val n = recent.size
        val below = recent.count { it < latest }
        val above = recent.count { it > latest }
        val needed = kotlin.math.ceil(n * 0.9).toInt()
        return when {
            below == n -> Statement(1, n, n, "${spec.higherWordFr.replaceFirstChar { it.uppercase() }} que vos $n $nounFr précédent${if (nounFr == "jours") "s" else "es"}. Inhabituel pour vous, sans autre conclusion.")
            above == n -> Statement(-1, n, n, "${spec.lowerWordFr.replaceFirstChar { it.uppercase() }} que vos $n $nounFr précédent${if (nounFr == "jours") "s" else "es"}. Inhabituel pour vous, sans autre conclusion.")
            below >= needed -> Statement(1, below, n, "${spec.higherWordFr.replaceFirstChar { it.uppercase() }} que $below de vos $n $nounFr précédent${if (nounFr == "jours") "s" else "es"}. Inhabituel pour vous, sans autre conclusion.")
            above >= needed -> Statement(-1, above, n, "${spec.lowerWordFr.replaceFirstChar { it.uppercase() }} que $above de vos $n $nounFr précédent${if (nounFr == "jours") "s" else "es"}. Inhabituel pour vous, sans autre conclusion.")
            else -> null
        }
    }
}
