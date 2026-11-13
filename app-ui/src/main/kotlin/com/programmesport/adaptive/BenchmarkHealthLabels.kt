package com.programmesport.adaptive

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Presentation only: the exact Health Connect measurement window remains unchanged. */
internal object BenchmarkHealthLabels {
    private val clock = DateTimeFormatter.ofPattern("HH 'h' mm", Locale.FRENCH)
    private val date = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.FRENCH)

    fun interval(from: Instant, until: Instant, zone: ZoneId = ZoneId.systemDefault(), today: LocalDate = LocalDate.now(zone)): String {
        val start = from.atZone(zone)
        val end = until.atZone(zone)
        if (start.toLocalDate() == end.toLocalDate()) {
            val day = if (start.toLocalDate() == today) "" else " du ${start.format(date)}"
            return "Test$day de ${start.format(clock)} à ${end.format(clock)}"
        }
        fun label(value: java.time.ZonedDateTime): String = value.format(clock) +
            if (value.toLocalDate() == today) "" else " le ${value.format(date)}"
        return "Test de ${label(start)} à ${label(end)}"
    }

    fun source(name: String, watchDeclared: Boolean): String = "Source : $name" +
        if (watchDeclared) " · montre déclarée par la source" else ""

    fun heartRate(value: Int?): String? = value?.let { "Fréquence cardiaque moyenne : $it bpm" }
}
