package com.programmesport.adaptive

import com.programmesport.healtharchive.*
import java.time.*
import kotlinx.coroutines.*
import kotlinx.serialization.json.JsonArray

internal data class HealthMetricRead(val values: List<HealthDashboardValue>, val episodes: List<HealthEpisode>,
    val limited: Boolean, val exclusions: HealthExclusionCounts = HealthExclusionCounts(emptyList(),false),
    val intervalObservations: List<HealthDashboardValue> = emptyList()) {
    override fun toString() = "HealthMetricRead(REDACTED)"
}

private data class DecodedMetricObservations(val observations: List<HealthDashboardValue>,
    val intervals: List<HealthDashboardValue>, val limited: Boolean)

/** Same point, header and exclusion rules as a 25-hour window. The caller owns the receipt. */
private fun decodeMetricObservations(records: List<VersionedHealthRecord>, range: HealthMetricRange,
    corrections: HealthCorrections, includeSourceSummaries: Boolean, onRecord: () -> Unit): DecodedMetricObservations {
    val values = linkedMapOf<String, HealthDashboardValue>()
    val intervals = linkedMapOf<String, HealthDashboardValue>()
    for (record in records) {
        onRecord()
        // Scalar headers in a time-series source are source summaries, not extra samples.
        // Keep this rule even when every fine point is excluded or sliced out of this window:
        // a summary must never reappear as a fallback for missing observations.
        val hasSeries = listOf("SERIES_DATA", "samples").any { field ->
            (record.raw.fields[field] as? JsonArray)?.isNotEmpty() == true
        }
        val scalarOnly = setOf("skin_temperature_min_source", "skin_temperature_max_source")
        val headers = HealthDashboard.values(record, corrections, includeExcluded = true)
        headers.filter { it.metric in HealthIntervalTotals.metrics }.forEach { intervals[it.id] = it }
        headers.filter {
            range.contains(it.at) && (!hasSeries || includeSourceSummaries || it.metric in scalarOnly)
        }.forEach { values[it.id] = it }
        val points = corrections.markPoints(HealthEpisodes.stableId(record.raw.key), HealthEpisodes.points(record))
        points.asSequence().filter { range.contains(it.start) }.mapNotNull { HealthMetricExplorer.value(it, record.raw,
            record.revisionInfo, corrections.pointDecision(it), includeExcluded = true) }
            .forEach { values[it.id] = it }
        if (values.size > 20_000) return DecodedMetricObservations(emptyList(), emptyList(), true)
    }
    return DecodedMetricObservations(values.values.toList(), intervals.values.toList(), false)
}

/** A record interval can overlap two local days. Sample points use their own instant instead. */
private fun intervalHits(value: HealthDashboardValue, from: Instant, until: Instant): Boolean {
    val end = value.until
    return value.at < until && if (end == null || end == value.at) value.at >= from else end > from
}

