package com.programmesport

import java.time.Instant
import org.junit.Assert.*
import org.junit.Test

/** Intended doses constrain the calendar; only completed outings establish progression evidence. */
class LoadedWalkIntentTransitionsTest {
    private val monday = LoadedCarryFixture(Instant.parse("2026-11-16T12:00:00Z").toEpochMilli())

    @Test fun aPlannedLoadOnlyChangeDoesNotInventADurationChange() {
        val f = monday
        val prior = f.walk("SYNTHETIC-prior", kg = 5.0, at = f.now - 5 * f.day)
        val planned = f.walk("SYNTHETIC-friday", kg = 7.0, at = f.now + 4 * f.day, state = ActivityState.PLANNED)
        val report = LoadedWalkPrograms.build(f.pack, f.journal(listOf(prior, planned)), f.now, f.now,
            LoadedWalkRequest(7.0, LoadedTerrain.FLAT, CarryChange.LOAD, heat = f.heat()))
        assertNotNull("Equal prescribed and observed durations must not become 3600→null: ${report.blockers}", report.plan)
        assertEquals(3600L, report.dose!!.totalSeconds)
        assertEquals(7.0, report.dose!!.carriedKg, 0.0)
        assertTrue(report.sources.any { it.id == planned.id && it.revision == "revision-activity-${planned.id}" && it.at == f.now })
        assertFalse(report.writes)
    }

    @Test fun aDurationChangeBetweenTwoIntentionsReservesTheActualWeeklyAxis() {
        val f = LoadedCarryFixture(Instant.parse("2026-11-20T12:00:00Z").toEpochMilli())
        val prior = f.walk("SYNTHETIC-demonstrated", kg = 5.0, at = f.now - 16 * f.day)
        val previous = f.walk("SYNTHETIC-intended-previous-week", kg = 5.0, at = f.now - 8 * f.day, state = ActivityState.PLANNED)
        val current = f.walk("SYNTHETIC-intended-monday", seconds = 4320, kg = 5.0, at = f.now - 4 * f.day, state = ActivityState.PROPOSED)
        val report = LoadedWalkPrograms.build(f.pack, f.journal(listOf(prior, previous, current)), f.now, f.now,
            LoadedWalkRequest(7.0, LoadedTerrain.FLAT, CarryChange.LOAD, heat = f.heat()))
        assertNull("The planned 60→72 min change must not disappear as null→null", report.plan)
        assertTrue(report.sources.any { it.id == current.id && it.revision == "revision-activity-${current.id}" })
        assertFalse(report.writes)
    }

    @Test fun theFirstLoadedCandidateIsInsertedBeforeTheAlreadyIntendedOuting() {
        val f = monday
        val prior = f.walk("SYNTHETIC-unloaded", at = f.now - 5 * f.day)
        val future = f.walk("SYNTHETIC-first-intention", seconds = 4320, kg = 7.0, at = f.now + 4 * f.day, state = ActivityState.PLANNED)
        val report = LoadedWalkPrograms.build(f.pack, f.journal(listOf(prior, future)), f.now, f.now,
            LoadedWalkRequest(5.0, LoadedTerrain.FLAT, CarryChange.INITIAL, heat = f.heat()))
        assertNull("5 kg/60 min→7 kg/72 min would change both variables in the candidate week", report.plan)
        assertTrue(report.sources.any { it.id == future.id })
        assertFalse(report.writes)
    }

    @Test fun anUnknownIntendedDurationCannotBeTreatedAsAnUnchangedDose() {
        val f = monday
        val prior = f.walk("SYNTHETIC-prior", kg = 5.0, at = f.now - 5 * f.day)
        val unknown = f.walk("SYNTHETIC-unknown-intent", kg = 5.0, at = f.now + 4 * f.day, state = ActivityState.PLANNED).copy(duration = null)
        val report = LoadedWalkPrograms.build(f.pack, f.journal(listOf(prior, unknown)), f.now, f.now,
            LoadedWalkRequest(5.0, LoadedTerrain.FLAT, CarryChange.MAINTAIN, heat = f.heat()))
        assertNull("An unknown intended duration cannot prove a compatible calendar", report.plan)
        assertTrue(report.sources.any { it.id == unknown.id })
        assertFalse(report.writes)
    }
}
