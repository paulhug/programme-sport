package com.programmesport

import java.time.Instant
import org.junit.Assert.*
import org.junit.Test

class HealthAutoScheduleTest {
    private fun ms(value: String) = Instant.parse(value).toEpochMilli()

    @Test
    fun defaultsDoNotConsentAndSettingsAreStrict() {
        val config = HealthAutoConfig()
        config.validate()
        assertFalse(config.enabled)
        assertFalse(config.background)
        assertEquals(listOf("15:00", "23:00"), config.windows)
        for (bad in listOf("24:00", "12:60", "3:30", "15:00:00", "-1:00")) assertThrows(
            IllegalArgumentException::class.java
        ) {
            config.copy(windows = listOf(bad)).validate()
        }
        assertThrows(IllegalArgumentException::class.java) {
            // Les catégories sont toutes cochées par défaut ; activer sans aucune catégorie reste refusé.
            config.copy(enabled = true, categories = emptySet()).validate()
        }
        assertThrows(IllegalArgumentException::class.java) {
            config.copy(windows = listOf("15:00", "15:00")).validate()
        }
        config.copy(windows = emptyList()).validate()
    }

    @Test
    fun nextWindowUsesLocalDateAndDoesNotReplayMissedDays() {
        assertEquals(
            ms("2026-09-16T13:00:00Z"),
            nextHealthWindow("15:00", ms("2026-09-16T12:00:00Z"), "Europe/Paris"),
        )
        assertEquals(
            ms("2026-09-17T13:00:00Z"),
            nextHealthWindow("15:00", ms("2026-09-16T13:00:00Z"), "Europe/Paris"),
        )
        assertEquals(
            ms("2026-10-01T21:00:00Z"),
            nextHealthWindow("23:00", ms("2026-10-01T18:00:00Z"), "Europe/Paris"),
        )
    }

    @Test
    fun dstGapAndOverlapGiveOneOpportunityPerDay() {
        assertEquals(
            ms("2026-03-29T01:30:00Z"),
            nextHealthWindow("02:30", ms("2026-03-28T12:00:00Z"), "Europe/Paris"),
        )
        assertEquals(
            ms("2026-10-25T00:30:00Z"),
            nextHealthWindow("02:30", ms("2026-10-24T12:00:00Z"), "Europe/Paris"),
        )
        assertEquals(
            ms("2026-10-26T01:30:00Z"),
            nextHealthWindow("02:30", ms("2026-10-25T00:45:00Z"), "Europe/Paris"),
        )
    }
}
