package com.programmesport.healtharchive

import java.time.LocalDate
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

internal data class PreferredDailyValue(val value: Double?, val origin: String?)

/** One producer for the whole civil day. Only explicit single-producer discovery can be reused. */
internal object HealthDailyOriginSelection {
    const val SAMSUNG = "com.sec.android.app.shealth"
    const val SAMSUNG_WEAR = "com.samsung.android.wear.shealth"
    const val GARMIN = "com.garmin.android.apps.connectmobile"

    fun order(origins: Set<String>): List<String> = origins.sortedWith(compareBy<String> {
        when (it) { SAMSUNG -> 0; SAMSUNG_WEAR -> 1; GARMIN -> 2; else -> 3 }
    }.thenBy { it })

    suspend fun read(from: LocalDate, until: LocalDate, origins: Set<String>, current: () -> Unit,
        discovery: Map<LocalDate, PreferredDailyValue> = emptyMap(),
        source: suspend (String) -> Map<LocalDate, Double?>): Map<LocalDate, PreferredDailyValue> {
        require(from < until)
        val days = generateSequence(from) { it.plusDays(1) }.takeWhile { it < until }.toList()
        val selected = linkedMapOf<LocalDate, PreferredDailyValue>()
        // An unfiltered total may combine producers or hide a preferred producer. Reuse
        // only a complete window explicitly attributed to one producer, and still probe
        // every higher-priority producer first. Zero is evidence; null/missing is not.
        val provenOrigin=discovery.values.mapNotNull {it.origin}.distinct().singleOrNull()?.takeIf {origin->
            discovery.keys==days.toSet() && discovery.values.all {
                it.origin==origin && it.value?.let {number->number.isFinite() && number>=0}==true
            }
        }
        for (origin in order(origins)) {
            currentCoroutineContext().ensureActive(); current()
            val values = if(origin==provenOrigin)discovery.mapValues {it.value.value} else source(origin)
            currentCoroutineContext().ensureActive(); current()
            require(values.keys.all { it >= from && it < until }) { "HEALTH_DAILY_SOURCE_WINDOW" }
            values.forEach { (day, value) ->
                require(value == null || value.isFinite() && value >= 0) { "HEALTH_DAILY_SOURCE_VALUE" }
                if (value != null && day !in selected) selected[day] = PreferredDailyValue(value, origin)
            }
            if (selected.size == days.size) break
        }
        currentCoroutineContext().ensureActive(); current()
        return days.associateWith { selected[it] ?: PreferredDailyValue(null, null) }
    }
}
