@file:OptIn(androidx.health.connect.client.feature.ExperimentalMindfulnessSessionApi::class)

package com.programmesport.healtharchive

import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.HealthConnectFeatures
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.SkinTemperatureRecord
import androidx.health.connect.client.records.MindfulnessSessionRecord
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import java.time.Instant
import kotlin.reflect.KClass

/** Foreground snapshot reader. Registration/UI and changes adapter remain integration tasks. */
class HealthConnectArchiveReader<T : Record>(
    private val client: HealthConnectClient,
    private val recordType: KClass<T>,
    private val from: Instant,
    private val until: Instant,
    private val now: () -> Instant = Instant::now,
) : ArchiveGateway {
    val stream: String = "hc.${recordType.simpleName}." + java.security.MessageDigest.getInstance("SHA-256")
        .digest("snapshot-v1|${recordType.qualifiedName}|$from|$until|route=false".toByteArray())
        .take(16).joinToString("") { "%02x".format(it) }
    init { require(recordType in HealthConnectArchiveMapping.supported && from < until) }

    override suspend fun canRead(stream: String): Boolean {
        require(stream == this.stream)
        val feature = when (recordType) {
            SkinTemperatureRecord::class -> HealthConnectFeatures.FEATURE_SKIN_TEMPERATURE
            MindfulnessSessionRecord::class -> HealthConnectFeatures.FEATURE_MINDFULNESS_SESSION
            else -> null
        }
        if (feature != null && client.features.getFeatureStatus(feature) != HealthConnectFeatures.FEATURE_STATUS_AVAILABLE) return false
        return HealthPermission.getReadPermission(recordType) in client.permissionController.getGrantedPermissions()
    }

    override suspend fun page(cursor: ArchiveCursor): ArchiveBatch {
        require(cursor.stream == stream && !cursor.complete)
        check(canRead(stream)) { "HEALTH_PERMISSION_REQUIRED" }
        val response = client.readRecords(ReadRecordsRequest(recordType,
            TimeRangeFilter.between(from, until), pageSize = ArchiveLimits.MAX_RECORDS,
            pageToken = cursor.token))
        val importedAt = now()
        val records = response.records.map { HealthConnectArchiveMapping.map(it, importedAt) }
        val token = response.pageToken?.takeIf { it.isNotEmpty() }
        return ArchiveBatch(cursor, cursor.copy(token = token, page = cursor.page + 1,
            complete = token == null), records)
    }
}
