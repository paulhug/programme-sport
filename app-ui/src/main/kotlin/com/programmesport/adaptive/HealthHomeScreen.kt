package com.programmesport.adaptive

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.programmesport.healtharchive.*
import com.programmesport.healtharchive.presentation.TrustedHealthDisplay
import java.math.RoundingMode
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.*
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.*

private data class DashboardRead(val values: List<HealthDashboardValue>, val episodes: List<HealthEpisode>, val limited: Boolean,
    val descriptors: List<HealthMetricDescriptor> = emptyList())

/** Read small scalar windows from SQLCipher; neither raw sample arrays nor years of JSON in UI memory. */
private suspend fun readDashboard(data: HealthDataStore, from: LocalDate, through: LocalDate, zone: ZoneId,
    query: String = "", progress: (LocalDate) -> Unit): DashboardRead = withContext(Dispatchers.Default) {
    if (java.time.temporal.ChronoUnit.DAYS.between(from, through) > 36_600)
        return@withContext DashboardRead(emptyList(), emptyList(), true)
    withContext(Dispatchers.IO) { data.prepareDashboardIndex() }
    val values = linkedMapOf<String, HealthDashboardValue>()
    val episodes = linkedMapOf<String, HealthEpisode>()
    val descriptors = linkedMapOf<String, HealthMetricDescriptor>()
    val corrections = withContext(Dispatchers.IO) { data.corrections() }
    var day = from
    while (day <= through) {
        ensureActive()
        val a = day.atStartOfDay(zone).toInstant()
        val b = day.plusDays(1).atStartOfDay(zone).toInstant()
        val records = withContext(Dispatchers.IO) {
            while (data.indexBrowsePage(a, b)) { ensureActive(); yield() }
            data.overviewRecords(a, b, types = HealthBrowseProjection.dashboardTypes)
        }
        // A limited period has no reassuring partial total or trend. The archive remains accessible.
        if (records.limited) return@withContext DashboardRead(emptyList(), emptyList(), true)
        records.records.flatMap { HealthDashboard.values(it, corrections) }.forEach { v ->
            if (v.at >= from.atStartOfDay(zone).toInstant() && v.at < through.plusDays(1).atStartOfDay(zone).toInstant() && HealthDashboard.matches(query, "${v.label} ${v.family} ${v.source}", v.at, zone)) values[v.id] = v
        }
        records.records.flatMap(HealthMetricExplorer::descriptors).filter {
            HealthDashboard.matches(query, "${it.label} ${it.family} ${it.source}", it.at, zone)
        }.forEach { descriptor ->
            val old = descriptors[descriptor.key]
            if (old == null || descriptor.at > old.at) descriptors[descriptor.key] = descriptor
        }
        HealthEpisodes.build(records.records.filter { it.raw.key.type in HealthBrowseProjection.eventTypes }, zone = zone, corrections = corrections)
            .filter { it.kind != HealthEpisodeKind.UNASSIGNED && HealthDashboard.matches(query, it.title + " " + it.seeds.joinToString { seed -> "${seed.raw.provenance.application} ${seed.raw.provenance.model}" }, it.start, zone) }.forEach { episodes[it.id] = it }
        if (values.size > 20_000 || episodes.size > 10_000 || descriptors.size > 2000) return@withContext DashboardRead(emptyList(), emptyList(), true)
        withContext(Dispatchers.Main) { progress(day) }
        day = day.plusDays(1)
    }
    DashboardRead(values.values.toList(), episodes.values.sortedByDescending { it.start }, false, descriptors.values.toList())
}

