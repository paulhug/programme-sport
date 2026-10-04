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

private data class DashboardRead(val values: List<HealthDashboardValue>, val episodes: List<HealthEpisode>, val limited: Boolean)

/** Read small scalar windows from SQLCipher; neither raw sample arrays nor years of JSON in UI memory. */
private suspend fun readDashboard(data: HealthDataStore, from: LocalDate, through: LocalDate, zone: ZoneId,
    query: String = "", progress: (LocalDate) -> Unit): DashboardRead = withContext(Dispatchers.Default) {
    if (java.time.temporal.ChronoUnit.DAYS.between(from, through) > 36_600)
        return@withContext DashboardRead(emptyList(), emptyList(), true)
    withContext(Dispatchers.IO) { data.prepareDashboardIndex() }
    val values = linkedMapOf<String, HealthDashboardValue>()
    val episodes = linkedMapOf<String, HealthEpisode>()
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
        HealthEpisodes.build(records.records.filter { it.raw.key.type in HealthBrowseProjection.eventTypes }, zone = zone, corrections = corrections)
            .filter { it.kind != HealthEpisodeKind.UNASSIGNED && HealthDashboard.matches(query, it.title + " " + it.seeds.joinToString { seed -> "${seed.raw.provenance.application} ${seed.raw.provenance.model}" }, it.start, zone) }.forEach { episodes[it.id] = it }
        if (values.size > 20_000 || episodes.size > 10_000) return@withContext DashboardRead(emptyList(), emptyList(), true)
        withContext(Dispatchers.Main) { progress(day) }
        day = day.plusDays(1)
    }
    DashboardRead(values.values.toList(), episodes.values.sortedByDescending { it.start }, false)
}

