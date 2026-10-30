package com.programmesport.experience.health

import java.math.BigDecimal
import org.junit.Assert.*
import org.junit.Test

/** Regression exposed by the native P5 fixture: a 15-minute sleep yields negative padded ticks. */
class HealthAxesDurationTest {
    @Test fun zeroAndShortSleepAxesNeverFormatANegativeDuration() {
        for (seconds in listOf(0, 1, 60, 900, 1800, 28800)) {
            val value = BigDecimal(seconds)
            val axis = HealthAxes.valueAxis(value, value, "s", HealthCatalog.spec("sleep_duration"))
            assertTrue(axis.low >= BigDecimal.ZERO)
            assertTrue(axis.low <= value && axis.high >= value)
            assertTrue(axis.high > axis.low)
            assertTrue(axis.ticks.isNotEmpty())
            assertTrue(axis.ticks.all { it.position in 0f..1f && !it.labelFr.startsWith("-") })
        }
    }

    @Test fun signedMeasurementsRetainTheirNegativeAxis() {
        val axis = HealthAxes.valueAxis(BigDecimal("-5"), BigDecimal("-5"), "degC", HealthCatalog.spec("skin_temperature"))
        assertTrue(axis.low < BigDecimal("-5"))
        assertTrue(axis.high > BigDecimal("-5"))
        assertTrue(axis.ticks.any { it.labelFr.startsWith("-") })
    }
}
