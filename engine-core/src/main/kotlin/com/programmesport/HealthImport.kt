package com.programmesport

import java.time.Instant
import java.time.ZoneId
import java.util.UUID
import kotlin.math.abs
import kotlinx.serialization.encodeToString

object HealthImport {
    const val SOURCE = "health_connect"

    fun id(kind: String, sourceId: String) =
        "hc-" + UUID.nameUUIDFromBytes("$kind|$sourceId".toByteArray(Charsets.UTF_8))

    fun observation(
        category: HealthCategory,
        sourceId: String,
        metric: String,
        value: Double,
        unit: String,
        at: Long,
        zone: String,
        origin: String,
        updated: Long,
        context: String? = null,
    ): IncomingHealthRecord {
        require(value.isFinite() && value >= 0)
        val entity = id("observation", sourceId)
        val o =
            Observation(
                entity,
                metric,
                value,
                unit,
                at,
                zone,
                Source(Origin.IMPORTED, "Health Connect · $origin", sourceId, updated),
                context,
            )
        return IncomingHealthRecord(
            category,
            entity,
            "observation",
            sourceId,
            at,
            Codec.json.encodeToString(o),
        )
    }

    fun activity(
        sourceId: String,
        sport: String,
        at: Long,
        zone: String,
        duration: Long,
        origin: String,
        updated: Long,
        notes: String,
    ): IncomingHealthRecord {
        require(duration > 0)
        val entity = id("activity", sourceId)
        val a =
            Activity(
                entity,
                sport,
                at,
                zone,
                duration = duration,
                sources =
                    listOf(Source(Origin.IMPORTED, "Health Connect · $origin", sourceId, updated)),
                notes = notes,
            )
        return IncomingHealthRecord(
            HealthCategory.EXERCISE,
            entity,
            "activity",
            sourceId,
            at,
            Codec.json.encodeToString(a),
        )
    }

    fun validate(r: IncomingHealthRecord): Boolean =
        try {
            require(r.sourceId.isNotBlank() && r.entity == id(r.kind, r.sourceId))
            val entry =
                Entry(
                    "candidate",
                    r.entity,
                    r.kind,
                    r.at,
                    r.at,
                    "UTC",
                    r.payload,
                    null,
                    false,
                    SOURCE,
                    r.sourceId,
                )
            require(Journal.validate(listOf(entry)).isEmpty())
            when (r.kind) {
                "activity" -> {
                    val a = Codec.json.decodeFromString<Activity>(r.payload)
                    ZoneId.of(a.zone)
                    require(
                        r.category == HealthCategory.EXERCISE && a.at == r.at && a.sets.isEmpty()
                    )
                    require(a.duration != null && a.planned.isEmpty() && a.context == "normal")
                    require(
                        a.sources.single().origin == Origin.IMPORTED &&
                            a.sources.single().recordId == r.sourceId
                    )
                    require(
                        a.rpe == null &&
                            a.carriedKg == null &&
                            // D-61 : une distance mesurée par la source (DistanceRecord de la même application pendant
                            // la séance) est admise ; jamais une distance calculée, et toujours finie, positive, plausible.
                            (a.distanceM == null || a.distanceM!!.let { it.isFinite() && it > 0 && it <= 1_000_000 }) &&
                            a.targets.isEmpty()
                    )
                }
                "observation" -> {
                    val o = Codec.json.decodeFromString<Observation>(r.payload)
                    ZoneId.of(o.zone)
                    val metric =
                        when (r.category) {
                            HealthCategory.WEIGHT -> "weight" to "kg"
                            HealthCategory.STEPS -> "steps" to "pas"
                            HealthCategory.SLEEP -> "sleep" to "h"
                            HealthCategory.RESTING_HEART_RATE -> "rhr" to "bpm"
                            HealthCategory.HRV -> "hrv" to "ms"
                            else -> error("Catégorie incompatible")
                        }
                    require(o.metric == metric.first && o.unit == metric.second && o.at == r.at)
                    require(
                        o.source.origin == Origin.IMPORTED &&
                            o.source.recordId == r.sourceId &&
                            o.value >= 0
                    )
                }
                else -> error("Type d’import invalide")
            }
            true
        } catch (_: Exception) {
            false
        }

    fun associations(entries: List<Entry>): Map<String, Entry> =
        entries
            .filter { it.kind == "activity" && it.payload != "null" }
            .sortedWith(compareBy<Entry> { it.recorded }.thenBy { it.id })
            .flatMap { e ->
                Codec.json
                    .decodeFromString<Activity>(e.payload)
                    .sources
                    .filter {
                        it.origin == Origin.IMPORTED && it.name.startsWith("Health Connect · ")
                    }
                    .mapNotNull { source -> source.recordId?.let { it to e } }
            }
            .toMap()

