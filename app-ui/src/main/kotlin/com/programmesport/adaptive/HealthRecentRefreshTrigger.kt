package com.programmesport.adaptive

import java.time.LocalDate

/** Process memory only. A new zone/day/selection cannot inherit a different cache's throttle. */
internal class HealthRecentRefreshTrigger {
    data class Key(val zone: String, val day: LocalDate, val generation: String, val selection: String?)
    private var key: Key? = null
    private var succeededAt: Long? = null

    @Synchronized fun needed(next: Key, now: Long, explicit: Boolean): Boolean = explicit || next != key ||
        succeededAt?.let { now - it !in 0 until 15 * 60_000L } != false

    @Synchronized fun completed(next: Key, at: Long) { key = next; succeededAt = at }
}
