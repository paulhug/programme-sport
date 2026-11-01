package com.programmesport.adaptive

import com.programmesport.healtharchive.*
import java.math.BigDecimal
import java.time.*
import kotlinx.coroutines.*

/** Platform capability for Claude, not a replacement Experience. Only compact scalar headers
 * are counted; fine samples, sleep phases, and deduplicated activity totals are not inferred. */
internal enum class HealthSummaryResolution { DAY, MONTH, YEAR }
internal data class HealthSummaryBucket(val series:HealthSeriesId,val family:String,val from:LocalDate,
    val through:LocalDate,val count:Long,val sum:BigDecimal,val minimum:HealthDashboardValue,
    val maximum:HealthDashboardValue,val latest:HealthDashboardValue,val first:HealthDashboardValue=latest) {
    // Sum of observations is deliberately not exposed as a verified physiological total.
    override fun toString()="HealthSummaryBucket(REDACTED)"
}
internal data class HealthSummaryRead(val buckets:List<HealthSummaryBucket>,val descriptors:List<HealthMetricDescriptor>,
    val limited:Boolean,val range:HealthMetricRange,val resolution:HealthSummaryResolution,
    val recordsScanned:Long=0,val episodes:List<HealthEpisode> = emptyList(),val exclusions:HealthExclusionCounts=HealthExclusionCounts(emptyList(),false,HealthObservationScope.SCALAR_HEADERS),
    val readingScopes:Map<HealthSeriesId,Set<HealthImportReadingScope>> = emptyMap(),
    val unknownReadingScopes:Set<HealthSeriesId> = emptySet(),val retryRequired:Boolean=false,
    val metricTypes:Map<String,Set<String>> = emptyMap(),val intervalSeries:Map<HealthSeriesId,String> = emptyMap()) {
    override fun toString()="HealthSummaryRead(REDACTED)"
}

/** One pass over all families/sources. State retained is bucket statistics and original extrema,
 * not a concatenation of pages. Current heads and corrections are checked before/after the pass;
 * mutation, navigation error, or budget exhaustion discards the entire summary. */
internal suspend fun readHealthSummary(data:HealthDataStore,range:HealthMetricRange,zone:ZoneId,
    resolution:HealthSummaryResolution,query:String?=null,progress:(Long)->Unit={}):HealthSummaryRead =
    readHealthSummary(data,range,zone,resolution,query,progress,includeReadingScopes=false)

