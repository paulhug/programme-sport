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
 * count/sum plus the true extrema. A limit discards the whole requested result.
 * Occupied days share one current() while the projected page stays inside the existing view
 * limits; the same day statistics are rebuilt afterwards. A single limited day still uses the
 * hourly window. One stamp before the spans and one after discards every source from this pass
 * when the archive or its corrections move. Inner stamps are not repeated: a partial mix is not published. */
internal suspend fun readHealthMetricAggregation(data: HealthDataStore, metric: String, unit: String,
    sourceKey: String, range: HealthMetricRange, zone: ZoneId,
    progress: (LocalDate) -> Unit = {}): HealthMetricAggregationRead = withContext(Dispatchers.Default) {
    if (Duration.between(range.from, range.until) > Duration.ofDays(36600))
        return@withContext HealthMetricAggregationRead(emptyList(), true)
    class SeriesBuild {
        val days = ArrayList<HealthMetricDayAggregate>()
        val counts = linkedMapOf<HealthSeriesId, Pair<Int, Int>>()
        var observations = 0L
    }
    val built = linkedMapOf<String, SeriesBuild>()
    fun series(key: String) = built.getOrPut(key) { SeriesBuild() }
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
    var readings = 0
    val fineSession=data.fineReadSession()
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
    fun add(target: SeriesBuild, source: String, accumulator: HealthMetricDayAccumulator, read: HealthMetricRead, intervals: MutableMap<String, HealthDashboardValue>) {
        val actual = read.values.filter { it.metric == metric && it.unit == unit && it.sourceKey == source }
        target.observations += actual.size
        check(target.observations <= 20_000_000) { "HEALTH_AGGREGATION_POINT_LIMIT" }
        accumulator.add(actual)
        read.intervalObservations.filter { it.metric == metric && it.unit == unit && it.sourceKey == source }
            .forEach { intervals[it.id] = it }
        check(intervals.size <= 20_000) { "HEALTH_AGGREGATION_INTERVAL_LIMIT" }
        read.exclusions.series.filter { it.series == HealthSeriesId(metric, unit, source) }.forEach { c ->
            val old = target.counts[c.series] ?: (0 to 0)
            target.counts[c.series] = Math.addExact(old.first, c.excluded) to Math.addExact(old.second, c.restored)
        }
    }
    fun finish(source: String, from: Instant, until: Instant, accumulator: HealthMetricDayAccumulator, intervals: Map<String, HealthDashboardValue>) {
        accumulator.build()?.let { aggregate ->
            series(source).days.add(aggregate.copy(quantity = HealthIntervalTotals.inspect(intervals.values.toList(), from, until).singleOrNull()))
        }
    }
    fun absorb(read: HealthMetricRead, day: LocalDate, from: Instant, until: Instant) {
        val sources = (read.values.map { it.sourceKey } + read.intervalObservations.map { it.sourceKey } + sourceKey).distinct()
        for (source in sources) {
            val accumulator = HealthMetricDayAccumulator(day, from, until)
            val intervals = linkedMapOf<String, HealthDashboardValue>()
            add(series(source), source, accumulator, read, intervals)
            finish(source, from, until, accumulator, intervals)
        }
    }
    suspend fun loadSpan(from: Instant, until: Instant): DecodedMetricObservations {
        ensureActive()
        check(++readings <= 30_000) { "HEALTH_AGGREGATION_READ_LIMIT" }
        val window = try {
            withContext(Dispatchers.IO) {
                data.current(from, until, limit = 2000, types = types, detailWindow = true, fineReadSession = fineSession)
            }
        } catch (c: CancellationException) { throw c }
        catch (t: Throwable) {
            if (!healthViewLimit(t)) throw t
            return DecodedMetricObservations(emptyList(), emptyList(), true)
        }
        if (window.limited || window.records.any { it.navigationIssue != null || !HealthTimeAudit.inspect(it.raw).coherent })
            return DecodedMetricObservations(emptyList(), emptyList(), true)
        return decodeMetricObservations(window.records, HealthMetricRange(from, until), corrections, false) { ensureActive() }
    }
    fun absorbSpan(decoded: DecodedMetricObservations, dayList: List<LocalDate>) {
        val observationsByDay = decoded.observations.groupBy { it.at.atZone(zone).toLocalDate() }
        for (day in dayList) {
            ensureActive()
            val from = maxOf(range.from, day.atStartOfDay(zone).toInstant())
            val until = minOf(range.until, day.plusDays(1).atStartOfDay(zone).toInstant())
            val present = from.isBefore(until)
            val dayRange = if (present) HealthMetricRange(from, until) else null
            val dayObservations = if (dayRange == null) emptyList() else observationsByDay[day].orEmpty().filter { dayRange.contains(it.at) }
            val dayIntervals = if (!present) emptyList() else decoded.intervals.filter { intervalHits(it, from, until) }
            absorb(HealthMetricRead(dayObservations.filter { it.personalDecision != HealthPointDecision.EXCLUDED }, emptyList(), false,
                if (dayObservations.isEmpty()) HealthExclusionCounts(emptyList(), true) else HealthExclusionCounts.from(dayObservations, true),
                dayIntervals), day, from, until)
            ensureActive(); progress(day)
        }
    }
    suspend fun oneDay(day: LocalDate): Boolean {
        val from = maxOf(range.from, day.atStartOfDay(zone).toInstant())
        val until = minOf(range.until, day.plusDays(1).atStartOfDay(zone).toInstant())
        if (!from.isBefore(until)) { progress(day); return true }
        val decoded = loadSpan(from, until)
        if (!decoded.limited) { absorbSpan(decoded, listOf(day)); return true }
        val accumulators = linkedMapOf<String, HealthMetricDayAccumulator>()
        val intervalsBySource = linkedMapOf<String, LinkedHashMap<String, HealthDashboardValue>>()
        var at = from
        while (at < until) {
            ensureActive()
            val next = minOf(at.plusSeconds(3600), until)
            val hourly = batch(at, next)
            if (hourly.limited) return false
            val sources = (hourly.values.map { it.sourceKey } + hourly.intervalObservations.map { it.sourceKey } + sourceKey).distinct()
            for (source in sources) {
                val accumulator = accumulators.getOrPut(source) { HealthMetricDayAccumulator(day, from, until) }
                val intervals = intervalsBySource.getOrPut(source) { linkedMapOf() }
                add(series(source), source, accumulator, hourly, intervals)
            }
            at = next
        }
        for ((source, accumulator) in accumulators) finish(source, from, until, accumulator, intervalsBySource[source] ?: emptyMap())
        ensureActive(); progress(day)
        return true
    }
    suspend fun walk(dayList: List<LocalDate>): Boolean {
        if (dayList.isEmpty()) return true
        ensureActive()
        if (dayList.size == 1) return oneDay(dayList.single())
        val from = maxOf(range.from, dayList.first().atStartOfDay(zone).toInstant())
        val until = minOf(range.until, dayList.last().plusDays(1).atStartOfDay(zone).toInstant())
        if (!from.isBefore(until)) { dayList.forEach { progress(it) }; return true }
        val decoded = loadSpan(from, until)
        if (!decoded.limited) { absorbSpan(decoded, dayList); return true }
        val mid = dayList.size / 2
        return walk(dayList.subList(0, mid)) && walk(dayList.subList(mid, dayList.size))
    }
    val complete = try { walk(dates) } catch (failure: IllegalStateException) {
        if (failure.message !in setOf("HEALTH_AGGREGATION_POINT_LIMIT", "HEALTH_AGGREGATION_READ_LIMIT", "HEALTH_AGGREGATION_INTERVAL_LIMIT")) throw failure
        false
    } finally {fineSession.close()}
    if (!complete) return@withContext HealthMetricAggregationRead(emptyList(), true)
    // A revision between two spans invalidates every source built above. Nothing is cached.
    ensureActive()
    if (receipt != stamp()) return@withContext HealthMetricAggregationRead(emptyList(), true)
    fun publish(source: String): HealthMetricAggregationRead {
        val target = built[source]
        return HealthMetricAggregationRead(target?.days ?: emptyList(), false,
            HealthExclusionCounts((target?.counts ?: emptyMap()).map { (s, c) -> HealthSeriesExclusions(s, c.first, c.second) }, true))
    }
    // Only compact, exhaustive day statistics are retained; never decoded source pages.
    // The other sources decoded by the same pass are cached so a second history row does not rescan.
    for (source in built.keys + sourceKey) {
        val result = publish(source)
        val countKinds = built[source]?.counts?.size ?: 0
        if (result.days.size <= 2048 && countKinds <= 256)
            HealthReadCache.put(data, "fine:$metric:$unit:$source:$range:$zone:$receipt", result)
    }
    publish(sourceKey)
}
