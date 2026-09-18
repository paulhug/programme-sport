package com.programmesport

import java.time.Instant
import java.time.ZoneId
import kotlinx.serialization.Serializable

enum class HealthCategory(val title: String) {
    EXERCISE("Séances sportives"),
    WEIGHT("Poids"),
    STEPS("Pas quotidiens"),
    SLEEP("Sommeil quotidien"),
    RESTING_HEART_RATE("Fréquence cardiaque au repos"),
    HRV("VFC / HRV RMSSD"),
}

@Serializable
data class HealthWindow(val from: Long, val until: Long, val zone: String) {
    companion object {
        fun recent(days: Int, now: Long, zone: String): HealthWindow {
            require(days in setOf(7, 14, 28))
            val z = ZoneId.of(zone)
            val first = Instant.ofEpochMilli(now).atZone(z).toLocalDate().minusDays(days - 1L)
            return HealthWindow(first.atStartOfDay(z).toInstant().toEpochMilli(), now, zone)
        }
    }
}

/** A read-only provider result. No journal mutation occurs before the user's review. */
@Serializable
data class IncomingHealthRecord(
    val category: HealthCategory,
    val entity: String,
    val kind: String,
    val sourceId: String,
    val at: Long,
    val payload: String,
)

enum class HealthImportStatus {
    NEW,
    UPDATE,
    UPDATE_POSSIBLE_DUPLICATE,
    UNCHANGED,
    POSSIBLE_DUPLICATE,
    LOCAL_CHANGE,
    DELETED,
    LINKED,
    LINK_REMOVED,
    SAMSUNG_PREFERRED,
    SAMSUNG_DUPLICATE,
}

enum class HealthImportAction {
    SKIP,
    IMPORT,
    KEEP_SEPARATE,
    REPLACE_LOCAL,
    LINK,
    REMOVE_SOURCE_COPY,
    PREFER_SAMSUNG,
}

data class HealthImportChoice(val action: HealthImportAction, val target: String? = null)

data class HealthImportItem(
    val record: IncomingHealthRecord,
    val status: HealthImportStatus,
    val local: Entry? = null,
    val similar: List<String> = emptyList(),
    val existingMatches: List<Entry> = emptyList(),
    val preferredEntity: String? = null,
    val duplicateEntities: List<String> = emptyList(),
)

data class HealthImportReview(
    val records: List<IncomingHealthRecord>,
    val revisions: Set<String>,
    val items: List<HealthImportItem>,
    val deletions: List<HealthDeletion> = emptyList(),
    val deletionItems: List<HealthDeletionItem> = emptyList(),
    val checkpointRevision: String? = null,
)

/** Current facts and historical source associations, read together without creating new facts. */
data class HealthJournalSnapshot(
    val heads: List<Entry>,
    val historicalLinks: Map<String, Entry> = emptyMap(),
    val knownSourceIds: Set<String> = emptySet(),
)
