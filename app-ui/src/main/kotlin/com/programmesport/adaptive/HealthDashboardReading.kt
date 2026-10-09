package com.programmesport.adaptive

import com.programmesport.healtharchive.*
import java.time.*
import kotlinx.coroutines.*

internal data class DashboardRead(val values: List<HealthDashboardValue>, val episodes: List<HealthEpisode>, val limited: Boolean,
    val descriptors: List<HealthMetricDescriptor> = emptyList(),
    val exclusions: HealthExclusionCounts = HealthExclusionCounts(emptyList(), false, HealthObservationScope.SCALAR_HEADERS),
    val intervalObservations: List<HealthDashboardValue> = emptyList(),
    val sleepSummaries: List<HealthSleepSummary> = emptyList(), val factWindow:HealthMetricRange?=null,
    val exclusionsByDay: Map<LocalDate,HealthExclusionCounts> = emptyMap()) {
    val identityReferences get() = episodes.map { it.identityReference }
    fun quantityDay(day:LocalDate,zone:ZoneId):HealthQuantityRead {
        val a=day.atStartOfDay(zone).toInstant();val b=day.plusDays(1).atStartOfDay(zone).toInstant()
        val complete=!limited && factWindow?.let { a>=it.from && b<=it.until }==true
        return HealthQuantityRead(if(complete)HealthIntervalTotals.day(intervalObservations,day,zone) else emptyList(),complete)
    }
    fun exclusionWindow(from: LocalDate, through: LocalDate, zone: ZoneId): HealthExclusionCounts {
        val covered = !limited && exclusions.complete && factWindow?.let {
            from.atStartOfDay(zone).toInstant() >= it.from && through.plusDays(1).atStartOfDay(zone).toInstant() <= it.until
        } == true
        if (!covered) return HealthExclusionCounts(emptyList(),false,HealthObservationScope.SCALAR_HEADERS)
        val groups = exclusionsByDay.filterKeys { it in from..through }.values.flatMap { it.series }.groupBy { it.series }
        return HealthExclusionCounts(groups.map { (s,v) -> HealthSeriesExclusions(s,v.sumOf { it.excluded },v.sumOf { it.restored }) },true,HealthObservationScope.SCALAR_HEADERS)
    }
    override fun toString() = "DashboardRead(REDACTED)"
}

