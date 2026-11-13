package com.programmesport

import com.programmesport.healtharchive.HealthDailyOriginSelection
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/** Whole-day preference. The unfiltered response discovers sources, never supplies a sum. */
internal suspend fun preferredWholeDayHealthAggregate(read: suspend (String?) -> HealthAggregate): HealthAggregate {
    val discovered = read(null)
    currentCoroutineContext().ensureActive()
    if (discovered.value == null && discovered.origins.isEmpty()) return HealthAggregate(null, emptyList())
    val origins = discovered.origins.toSet() + setOf(HealthDailyOriginSelection.SAMSUNG,
        HealthDailyOriginSelection.SAMSUNG_WEAR, HealthDailyOriginSelection.GARMIN)
    for (origin in HealthDailyOriginSelection.order(origins)) {
        currentCoroutineContext().ensureActive()
        val value = read(origin)
        currentCoroutineContext().ensureActive()
        require(value.origins.all { it == origin }) { "La source a changé pendant la lecture du total journalier." }
        val number = value.value ?: continue
        require(number.isFinite() && number >= 0)
        return HealthAggregate(number, listOf(origin),
            "Total du jour d'une seule source : Samsung Health, puis Garmin, puis les autres applications selon leur présence. Aucun complément d'une autre source.")
    }
    return HealthAggregate(null, emptyList())
}