/** Fine observations are loaded only for an explicit, bounded window; source arrays stay off the UI thread. */
internal suspend fun readHealthMetricWindow(data: HealthDataStore, range: HealthMetricRange,
    zone: ZoneId, types: Set<String> = HealthBrowseProjection.dashboardTypes,
    includeSourceSummaries: Boolean = false, correctionsOverride: HealthCorrections? = null,
    includeEpisodes: Boolean = true, fineReadSession: HealthFineReadSession? = null): HealthMetricRead = withContext(Dispatchers.Default) {
    require(Duration.between(range.from, range.until) <= Duration.ofHours(25))
    val receipt=withContext(Dispatchers.IO) {data.projectionStamp(range.from,range.until,types,2000)}
        ?: return@withContext HealthMetricRead(emptyList(),emptyList(),true)
    val window = withContext(Dispatchers.IO) {
        data.current(range.from, range.until, limit = 2000,
            types = types, detailWindow = true,fineReadSession=fineReadSession)
    }
    if (window.limited) return@withContext HealthMetricRead(emptyList(), emptyList(), true)
    if (window.records.any { it.navigationIssue != null || !HealthTimeAudit.inspect(it.raw).coherent })
        return@withContext HealthMetricRead(emptyList(), emptyList(), true)
    val corrections = correctionsOverride ?: withContext(Dispatchers.IO) { data.corrections() }
    val decoded = decodeMetricObservations(window.records, range, corrections, includeSourceSummaries) { ensureActive() }
    if (decoded.limited) return@withContext HealthMetricRead(emptyList(), emptyList(), true)
    val episodes = if (includeEpisodes) {
        val links = withContext(Dispatchers.IO) { data.links(window.records.map { it.raw.key }.toSet()) }
        HealthEpisodes.build(window.records, links, zone, corrections).filter { it.kind != HealthEpisodeKind.UNASSIGNED }
    } else emptyList()
    ensureActive()
    if(receipt!=withContext(Dispatchers.IO) {data.projectionStamp(range.from,range.until,types,2000)})
        return@withContext HealthMetricRead(emptyList(),emptyList(),true)
    HealthMetricRead(decoded.observations.filter { it.personalDecision!=HealthPointDecision.EXCLUDED }, episodes, false,
        HealthExclusionCounts.from(decoded.observations,true), decoded.intervals)
}

/** Bounded observation counts without exposing correction history or contents. */
internal suspend fun readHealthExclusions(data:HealthDataStore,range:HealthMetricRange,zone:ZoneId,
    types:Set<String> = HealthBrowseProjection.dashboardTypes):HealthExclusionCounts =
    readHealthMetricWindow(data,range,zone,types,includeEpisodes=false).exclusions

internal data class HealthMetricAggregationRead(val days: List<HealthMetricDayAggregate>, val limited: Boolean,
    val exclusions: HealthExclusionCounts = HealthExclusionCounts(emptyList(),false),
    val sources: List<String> = emptyList(), val retryRequired: Boolean = false) {
    override fun toString() = "HealthMetricAggregationRead(REDACTED)"
}

internal fun metricRecordTypes(metric: String): Set<String> = when (metric) {
    "heart_rate" -> setOf("HeartRateType", "HeartRateRecord", "ExerciseType")
    "skin_temperature" -> setOf("SkinTemperatureType", "SkinTemperatureRecord", "ExerciseType")
    "skin_temperature_delta" -> setOf("SkinTemperatureRecord")
    "speed" -> setOf("SpeedRecord", "ExerciseType")
    "cadence" -> setOf("StepsCadenceRecord", "CyclingPedalingCadenceRecord", "ExerciseType")
    "power" -> setOf("PowerRecord", "ExerciseType")
    "altitude" -> setOf("ExerciseType")
    "oxygen" -> setOf("BloodOxygenType", "OxygenSaturationRecord")
    "temperature" -> setOf("BodyTemperatureType", "BodyTemperatureRecord")
    "respiration" -> setOf("RespiratoryRateRecord")
    "hrv_rmssd" -> setOf("HeartRateVariabilityRmssdRecord")
    else -> HealthBrowseProjection.dashboardTypes
}

/** Source/unit-specific streaming. Points are folded as each record is released: a year view does
 * not keep the series, and a dense day is not reread as twenty-four windows. A limit discards the
 * whole requested result. One stamp before the pass and one after discards every source when the
 * archive or its corrections move. A partial mix is not published. */