@Composable internal fun HealthHomeScreen(sources: () -> Unit, archive: () -> Unit, assistant: (String, com.programmesport.AssistantContextSelection?) -> Unit,
    dataOverride: HealthDataStore? = null, initialMetricKey: String? = null) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val zone = ZoneId.systemDefault()
    var data by remember { mutableStateOf<HealthDataStore?>(null) }
    var bounds by remember { mutableStateOf<Pair<LocalDate, LocalDate>?>(null) }
    var period by rememberSaveable { mutableStateOf(HealthMetricPeriod.MONTH) }
    var hourOffset by rememberSaveable { mutableLongStateOf(0L) }
    var hourMinutes by rememberSaveable { mutableIntStateOf(60) }
    var end by rememberSaveable { mutableStateOf(LocalDate.now(zone).toString()) }
    var family by rememberSaveable { mutableStateOf("Tout") }
    var query by rememberSaveable { mutableStateOf("") }
    var searchAll by rememberSaveable { mutableStateOf(true) }
    var settledQuery by remember { mutableStateOf("") }
    LaunchedEffect(query) { delay(300); settledQuery = query }
    var inspectedPoint by rememberSaveable { mutableStateOf<String?>(null) }
    var comparison by remember { mutableStateOf<DashboardRead?>(null) }
    var comparisonBusy by remember { mutableStateOf(false) }
    var fineRead by remember { mutableStateOf<HealthMetricRead?>(null) }
    var fineError by remember { mutableStateOf(false) }
    var aggregateRead by remember { mutableStateOf<HealthMetricAggregationRead?>(null) }
    var aggregatePrevious by remember { mutableStateOf<HealthMetricAggregationRead?>(null) }
    var aggregateError by remember { mutableStateOf(false) }
    var aggregateThrough by remember { mutableStateOf<LocalDate?>(null) }
    var aggregateToken by remember { mutableStateOf<String?>(null) }
    var aggregatePreviousToken by remember { mutableStateOf<String?>(null) }
    var showingCoverage by rememberSaveable { mutableStateOf(false) }
    var selected by rememberSaveable(initialMetricKey) { mutableStateOf(initialMetricKey) }
    // A user can choose hours while the incoming metric is still being resolved. Keep
    // that explicit request, then align once to its source observation when it is known.
    var pendingHourMetricKey by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(initialMetricKey) {
        if (initialMetricKey != null && selected != initialMetricKey) {
            pendingHourMetricKey = null
            selected = initialMetricKey
            period = HealthMetricPeriod.MONTH
            query = ""
        }
    }
    var selectedMetadata by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedEpisode by remember { mutableStateOf<HealthEpisode?>(null) }
    var rawRevision by rememberSaveable { mutableStateOf<String?>(null) }
    var raw by remember { mutableStateOf<RawHealthRecord?>(null) }
    var result by remember { mutableStateOf<DashboardRead?>(null) }
    var error by remember { mutableStateOf(false) }
    var loadedThrough by remember { mutableStateOf<LocalDate?>(null) }
    var retry by remember { mutableIntStateOf(0) }
    var favorites by remember { mutableStateOf<List<String>>(emptyList()) }
    var arranging by rememberSaveable { mutableStateOf(false) }
    var eventLimit by rememberSaveable { mutableIntStateOf(20) }
    val serializer = ListSerializer(String.serializer())
    DisposableEffect(context) {
        val release = HealthWindowPrivacy.acquire(context.healthActivity()?.window)
        onDispose { release() }
    }
    LaunchedEffect(retry) {
        try {
            val d = withContext(Dispatchers.IO) { dataOverride ?: HealthDataFiles.open(context) }
            val range = withContext(Dispatchers.IO) { d.bounds() }
            bounds = range?.let { it.first.atZone(zone).toLocalDate() to it.second.atZone(zone).toLocalDate() }
            favorites = withContext(Dispatchers.IO) { d.setting("dashboard_favorites") }?.let { Json.decodeFromString(serializer, it) }.orEmpty()
            data = d
        } catch (c: CancellationException) { throw c }
        catch (t: Throwable) { if (com.programmesport.ScreenFailures.fatal(t)) throw t; error = true }
    }
    // A search locates an observation. Once it opens, the metric owns its own window.
    // Retain the overview query for Back without letting another source's bounds move this detail.
    val searchingHistory = selected == null && searchAll && settledQuery.isNotBlank()
    val overviewQuery = if (selected == null) settledQuery else ""
    val searchDates=remember(settledQuery,zone) { com.programmesport.MemoryQuery.fromNaturalText(settledQuery,zone) }
    val through = if (searchingHistory) minOf(bounds?.second ?: LocalDate.parse(end),Instant.ofEpochMilli(searchDates.until).atZone(zone).toLocalDate()) else LocalDate.parse(end)
    val range = period.range(through, zone, bounds?.first, hourOffset, hourMinutes)
    val from = if (searchingHistory) maxOf(bounds?.first ?: range.from.atZone(zone).toLocalDate(),Instant.ofEpochMilli(searchDates.from).atZone(zone).toLocalDate()) else range.from.atZone(zone).toLocalDate()
    LaunchedEffect(data, from, through, retry, overviewQuery) {
        val d = data ?: return@LaunchedEffect
        result = null; error = false; loadedThrough = null
        try { result = readDashboard(d, maxOf(from, bounds?.first ?: from), through, zone, overviewQuery) { loadedThrough = it } }
        catch (c: CancellationException) { throw c }
        catch (t: Throwable) { if (com.programmesport.ScreenFailures.fatal(t)) throw t; error = true }
    }
    LaunchedEffect(rawRevision, data) {
        raw = null
        val revision = rawRevision ?: return@LaunchedEffect
        try { raw = withContext(Dispatchers.IO) { data?.source(revision)?.raw } }
        catch (c: CancellationException) { throw c }
        catch (t: Throwable) { if (com.programmesport.ScreenFailures.fatal(t)) throw t; error = true }
    }
    fun key(values: List<HealthDashboardValue>) = values.first().let { "${it.metric}|${it.unit}|${it.sourceKey}" }
    val series = remember(result) { HealthDashboard.series(result?.values.orEmpty()) }
    val selectedSeries = series.firstOrNull { key(it) == selected }
    val descriptors = remember(result, series) {
        (series.map { row -> row.last().let { HealthMetricDescriptor(it.metric, it.family, it.label, it.unit, it.source, it.sourceKey, it.revision, it.at) } } +
            result?.descriptors.orEmpty()).groupBy { it.key }.values.map { rows ->
                val sampled = rows.firstOrNull { it.fine }
                (sampled ?: rows.first()).copy(at = rows.maxOf { it.at }, fine = sampled != null)
            }
    }
    val selectedDescriptor = descriptors.firstOrNull { it.key == selected } ?: selectedMetadata?.let { encoded ->
        runCatching {
            val row = Json.parseToJsonElement(encoded).jsonObject
            fun s(name: String) = row.getValue(name).jsonPrimitive.content
            HealthMetricDescriptor(s("metric"), s("family"), s("label"), s("unit"), s("source"), s("sourceKey"), s("revision"), Instant.parse(s("at")),
                fine = (row["fine"] as? JsonPrimitive)?.booleanOrNull == true)
        }.getOrNull()
    }?.takeIf { it.key == selected }
    fun metadata(descriptor: HealthMetricDescriptor) = buildJsonObject {
            put("metric", descriptor.metric); put("family", descriptor.family); put("label", descriptor.label); put("unit", descriptor.unit)
            put("source", descriptor.source); put("sourceKey", descriptor.sourceKey); put("revision", descriptor.revision); put("at", descriptor.at.toString())
            put("fine", descriptor.fine)
        }.toString()
    LaunchedEffect(selectedDescriptor) { selectedDescriptor?.let { selectedMetadata = metadata(it) } }
    LaunchedEffect(pendingHourMetricKey, selectedDescriptor, selected, period) {
        val requested = pendingHourMetricKey ?: return@LaunchedEffect
        if (selected != requested || period != HealthMetricPeriod.HOUR) {
            pendingHourMetricKey = null
            return@LaunchedEffect
        }
        val descriptor = selectedDescriptor?.takeIf { it.key == requested } ?: return@LaunchedEffect
        val at = descriptor.at.atZone(zone)
        end = at.toLocalDate().toString()
        hourOffset = Duration.between(at.toLocalDate().atStartOfDay(zone).toInstant(), at.toInstant()).seconds / 3600 * 3600
        pendingHourMetricKey = null
    }
    fun selectMetric(descriptor: HealthMetricDescriptor) {
        pendingHourMetricKey = null
        selected = descriptor.key
        selectedMetadata = metadata(descriptor)
        if (series.none { key(it) == descriptor.key }) {
            end = descriptor.at.atZone(zone).toLocalDate().toString()
            period = HealthMetricPeriod.HOUR
            hourOffset = Duration.between(descriptor.at.atZone(zone).toLocalDate().atStartOfDay(zone).toInstant(), descriptor.at).seconds / 3600 * 3600
        }
    }
    val fine = selected != null && period in setOf(HealthMetricPeriod.HOUR, HealthMetricPeriod.DAY)
    val aggregated = selectedDescriptor?.fine == true && !fine
    val aggregateRequest = "$selected:${range.from}:${range.until}"
    LaunchedEffect(data, selected, range, fine, selectedDescriptor?.fine, retry) {
        fineRead = null; fineError = false
        val d = data ?: return@LaunchedEffect
        if (!fine) return@LaunchedEffect
        try { fineRead = readHealthMetricWindow(d, range, zone, includeSourceSummaries = selectedDescriptor?.fine != true) }
        catch (c: CancellationException) { throw c }
        catch (t: Throwable) { if (com.programmesport.ScreenFailures.fatal(t)) throw t; fineError = true }
    }
    LaunchedEffect(data, selectedDescriptor, range, aggregated, retry) {
        aggregateRead = null; aggregateToken = null; aggregateError = false; aggregateThrough = null
        val d = data ?: return@LaunchedEffect
        val descriptor = selectedDescriptor ?: return@LaunchedEffect
        if (!aggregated) return@LaunchedEffect
        try {
            aggregateRead = readHealthMetricAggregation(d, descriptor.metric, descriptor.unit, descriptor.sourceKey, range, zone) { aggregateThrough = it }
            aggregateToken = aggregateRequest
        }
        catch (c: CancellationException) { throw c }
        catch (t: Throwable) { if (com.programmesport.ScreenFailures.fatal(t)) throw t; aggregateError = true }
    }
    val metricValues = remember(fine, fineRead, selectedSeries, selected, range) {
        (if (fine) fineRead?.values.orEmpty() else selectedSeries.orEmpty()).filter { "${it.metric}|${it.unit}|${it.sourceKey}" == selected && range.contains(it.at) }
    }
    LaunchedEffect(data, selected, range, period, searchingHistory, fine, aggregated, selectedDescriptor?.fine) {
        comparison = null; aggregatePrevious = null; aggregatePreviousToken = null; comparisonBusy = false
        val d = data ?: return@LaunchedEffect
        if (selected == null || period == HealthMetricPeriod.ALL || searchingHistory) return@LaunchedEffect
        comparisonBusy = true
        try {
            val previous = range.previous()
            if (aggregated && selectedDescriptor != null) {
                aggregatePrevious = readHealthMetricAggregation(d,
                    selectedDescriptor.metric, selectedDescriptor.unit, selectedDescriptor.sourceKey, previous, zone)
                aggregatePreviousToken = aggregateRequest
            }
            else comparison = if (fine) {
                val read = readHealthMetricWindow(d, previous, zone, includeSourceSummaries = selectedDescriptor?.fine != true)
                DashboardRead(read.values, read.episodes, read.limited)
            } else readDashboard(d, previous.from.atZone(zone).toLocalDate(), previous.until.minusNanos(1).atZone(zone).toLocalDate(), zone) { }
        } catch (c: CancellationException) { throw c }
        catch (t: Throwable) { if (com.programmesport.ScreenFailures.fatal(t)) throw t }
        finally { comparisonBusy = false }
    }
    fun explainMetric(descriptor: HealthMetricDescriptor) {
        assistant("Explique ces données.", com.programmesport.AssistantContextSelection("health_metric",
            healthMetric = com.programmesport.AssistantHealthMetricContext(descriptor.metric, descriptor.sourceKey,
                descriptor.unit, range.from.toEpochMilli(), range.until.toEpochMilli())))
    }
    fun openExact(day: LocalDate, point: HealthDashboardValue?) {
        pendingHourMetricKey = null
        end = day.toString()
        period = if (point == null) HealthMetricPeriod.DAY else HealthMetricPeriod.HOUR
        if (point != null) hourMinutes = 60
        hourOffset = point?.let { Duration.between(day.atStartOfDay(zone).toInstant(), it.at).seconds / 3600 * 3600 } ?: 0
        inspectedPoint = point?.id
    }
    fun returnToOverview() { pendingHourMetricKey = null; selected = null; if (period == HealthMetricPeriod.HOUR) period = HealthMetricPeriod.DAY }
    BackHandler(selected != null || showingCoverage) { if (showingCoverage) showingCoverage = false else returnToOverview() }
    fun saveFavorites(next: List<String>) {
        scope.launch {
            try { withContext(Dispatchers.IO) { data?.setting("dashboard_favorites", Json.encodeToString(serializer, next)) }; favorites = next }
            catch (c: CancellationException) { throw c }
            catch (t: Throwable) { if (com.programmesport.ScreenFailures.fatal(t)) throw t; error = true }
        }
    }
    if (showingCoverage) {
        HealthDataCoverageScreen({ showingCoverage = false }, archive, sources, data)
        return
    }
    Page(selectedDescriptor?.label ?: "Santé", if (selected == null) "Les repères qui comptent pour vous" else "Historique personnel") {
        if (selected != null) TextButton({ returnToOverview() }) { Text("Retour à Santé") }
        if (selected == null && result != null && !result!!.limited) SignatureSurface(SignatureTone.AURORA) {
            Overline("Votre santé, dans le temps")
            Text(if (descriptors.isEmpty()) "Votre histoire commence ici" else if (descriptors.size == 1) "1 repère à explorer" else "${descriptors.size} repères à explorer", style = MaterialTheme.typography.headlineLarge)
            Text("Consultez vos mesures, ouvrez leur histoire et vérifiez ce que vos sources ont réellement conservé.", style = MaterialTheme.typography.bodyMedium)
        }
        HealthMetricPeriods(period, includeHours = selected != null) { next ->
            if (next == HealthMetricPeriod.HOUR && period != HealthMetricPeriod.HOUR) {
                val descriptor = selectedDescriptor
                if (descriptor == null) pendingHourMetricKey = selected
                else {
                    pendingHourMetricKey = null
                    val at = descriptor.at.atZone(zone)
                    end = at.toLocalDate().toString()
                    hourOffset = Duration.between(at.toLocalDate().atStartOfDay(zone).toInstant(), at.toInstant()).seconds / 3600 * 3600
                }
            } else if (next != HealthMetricPeriod.HOUR) pendingHourMetricKey = null
            period = next; eventLimit = 20
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton({
                // Explicit window movement takes precedence over a pending source alignment.
                pendingHourMetricKey = null
                if (period == HealthMetricPeriod.HOUR) {
                    val target = range.from.minusSeconds(hourMinutes * 60L).atZone(zone)
                    end = target.toLocalDate().toString()
                    hourOffset = Duration.between(target.toLocalDate().atStartOfDay(zone).toInstant(), target.toInstant()).seconds
                } else { end = period.move(through, -1).toString(); hourOffset = 0 }
            }, enabled = period != HealthMetricPeriod.ALL) { Text("← Précédent") }
            TextButton({
                // Explicit window movement takes precedence over a pending source alignment.
                pendingHourMetricKey = null
                if (period == HealthMetricPeriod.HOUR) {
                    val target = range.until.atZone(zone)
                    end = target.toLocalDate().toString()
                    hourOffset = Duration.between(target.toLocalDate().atStartOfDay(zone).toInstant(), target.toInstant()).seconds
                } else { end = period.move(through, 1).toString(); hourOffset = 0 }
            }, enabled = period != HealthMetricPeriod.ALL && range.until < Instant.now()) { Text("Suivant →") }
        }
        if (period == HealthMetricPeriod.HOUR) {
            Text("${range.from.atZone(zone).format(healthExactDate)} → ${range.until.atZone(zone).format(healthExactDate)}", style = MaterialTheme.typography.labelLarge)
            Row { listOf(15, 60, 360).forEach { minutes -> FilterChip(hourMinutes == minutes, { hourMinutes = minutes },
                label = { Text(if (minutes < 60) "$minutes min" else "${minutes / 60} h") }) } }
        } else Text("${from.format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.FRENCH))} → ${through.format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.FRENCH))}", style = MaterialTheme.typography.labelLarge)
        if (selected == null) {
            OutlinedTextField(query, { query = it.take(200); eventLimit = 20 }, label = { Text("Mesure, sport, date, source, appareil…") },
                modifier = Modifier.fillMaxWidth().testTag("health-global-search"), singleLine = true)
            if (query.isNotBlank()) FilterChip(searchAll, { searchAll = !searchAll }, label = { Text("Dans tout l’historique") }, modifier = Modifier.testTag("health-search-all"))
        }
        if (selected != null && selectedDescriptor == null && result != null && !result!!.limited && !error) {
            EmptyState(SportIcons.Progress, "Mesure indisponible dans cette vue", "Aucune observation de cette métrique et de cette source n’a été retrouvée dans la période. Changez la fenêtre ou vérifiez les données originales.")
            TextButton(archive) { Text("Toutes mes données") }
            TextButton(sources) { Text("Sources et diagnostic") }
        } else if (aggregated && selectedDescriptor != null) {
            if (aggregateError || aggregateRead?.limited == true) {
                EmptyState(SportIcons.Progress, "Fenêtre limitée ou non vérifiable", "Cette synthèse n’est pas affichée partiellement. Choisissez une période plus courte ou consultez les mesures originales.")
                TextButton({ period = HealthMetricPeriod.WEEK; retry++ }) { Text("Consulter une semaine") }
                TextButton(archive) { Text("Toutes mes données") }
            } else if (aggregateRead == null || aggregateToken != aggregateRequest) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
                Text(aggregateThrough?.let { "Lecture des mesures originales · $it" } ?: "Calcul local des jours observés…", style = MaterialTheme.typography.bodySmall)
            } else HealthMetricAggregatedDetails(selectedDescriptor, aggregateRead!!, aggregatePrevious.takeIf { aggregatePreviousToken == aggregateRequest },
                comparisonBusy, range, ::openExact, { rawRevision = it }, archive, sources) { explainMetric(selectedDescriptor) }
        } else if (selected != null && fine) {
            if (fineError || fineRead?.limited == true) {
                EmptyState(SportIcons.Progress, "Fenêtre trop dense ou indisponible", "Choisissez 15 min, avancez dans la journée ou ouvrez les données originales. Vos archives restent intactes.")
                TextButton({ hourMinutes = 15; period = HealthMetricPeriod.HOUR; retry++ }) { Text("Consulter 15 min") }
                TextButton(archive) { Text("Toutes mes données") }
            } else if (fineRead == null) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
                Text("Chargement des mesures exactes de cette fenêtre…", style = MaterialTheme.typography.bodySmall)
            } else selectedDescriptor?.let { descriptor ->
                HealthMetricDetails(descriptor, metricValues, fineRead!!.episodes,
                    comparison?.takeUnless { it.limited }?.values.orEmpty().filter { "${it.metric}|${it.unit}|${it.sourceKey}" == selected && range.previous().contains(it.at) },
                    comparisonBusy, range, period, descriptor.fine, { rawRevision = it }, { selectedEpisode = it },
                    { inspectedPoint = it }, archive, sources, initialInspectedId = inspectedPoint) { explainMetric(descriptor) }
            }
        } else if (error) {
            EmptyState(SportIcons.Archive, "Lecture indisponible", "Vos archives sont conservées. Vous pouvez réessayer ou ouvrir vos sources.")
            TextButton({ retry++ }) { Text("Réessayer") }
        } else if (result == null) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
            Text(loadedThrough?.let { "Lecture de l’historique · $it" } ?: "Ouverture de l’archive locale…", style = MaterialTheme.typography.bodySmall)
        } else if (result!!.limited) {
            EmptyState(SportIcons.Archive, "Période trop dense pour cette synthèse", "Choisissez une fenêtre plus courte ou ouvrez toutes les données ; aucun total partiel n’est affiché.")
            TextButton(archive) { Text("Toutes mes données") }
        } else if (selected != null && selectedDescriptor != null) {
            HealthMetricDetails(selectedDescriptor, metricValues, result!!.episodes,
                comparison?.takeUnless { it.limited }?.values.orEmpty().filter { "${it.metric}|${it.unit}|${it.sourceKey}" == selected && range.previous().contains(it.at) },
                comparisonBusy, range, period, false, { rawRevision = it }, { selectedEpisode = it },
                { inspectedPoint = it }, archive, sources) { explainMetric(selectedDescriptor) }
        } else {
            val families = listOf("Tout") + (descriptors.map { it.family } + result!!.episodes.map { if (it.kind == HealthEpisodeKind.SLEEP) "Sommeil" else "Activité" }).distinct().sorted()
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                families.forEach { item -> FilterChip(family == item, { family = item; eventLimit = 20 }, label = { Text(item) }) }
            }
            val visible = series.filter { row -> family == "Tout" || row.first().family == family }
                .sortedWith(compareBy<List<HealthDashboardValue>> { favorites.indexOf(key(it)).takeIf { i -> i >= 0 } ?: Int.MAX_VALUE }.thenBy { it.first().label })
            if (visible.isNotEmpty()) SectionHeader("Vos repères", trailing = { TextButton({ arranging = !arranging }) { Text(if (arranging) "Terminer" else "Personnaliser") } })
            visible.forEachIndexed { index,row ->
                val latest = row.last(); val id = key(row)
                val value=if(latest.unit=="s")TrustedHealthDisplay.duration(latest.value) else TrustedHealthDisplay.decimal(latest.value.setScale(2,RoundingMode.HALF_UP))
                val detail="${latest.at.atZone(zone).toLocalDate()} · ${latest.source} · ${row.size} observations"
                if(index<2 || id in favorites) SummaryTile(latest.label,value,if(latest.unit=="s")null else latest.unit,detail) { descriptors.firstOrNull { it.key == id }?.let(::selectMetric) }
                else ListRow("",latest.label,"$value ${if(latest.unit=="s")"" else latest.unit} · $detail",icon=SportIcons.Progress) { descriptors.firstOrNull { it.key == id }?.let(::selectMetric) }
                if (arranging) Row {
                    TextButton({ saveFavorites(if (id in favorites) favorites - id else favorites + id) }) { Text(if (id in favorites) "Retirer des favoris" else "Épingler") }
                    if (id in favorites) TextButton({ saveFavorites(listOf(id) + (favorites - id)) }) { Text("Placer en premier") }
                }
            }
            val fineMetrics = descriptors.filter { descriptor ->
                (family == "Tout" || descriptor.family == family) && series.none { key(it) == descriptor.key }
            }
            if (fineMetrics.isNotEmpty()) SectionHeader("Mesures à explorer")
            fineMetrics.forEach { descriptor ->
                ListRow("", descriptor.label, "Mesures fines · ${descriptor.source}", icon = SportIcons.Progress) { selectMetric(descriptor) }
            }
            val events = result!!.episodes.filter { event ->
                val group = if (event.kind == HealthEpisodeKind.SLEEP) "Sommeil" else "Activité"
                family == "Tout" || family == group
            }
            if (events.isNotEmpty()) {
                SectionHeader("Activités et nuits · ${events.size}")
                events.take(eventLimit).forEach { event -> ListRow("", event.title,
                    event.start.atZone(zone).format(DateTimeFormatter.ofPattern("EEE d MMM yyyy · HH:mm", Locale.FRENCH)),
                    icon = SportIcons.Archive) { selectedEpisode = event } }
                if (eventLimit < events.size) TextButton({ eventLimit += 20 }) { Text("Afficher les suivantes") }
            }
            if (visible.isEmpty() && fineMetrics.isEmpty() && events.isEmpty()) {
                EmptyState(SportIcons.Body, "Aucune donnée dans cette vue", "Changez la période ou les filtres pour retrouver votre historique.")
                bounds?.let { b -> TextButton({ end = b.second.toString(); query = ""; family = "Tout" }) { Text("Aller aux dernières données · ${b.second}") } }
            }

        }
        if(selected==null) {
            HealthDataCoverageEntry({ showingCoverage = true }, data)
            ListRow("", "Toutes mes données", "Mesures fines, historique complet, sources et corrections", icon = SportIcons.Archive, onClick = archive)
            ListRow("", "Sources et imports", "Samsung Health, Health Connect, fichiers et sauvegardes", icon = SportIcons.Sync, onClick = sources)
        }
    }
    selectedEpisode?.let { episode -> data?.let { d ->
        HealthEpisodeBrowser(d, episode, { rawRevision = it }, { correction ->
            withContext(Dispatchers.IO) { d.correct(correction) }; selectedEpisode = null; retry++
        }) { selectedEpisode = null }
    } }
    if (rawRevision != null) {
        val record = raw
        if (record == null) FormDialog("Source", { rawRevision = null }) { Text(if (error) "Source indisponible, aucune donnée modifiée." else "Chargement…") }
        else SamsungRecordDetail(record, dismiss = { rawRevision = null })
    }
}
