package com.programmesport.adaptive

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class HealthRecentRefreshTriggerTest {
    private val key = HealthRecentRefreshTrigger.Key("Europe/Paris", LocalDate.of(2026, 10, 25), "SYNTHETIC-generation", "SYNTHETIC-selection")

    @Test fun aNewZoneNeverInheritsThePreviousZonesRecentSuccessThrottle() {
        val trigger = HealthRecentRefreshTrigger()
        assertTrue(trigger.needed(key, 1000, false))
        trigger.completed(key, 1000)
        assertFalse(trigger.needed(key, 2000, false))
        assertTrue(trigger.needed(key.copy(zone = "Pacific/Honolulu"), 2000, false))
        assertTrue(trigger.needed(key.copy(day = key.day.plusDays(1)), 2000, false))
    }

    @Test fun newSelectionAndGenerationRequireTheirOwnReadAndExplicitRefreshRemainsAvailable() {
        val trigger = HealthRecentRefreshTrigger().apply { completed(key, 1000) }
        assertTrue(trigger.needed(key.copy(selection = "SYNTHETIC-other"), 2000, false))
        assertTrue(trigger.needed(key.copy(generation = "SYNTHETIC-new"), 2000, false))
        assertTrue(trigger.needed(key, 2000, true))
        assertFalse(trigger.needed(key, 2000, false))
    }

    @Test fun clockCorrectionsAndOrdinaryExpiryDoNotFreezeTheCache() {
        val trigger = HealthRecentRefreshTrigger().apply { completed(key, 1000) }
        assertTrue(trigger.needed(key, 999, false))
        assertTrue(trigger.needed(key, 1000 + 15 * 60_000L, false))
        assertFalse(trigger.needed(key, 1000 + 15 * 60_000L - 1, false))
    }
}
