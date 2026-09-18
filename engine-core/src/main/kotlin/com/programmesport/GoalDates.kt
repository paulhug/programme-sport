package com.programmesport

import java.time.*
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle

/** Calendar deadlines are local dates, independent from result timestamps. */
object GoalDates {
    private val format = DateTimeFormatter.ofPattern("dd/MM/uuuu").withResolverStyle(ResolverStyle.STRICT)
    fun display(at: Long, zone: ZoneId = ZoneId.systemDefault()): String = Instant.ofEpochMilli(at).atZone(zone).format(format)
    fun parse(text: String, zone: ZoneId = ZoneId.systemDefault()): Long? {
        if (text.isBlank()) return null
        val d = runCatching { LocalDate.parse(text.trim(), format) }.getOrElse {
            throw IllegalArgumentException("Date attendue : JJ/MM/AAAA, par exemple 25/11/2026.")
        }
        return d.atStartOfDay(zone).toInstant().toEpochMilli()
    }
    fun days(at: Long, now: Long, zone: ZoneId = ZoneId.systemDefault()): Long =
        java.time.temporal.ChronoUnit.DAYS.between(Instant.ofEpochMilli(now).atZone(zone).toLocalDate(), Instant.ofEpochMilli(at).atZone(zone).toLocalDate())
}
