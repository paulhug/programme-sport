package com.programmesport

import org.junit.Assert.*
import org.junit.Test

class ActivityFormCorrectionTest {
    private val source = Source(Origin.MEASURED, "SYNTHETIC GPS", "outdoor:fixture", 1000)
    private val old = Activity("fixture", "run", 1_000_123, "Europe/Paris", duration = 3601, distanceM = 8432.7,
        activeDuration = 2101, effortContinuity = EffortContinuity.PAUSES_DECLARED,
        sources = listOf(source), fieldSources = mapOf("duration" to source, "distanceM" to source, "activeDuration" to source))
    private val manual = Source(Origin.MANUAL, "correction manuelle", at = 2000)
    private fun proposed() = old.copy(duration = 3600, distanceM = 8430.0, at = 1_000_000, zone = "UTC",
        activeDuration = null, effortContinuity = EffortContinuity.PAR_DEFAULT, sources = listOf(source, manual))

    @Test fun unchangedFormKeepsAllFactsPrecisionAndProvenance() {
        assertSame(old, ActivityFormCorrection.apply(old, proposed(), emptySet()))
    }
    @Test fun noteCorrectionPreservesActiveDurationContinuityAndUntouchedFacts() {
        val next = ActivityFormCorrection.apply(old, proposed().copy(notes = "SYNTHETIC"), setOf("notes"))
        assertEquals(old.copy(notes = "SYNTHETIC", sources = old.sources + manual,
            fieldSources = old.fieldSources + ("notes" to manual), corrected = true), next)
    }
    @Test fun deliberateDurationCorrectionChangesOnlyItsDeclaredField() {
        val next = ActivityFormCorrection.apply(old, proposed(), setOf("duration"))
        assertEquals(3600L, next.duration)
        assertEquals(old.activeDuration, next.activeDuration)
        assertEquals(old.effortContinuity, next.effortContinuity)
        assertEquals(source, next.fieldSources["activeDuration"])
        assertEquals(manual, next.fieldSources["duration"])
        assertEquals(old.distanceM, next.distanceM)
    }
}
