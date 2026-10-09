package com.programmesport.adaptive

import com.programmesport.experience.health.ActivityEventInput
import com.programmesport.experience.health.FineMetricInput
import com.programmesport.experience.health.HealthPeriod
import com.programmesport.experience.health.SeriesKey
import com.programmesport.experience.health.SleepNightInput
import com.programmesport.healtharchive.*
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Lectures Santé 2027 : uniquement les lectures bornées de Work (`readDashboard`, fenêtre fine,
 * agrégation journalière en flux, jalons d'import) ; ce fichier ne fait que traduire leurs résultats
 * vers les entrées neutres du moteur `experience-2027`. Aucune nouvelle requête de stockage.
 */
internal data class HealthUniverseRead(
    val from: LocalDate,
    val through: LocalDate,
    val values: List<HealthDashboardValue>,
    val episodes: List<HealthEpisode>,
    val nights: List<SleepNightInput>,
    val activities: List<ActivityEventInput>,
    val fine: List<FineMetricInput>,
    val limited: Boolean,
) { override fun toString() = "HealthUniverseRead(REDACTED)" }

internal object HealthReading2027 {
    /** Fenêtre lue pour l'accueil (le moteur n'affirme rien au-delà). */
    const val HOME_DAYS = 35L
    /** Fenêtre lue pour une famille : 30 jours montrés, 60 jours précédents pour la plage habituelle. */
    const val FAMILY_DAYS = 90L

    suspend fun universe(data: HealthDataStore, from: LocalDate, through: LocalDate, zone: ZoneId, progress: (LocalDate) -> Unit = {}): HealthUniverseRead {
        val read = readDashboard(data, from, through, zone, progress = progress)
        if (read.limited) return HealthUniverseRead(from, through, emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), true)
        return withContext(Dispatchers.Default) {
            val sleepValues = read.values.filter { it.metric == "sleep_duration" || it.metric == "sleep_score" }.groupBy { it.revision }
            val nights = read.episodes.filter { it.kind == HealthEpisodeKind.SLEEP }.map { night(it, sleepValues) }
            val activities = read.episodes.filter { it.kind != HealthEpisodeKind.SLEEP && it.kind != HealthEpisodeKind.UNASSIGNED }.map(::activity)
            val fine = read.descriptors.filter { it.fine }.map { FineMetricInput(SeriesKey(it.metric, it.unit, it.sourceKey), it.label, it.family, it.source, it.at) }
            HealthUniverseRead(from, through, read.values, read.episodes, nights, activities, fine, false)
        }
    }

    private fun night(e: HealthEpisode, sleepValues: Map<String, List<HealthDashboardValue>>): SleepNightInput {
        val own = e.sourceRevisions.flatMap { sleepValues[it].orEmpty() }
        val overview = runCatching { HealthEpisodes.sleep(e) }.getOrNull()
        return SleepNightInput(e.id, e.start, e.end, overview,
            providedSeconds = own.firstOrNull { it.metric == "sleep_duration" && it.unit == "s" }?.value,
            providedSourceFr = own.firstOrNull { it.metric == "sleep_duration" }?.source,
            scoreSamsung = own.firstOrNull { it.metric == "sleep_score" }?.value,
            sourcesFr = e.seeds.map { HealthMetricExplorer.sourceLabel(it.raw) }.distinct(),
            observations = e.seeds.map { it.raw.key }.distinct().size,
            evidenceRevision = e.sourceRevisions.firstOrNull())
    }

    private fun activity(e: HealthEpisode): ActivityEventInput {
        fun canonical(metric: String, unit: String): BigDecimal? = e.canonicalMetrics.firstOrNull { it.metric == metric }?.canonical
            ?.evidence?.takeIf { it.normalizedUnit == unit }?.normalizedValue
        return ActivityEventInput(e.id, e.title, e.start, e.end,
            declaredSeconds = canonical("duration", "s"), distanceMeters = canonical("distance", "m"), calories = canonical("calories", "kcal"),
            sourcesFr = e.seeds.map { HealthMetricExplorer.sourceLabel(it.raw) }.distinct(),
            observations = e.seeds.map { it.raw.key }.distinct().size,
            conflictsFr = e.canonicalMetrics.filter { it.conflicting }.map { metricLabel(it.metric).lowercase() },
            personal = e.confidence == ContextConfidence.PERSONAL_DECISION,
            evidenceRevision = e.sourceRevisions.firstOrNull())
    }

    /**
     * État de lecture des sources, exactement comme l'écran de couverture de Work le calcule ; seuls les
     * états qui peuvent expliquer une absence récente sont rapportés (jamais un faux « tout est à jour »).
     */
    suspend fun readStatus(data: HealthDataStore): String? = withContext(Dispatchers.IO) {
        val milestones = data.importMilestones()
        val problems = HealthCoverage.sources.mapNotNull { source ->
            val attempts = milestones[source].orEmpty()
            val pending = data.pendingImports(source)
            val latest = HealthCoverage.latestAttempt(attempts + pending.mapNotNull { it.run })
            val confirmed = attempts.firstOrNull { it.status == HealthImportStatus.CONFIRMED }
            val problem = pending.any { it.id == latest?.id && it.problem != null }
            if (latest == null && confirmed == null) return@mapNotNull null
            HealthCoverage.readState(latest, confirmed, problem).takeIf {
                it in setOf(HealthCoverageReadState.FAILED, HealthCoverageReadState.PARTIAL, HealthCoverageReadState.PAUSED,
                    HealthCoverageReadState.READING, HealthCoverageReadState.REVIEW, HealthCoverageReadState.CANCELLED)
            }?.let { "${coverageSourceName(source)} : ${it.label.lowercase()}" }
        }
        problems.takeIf { it.isNotEmpty() }?.joinToString(" ; ")
    }

    /** Ce qu'une vue métrique doit lire, selon la nature et la période (jamais des années de mesures fines en mémoire). */
    sealed interface MetricRead {
        data class Values(val values: List<HealthDashboardValue>, val previous: List<HealthDashboardValue>) : MetricRead
        data class Aggregates(val days: List<HealthMetricDayAggregate>, val limited: Boolean) : MetricRead
        data object Limited : MetricRead
    }

    suspend fun metric(data: HealthDataStore, key: SeriesKey, fine: Boolean, period: HealthPeriod, through: LocalDate,
                       first: LocalDate?, zone: ZoneId): MetricRead {
        val from = period.from(through, first)
        val range = HealthMetricRange(from.atStartOfDay(zone).toInstant(), through.plusDays(1).atStartOfDay(zone).toInstant())
        return try {
            when {
                period == HealthPeriod.DAY -> {
                    val read = readHealthMetricWindow(data, range, zone, includeSourceSummaries = !fine)
                    if (read.limited) MetricRead.Limited else MetricRead.Values(read.values, emptyList())
                }
                fine || period in setOf(HealthPeriod.YEAR, HealthPeriod.ALL) -> {
                    val agg = readHealthMetricAggregation(data, key.metric, key.unit, key.sourceKey, range, zone)
                    if (agg.limited) MetricRead.Limited else MetricRead.Aggregates(agg.days, false)
                }
                else -> {
                    // Semaine, mois, 3 mois : la période et la précédente, pour comparer et situer la plage habituelle.
                    val read = readDashboard(data, period.from(through.minusDays(period.days!!), first), through, zone)
                    if (read.limited) MetricRead.Limited
                    else MetricRead.Values(read.values.filter { SeriesKey.of(it) == key }, read.values.filter { SeriesKey.of(it) == key })
                }
            }
        } catch (c: CancellationException) { throw c }
        catch (t: Throwable) { if (healthViewLimit(t)) MetricRead.Limited else throw t }
    }

    /** Une journée de fréquence cardiaque fine (≤ 25 h), avec ses épisodes. */
    suspend fun heartDay(data: HealthDataStore, day: LocalDate, zone: ZoneId): HealthMetricRead =
        readHealthMetricWindow(data, HealthMetricRange(day.atStartOfDay(zone).toInstant(), day.plusDays(1).atStartOfDay(zone).toInstant()), zone)

    /** Clé « métrique|unité|source » transmise par Aujourd'hui (`openHealthMetric`). */
    fun parseKey(text: String?): SeriesKey? {
        val parts = text?.split('|', limit = 3) ?: return null
        return if (parts.size == 3 && parts.all { it.isNotEmpty() }) SeriesKey(parts[0], parts[1], parts[2]) else null
    }

    fun keyText(key: SeriesKey) = "${key.metric}|${key.unit}|${key.sourceKey}"

    fun latestBefore(values: List<HealthDashboardValue>, metric: String, at: Instant): HealthDashboardValue? =
        values.filter { it.metric == metric && it.at <= at }.maxByOrNull { it.at }
}
