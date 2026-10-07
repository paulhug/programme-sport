package com.programmesport.adaptive

import com.programmesport.healtharchive.*
import java.time.*
import kotlinx.coroutines.*
import kotlinx.serialization.json.JsonArray

internal data class HealthMetricRead(val values: List<HealthDashboardValue>, val episodes: List<HealthEpisode>,
    val limited: Boolean) {
    override fun toString() = "HealthMetricRead(REDACTED)"
}

/** Fine observations are loaded only for an explicit, bounded window; source arrays stay off the UI thread. */
internal suspend fun readHealthMetricWindow(data: HealthDataStore, range: HealthMetricRange,
    zone: ZoneId): HealthMetricRead = withContext(Dispatchers.Default) {
    require(Duration.between(range.from, range.until) <= Duration.ofHours(25))
    val window = withContext(Dispatchers.IO) {
        data.current(range.from, range.until, limit = 2000,
            types = HealthBrowseProjection.dashboardTypes, detailWindow = true)
    }
    if (window.limited) return@withContext HealthMetricRead(emptyList(), emptyList(), true)
    val corrections = withContext(Dispatchers.IO) { data.corrections() }
    val values = linkedMapOf<String, HealthDashboardValue>()
    window.records.forEach { record ->
        ensureActive()
        // Scalar headers in a time-series source are source summaries, not extra samples.
        // Keep this rule even when every fine point is excluded or sliced out of this window:
        // a summary must never reappear as a fallback for missing observations.
        val hasSeries = listOf("SERIES_DATA", "samples").any { field ->
            (record.raw.fields[field] as? JsonArray)?.isNotEmpty() == true
        }
        if (!hasSeries) HealthDashboard.values(record, corrections).filter { range.contains(it.at) }.forEach { values[it.id] = it }
        val points = corrections.markPoints(HealthEpisodes.stableId(record.raw.key), HealthEpisodes.points(record))
        points.asSequence().filter { range.contains(it.start) }.mapNotNull { HealthMetricExplorer.value(it, record.raw) }
            .forEach { values[it.id] = it }
        if (values.size > 20_000) return@withContext HealthMetricRead(emptyList(), emptyList(), true)
    }
    val links = withContext(Dispatchers.IO) { data.links(window.records.map { it.raw.key }.toSet()) }
    val episodes = HealthEpisodes.build(window.records, links, zone, corrections)
        .filter { it.kind != HealthEpisodeKind.UNASSIGNED }
    HealthMetricRead(values.values.toList(), episodes, false)
}
