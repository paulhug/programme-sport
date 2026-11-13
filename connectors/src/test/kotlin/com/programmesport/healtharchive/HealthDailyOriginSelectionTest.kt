package com.programmesport.healtharchive

import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class HealthDailyOriginSelectionTest {
    private val first = LocalDate.of(2026, 10, 24)
    private val samsung = HealthDailyOriginSelection.SAMSUNG
    private val wear = HealthDailyOriginSelection.SAMSUNG_WEAR
    private val garmin = HealthDailyOriginSelection.GARMIN
    private val phone = "synthetic.phone"

    @Test fun samsungAndWearHavePriorityPerDayWithoutAddingTheirTotals() = runBlocking {
        val next = first.plusDays(1)
        val values = mapOf(samsung to mapOf(first to 3000.0), wear to mapOf(first to 3100.0, next to 4200.0),
            garmin to mapOf(first to 5000.0, next to 6000.0), phone to mapOf(first to 7000.0, next to 8000.0))
        val selected = HealthDailyOriginSelection.read(first, first.plusDays(2), values.keys, {}) { values[it].orEmpty() }
        assertEquals(PreferredDailyValue(3000.0, samsung), selected[first])
        assertEquals(PreferredDailyValue(4200.0, wear), selected[next])
    }

    @Test fun withoutSamsungGarminReplacesThePhoneInsteadOfAddingAComplement() = runBlocking {
        val values = mapOf(garmin to mapOf(first to 5000.0), phone to mapOf(first to 7000.0))
        val selected = HealthDailyOriginSelection.read(first, first.plusDays(1), values.keys, {}) { values[it].orEmpty() }
        assertEquals(PreferredDailyValue(5000.0, garmin), selected[first])
    }

    @Test fun aRecordedZeroWinsButMissingDaysRemainUnknownAcrossTheTwentyFiveHourDay() = runBlocking {
        val days = (0L..2L).map { first.plusDays(it) }
        val values = mapOf(samsung to mapOf(first to 0.0), phone to mapOf(first to 7000.0, days[1] to 8000.0))
        val selected = HealthDailyOriginSelection.read(first, first.plusDays(3), values.keys, {}) { values[it].orEmpty() }
        assertEquals(days, selected.keys.toList())
        assertEquals(PreferredDailyValue(0.0, samsung), selected[first])
        assertEquals(PreferredDailyValue(8000.0, phone), selected[days[1]])
        assertEquals(PreferredDailyValue(null, null), selected[days[2]])
    }

    @Test fun revocationOrZoneChangeDuringAProviderCallCannotReturnAPartialSelection() = runBlocking {
        var current = true
        var reads = 0
        try {
            HealthDailyOriginSelection.read(first, first.plusDays(1), setOf(samsung, phone),
                { check(current) { "SYNTHETIC_RETIRED_READ" } }) {
                reads++; current = false; mapOf(first to 3000.0)
            }
            fail("Retired read must not return facts or diagnostic origins")
        } catch (_: IllegalStateException) { }
        assertEquals(1, reads)
    }

    @Test fun aFailedPreferredProducerDoesNotSilentlyPromoteAnUnverifiedFallback() = runBlocking {
        val calls = mutableListOf<String>()
        try {
            HealthDailyOriginSelection.read(first, first.plusDays(1), setOf(samsung, phone), {}) { origin ->
                calls += origin
                if (origin == samsung) error("SYNTHETIC_PROVIDER_FAILURE")
                mapOf(first to 7000.0)
            }
            fail("A source failure is not evidence that its day is absent")
        } catch (_: IllegalStateException) { }
        assertEquals(listOf(samsung), calls)
    }
}