/** Read small scalar windows from SQLCipher; neither raw sample arrays nor years of JSON in UI memory. */
internal suspend fun readDashboard(data: HealthDataStore, from: LocalDate, through: LocalDate, zone: ZoneId,
    query: String = "", progress: (LocalDate) -> Unit = {}): DashboardRead = withContext(Dispatchers.Default) {
    if (java.time.temporal.ChronoUnit.DAYS.between(from, through) > 36_600)
        return@withContext DashboardRead(emptyList(), emptyList(), true)
    withContext(Dispatchers.IO) { data.prepareDashboardIndex() }
    val values = linkedMapOf<String, HealthDashboardValue>()
    val allValues = linkedMapOf<String, HealthDashboardValue>()
    val intervalValues = linkedMapOf<String, HealthDashboardValue>()
    val episodes = linkedMapOf<String, HealthEpisode>()
    val descriptors = linkedMapOf<String, HealthMetricDescriptor>()
    val corrections = withContext(Dispatchers.IO) { data.corrections() }
    val start = from.atStartOfDay(zone).toInstant()
    val until = through.plusDays(1).atStartOfDay(zone).toInstant()
    if (start >= until) return@withContext DashboardRead(emptyList(), emptyList(), false)
    val receipt=withContext(Dispatchers.IO) {data.projectionStamp(start,until,HealthBrowseProjection.dashboardTypes)}
        ?: return@withContext DashboardRead(emptyList(),emptyList(),true)
    val occupied = withContext(Dispatchers.IO) { data.observationDays(start, until, zone) }
    val days = occupied ?: generateSequence(from) { it.plusDays(1) }.takeWhile { it <= through }.toList()
    // Warm bounded windows need one read, not 35 SQLite trips/decodes. Reuse the existing
    // index/limits and fall back to daily pages when the whole window is too large.
    val compactWindow=withContext(Dispatchers.IO) {
        while(data.indexBrowsePage(start,until)) {ensureActive();yield()}
        try {data.overviewRecords(start,until,types=HealthBrowseProjection.dashboardTypes).takeUnless {it.limited}}
        catch(e:IllegalStateException) {if(e.message=="HEALTH_VIEW_BYTE_LIMIT")null else throw e}
    }
    val scalars=compactWindow?.records?.associate {it.revision to HealthDashboard.values(it,corrections,includeExcluded=true)}
    val catalogs=compactWindow?.records?.associate {it.revision to HealthMetricExplorer.descriptors(it)}
    val compactTimes=compactWindow?.records?.map {record ->Triple(record,Instant.parse(record.raw.time.start),
        Instant.parse(record.raw.time.end ?: record.raw.time.start))}
    for (day in days.asReversed()) {
        ensureActive()
        val a = day.atStartOfDay(zone).toInstant()
        val b = day.plusDays(1).atStartOfDay(zone).toInstant()
        val records = if(compactTimes!=null)HealthRecordWindow(compactTimes.filter {(_,x,y) ->
            x<b && (if(x==y)x>=a else y>a)
        }.map {it.first},false) else withContext(Dispatchers.IO) {
            while (data.indexBrowsePage(a, b)) { ensureActive(); yield() }
            data.overviewRecords(a, b, types = HealthBrowseProjection.dashboardTypes)
        }
        // A limited period has no reassuring partial total or trend. The archive remains accessible.
        if (records.limited) return@withContext DashboardRead(emptyList(), emptyList(), true)
        if(records.records.any {it.navigationIssue!=null})return@withContext DashboardRead(emptyList(),emptyList(),true)
        records.records.flatMap { scalars?.get(it.revision) ?: HealthDashboard.values(it, corrections, includeExcluded=true) }.forEach { v ->
            if(v.metric in HealthIntervalTotals.metrics) intervalValues[v.id]=v
            if (v.at >= start && v.at < until && HealthDashboard.matches(query, "${v.label} ${v.family} ${v.source}", v.at, zone)) {
                allValues[v.id]=v
                if(v.personalDecision!=HealthPointDecision.EXCLUDED) values[v.id] = v
            }
        }
        records.records.flatMap { catalogs?.get(it.revision) ?: HealthMetricExplorer.descriptors(it) }.filter {
            HealthDashboard.matches(query, "${it.label} ${it.family} ${it.source}", it.at, zone)
        }.forEach { descriptor ->
            val old = descriptors[descriptor.key]
            if (old == null || descriptor.at > old.at) descriptors[descriptor.key] = descriptor
        }
        HealthEpisodes.build(records.records.filter { it.raw.key.type in HealthBrowseProjection.eventTypes }, zone = zone, corrections = corrections)
            .filter { it.kind != HealthEpisodeKind.UNASSIGNED && HealthDashboard.matches(query, it.title + " " + it.seeds.joinToString { seed -> "${seed.raw.provenance.application} ${seed.raw.provenance.model}" }, it.start, zone) }.forEach { episodes[it.id] = it }
        if (allValues.size > 20_000 || intervalValues.size > 20_000 || episodes.size > 10_000 || descriptors.size > 2000) return@withContext DashboardRead(emptyList(), emptyList(), true)
        progress(day)
    }
    val actualEpisodes=episodes.values.sortedByDescending { it.start }
    ensureActive()
    if(receipt!=withContext(Dispatchers.IO) {data.projectionStamp(start,until,HealthBrowseProjection.dashboardTypes)})
        return@withContext DashboardRead(emptyList(),emptyList(),true)
    DashboardRead(values.values.toList(), actualEpisodes, false, descriptors.values.toList(),
        HealthExclusionCounts.from(allValues.values.toList(),query.isBlank(),HealthObservationScope.SCALAR_HEADERS),
        intervalValues.values.toList(),actualEpisodes.filter { it.kind==HealthEpisodeKind.SLEEP }.map(HealthSleepSummaries::episode),HealthMetricRange(start,until),
        allValues.values.groupBy { it.at.atZone(zone).toLocalDate() }.mapValues { (_,v) -> HealthExclusionCounts.from(v,query.isBlank(),HealthObservationScope.SCALAR_HEADERS) })
}

