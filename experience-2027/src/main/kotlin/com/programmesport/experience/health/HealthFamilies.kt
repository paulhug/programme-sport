package com.programmesport.experience.health

import com.programmesport.healtharchive.HealthDashboardValue
import com.programmesport.healtharchive.HealthMetricDayAggregate
import com.programmesport.healtharchive.HealthMetricRange
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/** Échelle de temps d'une vue Santé. La fenêtre se termine au jour `through` inclus. */
enum class HealthPeriod(val labelFr: String, val days: Long?) {
    DAY("Jour", 1), WEEK("Semaine", 7), MONTH("Mois", 30), QUARTER("3 mois", 91), YEAR("Année", 365), ALL("Tout", null);

    fun from(through: LocalDate, first: LocalDate?): LocalDate = days?.let { through.minusDays(it - 1) } ?: (first ?: through.minusDays(364)).coerceAtMost(through)
    fun move(through: LocalDate, direction: Int): LocalDate = days?.let { through.plusDays(it * direction) } ?: through
}

sealed interface FamilySection {
    val titleFr: String
    val key: SeriesKey?

    data class Series(val scene: SeriesScene, val otherSourcesFr: List<String>) : FamilySection {
        override val titleFr get() = scene.titleFr; override val key get() = scene.key
    }
    data class Days(val scene: DailyScene, val otherSourcesFr: List<String>) : FamilySection {
        override val titleFr get() = scene.titleFr; override val key get() = scene.key
    }
    data class Sleep(val scene: SleepScene) : FamilySection {
        override val titleFr = "Nuits"; override val key: SeriesKey? = null
    }
    data class Pressure(val scene: PressureScene) : FamilySection {
        override val titleFr = "Tension"; override val key: SeriesKey? = null
    }
    data class Sessions(val scene: ActivityScene) : FamilySection {
        override val titleFr = "Séances"; override val key: SeriesKey? = null
    }
    /** Mesures fines (échantillons) : elles s'ouvrent par journée, jamais chargées en bloc. */
    data class Fine(val entries: List<FineMetricInput>) : FamilySection {
        override val titleFr = "Mesures détaillées"; override val key: SeriesKey? = null
    }
}

data class FamilyScene(
    val family: HealthFamily,
    val titleFr: String,
    val intentFr: String,
    val periodFr: String,
    val sections: List<FamilySection>,
    val emptyFr: String?,
    val descriptionFr: String,
)

/**
 * Un univers par famille. Chaque métrique reçoit la vue de sa nature (jours, points, paires, nuits,
 * séances) ; chaque source a sa propre section, la plus fournie en premier ; rien n'est fusionné.
 */
