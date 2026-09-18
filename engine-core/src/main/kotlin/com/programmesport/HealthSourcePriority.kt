package com.programmesport

import kotlin.math.abs

/** App-local preference. Health Connect's system-wide priority list is never changed. */
object HealthSourcePriority {
    const val SAMSUNG = "com.sec.android.app.shealth"
    const val SEPARATE = "health_connect_separate"
    const val RETIRED = "health_connect_samsung_priority:"

    private data class Fact(
        val entity: String,
        val kind: String,
        val at: Long,
        val source: String,
        val metric: String? = null,
        val unit: String? = null,
        val sport: String? = null,
        val duration: Long? = null,
    )

    private fun fact(entity: String, kind: String, payload: String): Fact? {
        val sources: List<Source>
        val base =
            when (kind) {
                "activity" -> {
                    val a = Codec.json.decodeFromString<Activity>(payload)
                    if (
                        a.sets.isNotEmpty() ||
                            a.planned.isNotEmpty() ||
                            a.rpe != null ||
                            a.distanceM != null ||
                            a.targets.isNotEmpty() ||
                            a.sport == "other"
                    )
                        return null
                    sources = a.sources
                    Fact(entity, kind, a.at, "", sport = a.sport, duration = a.duration)
                }
                "observation" -> {
                    val o = Codec.json.decodeFromString<Observation>(payload)
                    // Weight / body composition never inherit a Samsung preference from other data.
                    if (o.metric !in setOf("rhr", "hrv")) return null
                    sources = listOf(o.source)
                    Fact(entity, kind, o.at, "", metric = o.metric, unit = o.unit)
                }
                else -> return null
            }
        val source = sources.singleOrNull() ?: return null
        val recordId = source.recordId ?: return null
        if (
            source.origin != Origin.IMPORTED ||
                !recordId.startsWith("record/") ||
                entity != HealthImport.id(kind, recordId)
        )
            return null
        if (!source.name.startsWith("Health Connect · ")) return null
        val name = source.name.removePrefix("Health Connect · ")
        if (!name.matches(Regex("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z0-9_]+)+"))) return null
        return base.copy(source = name)
    }

    private fun strongMatch(a: Fact, b: Fact): Boolean {
        if (a.kind != b.kind || a.source == b.source) return false
        if (a.kind == "observation") return a.metric == b.metric && a.unit == b.unit && a.at == b.at
        if (a.sport != b.sport || abs(a.at.toDouble() - b.at.toDouble()) > 300000) return false
        val da = a.duration?.toDouble()?.times(1000) ?: return false
        val db = b.duration?.toDouble()?.times(1000) ?: return false
        if (da <= 0 || db <= 0) return false
        val short = minOf(da, db)
        val overlap = minOf(a.at.toDouble() + da, b.at.toDouble() + db) - maxOf(a.at, b.at)
        return maxOf(da, db) / short <= 1.1 && overlap / short >= .9
    }

    fun apply(items: List<HealthImportItem>, heads: List<Entry>): List<HealthImportItem> {
        val eligible =
            setOf(
                HealthImportStatus.NEW,
                HealthImportStatus.UPDATE,
                HealthImportStatus.UNCHANGED,
                HealthImportStatus.POSSIBLE_DUPLICATE,
                HealthImportStatus.UPDATE_POSSIBLE_DUPLICATE,
            )
        val facts =
            heads
                .filter { !it.deleted && it.source == HealthImport.SOURCE }
                .associate { it.entity to fact(it.entity, it.kind, it.payload) }
                .toMutableMap()
        // Incoming revisions supersede old shapes. Never match against a stale date or sport.
        items.forEach { item ->
            facts[item.record.entity] =
                if (
                    item.status in eligible &&
                        (item.local == null || item.local?.source == HealthImport.SOURCE)
                )
                    fact(item.record.entity, item.record.kind, item.record.payload)
                else null
        }
        return items.map { item ->
            val own = facts[item.record.entity] ?: return@map item
            if (item.status !in eligible || item.similar.isEmpty() || item.similar.size >= 20)
                return@map item
            val others = item.similar.map { facts[it] }
            // A manual entry, unclear match, or multiple Samsung candidates prevents auto-choice.
            if (others.any { it == null }) return@map item
            val candidates = listOf(own) + others.filterNotNull()
            val samsung = candidates.singleOrNull { it.source == SAMSUNG } ?: return@map item
            if (candidates.filter { it.entity != samsung.entity }.any { !strongMatch(samsung, it) })
                return@map item
            item.copy(
                status =
                    if (own.entity == samsung.entity) HealthImportStatus.SAMSUNG_PREFERRED
                    else HealthImportStatus.SAMSUNG_DUPLICATE,
                preferredEntity = samsung.entity,
                duplicateEntities =
                    candidates.filter { it.entity != samsung.entity }.map { it.entity }.sorted(),
            )
        }
    }
}
