package com.programmesport.adaptive

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import com.programmesport.experience.health.*
import com.programmesport.ScreenFailures
import com.programmesport.healtharchive.*
import java.math.BigDecimal
import java.time.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first

/** One authoritative read, with the same source-day/fine-point readers as metric drill-down. */
internal suspend fun readHealthHistory2027(data: HealthDataStore, key: SeriesKey,
    from: LocalDate, through: LocalDate, resolution: HistoryResolution, zone: ZoneId,
    profile: HealthReadProfile? = null, progress: (Long) -> Unit = {}): HistoryRead = withContext(Dispatchers.Default) {
    val range = HealthMetricRange(from.atStartOfDay(zone).toInstant(), through.plusDays(1).atStartOfDay(zone).toInstant())
    val needsDays = HealthCatalog.spec(key.metric).nature == MetricNature.SAMPLES || key.metric in HealthIntervalTotals.metrics
    fun start(d: LocalDate) = when (resolution) {
        HistoryResolution.DAY -> d
        HistoryResolution.MONTH -> d.withDayOfMonth(1)
        HistoryResolution.YEAR -> d.withDayOfYear(1)
    }
    val result = if (!needsDays) {
        val summary = readHealthSummary(data, range, zone, HealthSummaryResolution.valueOf(resolution.name), progress = progress)
        if (summary.retryRequired) return@withContext HistoryRead.Refused
        if (summary.limited) return@withContext HistoryRead.TooDense
        summary.buckets.filter { it.series.metric == key.metric && it.series.unit == key.unit }.map { b -> HistoryBucket(
            SeriesKey(b.series.metric, b.series.unit, b.series.sourceKey), b.latest.source, b.from, b.through,
            b.count, b.sum, b.minimum.value, b.maximum.value, b.latest.value, b.latest.at)
        }
    } else buildList {
        var seen = 0L
        var sourceReads = emptyMap<String, HealthMetricAggregationRead>()
        val first = readHealthMetricAggregation(data, key.metric, key.unit, key.sourceKey, range, zone,
            onSources = { sourceReads = it }, profile=profile) {
            progress(++seen)
        }
        if (first.retryRequired) return@withContext HistoryRead.Refused
        if (first.limited) return@withContext HistoryRead.TooDense
        val sources = (first.sources + key.sourceKey).distinct()
        for (source in sources) {
            ensureActive()
            val read = sourceReads[source] ?: if (source == key.sourceKey) first else return@withContext HistoryRead.Refused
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
    // Each complete reader owns its before/after receipt, including corrections and every source.
    // Folding those immutable buckets needs no additional archive scan.
    HistoryRead.Ready(result)
}

@Composable
internal fun HealthHistoryHost2027(data: HealthDataStore, key: SeriesKey, bounds: Pair<LocalDate, LocalDate>,
    zone: ZoneId, today: LocalDate, refresh: Int, onDay: (SeriesKey, LocalDate) -> Unit, onBack: () -> Unit,
    onCatchUp: ((BackfillChannel) -> Unit)? = null, clock: () -> Instant = Instant::now,
    onAssistant: ((String, com.programmesport.AssistantContextSelection?) -> Unit)? = null) {
    val all = remember(bounds) { Crumb("Tout l'historique", bounds.first, bounds.second,
        HealthHistory.recommended(bounds.first, bounds.second)) }
    var fromText by rememberSaveable(key) { mutableStateOf(all.from.toString()) }
    var throughText by rememberSaveable(key) { mutableStateOf(all.through.toString()) }
    var wholeHistory by rememberSaveable(key) { mutableStateOf(true) }
    var resolutionText by rememberSaveable(key) { mutableStateOf(all.resolution.name) }
    var source by rememberSaveable(key) { mutableStateOf(key.sourceKey) }
    // Older imports can prepend columns or change the automatic scale. Keep the date,
    // not an index which could silently select another year after that refresh.
    var focusedDateText by rememberSaveable(key,
        stateSaver=Saver<String?,Any>(save={it},restore={it as? String})) { mutableStateOf<String?>(null) }
    var retry by remember { mutableIntStateOf(0) }
    // A sync can extend the archive while this screen is open. Follow its bounds only when
    // the person is reading all history; a deliberately opened year/month remains selected.
    val from = if(wholeHistory) bounds.first else LocalDate.parse(fromText)
    val through = if(wholeHistory) bounds.second else LocalDate.parse(throughText)
    val requestedResolution = HistoryResolution.valueOf(resolutionText)
    // Backfill may turn a short history into years. Keep a chosen scale while it fits;
    // otherwise show the entire new range rather than only its first 120 columns.
    val resolution = if (HealthHistory.periods(from,through,requestedResolution) > HealthHistory.MAX_COLUMNS)
        HealthHistory.recommended(from,through) else requestedResolution
    var read by remember(data, key, from, through, resolution, zone, refresh, retry) { mutableStateOf<HistoryRead>(HistoryRead.Reading(0)) }
    val progress=remember(data,key) { MutableStateFlow(0L) }
    val scanned by progress.collectAsState()
    var binding by remember(data,key,bounds,zone,refresh,retry) { mutableStateOf(HealthHistoryReadingBinding(pending=true)) }
    LaunchedEffect(data, key, from, through, resolution, refresh, retry, zone) {
        // La publication appartient à Main ; le progress callback ne touche qu'un StateFlow confluent.
        withContext(Dispatchers.Main.immediate) {
            read=HistoryRead.Reading(0);progress.value=0
            try {
                val owner=currentCoroutineContext()
                read=readHealthHistory2027(data,key,from,through,resolution,zone) { owner.ensureActive();progress.value=it }
            } catch(c:CancellationException) { throw c }
            catch(t:Throwable) { if(ScreenFailures.fatal(t))throw t;read=HistoryRead.Failed }
        }
    }
    val latestRead by rememberUpdatedState(read)
    LaunchedEffect(data,key,bounds,zone,refresh,retry) {
        // Give complete facts priority. Provenance neither delays their publication nor
        // restarts when the person opens another year/month or changes the visible source.
        snapshotFlow { latestRead }.first { it is HistoryRead.Ready }
        val evidence=try { withContext(Dispatchers.IO) { readHistoryReadingBinding(data,key,bounds,zone,clock()) } }
            catch(c:CancellationException) { throw c }
            catch(t:Throwable) { if(ScreenFailures.fatal(t))throw t
                HealthHistoryReadingBinding(failureFr="La provenance du rattrapage n’a pas pu être lue. Réessayez ; aucune période n’est déclarée couverte.") }
        withContext(Dispatchers.Main.immediate) { ensureActive();binding=evidence }
    }
    val displayedRead=if(read is HistoryRead.Reading) HistoryRead.Reading(scanned) else read
    val scene = remember(displayedRead, from, through, resolution, source, today, all, binding) {
        val scene=HealthHistory.scene(HistoryInputs(key.metric, key.unit, HealthCatalog.spec(key.metric).shortFr,
            from, through, resolution, displayedRead, source, today, zone,binding.unread,binding.channels,binding.notes,binding.labels), all)
        val withEvidence=when {
            displayedRead !is HistoryRead.Ready -> scene
            binding.pending -> scene.copy(readingEvidenceFr="Provenance en cours de vérification. Les mesures reçues sont consultables ; la couverture du fournisseur n’est pas encore attestée.")
            binding.failureFr!=null -> scene.copy(statusFr=binding.failureFr,retry=true)
            else -> scene
        }
        val chosen=withEvidence.sources.firstOrNull { it.selected }?.key ?: source
        val navigable=if(withEvidence.catchUp==null && binding.channels[chosen]!=null && withEvidence.readingEvidenceFr!=null)
            withEvidence.copy(catchUp=binding.channels[chosen],catchUpFr="Vérifier le rattrapage dans les sources") else withEvidence
        if(key.metric in HealthIntervalTotals.metrics)navigable.copy(legendFr=navigable.legendFr+
            " dans l’archive reçue ; exhaustivité du fournisseur non attestée.") else navigable
    }
    val focusedDate=focusedDateText?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    val focus=focusedDate?.let { date -> scene.columns.indexOfFirst { date >= it.from && date <= it.through }.takeIf { it >= 0 } }
    fun navigate(c: Crumb) {
        wholeHistory=c.from==bounds.first && c.through==bounds.second
        fromText=c.from.toString();throughText=c.through.toString();resolutionText=c.resolution.name;focusedDateText=null
    }
    fun back() { scene.breadcrumb.dropLast(1).lastOrNull()?.let(::navigate) ?: onBack() }
    BackHandler(onBack = ::back)
    val assistantSelection = runCatching {
        healthHistoryAssistantSelection(key.copy(sourceKey = scene.sources.firstOrNull { it.selected }?.key ?: source), from, through, zone)
    }.getOrNull()
    HealthHistory2027(scene, focus, { index -> focusedDateText=index?.let { scene.columns.getOrNull(it)?.from?.toString() } },
        { resolutionText = it.name; focusedDateText = null }, ::navigate,
        { source = it; focusedDateText = null }, ::navigate, { day ->
            scene.sources.firstOrNull { it.selected }?.let { chosen -> onDay(key.copy(sourceKey=chosen.key),day) }
        }, { retry++ }, ::back, onCatchUp, onExplain = onAssistant?.takeIf { assistantSelection != null }?.let { assistant -> {
            assistant("Qu’est-ce qui est observé sur cette période ?", assistantSelection)
        } })
}

/** Typed identity only: no values or archive reads before Send and its consent check. */
internal fun healthHistoryAssistantSelection(key: SeriesKey, from: LocalDate, through: LocalDate, zone: ZoneId) =
    com.programmesport.AssistantContextSelection("health_metric", healthMetric = com.programmesport.AssistantHealthMetricContext(
        key.metric, key.sourceKey, key.unit, from.atStartOfDay(zone).toInstant().toEpochMilli(),
        through.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()))