internal suspend fun readHealthMetricAggregation(data: HealthDataStore, metric: String, unit: String,
    sourceKey: String, range: HealthMetricRange, zone: ZoneId,
    onSources: ((Map<String, HealthMetricAggregationRead>) -> Unit)? = null,
    profile:HealthReadProfile?=null, recordTypes:Set<String>?=null, progress: (LocalDate) -> Unit = {}): HealthMetricAggregationRead = withContext(Dispatchers.Default) {
    if (Duration.between(range.from, range.until) > Duration.ofDays(36600))
        return@withContext HealthMetricAggregationRead(emptyList(), true)
    val types = recordTypes ?: metricRecordTypes(metric)
    require(types.isNotEmpty() && types.all {it in HealthBrowseProjection.dashboardTypes})
    val typeScope=recordTypes?.sorted()?.joinToString(",")
    val readingContext = currentCoroutineContext()
    suspend fun stamp() = withContext(Dispatchers.IO) {
        profile.measure(HealthReadProfile.Phase.STAMP) {data.streamingProjectionStamp(range.from, range.until, types) { readingContext.ensureActive() }}
    }
    val receipt = stamp() ?: return@withContext HealthMetricAggregationRead(emptyList(), true, retryRequired = true)
    // One bounded entry owns every source calculated by this pass. Source switches must
    // not evict each other and restart a million-point fold when there are >3 producers.
    val cacheKey = "fine-sources:${HealthMetricPersistentCache.ruleVersion}:$metric:$unit:$range:$zone:$receipt" + typeScope?.let { ":types=$it" }.orEmpty()
    @Suppress("UNCHECKED_CAST")
    val cachedSources = HealthReadCache.get(data,cacheKey) as? Map<String,HealthMetricAggregationRead>
    cachedSources?.get(sourceKey)?.let { cached ->
        ensureActive()
        return@withContext if (receipt == stamp()) {
            onSources?.invoke(cachedSources)
            cached
        } else HealthMetricAggregationRead(emptyList(), true, retryRequired = true)
    }
    // Reuse month projections during year -> month navigation too. Fine day windows
    // remain direct. A single bounded session can reuse source pages spanning months.
    var invalidated = false
    val fineSession = data.fineReadSession(profile)
    val retained = try {
        if ((metric !in HealthIntervalTotals.metrics || metric=="steps") && Duration.between(range.from,range.until) > Duration.ofHours(25)) {
            HealthMetricPersistentCache.readOrBuild(data,metric,unit,range,zone,types,onInvalidated={invalidated=true},profile=profile,typeScope=typeScope) { part ->
                foldHealthMetricSources(data,metric,unit,sourceKey,part,zone,types,fineSession,progress)
            }
        } else foldHealthMetricSources(data,metric,unit,sourceKey,listOf(range),zone,types,fineSession,progress)?.single()
    } finally { fineSession.close() }
    // The monthly cache checks each part. This envelope alone owns the whole-window
    // receipt; no nested full receipt or partial source publication is needed.
    ensureActive()
    if (receipt != stamp() || invalidated)
        return@withContext HealthMetricAggregationRead(emptyList(), true, retryRequired = true)
    if (retained == null) return@withContext HealthMetricAggregationRead(emptyList(), true)
    // Only day statistics are retained; decoded source pages were released above.
    if ((recordTypes==null || retained.values.any {it.sources.isNotEmpty() || it.days.isNotEmpty() || it.exclusions.series.isNotEmpty()}) && retained.size <= 256 && retained.values.sumOf {it.days.size} <= 16_384 &&
        retained.values.sumOf {it.exclusions.series.size} <= 256)
        HealthReadCache.put(data,cacheKey,retained)
    onSources?.invoke(retained)
    retained[sourceKey] ?: HealthMetricAggregationRead(emptyList(), false,
        HealthExclusionCounts(emptyList(),true),retained.values.flatMap {it.sources}.distinct().sorted())
}

