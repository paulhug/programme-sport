package com.programmesport

import kotlinx.serialization.Serializable

/** A source deletion has no timestamp in Health Connect. This is our detection time. */
@Serializable
data class HealthDeletion(val category: HealthCategory, val sourceId: String, val detectedAt: Long)

data class HealthDeletionItem(
    val deletion: HealthDeletion,
    val entity: String,
    val copy: Entry? = null,
    val related: List<Entry> = emptyList(),
    val acknowledged: Boolean = false,
) {
    val removable: Boolean
        get() =
            !acknowledged &&
                copy != null &&
                !copy.deleted &&
                copy.source in setOf("health_connect", "health_connect_separate") &&
                copy.sourceId == deletion.sourceId
}

@Serializable
data class HealthDeletionReceipt(
    val id: String,
    val category: HealthCategory,
    val sourceId: String,
    val detectedAt: Long,
    val removedCopy: Boolean,
    val relatedEntities: List<String>,
)

@Serializable data class HealthCursor(val token: String, val from: Long, val zone: String)

/** Device-local, encrypted staging. Tokens and unconfirmed data never enter journal exports. */
@Serializable
data class HealthSyncState(
    val version: Int = 1,
    val cursors: Map<HealthCategory, HealthCursor> = emptyMap(),
    val records: List<IncomingHealthRecord> = emptyList(),
    val deletions: List<HealthDeletion> = emptyList(),
    val selected: Set<HealthCategory> = emptySet(),
    val window: HealthWindow? = null,
    val notice: String? = null,
    val checkedAt: Long? = null,
)

data class HealthSyncCheckpoint(val revision: String, val state: HealthSyncState)

/** Match the review projection; parked categories must not create an invisible review blocker. */
val HealthSyncState.visiblePendingCount: Int
    get() = records.count { it.category in selected } + deletions.count { it.category in selected }

interface HealthSyncStore {
    suspend fun load(): HealthSyncCheckpoint

    suspend fun save(expectedRevision: String, state: HealthSyncState): HealthSyncCheckpoint

    suspend fun clear()
}
