package com.programmesport

import java.time.Instant
import org.junit.Assert.*
import org.junit.Test

/** D38 caps apply to the week, not independently to each four-day-spaced outing. */
class LoadedWalkWeeklyCapReceptionTest {
    private val f = LoadedCarryFixture(Instant.parse("2026-11-22T12:00:00Z").toEpochMilli())

    @Test fun sameWeekLoadIncreasesCannotAccumulateBeyondTwoKilograms() {
        val baseline = f.walk("SYNTHETIC-previous-week", kg = 5.0, at = f.now - 8 * f.day)
        val tuesday = f.walk("SYNTHETIC-tuesday", kg = 7.0, at = f.now - 5 * f.day)
        val journal = f.journal(listOf(baseline, tuesday))
        val report = LoadedWalkPrograms.build(f.pack, journal, f.now, f.now,
            LoadedWalkRequest(9.0, LoadedTerrain.FLAT, CarryChange.LOAD, heat = f.heat()))
        assertNull("5→7→9 kg adds 4 kg within one week despite five days between the last outings: ${report.dose}", report.plan)
        assertFalse(report.writes)
    }

    @Test fun sameWeekDurationIncreasesCannotCompoundBeyondTwentyPercent() {
        val baseline = f.walk("SYNTHETIC-previous-week", seconds = 3600, kg = 5.0, at = f.now - 8 * f.day)
        val tuesday = f.walk("SYNTHETIC-tuesday", seconds = 4320, kg = 5.0, at = f.now - 5 * f.day)
        val journal = f.journal(listOf(baseline, tuesday))
        val report = LoadedWalkPrograms.build(f.pack, journal, f.now, f.now,
            LoadedWalkRequest(5.0, LoadedTerrain.FLAT, CarryChange.DURATION, 5160, f.heat()))
        assertNull("60→72→86 min compounds past the weekly +20% ceiling: ${report.dose}", report.plan)
        assertFalse(report.writes)
    }

    @Test fun theRemainingWeeklyAllowanceAndLoweringAnObservedLoadStayUsable() {
        val baseline = f.walk("SYNTHETIC-previous-week", kg = 5.0, at = f.now - 10 * f.day)
        val tuesday = f.walk("SYNTHETIC-tuesday", kg = 6.0, at = f.now - 5 * f.day)
        fun propose(history: List<Activity>, request: LoadedWalkRequest) =
            LoadedWalkPrograms.build(f.pack, f.journal(history), f.now, f.now, request)
        val load = propose(listOf(baseline, tuesday),
            LoadedWalkRequest(7.0, LoadedTerrain.FLAT, CarryChange.LOAD, heat = f.heat()))
        assertNotNull(load.blockers.toString(), load.plan)
        assertEquals(7.0, load.dose!!.carriedKg, 0.0)
        val duration = propose(listOf(baseline, tuesday.copy(carriedKg = 5.0, duration = 3960)),
            LoadedWalkRequest(5.0, LoadedTerrain.FLAT, CarryChange.DURATION, 4320, f.heat()))
        assertNotNull(duration.blockers.toString(), duration.plan)
        assertEquals(4320L, duration.dose!!.totalSeconds)
        val reduction = propose(listOf(baseline, tuesday.copy(carriedKg = 9.0)),
            LoadedWalkRequest(8.0, LoadedTerrain.FLAT, CarryChange.LOAD, heat = f.heat()))
        assertNotNull(reduction.blockers.toString(), reduction.plan)
        assertEquals(8.0, reduction.dose!!.carriedKg, 0.0)
    }
}
