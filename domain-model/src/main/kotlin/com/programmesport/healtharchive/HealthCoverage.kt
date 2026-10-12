package com.programmesport.healtharchive

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/** Presence of confirmed source records, never a percentage of provider completeness.
 * Counts refer to records, not to the number of fine samples hidden inside a record. */
data class HealthCoverageDay(val day: LocalDate, val records: Int, val categories: Map<String, Int>)
/** A producer is proven only by source provenance.application. Null means that the source
 * actually omitted it, which is distinct from a derived index not yet rebuilt. */
data class HealthCoverageProducer(val application: String?, val days: List<HealthCoverageDay>,
    val categories: Map<String, Int>, val records: Int)
data class HealthCoverageChannel(
    val source: HealthImportSource,
    val days: List<HealthCoverageDay>,
    val categories: Map<String, Int>,
    val records: Int,
    val archiveFrom: Instant? = null,
    val archiveUntil: Instant? = null,
    val producers: List<HealthCoverageProducer> = emptyList(),
    val producerCoverageComplete: Boolean = false,
    val producerRecordsUnclassified: Int = 0,
    val producerRecordsUnreadable: Int = 0,
)
data class HealthCoverageWindow(
    val from: LocalDate,
    val through: LocalDate,
    val channels: List<HealthCoverageChannel>,
    /** A cap invalidates absence and totals. The UI must not draw incomplete days as empty. */
    val limited: Boolean,
)

enum class HealthCoverageReadState(val label: String) {
    NONE("Aucune lecture confirmée"),
    READING("Lecture en cours"),
    PAUSED("Lecture interrompue"),
    REVIEW("Lecture à confirmer"),
    CANCELLED("Dernier essai annulé"),
    PARTIAL("Lecture partielle"),
    FAILED("Erreur de lecture"),
    WINDOW_READ("Fenêtre demandée parcourue"),
    UNVERIFIABLE("Exhaustivité non vérifiable"),
}

/** A finished paginated request proves task completion, not all data on a watch/account.
 * Unknown legacy task outcomes therefore cannot become a reassuring green completion. */
object HealthCoverage {
    val sources = listOf(HealthImportSource.SAMSUNG_DIRECT, HealthImportSource.HEALTH_CONNECT)

    /** Pending queues retain their oldest-first order for resumption. A coverage summary
     * instead compares actual attempt start times; a retained old pause cannot hide a later
     * read or confirmation. First candidate wins ties, so the latest stored milestone should
     * precede the queue and duplicate identities do not change the choice. */
    fun latestAttempt(runs: Collection<HealthImportRun>): HealthImportRun? = runs.distinctBy { it.id }
        .maxByOrNull { run -> runCatching { Instant.parse(run.startedAt) }.getOrDefault(Instant.MIN) }

    fun channel(provider: String): HealthImportSource = when (provider) {
        "samsung_direct" -> HealthImportSource.SAMSUNG_DIRECT
        "health_connect" -> HealthImportSource.HEALTH_CONNECT
        else -> HealthImportSource.UNKNOWN
    }

    fun category(type: String): String = when {
        type in setOf("ExerciseType", "ExerciseSessionRecord") -> "Activité"
        type.contains("Sleep", true) -> "Sommeil"
        type.contains("Heart", true) || type.contains("Hrv", true) || type.contains("BloodPressure", true) -> "Cardio"
        type.contains("Oxygen", true) || type.contains("Respirat", true) -> "Respiration"
        type.contains("Body", true) || type.contains("Weight", true) || type.contains("Height", true) || type.contains("Fat", true) -> "Corps"
        type.contains("Temperature", true) || type.contains("Stress", true) || type.contains("EnergyScore", true) -> "Récupération"
        type.contains("Nutrition", true) || type.contains("Hydration", true) || type.contains("Water", true) || type.contains("Glucose", true) -> "Nutrition"
        type.contains("Step", true) || type.contains("Distance", true) || type.contains("Calorie", true) || type.contains("Speed", true) || type.contains("Cadence", true) || type.contains("Power", true) || type.contains("Elevation", true) || type.contains("Floors", true) -> "Mouvement"
        else -> "Autres"
    }

