package com.programmesport.adaptive

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class AssistantScreenQuestionsTest {
    @Test fun weekContextCoversCivilMondayToSundayAcrossSpringAndAutumnClockChanges() {
        val zone = ZoneId.of("Europe/Paris")
        listOf("2026-03-29" to 167L, "2026-10-25" to 169L).forEach { (day, hours) ->
            val question = AssistantScreenQuestions.week(LocalDate.parse(day), zone)
            val selection = requireNotNull(question.selection)
            val from = Instant.ofEpochMilli(requireNotNull(selection.from))
            val untilExclusive = Instant.ofEpochMilli(requireNotNull(selection.until) + 1)
            assertEquals(hours, Duration.between(from, untilExclusive).toHours())
            assertEquals(java.time.DayOfWeek.MONDAY, from.atZone(zone).dayOfWeek)
            assertEquals(java.time.DayOfWeek.MONDAY, untilExclusive.atZone(zone).dayOfWeek)
            assertEquals(java.time.LocalTime.MIDNIGHT, from.atZone(zone).toLocalTime())
            assertEquals(java.time.LocalTime.MIDNIGHT, untilExclusive.atZone(zone).toLocalTime())
        }
    }
}
