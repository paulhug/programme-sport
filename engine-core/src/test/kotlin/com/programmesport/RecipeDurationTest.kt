package com.programmesport

import org.junit.Assert.*
import org.junit.Test

/** Display boundaries of an actual timed prescription; the durable dose is never rewritten. */
class RecipeDurationTest {
    @Test fun assistantDigestKeepsSecondsAndHoursExplicitAndThePrescriptionExact() {
        val pack = ContentPack.load()
        for ((seconds, label) in listOf(45 to "45 s", 90 to "1 min 30 s", 3900 to "1 h 05 min")) {
            val step = Step("recipe-timed", "run", Block.MAIN, 1, seconds = seconds, rest = 0,
                instruction = "Fixture", purpose = "Fixture")
            assertTrue(SessionDigest.step(step, pack).contains(label))
            assertTrue(SessionDigest.step(step.copy(sets = 3), pack).contains("3 × $label"))
            assertTrue(step.label().contains(label))
            assertEquals(seconds, step.seconds)
        }
        val rest = Step("recipe-rest", "bench", Block.MAIN, 4, reps = 6, rest = 120,
            instruction = "Fixture", purpose = "Fixture")
        assertTrue(rest.label().contains("repos 2 min"))
        assertEquals(120, rest.rest)
        assertEquals("5:30/km", RunningGoals.paceLabel(330.0))
    }
}