class FamilyComposer(private val zone: ZoneId) {
    private val DAY = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.FRENCH)

    fun compose(family: HealthFamily, values: List<HealthDashboardValue>, from: LocalDate, through: LocalDate, now: Instant,
                nights: List<SleepNightInput> = emptyList(), activities: List<ActivityEventInput> = emptyList(),
                fine: List<FineMetricInput> = emptyList(), previous: List<HealthDashboardValue> = emptyList(),
                intervalObservations: List<HealthDashboardValue> = values, factWindow: HealthMetricRange? = null): FamilyScene {
        val own = values.filter { HealthCatalog.spec(it.metric, it.family, it.label).family == family }.distinctBy { it.id }
        val window = TimeWindow(from.atStartOfDay(zone).toInstant(), through.plusDays(1).atStartOfDay(zone).toInstant())
        val sections = ArrayList<FamilySection>()
        if (family == HealthFamily.SLEEP) {
            val sleep = SleepComposer(zone).compose(nights, from, through, now)
            if (sleep.nights.isNotEmpty()) sections += FamilySection.Sleep(sleep)
        }
        val bySeries = own.groupBy(SeriesKey::of)
        val metrics = bySeries.keys.map { it.metric }.distinct().sortedBy { ORDER.indexOf(it).let { i -> if (i < 0) 99 else i } }
        var pressureDone = false
        metrics.forEach { metric ->
            val spec = HealthCatalog.spec(metric)
            if (metric == "systolic" || metric == "diastolic") {
                if (!pressureDone) { pressureDone = true; sections += FamilySection.Pressure(CardioComposer(zone).pressure(own, window)) }
                return@forEach
            }
            // Dans l'univers Sommeil, la durée fournie et la fenêtre sont déjà dans les nuits.
            if (family == HealthFamily.SLEEP && metric in setOf("sleep_duration", "sleep_window") && sections.any { it is FamilySection.Sleep }) return@forEach
            val keys = bySeries.keys.filter { it.metric == metric }.sortedByDescending { k -> bySeries.getValue(k).size }
            keys.forEach { key ->
                val others = keys.filter { it != key }.map { bySeries.getValue(it).first().source }
                sections += when (spec.nature) {
                    MetricNature.DAILY_VALUE, MetricNature.INTERVAL_QUANTITY ->
                        FamilySection.Days(DailyComposer(zone).fromValues(key, own, from, through, now, previous,
                            intervalObservations = intervalObservations, factWindow = factWindow), others)
                    else -> FamilySection.Series(SeriesComposer(zone).compose(key, own, window, now, previous), others)
                }
            }
        }
        if (family == HealthFamily.ACTIVITY) {
            val act = ActivityComposer(zone).compose(activities, from, through)
            if (act.sessions.isNotEmpty()) sections += FamilySection.Sessions(act)
        }
        val fineHere = fine.filter { HealthCatalog.spec(it.key.metric, it.familyName).family == family }
        if (fineHere.isNotEmpty()) sections += FamilySection.Fine(fineHere)
        val periodFr = "${DAY.format(from)} → ${DAY.format(through)}"
        val empty = if (sections.isEmpty()) "Aucune donnée « ${family.titleFr} » enregistrée entre le ${DAY.format(from)} et le ${DAY.format(through)}." else null
        return FamilyScene(family, family.titleFr, family.intentFr, periodFr, sections, empty,
            "${family.titleFr}, $periodFr : " + (empty ?: sections.joinToString(" ; ") { it.titleFr }) + ".")
    }

    companion object {
        val ORDER = listOf("sleep_duration", "sleep_score", "sleep_window", "resting_heart_rate", "heart_rate", "oxygen", "systolic", "diastolic",
            "steps", "active_energy", "total_energy", "weight", "body_fat", "muscle", "lean_mass", "body_water_mass", "body_water_volume",
            "hrv_rmssd", "respiration", "temperature", "skin_temperature", "energy_score", "water", "food_energy")
    }
}

/** Comparaison à la période précédente de même durée : moyennes descriptives et comptes, même source. */
data class Comparison(val currentMean: BigDecimal, val previousMean: BigDecimal, val currentCount: Int, val previousCount: Int, val deltaFr: String, val textFr: String)

/** Le point inspecté et le chemin vers sa preuve. */
data class PointDetail(val obs: ObservationView, val unitFr: String?, val sourceFr: String, val revision: String, val textFr: String)

sealed interface MetricChart {
    data class Points(val scene: SeriesScene) : MetricChart
    data class Days(val scene: DailyScene) : MetricChart
}

data class MetricDetailScene(
    val key: SeriesKey,
    val spec: MetricSpec,
    val titleFr: String,
    val sourceFr: String,
    val period: HealthPeriod,
    val periodFr: String,
    val canGoNext: Boolean,
    val chart: MetricChart,
    val comparison: Comparison?,
    val inspected: PointDetail?,
    val observationsFr: String,
    val natureFr: String,
    val descriptionFr: String,
)

/**
 * Détail universel d'une métrique. Pour une période courte ou une mesure ponctuelle : les vraies
 * observations ; pour une période longue d'échantillons : les jours (agrégats de Work, des calculs) ;
 * pour une quantité : les jours (sommes des intervalles reçus). Toujours une seule source.
 */
