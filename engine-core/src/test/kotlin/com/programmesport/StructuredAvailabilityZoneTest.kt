package com.programmesport

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/** P2 — overload zoné de [StructuredAvailability.dayOfWeek] ; la fonction UTC historique reste inchangée. */
class StructuredAvailabilityZoneTest {
    private val paris = ZoneId.of("Europe/Paris")
    private fun at(d: String, t: String) = ZonedDateTime.of(LocalDate.parse(d), LocalTime.parse(t), paris).toInstant().toEpochMilli()

    @Test
    fun `zoned weekday follows the civil day while the historic UTC function is unchanged`() {
        val mondayLateUtc = at("2026-11-17", "00:30") // = 16/11 23:30 UTC
        assertEquals(1, StructuredAvailability.dayOfWeek(mondayLateUtc))
        assertEquals(2, StructuredAvailability.dayOfWeek(mondayLateUtc, paris))
        // Changements d'heure : 25/10/2026 02:30 (ambiguë, 1re occurrence) et 28/03/2027 03:00 — dimanche civil.
        assertEquals(7, StructuredAvailability.dayOfWeek(at("2026-10-25", "02:30"), paris))
        assertEquals(7, StructuredAvailability.dayOfWeek(at("2027-03-28", "03:00"), paris))
        assertEquals(6, StructuredAvailability.dayOfWeek(at("2027-03-28", "00:30"))) // UTC : samedi 23:30
    }
}
