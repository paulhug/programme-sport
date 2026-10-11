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
    val values = linkedMapOf<String, HealthDashboardValue>()
    val intervals = linkedMapOf<String, HealthDashboardValue>()
    window.records.forEach { record ->
        ensureActive()
        // Scalar headers in a time-series source are source summaries, not extra samples.
        // Keep this rule even when every fine point is excluded or sliced out of this window:
        // a summary must never reappear as a fallback for missing observations.
        val hasSeries = listOf("SERIES_DATA", "samples").any { field ->
            (record.raw.fields[field] as? JsonArray)?.isNotEmpty() == true
        }
        val scalarOnly = setOf("skin_temperature_min_source", "skin_temperature_max_source")
        val headers = HealthDashboard.values(record, corrections, includeExcluded=true)
        headers.filter { it.metric in HealthIntervalTotals.metrics }.forEach { intervals[it.id] = it }
        headers.filter {
            range.contains(it.at) && (!hasSeries || includeSourceSummaries || it.metric in scalarOnly)
        }.forEach { values[it.id] = it }
        val points = corrections.markPoints(HealthEpisodes.stableId(record.raw.key), HealthEpisodes.points(record))
        points.asSequence().filter { range.contains(it.start) }.mapNotNull { HealthMetricExplorer.value(it, record.raw,
            record.revisionInfo,corrections.pointDecision(it),includeExcluded=true) }
            .forEach { values[it.id] = it }
        if (values.size > 20_000) return@withContext HealthMetricRead(emptyList(), emptyList(), true)
    }
    val episodes = if (includeEpisodes) {
        val links = withContext(Dispatchers.IO) { data.links(window.records.map { it.raw.key }.toSet()) }
        HealthEpisodes.build(window.records, links, zone, corrections).filter { it.kind != HealthEpisodeKind.UNASSIGNED }
    } else emptyList()
    val observations=values.values.toList()
    ensureActive()
    if(receipt!=withContext(Dispatchers.IO) {data.projectionStamp(range.from,range.until,types,2000)})
        return@withContext HealthMetricRead(emptyList(),emptyList(),true)
    HealthMetricRead(observations.filter { it.personalDecision!=HealthPointDecision.EXCLUDED }, episodes, false,
        HealthExclusionCounts.from(observations,true), intervals.values.toList())
}

/** Bounded observation counts without exposing correction history or contents. */
internal suspend fun readHealthExclusions(data:HealthDataStore,range:HealthMetricRange,zone:ZoneId,
    types:Set<String> = HealthBrowseProjection.dashboardTypes):HealthExclusionCounts =
    readHealthMetricWindow(data,range,zone,types,includeEpisodes=false).exclusions

internal data class HealthMetricAggregationRead(val days: List<HealthMetricDayAggregate>, val limited: Boolean,
    val exclusions: HealthExclusionCounts = HealthExclusionCounts(emptyList(),false)) {
    override fun toString() = "HealthMetricAggregationRead(REDACTED)"
}

