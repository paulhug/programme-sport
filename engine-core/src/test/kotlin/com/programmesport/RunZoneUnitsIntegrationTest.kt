package com.programmesport

import org.junit.Assert.*
import org.junit.Test

class RunZoneUnitsIntegrationTest {
    @Test fun stageEightIsTwelveKmhAndFiveMinutesPerKmBeforeAnyFractionIsApplied() {
        val ref = requireNotNull(RunTrainingZones.fromShuttle(8, ShuttleBenchmark.count(8), 1))
        assertEquals(12.0, ref.vmaKmh, 0.000001)
        assertEquals(300, ref.vmaSecondsPerKm)
        val vma = requireNotNull(RunTrainingZones.paceWindow(ref, RunTrainingZones.ZoneKind.VMA))
        assertEquals(286, vma.fastestSecondsPerKm)
        assertEquals(326, vma.slowestSecondsPerKm)
    }

    @Test fun anIncompleteStageUsesOnlyThePreviousEntirelyCompletedStage() {
        assertEquals(11.5, RunTrainingZones.fromShuttle(8, 1, 1)!!.vmaKmh, 0.000001)
        assertNull(RunTrainingZones.fromShuttle(1, 1, 1))
        assertNull(RunTrainingZones.fromShuttle(22, 1, 1))
        assertNull(RunTrainingZones.fromShuttle(8, 100, 1))
    }

    @Test fun unqualifiedCooperConversionAndMissingReferenceProduceNoZone() {
        assertNull(RunTrainingZones.fromCooper(2800.0, 1))
        assertTrue(RunTrainingZones.allWindows(null).isEmpty())
    }
}
