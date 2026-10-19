package com.programmesport

/** Stub « avant » (test seulement) : le moteur Android 82461af4 n'a pas StructuredAvailability. Données seules. */
object StructuredAvailability {
    data class WeeklyAvailability(val minutesByDay: Map<Int, Int>)
    fun dayOfWeek(now: Long): Int = java.time.Instant.ofEpochMilli(now).atZone(java.time.ZoneOffset.UTC).dayOfWeek.value
}
