package com.programmesport.adaptive

import com.programmesport.healtharchive.*
import java.time.*
import kotlinx.coroutines.*

internal data class DashboardRead(val values: List<HealthDashboardValue>, val episodes: List<HealthEpisode>, val limited: Boolean,
    val descriptors: List<HealthMetricDescriptor> = emptyList()) {
    override fun toString() = "DashboardRead(REDACTED)"
}

/** Read small scalar windows from SQLCipher; neither raw sample arrays nor years of JSON in UI memory. */
internal suspend fun readDashboard(data: HealthDataStore, from: LocalDate, through: LocalDate, zone: ZoneId,
    query: String = "", progress: (LocalDate) -> Unit = {}): DashboardRead = withContext(Dispatchers.Default) {
    if (java.time.temporal.ChronoUnit.DAYS.between(from, through) > 36_600)
        return@withContext DashboardRead(emptyList(), emptyList(), true)
    withContext(Dispatchers.IO) { data.prepareDashboardIndex() }
    val values = linkedMapOf<String, HealthDashboardValue>()
    val episodes = linkedMapOf<String, HealthEpisode>()
    val descriptors = linkedMapOf<String, HealthMetricDescriptor>()
    val corrections = withContext(Dispatchers.IO) { data.corrections() }
    val start = from.atStartOfDay(zone).toInstant()
    val until = through.plusDays(1).atStartOfDay(zone).toInstant()
    if (start >= until) return@withContext DashboardRead(emptyList(), emptyList(), false)
    val occupied = withContext(Dispatchers.IO) { data.observationDays(start, until, zone) }
    val days = occupied ?: generateSequence(from) { it.plusDays(1) }.takeWhile { it <= through }.toList()
    for (day in days.asReversed()) {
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
        progress(day)
    }
    DashboardRead(values.values.toList(), episodes.values.sortedByDescending { it.start }, false, descriptors.values.toList())
}

