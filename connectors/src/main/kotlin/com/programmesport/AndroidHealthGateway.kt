package com.programmesport

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.HealthConnectFeatures
import androidx.health.connect.client.changes.DeletionChange
import androidx.health.connect.client.changes.UpsertionChange
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.*
import androidx.health.connect.client.records.metadata.DataOrigin
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ChangesTokenRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import java.time.Duration
import java.time.Instant
import kotlin.reflect.KClass
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

object HealthPermissions {
    fun record(category: HealthCategory): KClass<out Record> =
        when (category) {
            HealthCategory.EXERCISE -> ExerciseSessionRecord::class
            HealthCategory.WEIGHT -> WeightRecord::class
            HealthCategory.STEPS -> StepsRecord::class
            HealthCategory.SLEEP -> SleepSessionRecord::class
            HealthCategory.RESTING_HEART_RATE -> RestingHeartRateRecord::class
            HealthCategory.HRV -> HeartRateVariabilityRmssdRecord::class
        }

    fun forCategories(categories: Set<HealthCategory>) =
        categories.map { HealthPermission.getReadPermission(record(it)) }.toSet()

    fun categories(permissions: Set<String>) =
        HealthCategory.entries
            .filter { HealthPermission.getReadPermission(record(it)) in permissions }
            .toSet()
}

class AndroidHealthGateway(private val context: Context) : HealthGateway {
    private fun client() = HealthConnectClient.getOrCreate(context)

    override suspend fun access(): HealthAccess =
        withContext(Dispatchers.IO) {
            when (HealthConnectClient.getSdkStatus(context)) {
                HealthConnectClient.SDK_AVAILABLE -> {
                    val client = client()
                    val permissions = client.permissionController.getGrantedPermissions()
                    HealthAccess(
                        HealthAvailability.AVAILABLE,
                        HealthPermissions.categories(permissions),
                        client.features.getFeatureStatus(
                            HealthConnectFeatures.FEATURE_READ_HEALTH_DATA_IN_BACKGROUND
                        ) == HealthConnectFeatures.FEATURE_STATUS_AVAILABLE,
                        HealthPermission.PERMISSION_READ_HEALTH_DATA_IN_BACKGROUND in permissions,
                    )
                }
                HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED ->
                    HealthAccess(HealthAvailability.UPDATE_REQUIRED)
                else -> HealthAccess(HealthAvailability.UNAVAILABLE)
            }
        }

    override suspend fun disconnect() =
        withContext(Dispatchers.IO) {
            if (access().availability == HealthAvailability.AVAILABLE)
                client().permissionController.revokeAllPermissions()
        }

