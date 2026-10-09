package com.programmesport.experience.assistant

import com.programmesport.experience.assistant.AssistantResume.Kind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class AssistantResumeTest {
    private val zone = ZoneId.of("Europe/Paris")
    private val now = ZonedDateTime.of(2027, 1, 14, 9, 0, 0, 0, zone)
    private fun plan(hoursAgo: Double, bottom: Boolean, reading: Boolean = true) =
        AssistantResume.plan(now.minusMinutes((hoursAgo * 60).toLong()).toInstant(), now, bottom, reading)

    @Test
    fun aGlanceAwayKeepsTheExactReadingPosition() {
        assertEquals(Kind.RESTORE_READING, plan(0.2, bottom = false).kind)
        assertEquals(Kind.RESTORE_READING, plan(0.4, bottom = true).kind)
    }

    @Test
    fun sameDayRestoresReadingButKeepsTheBottomWhenTheUserWasThere() {
        assertEquals(Kind.RESTORE_READING, plan(3.0, bottom = false).kind)
        assertEquals(Kind.BOTTOM, plan(3.0, bottom = true).kind)
        assertEquals(Kind.BOTTOM, plan(3.0, bottom = false, reading = false).kind)
    }

    @Test
    fun aNewDayOpensAtTheBottomWithADayMarkerAndAWayBack() {
        val p = plan(26.0, bottom = false)
        assertEquals(Kind.BOTTOM_NEW_DAY, p.kind)
        assertEquals("Jeudi 14 janvier", p.dayMarkerFr)
        assertTrue(p.offerReturnToReading)
        assertEquals("Dernier échange hier", p.gapFr)
        assertTrue(p.contextNoteFr!!.contains("Nous sommes le jeudi 14 janvier"))
        assertTrue(p.contextNoteFr!!.contains("ne les présentez pas comme actuels"))
        assertFalse(plan(26.0, bottom = true).offerReturnToReading)
        assertEquals("Dernier échange il y a 5 jours", plan(24.0 * 5, bottom = true).gapFr)
        assertEquals("Dernier échange le 14 décembre", plan(24.0 * 31, bottom = true).gapFr)
    }

    @Test
    fun midnightAloneDoesNotResetAConversationInProgress() {
        val lateNight = ZonedDateTime.of(2027, 1, 14, 0, 30, 0, 0, zone)
        val p = AssistantResume.plan(lateNight.minusMinutes(50).toInstant(), lateNight, wasAtBottom = false, hadReadingPosition = true)
        assertEquals(Kind.RESTORE_READING, p.kind)
        // Plus de 6 h, même journée : nouvelle ouverture en bas.
        assertEquals(Kind.BOTTOM_NEW_DAY, plan(7.0, bottom = false).kind)
    }

    @Test
    fun noHistoryOrAClockGoingBackwardsOpensAtTheBottom() {
        assertEquals(Kind.BOTTOM, AssistantResume.plan(null, now, false, false).kind)
        val future = AssistantResume.plan(now.plusHours(1).toInstant(), now, false, true)
        assertEquals(Kind.BOTTOM, future.kind)
        assertNull(future.contextNoteFr)
    }
}