/** Option de preuve pour l'historique ; les lecteurs/tableaux courants gardent exactement leurs coûts de requête. */
internal suspend fun readHealthSummary(data:HealthDataStore,range:HealthMetricRange,zone:ZoneId,
    resolution:HealthSummaryResolution,query:String?=null,progress:(Long)->Unit={},
    includeReadingScopes:Boolean):HealthSummaryRead=withContext(Dispatchers.Default) {
    fun refused(retryRequired:Boolean=false)=HealthSummaryRead(emptyList(),emptyList(),true,range,resolution,retryRequired=retryRequired)
    if(Duration.between(range.from,range.until)>Duration.ofDays(36600))return@withContext refused()
    val reader=currentCoroutineContext()
    suspend fun stamp()=withContext(Dispatchers.IO) {data.streamingProjectionStamp(range.from,range.until,HealthBrowseProjection.dashboardTypes,progress) {reader.ensureActive()}}
    val receipt=stamp() ?: return@withContext refused(retryRequired=true)
    val search=query?.take(200)
    val cacheKey="summary:$range:$zone:$resolution:$search:$receipt" + if(includeReadingScopes) ":reading-scopes-v1" else ""
    (HealthReadCache.get(data,cacheKey) as? HealthSummaryRead)?.let { cached ->
        ensureActive()
        return@withContext if(receipt==stamp()) cached else refused(retryRequired=true)
    }
    // A refusal already proven for exactly this range and archive state is not re-scanned: its
    // verdict is deterministic per state, and any write alters the receipt and forces a real pass.
    if (HealthReadRefusals.known(data,cacheKey)) {
        ensureActive()
        return@withContext refused(retryRequired=receipt!=stamp())
    }
    /** Deterministic whole-range refusals are remembered for this exact receipt; a transient one
     *  (pending index, write during the pass) is returned but never remembered. */
    fun dense()=refused().also { HealthReadRefusals.remember(data,cacheKey) }
    withContext(Dispatchers.IO) {
        data.prepareDashboardIndex()
        while(data.indexBrowsePages(range.from,range.until,checkActive={reader.ensureActive()})>0) {ensureActive();yield()}
    }
    val corrections=withContext(Dispatchers.IO) {data.corrections()}
    data class Key(val series:HealthSeriesId,val day:LocalDate)
    data class Stats(var count:Long,var sum:BigDecimal,var min:HealthDashboardValue,var max:HealthDashboardValue,var latest:HealthDashboardValue,var first:HealthDashboardValue)
    val buckets=linkedMapOf<Key,Stats>()
    val descriptors=linkedMapOf<String,HealthMetricDescriptor>()
    val metricTypes=linkedMapOf<String,MutableSet<String>>()
    val intervalSeries=linkedMapOf<HealthSeriesId,String>()
    val exclusions=linkedMapOf<HealthSeriesId,Pair<Int,Int>>()
    val scopes=linkedMapOf<HealthSeriesId,MutableSet<HealthImportReadingScope>>()
    val unknownScopes=linkedSetOf<HealthSeriesId>()
    fun recordScope(series:HealthSeriesId, scope:HealthImportReadingScope?) {
        if (!includeReadingScopes) return
        if (scope == null) unknownScopes.add(series) else scopes.getOrPut(series) { linkedSetOf() }.add(scope)
        check(scopes.size + unknownScopes.size <= 10_000) { "HEALTH_VIEW_SUMMARY_LIMIT" }
    }
    val events=ArrayList<VersionedHealthRecord>()
    var eventBytes=0L
    var cursor:String?=null;var scanned=0L;var values=0L
    try {
        do {
            ensureActive()
            val page=withContext(Dispatchers.IO) {data.overviewPage(range.from,range.until,cursor)}
            val pageScopes=if(includeReadingScopes) withContext(Dispatchers.IO) { data.readingScopes(page.records.map { it.revision }) } else emptyMap()
            scanned+=page.scanned
            // Pages are released. Only bucket statistics stay. The ceiling still discards an
            // unfinished scan; it is not a reason to stop a multi-year fold that can finish.
            if(scanned>50_000_000)return@withContext dense()
            for(record in page.records) {
                ensureActive()
                if(record.navigationIssue!=null || !HealthTimeAudit.inspect(record.raw).coherent)return@withContext dense()
                // Search retains source envelopes only for episodes, never the dense scalar series.
                if(search!=null && record.raw.key.type in HealthBrowseProjection.eventTypes) {
                    events+=record
                    eventBytes+=com.programmesport.Codec.json.encodeToString(RawHealthRecord.serializer(),record.raw).length.toLong()*2
                    if(events.size>10_000 || eventBytes>32L*1024*1024)return@withContext dense()
                }
                HealthMetricExplorer.descriptors(record).filter { descriptor ->
                    search==null || HealthDashboard.matches(search,"${descriptor.label} ${descriptor.family} ${descriptor.source}",descriptor.at,zone)
                }.forEach {descriptor ->
                    recordScope(HealthSeriesId(descriptor.metric,descriptor.unit,descriptor.sourceKey),pageScopes[record.revision])
                    metricTypes.getOrPut(descriptor.metric) {linkedSetOf()}.add(record.raw.key.type)
                    val old=descriptors[descriptor.key]
                    if(old==null || descriptor.at>old.at)descriptors[descriptor.key]=descriptor
                }
                if(descriptors.size>2000)return@withContext dense()
                val allObservations=HealthDashboard.values(record,corrections,includeExcluded=true)
                for(v in allObservations) {
                    if(v.personalDecision!=HealthPointDecision.EXCLUDED && v.metric in HealthIntervalTotals.metrics && v.at<range.until && v.until?.let {it>range.from}==true &&
                        (search==null || HealthDashboard.matches(search,"${v.label} ${v.family} ${v.source}",v.at,zone))) {
                        intervalSeries.putIfAbsent(HealthSeriesId.of(v),v.source)
                        metricTypes.getOrPut(v.metric) {linkedSetOf()}.add(record.raw.key.type)
                    }
                }
                if(intervalSeries.size>2000)return@withContext dense()
                val observations=allObservations.filter {range.contains(it.at) && (search==null || HealthDashboard.matches(search,"${it.label} ${it.family} ${it.source}",it.at,zone))}
                observations.forEach {metricTypes.getOrPut(it.metric) {linkedSetOf()}.add(record.raw.key.type)}
                if(includeReadingScopes) observations.forEach { value -> recordScope(HealthSeriesId(value.metric,value.unit,value.sourceKey),pageScopes[record.revision]) }
                values+=observations.size
                if(values>20_000_000)return@withContext dense()
                HealthExclusionCounts.from(observations,true,HealthObservationScope.SCALAR_HEADERS).series.forEach {c ->
                    val old=exclusions[c.series] ?: (0 to 0)
                    exclusions[c.series]=Math.addExact(old.first,c.excluded) to Math.addExact(old.second,c.restored)
                }
                for(value in observations.filter {it.personalDecision!=HealthPointDecision.EXCLUDED}) {
                    val day=value.at.atZone(zone).toLocalDate()
                    val bucket=when(resolution) {HealthSummaryResolution.DAY->day;HealthSummaryResolution.MONTH->day.withDayOfMonth(1);HealthSummaryResolution.YEAR->day.withDayOfYear(1)}
                    val key=Key(HealthSeriesId(value.metric,value.unit,value.sourceKey),bucket)
                    val old=buckets[key]
                    if(old==null)buckets[key]=Stats(1,value.value,value,value,value,value)
                    else {old.count=Math.addExact(old.count,1);old.sum=old.sum.add(value.value)
                        if(value.value<old.min.value)old.min=value
                        if(value.value>old.max.value)old.max=value
                        if(value.at>old.latest.at)old.latest=value
                        if(value.at<old.first.at)old.first=value}
                    if(buckets.size>100_000)return@withContext dense()
                }
            }
            cursor=page.next;progress(scanned)
        } while(cursor!=null)
    } catch(c:CancellationException) {throw c}
    catch(t:Throwable) {
        // A pending browse index is transient: never remembered, the next attempt rebuilds it.
        if(t.message=="HEALTH_OVERVIEW_INDEX_PENDING")return@withContext refused()
        if(healthViewLimit(t))return@withContext dense()
        throw t
    }
    val episodes=try {
        if(search==null) emptyList() else HealthEpisodes.build(events,zone=zone,corrections=corrections)
            .filter { it.kind!=HealthEpisodeKind.UNASSIGNED && HealthDashboard.matches(search,
                it.title+" "+it.seeds.joinToString {seed -> "${seed.raw.provenance.application} ${seed.raw.provenance.model}"},it.start,zone) }
            .sortedByDescending {it.start}
    } catch(c:CancellationException) {throw c}
    catch(t:Throwable) {if(healthViewLimit(t))return@withContext dense() else throw t}
    ensureActive()
    if(receipt!=stamp())return@withContext refused(retryRequired=true)
    val first=range.from.atZone(zone).toLocalDate();val last=range.until.minusNanos(1).atZone(zone).toLocalDate()
    val result=HealthSummaryRead(buckets.map { (k,s) ->
        val end=when(resolution) {HealthSummaryResolution.DAY->k.day;HealthSummaryResolution.MONTH->k.day.plusMonths(1).minusDays(1);HealthSummaryResolution.YEAR->k.day.plusYears(1).minusDays(1)}
        HealthSummaryBucket(k.series,s.latest.family,maxOf(first,k.day),minOf(last,end),s.count,s.sum,s.min,s.max,s.latest,s.first)
    },descriptors.values.toList(),false,range,resolution,scanned,episodes,
        HealthExclusionCounts(exclusions.map {(s,c)->HealthSeriesExclusions(s,c.first,c.second)},search==null || search.isBlank(),HealthObservationScope.SCALAR_HEADERS),
        scopes.mapValues { it.value.toSet() },unknownScopes.toSet(),metricTypes=metricTypes.mapValues {it.value.toSet()},intervalSeries=intervalSeries.toMap())
    if(result.buckets.size<=2048 && result.descriptors.size<=256 && result.episodes.size<=256) HealthReadCache.put(data,cacheKey,result)
    result
}
