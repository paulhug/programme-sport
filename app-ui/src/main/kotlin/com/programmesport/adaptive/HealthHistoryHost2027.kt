package com.programmesport.adaptive

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import com.programmesport.experience.health.*
import com.programmesport.ScreenFailures
import com.programmesport.healtharchive.*
import java.math.BigDecimal
import java.time.*
import kotlinx.coroutines.*

/** One authoritative read, with the same source-day/fine-point readers as metric drill-down. */
internal suspend fun readHealthHistory2027(data: HealthDataStore, key: SeriesKey,
    from: LocalDate, through: LocalDate, resolution: HistoryResolution, zone: ZoneId,
    progress: (Long) -> Unit = {}): HistoryRead = withContext(Dispatchers.Default) {
    val range = HealthMetricRange(from.atStartOfDay(zone).toInstant(), through.plusDays(1).atStartOfDay(zone).toInstant())
    val ctx = currentCoroutineContext()
    suspend fun stamp() = withContext(Dispatchers.IO) {
        data.streamingProjectionStamp(range.from, range.until, HealthBrowseProjection.dashboardTypes, progress) { ctx.ensureActive() }
    }
    val receipt = stamp() ?: return@withContext HistoryRead.Refused
    val needsDays = HealthCatalog.spec(key.metric).nature == MetricNature.SAMPLES || key.metric in HealthIntervalTotals.metrics
    fun start(d: LocalDate) = when (resolution) {
        HistoryResolution.DAY -> d
        HistoryResolution.MONTH -> d.withDayOfMonth(1)
        HistoryResolution.YEAR -> d.withDayOfYear(1)
    }
    val result = if (!needsDays) {
        val summary = readHealthSummary(data, range, zone, HealthSummaryResolution.valueOf(resolution.name), progress = progress)
        if (receipt != stamp()) return@withContext HistoryRead.Refused
        if (summary.limited) return@withContext HistoryRead.TooDense
        summary.buckets.filter { it.series.metric == key.metric && it.series.unit == key.unit }.map { b -> HistoryBucket(
            SeriesKey(b.series.metric, b.series.unit, b.series.sourceKey), b.latest.source, b.from, b.through,
            b.count, b.sum, b.minimum.value, b.maximum.value, b.latest.value, b.latest.at)
        }
    } else buildList {
        var seen = 0L
        val first = readHealthMetricAggregation(data, key.metric, key.unit, key.sourceKey, range, zone) {
            progress(++seen)
        }
        if (receipt != stamp()) return@withContext HistoryRead.Refused
        if (first.limited) return@withContext HistoryRead.TooDense
        val sources = (first.sources + key.sourceKey).distinct()
        for (source in sources) {
            ensureActive()
            val read = if (source == key.sourceKey) first else readHealthMetricAggregation(data, key.metric, key.unit, source, range, zone)
            if (receipt != stamp()) return@withContext HistoryRead.Refused
            if (read.limited) return@withContext HistoryRead.TooDense
            for ((period, days) in read.days.groupBy { start(it.day) }) {
                val end = when (resolution) {
                    HistoryResolution.DAY -> period
                    HistoryResolution.MONTH -> period.plusMonths(1).minusDays(1)
                    HistoryResolution.YEAR -> period.plusYears(1).minusDays(1)
                }
                // A partial received interval sum cannot become a verified full-day total.
                val verified = days.mapNotNull { d -> d.quantity?.takeIf {
                    it.receivedIntervalsCoverWindow && it.issues.isEmpty()
                }?.verifiedTotal }
                val latest = days.maxBy { it.latest.at }.latest
                add(HistoryBucket(SeriesKey(key.metric, key.unit, source), latest.source,
                    maxOf(from, period), minOf(through, end), days.sumOf { it.count },
                    days.fold(BigDecimal.ZERO) { sum, day -> sum + day.sum },
                    days.minOf { it.minimum.value }, days.maxOf { it.maximum.value }, latest.value, latest.at,
                    verified.takeIf { it.size == days.size }?.fold(BigDecimal.ZERO, BigDecimal::add),
                    verified.size.takeIf { it == days.size && it > 0 }))
            }
        }
    }
    ensureActive()
    if (receipt != stamp()) HistoryRead.Refused else HistoryRead.Ready(result)
}

/**
 * CV-SANTE-11 (L-CL-28) : ce qu'une exception de lecture veut dire à l'écran. [HistoryRead.Refused] reste réservé au
 * changement d'empreinte, rendu par [readHealthHistory2027] lui-même ; une limite de vue est [HistoryRead.TooDense] ; toute
 * autre erreur ordinaire (SQLite, E/S, état) est [HistoryRead.Failed]. Annulation et erreurs fatales ne sont jamais avalées.
 */
internal fun historyReadFailure(t: Throwable): HistoryRead {
    if (t is CancellationException || ScreenFailures.fatal(t)) throw t
    return if (healthViewLimit(t)) HistoryRead.TooDense else HistoryRead.Failed
}

@Composable
internal fun HealthHistoryHost2027(data: HealthDataStore, key: SeriesKey, bounds: Pair<LocalDate, LocalDate>,
    zone: ZoneId, today: LocalDate, refresh: Int, onDay: (SeriesKey, LocalDate) -> Unit, onBack: () -> Unit) {
    val all = remember(bounds) { Crumb("Tout l'historique", bounds.first, bounds.second,
        HealthHistory.recommended(bounds.first, bounds.second)) }
    var fromText by rememberSaveable { mutableStateOf(all.from.toString()) }
    var throughText by rememberSaveable { mutableStateOf(all.through.toString()) }
    var resolutionText by rememberSaveable { mutableStateOf(all.resolution.name) }
    var source by rememberSaveable { mutableStateOf(key.sourceKey) }
    var focus by rememberSaveable { mutableStateOf<Int?>(null) }
    var retry by remember { mutableIntStateOf(0) }
    val from = LocalDate.parse(fromText)
    val through = LocalDate.parse(throughText)
    val resolution = HistoryResolution.valueOf(resolutionText)
    var read by remember(data, key, from, through, resolution, refresh, retry) { mutableStateOf<HistoryRead>(HistoryRead.Reading(0)) }
    LaunchedEffect(data, key, from, through, resolution, refresh, retry) {
        try { read = readHealthHistory2027(data, key, from, through, resolution, zone) { read = HistoryRead.Reading(it) } }
        catch (c: CancellationException) { throw c }
        catch (t: Throwable) { read = historyReadFailure(t) }
    }
    val scene = remember(read, from, through, resolution, source, today, all) {
        val scene=HealthHistory.scene(HistoryInputs(key.metric, key.unit, HealthCatalog.spec(key.metric).shortFr,
            from, through, resolution, read, source, today, zone), all)
        if(key.metric in HealthIntervalTotals.metrics)scene.copy(legendFr=scene.legendFr+
            " dans l’archive reçue ; exhaustivité du fournisseur non attestée.") else scene
    }
    fun navigate(c: Crumb) { fromText = c.from.toString(); throughText = c.through.toString(); resolutionText = c.resolution.name; focus = null }
    fun back() { scene.breadcrumb.dropLast(1).lastOrNull()?.let(::navigate) ?: onBack() }
    BackHandler(onBack = ::back)
    HealthHistory2027(scene, focus, { focus = it }, { resolutionText = it.name; focus = null }, ::navigate,
        { source = it; focus = null }, ::navigate, { day ->
            scene.sources.firstOrNull { it.selected }?.let { chosen -> onDay(key.copy(sourceKey=chosen.key),day) }
        }, { retry++ }, ::back)
}
