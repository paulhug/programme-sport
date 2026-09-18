package com.programmesport

import java.time.Instant

data class HealthCoverage(val start: Instant, val end: Instant)

/** Non-overlapping half-open ranges. Coverage is based on recorded intervals, never value > 0. */
fun samsungCoverage(
    start: Instant,
    end: Instant,
    intervals: List<HealthCoverage>,
): List<HealthCoverage> {
    require(start < end && intervals.size <= 5000)
    val clipped =
        intervals
            .mapNotNull {
                require(it.start < it.end)
                val a = maxOf(start, it.start)
                val b = minOf(end, it.end)
                if (a < b) HealthCoverage(a, b) else null
            }
            .sortedBy { it.start }
    val merged = mutableListOf<HealthCoverage>()
    clipped.forEach { interval ->
        val last = merged.lastOrNull()
        if (last != null && interval.start <= last.end)
            merged[merged.lastIndex] = last.copy(end = maxOf(last.end, interval.end))
        else merged += interval
    }
    return merged
}

/** Samsung on its exact recorded ranges, Health Connect's deduplicated aggregate in the gaps. */
suspend fun preferredHealthAggregate(
    start: Instant,
    end: Instant,
    intervals: List<HealthCoverage>,
    read: suspend (Instant, Instant, Boolean) -> HealthAggregate,
): HealthAggregate {
    val covered = samsungCoverage(start, end, intervals)
    // Bound binder work as well as data size; never return an incomplete daily total.
    require(covered.size <= 120) {
        "Journée trop fragmentée pour calculer un total fiable. Aucun total partiel n’est importé."
    }
    suspend fun gap(a: Instant, b: Instant): HealthAggregate {
        // A raw record starting before the lookback (or changed during the read) can still
        // contribute to an aggregate. Never silently treat such a range as lacking Samsung.
        require(read(a, b, true).value == null) {
            "Une plage Samsung manque à la lecture des intervalles. Relancez l’aperçu ; aucun total partiel n’est importé."
        }
        return read(a, b, false)
    }
    if (covered.isEmpty()) return gap(start, end)
    val results = mutableListOf<HealthAggregate>()
    var cursor = start
    covered.forEach { interval ->
        if (cursor < interval.start) results += gap(cursor, interval.start)
        val samsung = read(interval.start, interval.end, true)
        require(
            samsung.value != null && samsung.origins.toSet() == setOf(HealthSourcePriority.SAMSUNG)
        ) {
            "Les données Samsung ont changé pendant le calcul. Relancez l’aperçu."
        }
        results += samsung
        cursor = interval.end
    }
    if (cursor < end) results += gap(cursor, end)
    require(results.all { it.value == null || (it.value.isFinite() && it.value >= 0) })
    // A null gap stays unknown; it does not create a zero observation. A recorded zero is kept.
    val known = results.filter { it.value != null }
    val total = known.sumOf { requireNotNull(it.value) }
    require(total.isFinite())
    return HealthAggregate(
        total,
        known.flatMap { it.origins }.distinct().sorted(),
        "Samsung Health prioritaire sur ses plages enregistrées ; complément Health Connect hors de ces plages, sans addition des chevauchements.",
    )
}
