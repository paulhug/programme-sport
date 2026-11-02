package com.programmesport.adaptive

import com.programmesport.*
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class AmbitionPathFeedClockTest {
    private val now = 1_800_000_000_000L
    private fun pain(id: String, start: Long, until: Long?, status: String = "active") =
        Pain(id, "knee", "left", 3, start, "SYNTHETIC · déclaré", setOf("no_run"), status = status, until = until)

    @Test fun missingOrObsoleteTimezoneUsesTheSameDeviceZoneAsTheFil() {
        val phone = ZoneId.of("America/Los_Angeles")
        assertEquals(phone, AmbitionPathFeedClock.presentationZone(Settings(), phone))
        assertEquals(phone, AmbitionPathFeedClock.presentationZone(Settings(timeZoneId = "old/invalid-zone"), phone))
        assertEquals(ZoneId.of("Europe/Paris"), AmbitionPathFeedClock.presentationZone(Settings(timeZoneId = "Europe/Paris"), phone))
    }

    @Test fun nearestGateBoundaryIsReadAgainWithoutTreatingTimeAsAResolvedPain() {
        val first = pain("first", now - 100, now + 100)
        val second = pain("second", now - 100, now + 200)
        assertEquals(now + 100, AmbitionPathFeedClock.nextDeadline(listOf(second, first), now))
        assertEquals(now + 200, AmbitionPathFeedClock.nextDeadline(listOf(second, first), now + 100))
        assertNull(AmbitionPathFeedClock.nextDeadline(listOf(second, first), now + 200))
        assertEquals("active", first.status)
    }

    @Test fun resolvedExpiredAndEmptyWindowsDoNotSchedulePolling() {
        assertNull(AmbitionPathFeedClock.nextDeadline(listOf(pain("resolved", now - 100, now + 100, "resolved"),
            pain("expired", now - 100, now), pain("no-boundary", now - 100, null), pain("empty", now + 100, now + 50)), now))
        assertEquals(now + 100, AmbitionPathFeedClock.nextDeadline(listOf(pain("future", now + 100, now + 200)), now))
    }
}
