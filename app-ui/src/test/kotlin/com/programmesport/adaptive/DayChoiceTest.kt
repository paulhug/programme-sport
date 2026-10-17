package com.programmesport.adaptive

import com.programmesport.Activity
import com.programmesport.ActivityState
import com.programmesport.Decision
import com.programmesport.Origin
import com.programmesport.Source
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DayChoiceTest {
    private val now = 1_800_000_000_000L

    private fun mark(at: Long, reason: String) = Decision("d-$at", at, null, listOf(reason))

    private fun done(at: Long, state: ActivityState = ActivityState.COMPLETED) = Activity(
        "a-$at", "strength", at, "UTC",
        sources = listOf(Source(Origin.MANUAL, "journal", at = at)),
        state = state,
    )

    @Test fun theLatestMarkOfTheDayWinsAndAnObservedActivityClearsRest() {
        assertFalse(DayChoice.declined(emptyList(), emptyList(), now))
        val rest = mark(now - 3_000, DayChoice.REST_REASON)
        assertTrue(DayChoice.declined(listOf(rest), emptyList(), now))
        val resume = mark(now - 2_000, DayChoice.RESUME_REASON)
        assertFalse(DayChoice.declined(listOf(rest, resume), emptyList(), now))
        val again = mark(now - 1_000, DayChoice.REST_REASON)
        assertTrue(DayChoice.declined(listOf(rest, resume, again), emptyList(), now))
        assertTrue(DayChoice.declined(listOf(again), listOf(done(now - 2_000)), now))
        assertFalse(DayChoice.declined(listOf(again), listOf(done(now - 100)), now))
        assertTrue(DayChoice.declined(listOf(again), listOf(done(now - 100, ActivityState.ABANDONED)), now))
        assertFalse(DayChoice.declined(listOf(mark(now - DayChoice.DAY_MS - 1, DayChoice.REST_REASON)), emptyList(), now))
        assertFalse(DayChoice.declined(listOf(rest.copy(id = "deferred", deferredPlan = "plan-21")), emptyList(), now))
    }
}