/** Fold source records only; the caller owns receipts, publication and the bounded page session. */
private suspend fun foldHealthMetricSources(data: HealthDataStore, metric: String, unit: String,
    sourceKey: String, parts: List<HealthMetricRange>, zone: ZoneId, types: Set<String>,
    fineSession: HealthFineReadSession, progress: (LocalDate) -> Unit): List<Map<String,HealthMetricAggregationRead>>? =
    withContext(Dispatchers.Default) {
    require(parts.isNotEmpty() && parts.size <= 12)
    require(parts.zipWithNext().all { (a,b) -> a.until == b.from })
    val range = HealthMetricRange(parts.first().from,parts.last().until)
    // Only compact day accumulators span the batch. No sample arrays are retained.
    var recentPart=0
    fun partIndex(at: Instant): Int {
        if(parts[recentPart].contains(at))return recentPart
        var low=0;var high=parts.lastIndex
        while(low<high) {val mid=(low+high)/2;if(at<parts[mid].until)high=mid else low=mid+1}
        recentPart=low
        return low
    }
    class SeriesBuild {
        val days = ArrayList<HealthMetricDayAggregate>()
        val counts = linkedMapOf<HealthSeriesId, Pair<Int, Int>>()
        var observations = 0L
    }
    val built = parts.map { linkedMapOf<String, SeriesBuild>() }
    fun series(key: String, part: Int) = built[part].getOrPut(key) { SeriesBuild() }
    val readingContext = currentCoroutineContext()
    val first = range.from.atZone(zone).toLocalDate()
    val last = range.until.minusNanos(1).atZone(zone).toLocalDate()
    val corrections = withContext(Dispatchers.IO) { data.corrections() }
    val occupied = withContext(Dispatchers.IO) {
        data.observationDays(range.from, range.until, zone, types) { readingContext.ensureActive() }
    }
    val accumulators = linkedMapOf<Pair<String, LocalDate>, HealthMetricDayAccumulator>()
    val intervalDays = linkedMapOf<Pair<String, LocalDate>, LinkedHashMap<String, HealthDashboardValue>>()
    val dayBounds = hashMapOf<LocalDate,Pair<Instant,Instant>>()
    fun bounds(day: LocalDate): Pair<Instant, Instant>? {
        dayBounds[day]?.let {return it}
        val start = maxOf(range.from, day.atStartOfDay(zone).toInstant())
        val end = minOf(range.until, day.plusDays(1).atStartOfDay(zone).toInstant())
        return if (start.isBefore(end)) (start to end).also {dayBounds[day]=it} else null
    }
    fun overlappedDays(value: HealthDashboardValue): List<LocalDate> {
        val startDay = value.at.atZone(zone).toLocalDate()
        val endDay = (value.until ?: value.at).minusNanos(1).atZone(zone).toLocalDate()
        val fromDay = maxOf(startDay, first)
        val throughDay = minOf(if (endDay.isBefore(startDay)) startDay else endDay, last)
        if (throughDay.isBefore(fromDay)) return emptyList()
        return generateSequence(fromDay) { it.plusDays(1) }.takeWhile { it <= throughDay }.take(36601).filter { day ->
            val window = bounds(day) ?: return@filter false
            intervalHits(value, window.first, window.second)
        }.toList()
    }
    var recentDay: LocalDate? = null
    var recentBounds: Pair<Instant,Instant>? = null
    var recentAccumulator: HealthMetricDayAccumulator? = null
    var recentAccumulatorSource: String? = null
    fun accumulatorFor(source:String,at:Instant):HealthMetricDayAccumulator? {
        // Series commonly contain thousands of adjacent points in the same local day.
        // Bounds still use the real zone/DST; disorder simply falls back to conversion.
        val previousWindow = recentBounds
        val day = if (previousWindow != null && at >= previousWindow.first && at < previousWindow.second)
            recentDay!! else at.atZone(zone).toLocalDate()
        val window = bounds(day) ?: return null
        recentDay = day; recentBounds = window
        if (at < window.first || at >= window.second) return null
        val previousAccumulator = recentAccumulator
        val accumulator = if (recentAccumulatorSource == source && previousAccumulator != null &&
            previousAccumulator.day == day && previousAccumulator.from == window.first && previousAccumulator.until == window.second)
            previousAccumulator else accumulators.getOrPut(source to day) {
                HealthMetricDayAccumulator(day, window.first, window.second)
            }.also {
                check(parts.size == 1 || accumulators.size <= 16_384) { "HEALTH_AGGREGATION_BATCH_LIMIT" }
                recentAccumulator = it; recentAccumulatorSource = source
            }
        return accumulator
    }
    fun consider(seenPaths: MutableSet<String>, seenCorrections: MutableSet<String>,
        value: HealthDashboardValue, interval: Boolean) {
        if (value.metric != metric || value.unit != unit || !interval && !range.contains(value.at)) return
        // Both sets belong to one source revision. The public id is revision:path;
        // its constant prefix adds no identity here, but allocates/hashes a long string
        // for every point. Correction fingerprints retain their separate namespace.
        val correction = value.observationKey
        if (if (correction == null) !seenPaths.add(value.path) else !seenCorrections.add(correction)) return
        val source = value.sourceKey
        val target = series(source,partIndex(value.at))
        if (value.personalDecision == HealthPointDecision.EXCLUDED || value.personalDecision == HealthPointDecision.RESTORED) {
            val seriesId = HealthSeriesId(metric, unit, source)
            val old = target.counts[seriesId] ?: (0 to 0)
            target.counts[seriesId] = if (value.personalDecision == HealthPointDecision.EXCLUDED)
                Math.addExact(old.first, 1) to old.second else old.first to Math.addExact(old.second, 1)
        }
        if (interval) {
            for (day in overlappedDays(value)) {
                val map = intervalDays.getOrPut(source to day) { linkedMapOf() }
                map[value.id] = value
                check(map.size <= 20_000) { "HEALTH_AGGREGATION_INTERVAL_LIMIT" }
            }
        }
        if (value.personalDecision == HealthPointDecision.EXCLUDED || !range.contains(value.at)) return
        val accumulator=accumulatorFor(source,value.at) ?: return
        target.observations = Math.addExact(target.observations, 1)
        check(target.observations <= 400_000_000L) { "HEALTH_AGGREGATION_POINT_LIMIT" }
        accumulator.addObservation(value)
    }
    // Reuse the request-owned tables; clear removes every path from the previous record.
    val seen=HashSet<String>()
    val seenCorrections=HashSet<String>()
    fun fold(record: VersionedHealthRecord) {
        val raw = record.raw
        val hasSeries = (raw.fields["SERIES_DATA"] as? JsonArray)?.isNotEmpty() == true ||
            (raw.fields["samples"] as? JsonArray)?.isNotEmpty() == true
        val scalarOnly = setOf("skin_temperature_min_source", "skin_temperature_max_source")
        seen.clear();seenCorrections.clear()
        val sourceLabel = HealthMetricExplorer.sourceLabel(raw)
        val sourceIdentity = HealthMetricExplorer.sourceKey(raw)
        val correctionAnchor = if (corrections.history.isEmpty()) null else HealthEpisodes.stableId(raw.key)
        HealthDashboard.values(record, corrections, includeExcluded = true).forEach { header ->
            val keep = !hasSeries || header.metric in scalarOnly
            val interval = header.metric in HealthIntervalTotals.metrics
            if (keep || interval) consider(seen, seenCorrections, header, interval)
        }
        var walked = 0
        if((correctionAnchor==null || !corrections.hasPointCorrections(correctionAnchor)) && metric !in HealthIntervalTotals.metrics) {
            val pointSource=HealthMetricExplorer.PointSource(record.revision,raw.key,record.revisionInfo,sourceLabel,sourceIdentity)
            HealthEpisodes.visitQuantities(record) {point->
                if(++walked % 256==0)readingContext.ensureActive()
                val mapped=HealthMetricExplorer.acceptedMetric(point) ?: return@visitQuantities
                if(mapped!=metric || point.unit!=unit || !range.contains(point.start) ||
                    !seen.add(point.path))return@visitQuantities
                val accumulator=accumulatorFor(sourceIdentity,point.start) ?: return@visitQuantities
                val target=series(sourceIdentity,partIndex(point.start))
                target.observations=Math.addExact(target.observations,1)
                check(target.observations<=400_000_000L) {"HEALTH_AGGREGATION_POINT_LIMIT"}
                accumulator.addQuantified(point,pointSource)
            }
        } else {
        HealthEpisodes.visitPoints(record,renderText=false) { rawPoint ->
            if (++walked % 256 == 0) readingContext.ensureActive()
            val decision = corrections.pointDecision(rawPoint, correctionAnchor)
            val point = if (decision == HealthPointDecision.EXCLUDED) rawPoint.copy(excludedByUser = true) else rawPoint
            val value = HealthMetricExplorer.value(point, raw, record.revisionInfo, decision, includeExcluded = true,
                sourceLabel = sourceLabel, sourceKey = sourceIdentity) ?: return@visitPoints
            consider(seen, seenCorrections, value, value.metric in HealthIntervalTotals.metrics)
        }
        }
        fineSession.profile?.add(HealthReadProfile.Phase.POINTS,count=walked.toLong())
    }
    suspend fun stream(): Boolean {
        if (occupied != null && occupied.isEmpty()) return true
        var cursorPage = ""
        var cursorItem = -1
        var limit = 32
        var end = false
        var batches = 0
        while (!end) {
            ensureActive()
            check(++batches <= 5_000_000) { "HEALTH_AGGREGATION_READ_LIMIT" }
            val page = try {
                withContext(Dispatchers.IO) {
                    fineSession.profile.measure(HealthReadProfile.Phase.OVERLAP_READ) {data.overlappingRecords(range.from, range.until, types, cursorPage, cursorItem, limit, fineSession)}
                }
            } catch (c: CancellationException) { throw c }
            catch (t: Throwable) {
                if (healthViewLimit(t) && limit > 1) { limit = maxOf(1, limit / 2); batches--; continue }
                if (!healthViewLimit(t)) throw t
                return false
            }
            if (!page.end && page.cursorPage == cursorPage && page.cursorItem == cursorItem && page.records.isEmpty()) return false
            cursorPage = page.cursorPage
            cursorItem = page.cursorItem
            end = page.end
            limit = 32
            for (record in page.records) {
                ensureActive()
                if (record.navigationIssue != null || !HealthTimeAudit.inspect(record.raw).coherent) return false
                fineSession.profile.measure(HealthReadProfile.Phase.RECORD_FOLD) {fold(record)}
            }
        }
        for ((key, accumulator) in accumulators) {
            val window = bounds(key.second) ?: continue
            accumulator.build()?.let { aggregate ->
                series(key.first,partIndex(window.first)).days.add(aggregate.copy(quantity = HealthIntervalTotals.inspect(
                    intervalDays[key]?.values?.toList().orEmpty(), window.first, window.second).singleOrNull()))
            }
        }
        for (part in built) for (target in part.values) target.days.sortBy { it.day }
        return true
    }
    val hooks = if (occupied.isNullOrEmpty()) listOf(first) else occupied
    val complete = try {
        hooks.forEach { ensureActive(); progress(it) }
        stream()
    } catch (failure: IllegalStateException) {
        if (failure.message !in setOf("HEALTH_AGGREGATION_POINT_LIMIT", "HEALTH_AGGREGATION_READ_LIMIT", "HEALTH_AGGREGATION_INTERVAL_LIMIT", "HEALTH_AGGREGATION_BATCH_LIMIT")) throw failure
        false
    }
    if (!complete) return@withContext null
    ensureActive()
    built.map { part ->
        val names = part.keys.sorted()
        fun publish(source: String): HealthMetricAggregationRead {
            val target = part[source]
            return HealthMetricAggregationRead(target?.days ?: emptyList(), false,
                HealthExclusionCounts((target?.counts ?: emptyMap()).map { (s, c) -> HealthSeriesExclusions(s, c.first, c.second) }, true),
                names)
        }
        (part.keys + sourceKey).associateWith(::publish)
    }
}