    fun readState(latest: HealthImportRun?, confirmed: HealthImportRun?, pendingProblem: Boolean = false): HealthCoverageReadState = when {
        pendingProblem -> HealthCoverageReadState.FAILED
        latest?.status == HealthImportStatus.READING -> HealthCoverageReadState.READING
        latest?.status == HealthImportStatus.PAUSED -> if (latest.partial) HealthCoverageReadState.PARTIAL else HealthCoverageReadState.PAUSED
        latest?.status == HealthImportStatus.REVIEW -> if (latest.partial) HealthCoverageReadState.PARTIAL else HealthCoverageReadState.REVIEW
        latest?.status == HealthImportStatus.CANCELLED -> HealthCoverageReadState.CANCELLED
        confirmed == null -> HealthCoverageReadState.NONE
        confirmed.partial -> HealthCoverageReadState.PARTIAL
        requested(confirmed) != null && confirmed.tasks.isNotEmpty() && confirmed.tasks.all {
            it.cursor?.complete == true && it.effectiveResult in setOf(HealthTaskResult.SUCCESS, HealthTaskResult.EMPTY)
        } -> HealthCoverageReadState.WINDOW_READ
        else -> HealthCoverageReadState.UNVERIFIABLE
    }

    /** Temporal range is taken only from the request; no date inferred from import time. */
    fun requested(run: HealthImportRun?): Pair<String, String>? {
        val request = (run?.request?.get("hcChoice") as? JsonObject) ?: run?.request ?: return null
        val from = (request["from"] as? JsonPrimitive)?.contentOrNull ?: return null
        val until = (request["until"] as? JsonPrimitive)?.contentOrNull ?: return null
        return from to until
    }
}

/** Small streaming accumulator: one record key at a time, bounded calendar/category buckets.
 * A record contributes to its SOURCE START day. An interval is never expanded into invented
 * samples or an assertion that every day between its endpoints contains measurements. */
class HealthCoverageAccumulator(private val from: LocalDate, private val through: LocalDate, private val zone: ZoneId) {
    private val daily = HealthCoverage.sources.associateWith { sortedMapOf<LocalDate, MutableMap<String, Int>>() }
    private val producerDays = HealthCoverage.sources.associateWith { linkedMapOf<String?, java.util.SortedMap<LocalDate, MutableMap<String, Int>>>() }
    private val unclassified = HealthCoverage.sources.associateWith { 0 }.toMutableMap()
    private val unreadable = HealthCoverage.sources.associateWith { 0 }.toMutableMap()
    fun add(provider: String, type: String, start: Instant, application: String? = null, producerIndexed: Boolean = false,
        producerReadError: Boolean = false) {
        val source = HealthCoverage.channel(provider)
        val buckets = daily[source] ?: return
        val day = start.atZone(zone).toLocalDate()
        if (day !in from..through) return
        val category = HealthCoverage.category(type)
        fun count(target: MutableMap<LocalDate, MutableMap<String, Int>>) {
            val categories = target.getOrPut(day) { linkedMapOf() }
            categories[category] = Math.addExact(categories[category] ?: 0, 1)
        }
        count(buckets)
        if (producerReadError) unreadable[source] = Math.addExact(unreadable.getValue(source), 1)
        val applications = producerDays.getValue(source)
        val producer = application?.takeIf { it.isNotBlank() }
        // An adversarial archive cannot allocate one calendar per arbitrary application string.
        if (!producerIndexed || applications.size >= 128 && producer !in applications) {
            unclassified[source] = Math.addExact(unclassified.getValue(source), 1)
        } else count(applications.getOrPut(producer) { sortedMapOf() })
    }

    private fun summarize(buckets: Map<LocalDate, Map<String, Int>>): Pair<List<HealthCoverageDay>, Map<String, Int>> {
        val days = buckets.map { (day, counts) -> HealthCoverageDay(day, counts.values.sum(), counts.toMap()) }
        val categories = linkedMapOf<String, Int>()
        days.forEach { day -> day.categories.forEach { (category, count) -> categories[category] = Math.addExact(categories[category] ?: 0, count) } }
        return days to categories
    }

    fun finish(limited: Boolean, bounds: Map<HealthImportSource, Pair<Instant, Instant>> = emptyMap()): HealthCoverageWindow {
        return HealthCoverageWindow(from, through, HealthCoverage.sources.map { source ->
            val (days, categories) = summarize(daily.getValue(source))
            val producers = producerDays.getValue(source).map { (application, buckets) ->
                val (producerDays, producerCategories) = summarize(buckets)
                HealthCoverageProducer(application, producerDays, producerCategories, producerDays.sumOf { it.records })
            }.sortedWith(compareBy<HealthCoverageProducer> { it.application == null }.thenBy { it.application })
            HealthCoverageChannel(source, days, categories, days.sumOf { it.records }, bounds[source]?.first, bounds[source]?.second,
                producers, !limited && unclassified.getValue(source) == 0, unclassified.getValue(source), unreadable.getValue(source))
        }, limited)
    }
}
