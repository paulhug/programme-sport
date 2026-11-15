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
    val start = from.atStartOfDay(zone).toInstant()
    val until = through.plusDays(1).atStartOfDay(zone).toInstant()
    if (start >= until) return@withContext DashboardRead(emptyList(), emptyList(), false)
    suspend fun committedScalars(migrated:Boolean=false):DashboardRead? {
        if(query.isNotBlank())return null
        val known=withContext(Dispatchers.IO) {data.dashboardProjection(from,through,zone)} ?: return null
        // Mixed homes consume typed persisted event facts in HealthReading2027. Other
        // callers of this full-episode API retain its original bounded event reader.
        if(known.complete && known.events.isNotEmpty())return null
        if(known.overBudget && known.overBudgetWithEvents)return null
        // A civil day beyond the streaming reader's per-day ceiling is refused by that reader,
        // in bloc, with its remembered verdict and its rescue facts. The projection never
        // presents such a window as a complete scalar read.
        if(known.denseDay)return null
        // A scalar window over the whole-window fact budget is a deterministic refusal of the
        // committed projection: it says "limited" without retrying the raw archive readers.
        val overBudget=known.overBudget
        val cacheKey="dashboard:committed:${known.rule}:${known.generation}:$from:$through:${zone.id}"
        val cached=HealthReadCache.get(data,cacheKey) as? DashboardRead
        var day=through
        while(day>=from) {ensureActive();progress(day);day=day.minusDays(1)}
        ensureActive()
        if(withContext(Dispatchers.IO) {data.dashboardProjectionGeneration()}!=known.generation)
            return DashboardRead(emptyList(),emptyList(),true)
        ensureActive()
        if(overBudget)return DashboardRead(emptyList(),emptyList(),true)
        // Once the bounded migration has nothing left, an incomplete projection (days without rows) is read
        // directly below, with its own ceilings, instead of being reported as a dense refusal.
        // An incomplete projection first finishes its bounded migration (below), then is read directly
        // with its own ceilings: never reported as a dense refusal before either step ran.
        if(!known.complete)return null
        return cached ?: DashboardRead(known.values,emptyList(),false,known.descriptors,known.exclusions,
            known.intervalObservations,emptyList(),HealthMetricRange(start,until),known.exclusionsByDay)
            .also {HealthReadCache.put(data,cacheKey,it)}
    }
    committedScalars()?.let {return@withContext it}
    // Existing archives/rules/zones migrate once, in bounded background transactions.
    // The UI keeps its last known projection while this explicit worker runs.
    if(query.isBlank()) {
        while(withContext(Dispatchers.IO) {data.prepareDashboardProjection(zone,checkActive={ensureActive()})}) {ensureActive();yield()}
        committedScalars(migrated=true)?.let {return@withContext it}
    }
    withContext(Dispatchers.IO) { data.prepareDashboardIndex() }
    val values = linkedMapOf<String, HealthDashboardValue>()
    val allValues = linkedMapOf<String, HealthDashboardValue>()
    val intervalValues = linkedMapOf<String, HealthDashboardValue>()
    var episodes = emptyList<HealthEpisode>()
    val descriptors = linkedMapOf<String, HealthMetricDescriptor>()
    val readingContext=currentCoroutineContext()
    suspend fun stamp()=withContext(Dispatchers.IO) {data.streamingProjectionStamp(start,until,HealthBrowseProjection.dashboardTypes) {readingContext.ensureActive()}}
    val receipt=stamp()
        ?: return@withContext DashboardRead(emptyList(),emptyList(),true)
    val cacheKey="dashboard:$from:$through:$zone:$query:$receipt"
    (HealthReadCache.get(data,cacheKey) as? DashboardRead)?.let { cached ->
        ensureActive()
        if (receipt != stamp()) return@withContext DashboardRead(emptyList(), emptyList(), true)
        // A warm archive is still a read. Report every requested day before delivering, so a
        // cancellation during progress returns nothing and does not publish the cached facts.
        var day = through
        while (!day.isBefore(from)) {
            ensureActive()
            progress(day)
            day = day.minusDays(1)
        }
        ensureActive()
        return@withContext if (receipt == stamp()) cached else DashboardRead(emptyList(), emptyList(), true)
    }
    // A refusal already proven for exactly this window and archive state is not re-attempted: the
    // dense scan is the most expensive read in the app and its verdict is deterministic per state.
    // Any import, deletion, correction or producer change alters the receipt and forces a real read.
    if (HealthReadRefusals.known(data,cacheKey)) {
        if (receipt != stamp()) return@withContext DashboardRead(emptyList(), emptyList(), true)
        var day = through
        while (!day.isBefore(from)) {
            ensureActive()
            progress(day)
            day = day.minusDays(1)
        }
        ensureActive()
        return@withContext DashboardRead(emptyList(), emptyList(), true)
    }
    /** Deterministic whole-window refusals (budgets, navigation) are remembered for this exact
     *  receipt; a transient one (index pending, write during the read) is returned but never remembered.
     *  The days fully projected before the refusal are published as a rescue by-product: a summary
     *  whose range they cover can be built from these exact facts without re-decoding the archive. */
    val rescueTypes = linkedMapOf<LocalDate, LinkedHashMap<String, LinkedHashSet<String>>>()
    val rescueDayRecords = linkedMapOf<LocalDate, LinkedHashSet<String>>()
    val rescueDayDescriptors = linkedMapOf<LocalDate, MutableList<HealthMetricDescriptor>>()
    var rescueCoveredFrom: LocalDate? = null
    fun refusedRead(): DashboardRead {
        if (query.isBlank()) rescueCoveredFrom?.let { covered ->
            HealthDenseRescueMemory.publish(data, HealthDenseRescue(receipt, covered, through, start, until, zone,
                allValues.values.toList(), intervalValues.values.toList(),
                rescueDayDescriptors.mapValues { (_, list) -> list.toList() },
                rescueTypes.mapValues { (_, byMetric) -> byMetric.mapValues { it.value.toSet() } },
                rescueDayRecords.mapValues { it.value.toSet() }))
        }
        HealthReadRefusals.remember(data,cacheKey)
        return DashboardRead(emptyList(), emptyList(), true)
    }
    // Read corrections after the first receipt. A change before/during this read must then
    // invalidate the final receipt, rather than certifying results from older corrections.
    val corrections = withContext(Dispatchers.IO) { data.corrections() }
    val occupied = withContext(Dispatchers.IO) { data.observationDays(start, until, zone) { readingContext.ensureActive() } }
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
            val gathered=ArrayList<VersionedHealthRecord>()
            var cursor:String?=null
            do {
                ensureActive()
                val page=data.overviewPage(a,b,cursor)
                // Search can select a small result from a dense archive. Unfiltered views
                // retain their memory budget; a new typed summary reader serves larger views.
                gathered.addAll(page.records.filter {record ->
                    query.isBlank() || HealthDashboard.values(record,corrections,includeExcluded=true).any {
                        HealthDashboard.matches(query,"${it.label} ${it.family} ${it.source}",it.at,zone)
                    } || HealthMetricExplorer.descriptors(record).any {
                        HealthDashboard.matches(query,"${it.label} ${it.family} ${it.source}",it.at,zone)
                    } || record.raw.key.type in HealthBrowseProjection.eventTypes
                })
                if(gathered.size>2000)return@withContext HealthRecordWindow(emptyList(),true)
                cursor=page.next
            } while(cursor!=null)
            // Pages arrive by revision id. The dashboard order remains start time, then revision,
            // the same order as overviewRecords, so a dense fallback does not reshuffle facts.
            gathered.sortWith(compareByDescending<VersionedHealthRecord> { Instant.parse(it.raw.time.start) }.thenBy { it.revision })
            HealthRecordWindow(gathered,false)
        }
        // A limited period has no reassuring partial total or trend. The archive remains accessible.
        if (records.limited) return@withContext refusedRead()
        if(records.records.any {it.navigationIssue!=null})return@withContext refusedRead()
        // Rescue by-product: per-day record facts, accumulated exactly as the summary would read them.
        val dayTypes = rescueTypes.getOrPut(day) { linkedMapOf() }
        val dayRecords = rescueDayRecords.getOrPut(day) { LinkedHashSet() }
        val dayDescriptors = rescueDayDescriptors.getOrPut(day) { arrayListOf() }
        records.records.forEach { record ->
            dayRecords.add(record.revision)
            (catalogs?.get(record.revision) ?: HealthMetricExplorer.descriptors(record)).filter {
                HealthDashboard.matches(query, "${it.label} ${it.family} ${it.source}", it.at, zone)
            }.forEach { descriptor ->
                val old = descriptors[descriptor.key]
                if (old == null || descriptor.at > old.at) descriptors[descriptor.key] = descriptor
                dayDescriptors.add(descriptor)
                dayTypes.getOrPut(descriptor.metric) { LinkedHashSet() }.add(record.raw.key.type)
            }
            (scalars?.get(record.revision) ?: HealthDashboard.values(record, corrections, includeExcluded=true)).forEach { v ->
                if(v.metric in HealthIntervalTotals.metrics) intervalValues[v.id]=v
                if (v.at >= start && v.at < until && HealthDashboard.matches(query, "${v.label} ${v.family} ${v.source}", v.at, zone)) {
                    allValues[v.id]=v
                    if(v.personalDecision!=HealthPointDecision.EXCLUDED) values[v.id] = v
                }
                dayTypes.getOrPut(v.metric) { LinkedHashSet() }.add(record.raw.key.type)
            }
        }
        val rebuilt=HealthEpisodes.build(records.records.filter { it.raw.key.type in HealthBrowseProjection.eventTypes }, zone = zone, corrections = corrections)
            .filter { it.kind != HealthEpisodeKind.UNASSIGNED && HealthDashboard.matches(query, it.title + " " + it.seeds.joinToString { seed -> "${seed.raw.provenance.application} ${seed.raw.provenance.model}" }, it.start, zone) }
        val views=HealthEpisodeViews.singleViews(episodes+rebuilt,{it.id},{it.identityReference},
            {it.sourceRevisions.size+it.attachments.size})
        if(views.ambiguous)return@withContext refusedRead()
        episodes=views.values
        // The day is fully projected before any cumulative ceiling is checked: rescue coverage is exact.
        rescueCoveredFrom = day
        if (allValues.size > 20_000 || intervalValues.size > 20_000 || episodes.size > 10_000 || descriptors.size > 2000) return@withContext refusedRead()
        progress(day)
    }
    val actualEpisodes=episodes.sortedByDescending { it.start }
    ensureActive()
    if(receipt!=stamp())
        return@withContext DashboardRead(emptyList(),emptyList(),true)
    val result=DashboardRead(values.values.toList(), actualEpisodes, false, descriptors.values.toList(),
        HealthExclusionCounts.from(allValues.values.toList(),query.isBlank(),HealthObservationScope.SCALAR_HEADERS),
        // A query may have preselected records from a dense page. Its selected values are
        // complete for the query, but it cannot certify whole-day activity totals or absence.
        intervalValues.values.toList(),actualEpisodes.filter { it.kind==HealthEpisodeKind.SLEEP }.map(HealthSleepSummaries::episode),if(query.isBlank())HealthMetricRange(start,until) else null,
        allValues.values.groupBy { it.at.atZone(zone).toLocalDate() }.mapValues { (_,v) -> HealthExclusionCounts.from(v,query.isBlank(),HealthObservationScope.SCALAR_HEADERS) })
    // Compact scalar results only: episode seeds can carry large structured payloads.
    if(result.episodes.isEmpty() && result.values.size+result.intervalObservations.size<=2048 &&
        result.descriptors.size<=256) HealthReadCache.put(data,cacheKey,result)
    result
}

