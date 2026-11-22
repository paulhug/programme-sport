package com.programmesport.adaptive

import org.junit.Test
import org.junit.Assert.*

class NativeMapD50OpeningTargetTest {
    @Test fun actualProcessDeathUsesTheColdTargetIncludingTheOfflineWitness() {
        assertEquals(NativeOpeningRasterPixels.VISIBLE_DEADLINE_MS,NativeMapOpeningTarget.COLD.deadlineMs)
        assertTrue(NativeMapOpeningTarget.COLD.accepts(998L))
        assertTrue(NativeMapOpeningTarget.COLD.accepts(999L))
        assertFalse(NativeMapOpeningTarget.COLD.accepts(1_000L))
    }
    @Test fun liveApplicationReturnKeepsTheStrictThreeHundredMillisecondBoundary() {
        assertEquals(NativeOpeningRasterPixels.SEEN_ZONE_DEADLINE_MS,NativeMapOpeningTarget.HOT_RETURN.deadlineMs)
        assertTrue(NativeMapOpeningTarget.HOT_RETURN.accepts(299L))
        assertFalse(NativeMapOpeningTarget.HOT_RETURN.accepts(300L))
        assertFalse(NativeMapOpeningTarget.HOT_RETURN.accepts(998L))
    }
    @Test fun missingOrInvalidPixelCallbacksCannotSatisfyEitherOpeningTarget() {
        NativeMapOpeningTarget.entries.forEach {
            assertFalse(it.accepts(null));assertFalse(it.accepts(-1L))
        }
    }
}
