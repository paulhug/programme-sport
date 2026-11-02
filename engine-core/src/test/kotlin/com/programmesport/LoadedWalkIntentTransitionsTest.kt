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
    @Test fun theCandidateCannotCreateATwoAxisTransitionIntoTheFollowingWeek() {
        val f = LoadedCarryFixture(Instant.parse("2026-11-22T12:00:00Z").toEpochMilli())
        val prior = f.walk("SYNTHETIC-tuesday", kg = 5.0, at = f.now - 5 * f.day)
        val next = f.walk("SYNTHETIC-next-thursday", kg = 7.0, at = f.now + 4 * f.day, state = ActivityState.PLANNED)
        val report = LoadedWalkPrograms.build(f.pack, f.journal(listOf(prior, next)), f.now, f.now,
            LoadedWalkRequest(5.0, LoadedTerrain.FLAT, CarryChange.DURATION, 4320, f.heat()))
        assertNull("The next week would begin by changing both 5→7 kg and 72→60 min", report.plan)
        assertTrue(report.sources.any { it.id == next.id })
        assertFalse(report.writes)
    }

    @Test fun differentWeeksMayChooseDifferentAxesWithoutUsingIntentionsAsDemonstratedProgression() {
        val f = LoadedCarryFixture(Instant.parse("2026-11-22T12:00:00Z").toEpochMilli())
        val prior = f.walk("SYNTHETIC-tuesday", kg = 5.0, at = f.now - 5 * f.day)
        val next = f.walk("SYNTHETIC-next-thursday", seconds = 4320, kg = 7.0, at = f.now + 4 * f.day, state = ActivityState.PROPOSED)
        val report = LoadedWalkPrograms.build(f.pack, f.journal(listOf(prior, next)), f.now, f.now,
            LoadedWalkRequest(5.0, LoadedTerrain.FLAT, CarryChange.DURATION, 4320, f.heat()))
        assertNotNull("This week changes duration; next week changes only weight: ${report.blockers}", report.plan)
        assertEquals(4320L, report.dose!!.totalSeconds)
        assertEquals(5.0, report.dose!!.carriedKg, 0.0)
        assertFalse(report.writes)
    }

    @Test fun calendarTransitionsUseTheProducedDoseRatherThanTheRequestedRoundingBound() {
        val f = LoadedCarryFixture(Instant.parse("2026-11-22T12:00:00Z").toEpochMilli())
        val prior = f.walk("SYNTHETIC-tuesday", seconds = 3601, kg = 5.0, at = f.now - 5 * f.day)
        val request = LoadedWalkRequest(5.0, LoadedTerrain.FLAT, CarryChange.DURATION, 4321, f.heat())
        val alone = LoadedWalkPrograms.build(f.pack, f.journal(listOf(prior)), f.now, f.now, request)
        assertNotNull(alone.blockers.toString(), alone.plan)
        assertEquals(4320L, alone.dose!!.totalSeconds)
        val next = f.walk("SYNTHETIC-next-thursday", seconds = 4321, kg = 7.0,
            at = f.now + 4 * f.day, state = ActivityState.PLANNED)
        val incompatible = LoadedWalkPrograms.build(f.pack, f.journal(listOf(prior, next)), f.now, f.now, request)
        assertNull("The actual 4320→4321 s change cannot be hidden by comparing the 4321 s request bound", incompatible.plan)
        val compatible = LoadedWalkPrograms.build(f.pack, f.journal(listOf(prior, next.copy(duration = 4320))), f.now, f.now, request)
        assertNotNull(compatible.blockers.toString(), compatible.plan)
        assertEquals(4320L, compatible.dose!!.totalSeconds)
        assertEquals(5.0, compatible.dose!!.carriedKg, 0.0)
        assertTrue(compatible.sources.any { it.id == next.id })
        assertFalse(compatible.writes)
    }

}
