package com.programmesport.adaptive

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class BenchmarkHealthLabelsTest {
    private val paris = ZoneId.of("Europe/Paris")
    private val today = LocalDate.of(2026, 11, 5)

    @Test fun todaysLocalIntervalOmitsSecondsOffsetAndDate() {
        assertEquals("Test de 14 h 02 à 14 h 14", BenchmarkHealthLabels.interval(
            Instant.parse("2026-11-05T13:02:07Z"), Instant.parse("2026-11-05T13:14:07Z"), paris, today))
    }
    @Test fun yesterdayKeepsItsDateWithoutChangingTheWindow() {
        assertEquals("Test du 4 nov. 2026 de 14 h 02 à 14 h 14", BenchmarkHealthLabels.interval(
            Instant.parse("2026-11-04T13:02:07Z"), Instant.parse("2026-11-04T13:14:07Z"), paris, today))
    }
    @Test fun midnightUsesTheLocalDayAndNamesOnlyTheNonTodayBoundary() {
        assertEquals("Test de 23 h 56 le 4 nov. 2026 à 00 h 08", BenchmarkHealthLabels.interval(
            Instant.parse("2026-11-04T22:56:00Z"), Instant.parse("2026-11-04T23:08:00Z"), paris, today))
    }
    @Test fun absentHeartRateHasNoLabelAndPresentHeartRateIsSpelledOut() {
        assertNull(BenchmarkHealthLabels.heartRate(null))
        assertEquals("Fréquence cardiaque moyenne : 143 bpm", BenchmarkHealthLabels.heartRate(143))
    }
    @Test fun onlyAnActuallyDeclaredWatchAddsTheWatchMention() {
        assertEquals("Source : Samsung Health", BenchmarkHealthLabels.source("Samsung Health", false))
        assertEquals("Source : Samsung Health · montre déclarée par la source", BenchmarkHealthLabels.source("Samsung Health", true))
    }
}