    fun review(
        records: List<IncomingHealthRecord>,
        snapshot: HealthJournalSnapshot,
        deletions: List<HealthDeletion> = emptyList(),
    ): HealthImportReview = review(records, snapshot.heads, snapshot.historicalLinks, deletions)

    /** Heads include tombstones: an import must never resurrect a locally deleted record. */
    fun review(
        records: List<IncomingHealthRecord>,
        heads: List<Entry>,
        historicalLinks: Map<String, Entry> = emptyMap(),
        deletions: List<HealthDeletion> = emptyList(),
    ): HealthImportReview {
        require(records.size <= 5000 && records.all(::validate)) {
            "Lot Health Connect invalide ou trop volumineux"
        }
        require(records.map { it.entity }.toSet().size == records.size) {
            "Identifiants Health Connect répétés"
        }
        val active = heads.filterNot { it.deleted }
        val localShapes = active.associate { (it.kind to it.entity) to shape(it.kind, it.payload) }
        val incomingShapes = records.associate {
            (it.kind to it.entity) to shape(it.kind, it.payload)
        }
        val linkedSources = associations(heads)
        val items = records.map { r ->
            val local = heads.find { it.kind == r.kind && it.entity == r.entity }
            val linked =
                linkedSources[r.sourceId]?.takeIf { r.kind == "activity" && it.entity != r.entity }
            val former =
                historicalLinks[r.sourceId]?.takeIf {
                    r.kind == "activity" && it.entity != r.entity
                }
            val value = requireNotNull(incomingShapes[r.kind to r.entity])
            val existingMatches =
                active
                    .asSequence()
                    .filter {
                        it.entity != r.entity && resembles(value, localShapes[it.kind to it.entity])
                    }
                    .take(20)
                    .toList()
            val similar =
                existingMatches.map { it.entity } +
                    records
                        .asSequence()
                        .filter {
                            it.entity != r.entity &&
                                resembles(value, incomingShapes[it.kind to it.entity])
                        }
                        .take(20)
                        .map { it.entity }
                        .toList()
            val status =
                when {
                    local?.deleted == true || linked?.deleted == true -> HealthImportStatus.DELETED
                    linked != null -> HealthImportStatus.LINKED
                    local != null &&
                        local.source !in setOf(SOURCE, HealthSourcePriority.SEPARATE) ->
                        HealthImportStatus.LOCAL_CHANGE
                    local != null && local.payload == r.payload -> HealthImportStatus.UNCHANGED
                    local != null && similar.isNotEmpty() ->
                        HealthImportStatus.UPDATE_POSSIBLE_DUPLICATE
                    local != null -> HealthImportStatus.UPDATE
                    former != null -> HealthImportStatus.LINK_REMOVED
                    similar.isNotEmpty() -> HealthImportStatus.POSSIBLE_DUPLICATE
                    else -> HealthImportStatus.NEW
                }
            HealthImportItem(
                r,
                status,
                linked ?: local ?: former,
                similar.distinct(),
                existingMatches,
            )
        }
        require(
            deletions.size <= 5000 &&
                deletions.map { it.sourceId }.distinct().size == deletions.size
        )
        require(deletions.none { d -> records.any { it.sourceId == d.sourceId } })
        val deletionItems = deletions.map { d ->
            require(d.sourceId.startsWith("record/") && d.sourceId.length > 7 && d.detectedAt > 0)
            require(d.category !in setOf(HealthCategory.STEPS, HealthCategory.SLEEP))
            val kind = if (d.category == HealthCategory.EXERCISE) "activity" else "observation"
            val entity = id("health_deletion", d.sourceId)
            val copy = heads.find { it.kind == kind && it.entity == id(kind, d.sourceId) }
            val related =
                listOfNotNull(copy, linkedSources[d.sourceId], historicalLinks[d.sourceId])
                    .distinctBy { it.entity }
            HealthDeletionItem(
                d,
                entity,
                copy,
                related,
                heads.any { it.kind == "health_deletion" && it.entity == entity && !it.deleted },
            )
        }
        return HealthImportReview(
            records,
            heads.map { it.id }.toSet(),
            HealthSourcePriority.apply(items, heads),
            deletions,
            deletionItems,
        )
    }

    fun defaults(review: HealthImportReview) =
        review.items.associate { item ->
            item.record.entity to
                HealthImportChoice(
                    when {
                        item.status == HealthImportStatus.SAMSUNG_PREFERRED ->
                            HealthImportAction.PREFER_SAMSUNG
                        item.status == HealthImportStatus.SAMSUNG_DUPLICATE &&
                            review.items.none { it.record.entity == item.preferredEntity } ->
                            HealthImportAction.PREFER_SAMSUNG
                        item.status in setOf(HealthImportStatus.NEW, HealthImportStatus.UPDATE) ->
                            HealthImportAction.IMPORT
                        else -> HealthImportAction.SKIP
                    }
                )
        }

