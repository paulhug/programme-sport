package com.programmesport

import java.math.BigDecimal
import java.util.Locale
import org.junit.Assert.*
import org.junit.Test

class HumanDurationTest {
    @Test fun humanExamplesAndSportContext() {
        assertEquals("1 h 50 min", HumanDuration.seconds(6600L))
        assertEquals("5 h 30 min", HumanDuration.minutes(330L))
        assertEquals("1 h 35 min", HumanDuration.minutes(95L))
        assertEquals("45 s", HumanDuration.seconds(45L))
        assertEquals("90 s", HumanDuration.seconds(90L, HumanDuration.Precision.SPORT_REST))
        assertEquals("1 min 30 s", HumanDuration.seconds(90L))
        assertEquals("1 h 05 min", HumanDuration.seconds(3900L))
        assertEquals("1 h 05 min 0,123456789 s", HumanDuration.seconds(BigDecimal("3900.123456789"), HumanDuration.Precision.EXACT))
    }
    @Test fun exactLocaleAbsenceAndLargeDurations() {
        assertEquals("1 min 0,123456789 s", HumanDuration.seconds(BigDecimal("60.123456789"), HumanDuration.Precision.EXACT))
        assertEquals("0.25 s", HumanDuration.seconds(BigDecimal("0.25"), HumanDuration.Precision.EXACT, Locale.US))
        assertEquals("2 j 1 h", HumanDuration.seconds(176400L))
        assertEquals("Durée inconnue", HumanDuration.seconds(null as Double?))
        assertTrue(HumanDuration.seconds(Long.MAX_VALUE).contains("j"))
    }
    @Test fun invalidDoesNotBecomeRealZero() {
        for(value in listOf(-1.0, Double.NaN, Double.POSITIVE_INFINITY))
            assertThrows(IllegalArgumentException::class.java) { HumanDuration.seconds(value) }
    }
}
