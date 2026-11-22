package com.programmesport

import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class DayRestDecisionTest {
    private fun at(text: String) = Instant.parse(text).toEpochMilli()

    @Test fun aRestDecisionDoesNotSurviveTheNextCivilDay() {
        val zone = ZoneId.of("Europe/Paris")
        val rest = DayRestDecision.rest("rest", at("2026-10-24T21:30:00Z"))
        assertTrue(DayRestDecision.declined(listOf(rest), emptyList(), at("2026-10-24T21:59:00Z"), zone))
        assertFalse(DayRestDecision.declined(listOf(rest), emptyList(), at("2026-10-24T22:01:00Z"), zone))
        assertEquals(null, rest.chosen)
        assertFalse(rest.applied)
    }

    @Test fun civilDayCoversTheLongDstDayWithoutA24HourCutoff() {
        val zone = ZoneId.of("Europe/Paris")
        val rest = DayRestDecision.rest("rest", at("2026-10-24T22:05:00Z"))
        assertTrue(DayRestDecision.declined(listOf(rest), emptyList(), at("2026-10-25T22:30:00Z"), zone))
        assertFalse(DayRestDecision.declined(listOf(rest), emptyList(), at("2026-10-25T23:00:00Z"), zone))
    }

    @Test fun anExplicitResumeWinsAndFutureDecisionsAreNotEvidence() {
        val zone = ZoneId.of("Pacific/Auckland")
        val rest = DayRestDecision.rest("rest", at("2026-11-12T20:00:00Z"))
        val resume = rest.copy(id = "resume", at = at("2026-11-12T21:00:00Z"), reasons = listOf(DayRestDecision.RESUME_REASON))
        val now = at("2026-11-12T22:00:00Z")
        assertFalse(DayRestDecision.declined(listOf(rest, resume), emptyList(), now, zone))
        assertFalse(DayRestDecision.declined(listOf(rest.copy(at = now + 1)), emptyList(), now, zone))
    }
}
