package com.programmesport

import org.junit.Assert.*
import org.junit.Test

class IntervalTrackPlanTest {
    @Test fun `400 m at 240 seconds per km is one lap in 1 min 36 with 1 min 30 recovery`() {
        val laps = IntervalTrackPlan.laps(listOf(IntervalRep(400, 240, 90)))
        assertEquals(listOf("1. 400 m (1 tour) en 1:36 — récup 1:30"), laps)
    }

    @Test fun `1000 m on a 400 m track is two and a half laps`() {
        val laps = IntervalTrackPlan.laps(listOf(IntervalRep(1000, 240, 90)))
        assertEquals("1. 1000 m (2.5 tours) en 4:00 — récup 1:30", laps.single())
    }

    @Test fun `a second repetition is numbered 2 with whole laps`() {
        val laps = IntervalTrackPlan.laps(listOf(IntervalRep(400, 240, 90), IntervalRep(800, 240, 60)))
        assertEquals(
            listOf(
                "1. 400 m (1 tour) en 1:36 — récup 1:30",
                "2. 800 m (2 tours) en 3:12 — récup 1:00",
            ),
            laps,
        )
    }

    @Test fun `track shorter than 200 m is rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            IntervalTrackPlan.laps(listOf(IntervalRep(400, 240, 90)), trackLengthM = 100)
        }
    }
}