private fun metricRecordTypes(metric: String): Set<String> = when (metric) {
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

/** Source/unit-specific streaming. Original points exist only in a bounded batch, then become
 * count/sum plus the true extrema. A limit discards the whole requested result. */
internal suspend fun readHealthMetricAggregation(data: HealthDataStore, metric: String, unit: String,
    sourceKey: String, range: HealthMetricRange, zone: ZoneId,
    progress: (LocalDate) -> Unit = {}): HealthMetricAggregationRead = withContext(Dispatchers.Default) {
    if (Duration.between(range.from, range.until) > Duration.ofDays(36600))
        return@withContext HealthMetricAggregationRead(emptyList(), true)
    val days = ArrayList<HealthMetricDayAggregate>()
    val types = metricRecordTypes(metric)
    val readingContext = currentCoroutineContext()
    suspend fun stamp() = withContext(Dispatchers.IO) {
        data.streamingProjectionStamp(range.from, range.until, types) { readingContext.ensureActive() }
    }
    val receipt = stamp() ?: return@withContext HealthMetricAggregationRead(emptyList(), true)
    val cacheKey = "fine:$metric:$unit:$sourceKey:$range:$zone:$receipt"
    (HealthReadCache.get(data,cacheKey) as? HealthMetricAggregationRead)?.let { cached ->
        ensureActive()
        return@withContext if (receipt == stamp()) cached else HealthMetricAggregationRead(emptyList(),true)
    }
    val first = range.from.atZone(zone).toLocalDate()
    val last = range.until.minusNanos(1).atZone(zone).toLocalDate()
    val corrections = withContext(Dispatchers.IO) { data.corrections() }
    val occupied = withContext(Dispatchers.IO) {
        data.observationDays(range.from, range.until, zone, types) { readingContext.ensureActive() }
    }
    val dates = occupied ?: generateSequence(first) { it.plusDays(1) }.takeWhile { it <= last }.toList()
    var observations = 0L; var readings = 0
    val fineSession=data.fineReadSession()
    val counts = linkedMapOf<HealthSeriesId, Pair<Int, Int>>()
    suspend fun batch(from: Instant, until: Instant): HealthMetricRead {
        ensureActive()
        check(++readings <= 30_000) { "HEALTH_AGGREGATION_READ_LIMIT" }
        return try { readHealthMetricWindow(data, HealthMetricRange(from, until), zone, types, correctionsOverride = corrections, includeEpisodes = false,fineReadSession=fineSession) }
        catch (c: CancellationException) { throw c }
        catch (t: Throwable) {
            if (!healthViewLimit(t)) throw t
            HealthMetricRead(emptyList(), emptyList(), true)
        }
    }
    fun add(accumulator: HealthMetricDayAccumulator, read: HealthMetricRead, intervals: MutableMap<String,HealthDashboardValue>) {
        val actual = read.values.filter { it.metric == metric && it.unit == unit && it.sourceKey == sourceKey }
        observations += actual.size
        check(observations <= 20_000_000) { "HEALTH_AGGREGATION_POINT_LIMIT" }
        accumulator.add(actual)
        read.intervalObservations.filter { it.metric == metric && it.unit == unit && it.sourceKey == sourceKey }
            .forEach { intervals[it.id] = it }
        check(intervals.size <= 20_000) { "HEALTH_AGGREGATION_INTERVAL_LIMIT" }
        read.exclusions.series.filter { it.series == HealthSeriesId(metric,unit,sourceKey) }.forEach { c ->
            val old = counts[c.series] ?: (0 to 0)
            counts[c.series] = Math.addExact(old.first,c.excluded) to Math.addExact(old.second,c.restored)
        }
    }
    try {
        for (day in dates) {
            ensureActive()
            val from = maxOf(range.from, day.atStartOfDay(zone).toInstant())
            val until = minOf(range.until, day.plusDays(1).atStartOfDay(zone).toInstant())
            val accumulator = HealthMetricDayAccumulator(day, from, until)
            val intervals = linkedMapOf<String,HealthDashboardValue>()
            val daily = batch(from, until)
            if (!daily.limited) add(accumulator, daily, intervals)
            else {
                var at = from
                while (at < until) {
                    ensureActive()
                    val next = minOf(at.plusSeconds(3600), until)
                    val hourly = batch(at, next)
                    if (hourly.limited) return@withContext HealthMetricAggregationRead(emptyList(), true)
                    add(accumulator, hourly, intervals); at = next
                }
            }
            accumulator.build()?.let { a -> days.add(a.copy(quantity = HealthIntervalTotals.inspect(intervals.values.toList(), from, until).singleOrNull())) }
            ensureActive(); progress(day)
        }
    } catch (failure: IllegalStateException) {
        if (failure.message !in setOf("HEALTH_AGGREGATION_POINT_LIMIT", "HEALTH_AGGREGATION_READ_LIMIT", "HEALTH_AGGREGATION_INTERVAL_LIMIT")) throw failure
        return@withContext HealthMetricAggregationRead(emptyList(), true)
    } finally {fineSession.close()}
    // Every batch is checked too, but a revision between two batches must invalidate the
    // whole result rather than mix two versions of the archive or its personal corrections.
    ensureActive()
    if (receipt != stamp()) return@withContext HealthMetricAggregationRead(emptyList(), true)
    val result=HealthMetricAggregationRead(days, false, HealthExclusionCounts(counts.map { (s,c) -> HealthSeriesExclusions(s,c.first,c.second) },true))
    // Only compact, exhaustive day statistics are retained; never decoded source pages.
    // Resolution switches and details can reuse these after both current receipts are checked.
    if (days.size <= 2048 && counts.size <= 256) HealthReadCache.put(data,cacheKey,result)
    result
}
