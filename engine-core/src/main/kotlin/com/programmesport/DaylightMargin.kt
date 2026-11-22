package com.programmesport

import java.time.Duration
import java.time.LocalTime
import java.util.Locale

object DaylightMargin {
    fun minutes(arrival: LocalTime, sunset: LocalTime): Long =
        Duration.between(arrival, sunset).toMinutes()

    fun labelFr(minutes: Long): String =
        when {
            minutes < 0 -> "Arrivée après la nuit : prévoir une frontale"
            minutes < 60 -> "Marge courte avant la nuit ($minutes min)"
            else -> String.format(Locale.ROOT, "Marge confortable (%d h %02d)", minutes / 60, minutes % 60)
        }
}