class MetricDetailComposer(private val zone: ZoneId) {
    private val DAY = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.FRENCH)

    fun compose(key: SeriesKey, period: HealthPeriod, through: LocalDate, now: Instant, values: List<HealthDashboardValue>,
                previous: List<HealthDashboardValue> = emptyList(), aggregates: List<HealthMetricDayAggregate>? = null,
                aggregatesLimited: Boolean = false, firstDay: LocalDate? = null, inspectedId: String? = null,
                intervalObservations: List<HealthDashboardValue> = values, factWindow: HealthMetricRange? = null): MetricDetailScene {
        val first = values.firstOrNull { SeriesKey.of(it) == key } ?: aggregates?.firstOrNull()?.latest
        val spec = HealthCatalog.spec(key.metric, first?.family, first?.label)
        val from = period.from(through, firstDay)
        val window = TimeWindow(from.atStartOfDay(zone).toInstant(), through.plusDays(1).atStartOfDay(zone).toInstant())
        val today = now.atZone(zone).toLocalDate()
        val historyStart = firstDay?.atStartOfDay(zone)?.toInstant()
        val chart: MetricChart = when {
            // Mesures ponctuelles sur longue période : les vraies observations portées par les agrégats (plus basse, plus haute, dernière du jour).
            aggregates != null && spec.nature in setOf(MetricNature.SPOT, MetricNature.SOURCE_SCORE) -> MetricChart.Points(SeriesComposer(zone).compose(key,
                aggregates.flatMap { listOf(it.minimum, it.maximum, it.latest) }.distinctBy { it.id }, window, now, historyStart = historyStart))
            aggregates != null -> MetricChart.Days(DailyComposer(zone).fromAggregates(key, aggregates, from, through, now, aggregatesLimited, historyStart = firstDay))
            spec.nature == MetricNature.INTERVAL_QUANTITY && period != HealthPeriod.DAY ->
                MetricChart.Days(DailyComposer(zone).fromValues(key, values, from, through, now, previous, historyStart = firstDay,
                    intervalObservations = intervalObservations, factWindow = factWindow))
            spec.nature == MetricNature.DAILY_VALUE && (period.days ?: 999) >= 30 ->
                MetricChart.Days(DailyComposer(zone).fromValues(key, values, from, through, now, previous, historyStart = firstDay))
            else -> MetricChart.Points(SeriesComposer(zone).compose(key, values, window, now, previous, historyStart = historyStart))
        }
        val current = values.filter { SeriesKey.of(it) == key && window.contains(it.at) }.distinctBy { it.id }
        val before = previous.filter { SeriesKey.of(it) == key && window.previous().contains(it.at) }.distinctBy { it.id }
        val comparison = if (!spec.summable && period != HealthPeriod.ALL && current.size >= 3 && before.size >= 3 && aggregates == null) {
            fun mean(l: List<HealthDashboardValue>) = l.fold(BigDecimal.ZERO) { a, v -> a + v.value }.divide(BigDecimal(l.size), 6, RoundingMode.HALF_UP)
            val c = mean(current); val p = mean(before); val d = c - p
            val deltaFr = (if (d.signum() > 0) "+" else "") + HealthCatalog.format(d, key.unit, spec, calculated = true)
            Comparison(c, p, current.size, before.size, deltaFr,
                "Moyenne ${HealthCatalog.format(c, key.unit, spec, true)} sur ${current.size} mesures, contre ${HealthCatalog.format(p, key.unit, spec, true)} sur ${before.size} la période précédente (même source). Un écart n'est pas une amélioration ni une dégradation établie.")
        } else null
        val inspected = (current.firstOrNull { it.id == inspectedId })?.let { v ->
            PointDetail(ObservationView(v.id, v.revision, v.at, v.value, HealthCatalog.format(v.value, v.unit, spec), HealthAxes.instant(v.at, zone), v.source, v.revisionInfo?.providerRevised),
                HealthCatalog.unitFr(v.unit), v.source, v.revision,
                "${HealthCatalog.format(v.value, v.unit, spec)}, ${HealthAxes.instant(v.at, zone)}, ${v.source}. Instant de mesure fourni par la source ; l'enregistrement original et ses versions restent consultables.")
        }
        val observations = when (val c = chart) {
            is MetricChart.Points -> c.scene.stats?.let { "${it.count} mesure${if (it.count > 1) "s" else ""} · ${it.daysObserved} jour${if (it.daysObserved > 1) "s" else ""} représenté${if (it.daysObserved > 1) "s" else ""}" } ?: "Aucune mesure"
            is MetricChart.Days -> {
                val present = c.scene.slots.count { it is DaySlot.Present }
                val absent = c.scene.slots.count { it is DaySlot.Absent }
                "$present jour${if (present > 1) "s" else ""} avec mesure" + if (absent > 0) " · $absent sans mesure enregistrée" else ""
            }
        }
        val nature = when (spec.nature) {
            MetricNature.SAMPLES -> "Mesures détaillées fournies par la source ; sur une longue période, chaque jour est un calcul (moyenne des mesures enregistrées)."
            MetricNature.DAILY_VALUE -> "Une valeur par jour, fournie par la source."
            MetricNature.SPOT -> "Mesures ponctuelles datées ; rien n'est tracé entre deux mesures éloignées."
            MetricNature.INTERVAL_QUANTITY -> "Quantités par intervalle source ; le total d'un jour est la somme des intervalles enregistrés (calcul)."
            MetricNature.SOURCE_SCORE -> "Score calculé par la source elle-même ; Programme Sport ne le réinterprète pas."
            MetricNature.CALCULATED_DURATION -> "Durée calculée entre deux horaires enregistrés."
        }
        val periodFr = if (period == HealthPeriod.DAY) DAY.format(through) else "${DAY.format(from)} → ${DAY.format(through)}"
        val description = when (val c = chart) { is MetricChart.Points -> c.scene.descriptionFr; is MetricChart.Days -> c.scene.descriptionFr } +
            (comparison?.let { " ${it.textFr}" } ?: "")
        return MetricDetailScene(key, spec, spec.shortFr, first?.source ?: "Source inconnue", period, periodFr,
            period != HealthPeriod.ALL && through < today, chart, comparison, inspected, observations, nature, description)
    }
}

