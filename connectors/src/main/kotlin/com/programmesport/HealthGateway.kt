package com.programmesport

import java.time.Instant
import java.time.ZoneId

enum class HealthAvailability {
    AVAILABLE,
    UPDATE_REQUIRED,
    UNAVAILABLE,
}

data class HealthAccess(
    val availability: HealthAvailability,
    val granted: Set<HealthCategory> = emptySet(),
    val backgroundAvailable: Boolean = false,
    val backgroundGranted: Boolean = false,
)

data class HealthReadResult(val records: List<IncomingHealthRecord>, val omitted: Int = 0)

interface HealthGateway {
    suspend fun access(): HealthAccess

    suspend fun read(categories: Set<HealthCategory>, window: HealthWindow): HealthReadResult

    suspend fun changesToken(category: HealthCategory): String =
        error("Suivi des changements indisponible")

    suspend fun changes(
        category: HealthCategory,
        token: String,
        window: HealthWindow,
        knownSources: Set<String>,
    ): HealthChangesPage = error("Suivi des changements indisponible")

    suspend fun disconnect()
}

/** Exhaust pages without accepting a truncated read or a repeated continuation token. */
suspend fun <T> healthPages(readPage: suspend (String?) -> Pair<List<T>, String?>): List<T> {
    val output = mutableListOf<T>()
    val visited = mutableSetOf<String>()
    var token: String? = null
    do {
        val page = readPage(token)
        output += page.first
        require(output.size <= 5000) { "Trop de mesures : choisissez une période plus courte." }
        token = page.second?.takeIf { it.isNotEmpty() }
        if (token != null) {
            require(visited.add(token) && visited.size <= 100) {
                "Lecture Health Connect incomplète ; réessayez sur une période plus courte."
            }
        }
    } while (token != null)
    return output
}

/** A metric's aggregate and its own contributing origins, never origins from another metric. */
data class HealthAggregate(
    val value: Double?,
    val origins: List<String>,
    val context: String? = null,
)

suspend fun readHealthAggregates(
    categories: Set<HealthCategory>,
    window: HealthWindow,
    read: suspend (HealthCategory, Instant, Instant) -> HealthAggregate,
): List<IncomingHealthRecord> {
    require(window.until > window.from && window.until - window.from <= 29L * 86400000)
    val aggregated =
        categories.intersect(setOf(HealthCategory.STEPS, HealthCategory.SLEEP)).sortedBy { it.name }
    if (aggregated.isEmpty()) return emptyList()
    val zone = ZoneId.of(window.zone)
    var day = Instant.ofEpochMilli(window.from).atZone(zone).toLocalDate()
    // A daily ID is only valid for a full calendar-day start (last day may still be partial).
    require(day.atStartOfDay(zone).toInstant().toEpochMilli() == window.from)
    val end = Instant.ofEpochMilli(window.until)
    val result = mutableListOf<IncomingHealthRecord>()
    while (day.atStartOfDay(zone).toInstant() < end) {
        val start = day.atStartOfDay(zone).toInstant()
        val tomorrow = day.plusDays(1).atStartOfDay(zone).toInstant()
        val next = minOf(tomorrow, end)
        for (category in aggregated) {
            val aggregate = read(category, start, next)
            val value = aggregate.value ?: continue
            val sourceId = "aggregate/${category.name}/${window.zone}/$day"
            result +=
                HealthImport.observation(
                    category,
                    sourceId,
                    if (category == HealthCategory.STEPS) "steps" else "sleep",
                    value,
                    if (category == HealthCategory.STEPS) "pas" else "h",
                    start.toEpochMilli(),
                    window.zone,
                    aggregate.origins.distinct().sorted().joinToString(", ").ifBlank {
                        "origine non renseignée"
                    },
                    start.toEpochMilli(),
                    "Agrégat Health Connect du $day (${window.zone}) ; " +
                        (if (next < tomorrow) "journée en cours." else "journée terminée.") +
                        (aggregate.context?.let { " $it" }
                            ?: " Priorités des sources définies dans Health Connect."),
                )
        }
        day = day.plusDays(1)
    }
    return result
}

sealed interface HealthChange {
    data class Upsert(val record: IncomingHealthRecord) : HealthChange

    data class Delete(val deletion: HealthDeletion) : HealthChange
}

data class HealthChangesPage(
    val changes: List<HealthChange>,
    val nextToken: String,
    val hasMore: Boolean,
    val expired: Boolean = false,
    val omitted: Int = 0,
)