    override suspend fun read(
        categories: Set<HealthCategory>,
        window: HealthWindow,
    ): HealthReadResult =
        withContext(Dispatchers.IO) {
            require(categories.isNotEmpty())
            require(window.until > window.from && window.until - window.from <= 29L * 86400000)
            withTimeout(90000) {
                requirePermissions(categories)
                val client = client()
                val range =
                    TimeRangeFilter.between(
                        Instant.ofEpochMilli(window.from),
                        Instant.ofEpochMilli(window.until),
                    )
                val result = mutableListOf<IncomingHealthRecord>()
                var omitted = 0
                for (category in
                    categories
                        .filter { it !in setOf(HealthCategory.STEPS, HealthCategory.SLEEP) }
                        .sortedBy { it.name }) {
                    val records =
                        healthPages<Record> { token ->
                            requirePermissions(setOf(category))
                            val page =
                                client.readRecords(
                                    ReadRecordsRequest(
                                        recordType = HealthPermissions.record(category),
                                        timeRangeFilter = range,
                                        pageSize = 250,
                                        pageToken = token,
                                    )
                                )
                            page.records to page.pageToken
                        }
                    records.forEach { raw ->
                        val item = HealthRecordMapping.map(raw, window, context.packageName)
                        if (item == null) omitted++ else result += withSourceDistance(raw, item)
                    }
                    require(result.size <= 5000) {
                        "Trop de mesures : choisissez une période plus courte."
                    }
                }
                result +=
                    readHealthAggregates(categories, window) { category, start, next ->
                        requirePermissions(setOf(category))
                        preferredWholeDayHealthAggregate { origin ->
                            requirePermissions(setOf(category))
                            // One metric per request keeps its provenance separate from other
                            // categories.
                            val metric =
                                if (category == HealthCategory.STEPS) StepsRecord.COUNT_TOTAL
                                else SleepSessionRecord.SLEEP_DURATION_TOTAL
                            val totals =
                                client.aggregate(
                                    AggregateRequest(
                                        setOf(metric),
                                        TimeRangeFilter.between(start, next),
                                        dataOriginFilter = origin?.let { setOf(DataOrigin(it)) } ?: emptySet(),
                                    )
                                )
                            requirePermissions(setOf(category))
                            val value =
                                when (category) {
                                    HealthCategory.STEPS ->
                                        totals[StepsRecord.COUNT_TOTAL]?.toDouble()
                                    else ->
                                        totals[SleepSessionRecord.SLEEP_DURATION_TOTAL]
                                            ?.toMillis()
                                            ?.div(3600000.0)
                                }
                            HealthAggregate(value, totals.dataOrigins.map { it.packageName })
                        }
                    }
                requirePermissions(categories)
                val unique =
                    result
                        .groupBy { it.entity }
                        .map { (_, copies) ->
                            require(copies.distinct().size == 1) {
                                "La source a changé pendant la lecture. Relancez l’aperçu."
                            }
                            copies.first()
                        }
                require(unique.size <= 5000)
                HealthReadResult(
                    unique.sortedWith(
                        compareBy<IncomingHealthRecord> { it.at }.thenBy { it.entity }
                    ),
                    omitted,
                )
            }
        }

    override suspend fun changesToken(category: HealthCategory): String =
        withContext(Dispatchers.IO) {
            withTimeout(30000) {
                requirePermissions(setOf(category))
                val token =
                    client()
                        .getChangesToken(
                            ChangesTokenRequest(setOf(HealthPermissions.record(category)))
                        )
                requirePermissions(setOf(category))
                require(token.isNotBlank())
                token
            }
        }

    override suspend fun changes(
        category: HealthCategory,
        token: String,
        window: HealthWindow,
        knownSources: Set<String>,
    ): HealthChangesPage =
        withContext(Dispatchers.IO) {
            withTimeout(30000) {
                requirePermissions(setOf(category))
                val page = client().getChanges(token)
                requirePermissions(setOf(category))
                if (page.changesTokenExpired)
                    return@withTimeout HealthChangesPage(emptyList(), "", false, expired = true)
                var omitted = 0
                val changes =
                    page.changes.mapNotNull { change ->
                        when (change) {
                            is UpsertionChange -> {
                                val r = change.record
                                val mapped =
                                    HealthRecordMapping.mapChange(
                                        r,
                                        window,
                                        context.packageName,
                                        known = "record/${r.metadata.id}" in knownSources,
                                    )
                                if (mapped == null) {
                                    omitted++
                                    null
                                } else {
                                    require(mapped.category == category)
                                    HealthChange.Upsert(withSourceDistance(r, mapped))
                                }
                            }
                            is DeletionChange ->
                                HealthChange.Delete(
                                    HealthDeletion(
                                        category,
                                        "record/${change.recordId}",
                                        System.currentTimeMillis(),
                                    )
                                )
                            else -> error("Changement Health Connect non reconnu")
                        }
                    }
                HealthChangesPage(changes, page.nextChangesToken, page.hasMore, omitted = omitted)
            }
        }