@Composable internal fun HealthHomeScreen(sources: () -> Unit, archive: () -> Unit, assistant: (String) -> Unit,
    dataOverride: HealthDataStore? = null) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val zone = ZoneId.systemDefault()
    var data by remember { mutableStateOf<HealthDataStore?>(null) }
    var bounds by remember { mutableStateOf<Pair<LocalDate, LocalDate>?>(null) }
    var period by rememberSaveable { mutableStateOf(ProductPeriod.MONTH) }
    var end by rememberSaveable { mutableStateOf(LocalDate.now(zone).toString()) }
    var family by rememberSaveable { mutableStateOf("Tout") }
    var query by rememberSaveable { mutableStateOf("") }
    var searchAll by rememberSaveable { mutableStateOf(true) }
    var settledQuery by remember { mutableStateOf("") }
    LaunchedEffect(query) { delay(300); settledQuery = query }
    var inspectedPoint by rememberSaveable { mutableStateOf<String?>(null) }
    var comparison by remember { mutableStateOf<DashboardRead?>(null) }
    var comparisonBusy by remember { mutableStateOf(false) }
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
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
    val searchingHistory = searchAll && settledQuery.isNotBlank()
    val searchDates=remember(settledQuery,zone) { com.programmesport.MemoryQuery.fromNaturalText(settledQuery,zone) }
    val through = if (searchingHistory) minOf(bounds?.second ?: LocalDate.parse(end),Instant.ofEpochMilli(searchDates.until).atZone(zone).toLocalDate()) else LocalDate.parse(end)
    val from = if (searchingHistory) maxOf(bounds?.first ?: period.start(through, null),Instant.ofEpochMilli(searchDates.from).atZone(zone).toLocalDate()) else period.start(through, bounds?.first)
    LaunchedEffect(data, from, through, retry, settledQuery) {
        val d = data ?: return@LaunchedEffect
        result = null; error = false; loadedThrough = null
        try { result = readDashboard(d, maxOf(from, bounds?.first ?: from), through, zone, settledQuery) { loadedThrough = it } }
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
    LaunchedEffect(data, selected, from, through, period, searchingHistory) {
        comparison = null; comparisonBusy = false
        val d = data ?: return@LaunchedEffect
        if (selected == null || period == ProductPeriod.ALL || searchingHistory) return@LaunchedEffect
        comparisonBusy = true
        try {
            val days = java.time.temporal.ChronoUnit.DAYS.between(from, through) + 1
            comparison = readDashboard(d, from.minusDays(days), from.minusDays(1), zone) { }
        } catch (c: CancellationException) { throw c }
        catch (t: Throwable) { if (com.programmesport.ScreenFailures.fatal(t)) throw t }
        finally { comparisonBusy = false }
    }
    BackHandler(selected != null) { selected = null }
    fun saveFavorites(next: List<String>) {
        scope.launch {
            try { withContext(Dispatchers.IO) { data?.setting("dashboard_favorites", Json.encodeToString(serializer, next)) }; favorites = next }
            catch (c: CancellationException) { throw c }
            catch (t: Throwable) { if (com.programmesport.ScreenFailures.fatal(t)) throw t; error = true }
        }
    }
    Page(selectedSeries?.first()?.label ?: "Santé", if (selectedSeries == null) "Vos mesures, votre historique" else selectedSeries.first().source) {
        if (selected != null) TextButton({ selected = null }) { Text("Retour à Santé") }
        ProductPeriods(period) { period = it; eventLimit = 20 }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton({ end = through.minusDays(period.days ?: 365).toString() }) { Text("← Précédent") }
            TextButton({ end = through.plusDays(period.days ?: 365).toString() }, enabled = through < LocalDate.now(zone)) { Text("Suivant →") }
        }
        Text("$from → $through", style = MaterialTheme.typography.labelLarge)
        if (selected == null) {
            OutlinedTextField(query, { query = it.take(200); eventLimit = 20 }, label = { Text("Mesure, sport, date, source, appareil…") },
                modifier = Modifier.fillMaxWidth().testTag("health-global-search"), singleLine = true)
            if (query.isNotBlank()) FilterChip(searchAll, { searchAll = !searchAll }, label = { Text("Dans tout l’historique") }, modifier = Modifier.testTag("health-search-all"))
        }

        if (error) {
            Text("Lecture indisponible. Vos archives sont conservées.", color = MaterialTheme.colorScheme.error)
            TextButton({ retry++ }) { Text("Réessayer") }
        } else if (result == null) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
            Text(loadedThrough?.let { "Lecture de l’historique · $it" } ?: "Ouverture de l’archive locale…", style = MaterialTheme.typography.bodySmall)
        } else if (result!!.limited) {
            Text("Période trop dense pour cette synthèse. Choisissez une période plus courte ou ouvrez toutes les données.")
            TextButton(archive) { Text("Toutes mes données") }
        } else if (selectedSeries != null) {
            val latest = selectedSeries.last()
            ProductHero("Dernière observation", latest.label) {
                Metric(if(latest.unit=="s")TrustedHealthDisplay.duration(latest.value) else TrustedHealthDisplay.decimal(latest.value), if(latest.unit=="s")null else latest.unit)
                Text(latest.at.atZone(zone).toLocalDateTime().toString(), style = MaterialTheme.typography.bodySmall)
                if (selectedSeries.size > 1) {
                    val before = selectedSeries[selectedSeries.lastIndex - 1]
                    Text("Écart à la précédente observation : ${TrustedHealthDisplay.decimal(latest.value - before.value)} ${latest.unit}", style = MaterialTheme.typography.bodySmall)
                }
            }
            val chart = selectedSeries.map { value -> ProductChartPoint(value.id,
                value.at.atZone(zone).format(DateTimeFormatter.ofPattern("d MMM · HH:mm", Locale.FRENCH)), value.value.toDouble(),
                (if(value.unit=="s")TrustedHealthDisplay.duration(value.value) else "${TrustedHealthDisplay.decimal(value.value)} ${value.unit}"), value.at.toEpochMilli()) }
            ProductChart(chart, latest.unit, bars = latest.metric in setOf("steps", "water"), tag = "health-metric-chart") { inspectedPoint = it.id }
            val previous = comparison?.takeUnless { it.limited }?.values.orEmpty().filter {
                it.metric == latest.metric && it.unit == latest.unit && it.sourceKey == latest.sourceKey
            }
            if (comparisonBusy) LinearProgressIndicator(Modifier.fillMaxWidth())
            else if (previous.isNotEmpty()) {
                fun mean(values: List<HealthDashboardValue>) = values.map { it.value }.reduce(java.math.BigDecimal::add).divide(java.math.BigDecimal(values.size), 6, RoundingMode.HALF_UP)
                val currentMean = mean(selectedSeries); val previousMean = mean(previous)
                Panel("Comparaison à la période précédente", elevated = true) {
                    Metric(TrustedHealthDisplay.decimal(currentMean - previousMean), latest.unit)
                    Text("Écart des moyennes observées : ${selectedSeries.size} observations contre ${previous.size}. Moyennes non pondérées, même source et même unité ; fenêtres de même durée calendaire.", style = MaterialTheme.typography.bodySmall)
                    Text("Actuelle : ${TrustedHealthDisplay.decimal(currentMean)} · précédente : ${TrustedHealthDisplay.decimal(previousMean)} ${latest.unit}", style = MaterialTheme.typography.bodySmall)
                }
            } else if (period != ProductPeriod.ALL) Text("Comparaison indisponible : aucune observation comparable de la période précédente ou lecture limitée.", style = MaterialTheme.typography.bodySmall)
            selectedSeries.firstOrNull { it.id == inspectedPoint }?.let { point ->
                TextButton({ rawRevision = point.revision }) { Text("Source du point inspecté") }
            }
            Text("Observations de la même source et de la même unité. Aucune valeur manquante remplacée, aucun score médical calculé.", style = MaterialTheme.typography.bodySmall)
            TextButton({ rawRevision = latest.revision }) { Text("Source de la dernière observation") }
            TextButton({ assistant("Explique mes données ${latest.label} sur la période du $from au $through.") }) { Text("Comprendre avec l’Assistant") }
        } else {
            val families = listOf("Tout") + (series.map { it.first().family } + result!!.episodes.map { if (it.kind == HealthEpisodeKind.SLEEP) "Sommeil" else "Activité" }).distinct().sorted()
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
                if(index<2 || id in favorites) SummaryTile(latest.label,value,if(latest.unit=="s")null else latest.unit,detail) { selected=id }
                else ListRow("",latest.label,"$value ${if(latest.unit=="s")"" else latest.unit} · $detail",icon=SportIcons.Progress) { selected=id }
                if (arranging) Row {
                    TextButton({ saveFavorites(if (id in favorites) favorites - id else favorites + id) }) { Text(if (id in favorites) "Retirer des favoris" else "Épingler") }
                    if (id in favorites) TextButton({ saveFavorites(listOf(id) + (favorites - id)) }) { Text("Placer en premier") }
                }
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
            if (visible.isEmpty() && events.isEmpty()) {
                EmptyState(SportIcons.Body, "Aucune donnée dans cette vue", "Changez la période ou les filtres pour retrouver votre historique.")
                bounds?.let { b -> TextButton({ end = b.second.toString(); query = ""; family = "Tout" }) { Text("Aller aux dernières données · ${b.second}") } }
            }

        }
        if(selected==null) {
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
