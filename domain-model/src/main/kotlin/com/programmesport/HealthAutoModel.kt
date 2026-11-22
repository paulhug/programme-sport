package com.programmesport

import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.serialization.Serializable

/** Local consent is independent from permissions granted by Android. Never exported as consent. */
@Serializable
data class HealthAutoConfig(
    val enabled: Boolean = false,
    val background: Boolean = false,
    val categories: Set<HealthCategory> = HealthCategory.entries.toSet(),
    val days: Int = 7,
    val windows: List<String> = listOf("15:00", "23:00"),
) {
    fun validate() {
        require(days in setOf(7, 14, 28))
        require(!enabled || categories.isNotEmpty())
        require(windows.size <= 2 && windows.distinct().size == windows.size)
        windows.forEach {
            require(Regex("(?:[01][0-9]|2[0-3]):[0-5][0-9]").matches(it))
        }
    }
}

@Serializable
enum class HealthAutoStatus {
    DISABLED,
    READY,
    READING,
    PREVIEW_READY,
    NO_CHANGES,
    NEEDS_REVIEW,
    PERMISSION_REQUIRED,
    UNAVAILABLE,
    RETRY,
    INTERRUPTED,
}

@Serializable
data class HealthAutoState(
    val version: Int = 1,
    val generation: String = "initial",
    val config: HealthAutoConfig = HealthAutoConfig(),
    val status: HealthAutoStatus = HealthAutoStatus.DISABLED,
    val lastAttempt: Long? = null,
    val lastSuccess: Long? = null,
    val pendingCount: Int = 0,
)

interface HealthAutoStore {
    fun load(): HealthAutoState

    /** Compare-and-set: a late worker cannot overwrite a new consent decision. */
    fun save(expectedGeneration: String, state: HealthAutoState): Boolean
}

/** One opportunity per local day; skip missed days, honour DST, never schedule catch-up storms. */
fun nextHealthWindow(time: String, after: Long, zone: String): Long {
    HealthAutoConfig(windows = listOf(time)).validate()
    val at = Instant.ofEpochMilli(after).atZone(ZoneId.of(zone))
    val localTime = LocalTime.parse(time)
    var candidate = at.toLocalDate().atTime(localTime).atZone(at.zone)
    if (!candidate.toInstant().isAfter(at.toInstant()))
        candidate = at.toLocalDate().plusDays(1).atTime(localTime).atZone(at.zone)
    return candidate.toInstant().toEpochMilli()
}