/**
 * Navigation Santé, pure et sauvegardable : une pile de lieux. Le retour restaure exactement le lieu
 * précédent (famille, période, point inspecté) ; aucun lieu n'est recréé avec des valeurs par défaut.
 */
object HealthNav {
    sealed interface Place {
        data object Home : Place
        data class Family(val family: HealthFamily, val period: HealthPeriod = HealthPeriod.MONTH, val through: LocalDate? = null) : Place
        data class Metric(val key: SeriesKey, val period: HealthPeriod, val through: LocalDate?, val inspectedId: String? = null) : Place
        /**
         * Une nuit, datée par son réveil : la page la relit seule (deux jours), même après une reprise.
         * `id` = [ANY_NIGHT] : « la nuit terminée ce jour-là », pour passer d'une nuit à l'autre.
         */
        data class Night(val id: String, val wakeDay: LocalDate) : Place
        /** Une séance, datée par son début : la page la relit seule (une journée). */
        data class Session(val id: String, val day: LocalDate) : Place
        data class Source(val revision: String) : Place
    }

    /** Profondeur bornée : l'état sauvegardé reste petit (identités et dates, jamais de valeurs de santé). */
    const val MAX_DEPTH = 24
    const val ANY_NIGHT = "*"

    fun open(stack: List<Place>, place: Place): List<Place> = when {
        stack.lastOrNull() == place -> stack
        stack.size >= MAX_DEPTH -> listOf(Place.Home) + stack.drop(stack.size - MAX_DEPTH + 2) + place
        else -> stack + place
    }
    fun back(stack: List<Place>): List<Place> = if (stack.size <= 1) listOf(Place.Home) else stack.dropLast(1)
    /** Remplace le lieu courant (changement de période, de point inspecté) sans empiler. */
    fun replace(stack: List<Place>, place: Place): List<Place> = if (stack.isEmpty()) listOf(place) else stack.dropLast(1) + place

    fun encode(stack: List<Place>): String = stack.joinToString("\n") { p ->
        when (p) {
            Place.Home -> "H"
            is Place.Family -> "F|${p.family.name}|${p.period.name}|${p.through ?: ""}"
            is Place.Metric -> "M|${p.period.name}|${p.through ?: ""}|${p.inspectedId ?: ""}|${p.key.metric}|${p.key.unit}|${p.key.sourceKey}"
            is Place.Night -> "N|${p.wakeDay}|${p.id}"
            is Place.Session -> "A|${p.day}|${p.id}"
            is Place.Source -> "S|${p.revision}"
        }
    }

    /** Décodage tolérant : une ligne illisible ramène à l'accueil plutôt qu'à un lieu inventé. */
    fun decode(text: String?): List<Place> {
        if (text.isNullOrBlank() || text.length > 16_384) return listOf(Place.Home)
        val out = text.split('\n').map { line ->
            val f = line.split('|')
            runCatching {
                when (f[0]) {
                    "H" -> Place.Home
                    "F" -> Place.Family(HealthFamily.valueOf(f[1]), HealthPeriod.valueOf(f[2]), f[3].takeIf { it.isNotEmpty() }?.let(LocalDate::parse))
                    "M" -> Place.Metric(SeriesKey(f[4], f[5], f.drop(6).joinToString("|")), HealthPeriod.valueOf(f[1]),
                        f[2].takeIf { it.isNotEmpty() }?.let(LocalDate::parse), f[3].takeIf { it.isNotEmpty() })
                    "N" -> Place.Night(f.drop(2).joinToString("|").also { require(it.isNotEmpty()) }, LocalDate.parse(f[1]))
                    "A" -> Place.Session(f.drop(2).joinToString("|").also { require(it.isNotEmpty()) }, LocalDate.parse(f[1]))
                    "S" -> Place.Source(f.drop(1).joinToString("|"))
                    else -> null
                }
            }.getOrNull() ?: return listOf(Place.Home)
        }
        val rooted = if (out.firstOrNull() == Place.Home) out else listOf(Place.Home) + out
        return if (rooted.size > MAX_DEPTH) listOf(Place.Home) else rooted
    }
}