    /**
     * D-61 : la distance d'une séance est celle que sa source a mesurée (DistanceRecord de la même application pendant la
     * séance), calculée par HealthExerciseSports.sessionDistance comme pour l'archive. Sans permission Distance ou sans
     * enregistrement : la séance reste sans distance, rien n'est estimé.
     */
    private suspend fun withSourceDistance(raw: Record, item: IncomingHealthRecord): IncomingHealthRecord {
        if (raw !is ExerciseSessionRecord || item.category != HealthCategory.EXERCISE) return item
        val client = client()
        val permission = androidx.health.connect.client.permission.HealthPermission.getReadPermission(
            androidx.health.connect.client.records.DistanceRecord::class)
        if (permission !in runCatching { client.permissionController.getGrantedPermissions() }.getOrDefault(emptySet())) return item
        val origin = raw.metadata.dataOrigin.packageName
        val parts = runCatching {
            client.readRecords(ReadRecordsRequest(androidx.health.connect.client.records.DistanceRecord::class,
                TimeRangeFilter.between(raw.startTime.minusSeconds(60), raw.endTime.plusSeconds(60)), dataOriginFilter = setOf(DataOrigin(origin)), pageSize = 1000))
                .records.map { HealthExerciseSports.DistancePart(it.startTime, it.endTime, it.metadata.dataOrigin.packageName, it.distance.inMeters) }
        }.getOrElse { if (it is kotlinx.coroutines.CancellationException) throw it; emptyList() }
        return HealthExerciseSports.withDistance(item, HealthExerciseSports.sessionDistance(raw.startTime, raw.endTime, origin, parts))
    }

    private suspend fun requirePermissions(categories: Set<HealthCategory>) {
        val current = access()
        if (
            current.availability != HealthAvailability.AVAILABLE ||
                !current.granted.containsAll(categories)
        )
            throw SecurityException("Autorisation Health Connect absente ou retirée.")
    }
}

object HealthRecordMapping {
    /**
     * Changes arriving while a snapshot is read must not be consumed then dropped at its old end.
     */
    fun mapChange(
        record: Record,
        window: HealthWindow,
        ownPackage: String,
        known: Boolean,
        observedAt: Long = System.currentTimeMillis(),
    ): IncomingHealthRecord? = map(record, window.copy(until = observedAt + 1), ownPackage, known)

    fun map(
        record: Record,
        window: HealthWindow,
        ownPackage: String,
        known: Boolean = false,
    ): IncomingHealthRecord? {
        val m = record.metadata
        if (m.id.isBlank() || m.dataOrigin.packageName == ownPackage) return null
        val origin = m.dataOrigin.packageName.ifBlank { "origine non renseignée" }
        val sourceId = "record/${m.id}"
        val updated = m.lastModifiedTime.toEpochMilli()
        fun accepted(at: Long) = (known || at >= window.from) && at < window.until
        fun measure(
            category: HealthCategory,
            at: Instant,
            offset: java.time.ZoneOffset?,
            metric: String,
            value: Double,
            unit: String,
        ): IncomingHealthRecord? {
            if (!accepted(at.toEpochMilli()) || !value.isFinite() || value < 0) return null
            return HealthImport.observation(
                category,
                sourceId,
                metric,
                value,
                unit,
                at.toEpochMilli(),
                offset?.id ?: window.zone,
                origin,
                updated,
                if (offset == null)
                    "Décalage horaire source absent ; affichage dans ${window.zone}."
                else null,
            )
        }
        return when (record) {
            is WeightRecord ->
                measure(
                    HealthCategory.WEIGHT,
                    record.time,
                    record.zoneOffset,
                    "weight",
                    record.weight.inKilograms,
                    "kg",
                )
            is RestingHeartRateRecord ->
                measure(
                    HealthCategory.RESTING_HEART_RATE,
                    record.time,
                    record.zoneOffset,
                    "rhr",
                    record.beatsPerMinute.toDouble(),
                    "bpm",
                )
            is HeartRateVariabilityRmssdRecord ->
                measure(
                    HealthCategory.HRV,
                    record.time,
                    record.zoneOffset,
                    "hrv",
                    record.heartRateVariabilityMillis,
                    "ms",
                )
            is ExerciseSessionRecord -> {
                if (
                    !accepted(record.startTime.toEpochMilli()) ||
                        record.endTime.toEpochMilli() > window.until
                )
                    return null
                val seconds = Duration.between(record.startTime, record.endTime).seconds
                if (seconds <= 0) return null
                val sport = HealthExerciseSports.of(record.exerciseType)
                HealthImport.activity(
                    sourceId,
                    sport,
                    record.startTime.toEpochMilli(),
                    record.startZoneOffset?.id ?: window.zone,
                    seconds,
                    origin,
                    updated,
                    HealthExerciseSports.notes(record.title, sport, record.exerciseType, record.startZoneOffset == null, window.zone),
                )
            }
            else -> null
        }
    }
}