    fun validateChoice(item: HealthImportItem, choice: HealthImportChoice, heads: List<Entry>) {
        if (choice.action == HealthImportAction.SKIP) return
        require(
            item.status !in
                setOf(
                    HealthImportStatus.DELETED,
                    HealthImportStatus.LINKED,
                    HealthImportStatus.LINK_REMOVED,
                    HealthImportStatus.UNCHANGED,
                )
        )
        require(choice.action != HealthImportAction.REMOVE_SOURCE_COPY)
        when (choice.action) {
            HealthImportAction.IMPORT ->
                require(item.status in setOf(HealthImportStatus.NEW, HealthImportStatus.UPDATE))
            HealthImportAction.KEEP_SEPARATE ->
                require(
                    item.status in
                        setOf(
                            HealthImportStatus.POSSIBLE_DUPLICATE,
                            HealthImportStatus.UPDATE_POSSIBLE_DUPLICATE,
                            HealthImportStatus.SAMSUNG_PREFERRED,
                            HealthImportStatus.SAMSUNG_DUPLICATE,
                        )
                )
            HealthImportAction.REPLACE_LOCAL ->
                require(item.status == HealthImportStatus.LOCAL_CHANGE)
            HealthImportAction.PREFER_SAMSUNG ->
                require(
                    item.status in
                        setOf(
                            HealthImportStatus.SAMSUNG_PREFERRED,
                            HealthImportStatus.SAMSUNG_DUPLICATE,
                        ) && item.preferredEntity != null && item.duplicateEntities.isNotEmpty()
                )
            HealthImportAction.LINK ->
                require(
                    item.status == HealthImportStatus.POSSIBLE_DUPLICATE &&
                        item.local == null &&
                        item.record.kind == "activity" &&
                        choice.target in item.similar &&
                        heads.any {
                            it.kind == "activity" && it.entity == choice.target && !it.deleted
                        }
                )
            else -> Unit
        }
    }

    private data class Shape(
        val kind: String,
        val at: Long,
        val zone: String,
        val sport: String? = null,
        val hasSets: Boolean = false,
        val metric: String? = null,
        val unit: String? = null,
        val duration: Long? = null,
    )

    private fun shape(kind: String, payload: String): Shape? =
        when (kind) {
            "activity" ->
                Codec.json.decodeFromString<Activity>(payload).let {
                    Shape(
                        kind,
                        it.at,
                        it.zone,
                        sport = it.sport,
                        hasSets = it.sets.isNotEmpty(),
                        duration = it.duration,
                    )
                }
            "observation" ->
                Codec.json.decodeFromString<Observation>(payload).let {
                    Shape(kind, it.at, it.zone, metric = it.metric, unit = it.unit)
                }
            else -> null
        }

    private fun resembles(a: Shape, b: Shape?): Boolean {
        if (b == null || a.kind != b.kind) return false
        if (a.kind == "activity") {
            if (a.sport != b.sport && !a.hasSets && !b.hasSets) return false
            if (abs(a.at - b.at) <= 5 * 60000) return true
            val da = a.duration?.toDouble()?.times(1000) ?: return false
            val db = b.duration?.toDouble()?.times(1000) ?: return false
            if (da <= 0 || db <= 0) return false
            val shortest = minOf(da, db)
            val longest = maxOf(da, db)
            val overlap = minOf(a.at.toDouble() + da, b.at.toDouble() + db) - maxOf(a.at, b.at)
            if (longest / shortest <= 1.1 && overlap / shortest >= .9) return true
            // Propriétaire, 21/11 : Samsung Health démarre seul après ~10 min d'effort et s'arrête à part ; la sortie
            // enregistrée par l'appli et celle de la montre ne se recouvrent alors qu'en partie. Une séance du même sport
            // recouverte à 60 % par l'autre est un doublon POSSIBLE : la personne choisit, rien n'est fusionné sans elle.
            return a.sport == b.sport && overlap / shortest >= .6
        }
        if (a.metric != b.metric || a.unit != b.unit) return false
        return if (a.metric in setOf("steps", "sleep")) {
            val zone = ZoneId.of(a.zone)
            Instant.ofEpochMilli(a.at).atZone(zone).toLocalDate() ==
                Instant.ofEpochMilli(b.at).atZone(zone).toLocalDate()
        } else abs(a.at - b.at) <= 5 * 60000
    }
}
