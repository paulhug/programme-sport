package com.programmesport.physiology

import com.programmesport.ActivityState
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Charge sRPE (METHODES.md §1). Chaque cas est construit à la main :
 * charge (UA) = durée (minutes) × effort ressenti (RPE 0–10).
 */
class TrainingLoadTest {
    private val day = LocalDate.of(2026, 11, 7)

    private fun session(
        id: String,
        minutes: Long?,
        rpe: Double?,
        status: ActivityState = ActivityState.COMPLETED,
        day: LocalDate = this.day,
    ) = SessionLogInput(id, day, minutes?.let { it * 60L }, rpe, status)

    @Test
    fun oneHourAtRpeSixIs360Au() {
        // 60 min × 6 = 360 UA, à la main.
        val load = TrainingLoad.sessionLoad(session("s1", 60, 6.0))
        assertEquals(360.0, load.au!!, 1e-9)
        assertTrue(load.counted)
        assertFalse(load.discarded)
        assertEquals(
            "Charge de la séance : 1 h 00 à l'effort 6 → 360 UA (durée × effort ressenti).",
            load.reasons.single(),
        )
    }

    @Test
    fun ninetySecondsAtRpeEightIs12Au() {
        // 90 s = 1,5 min ; 1,5 × 8 = 12 UA. La charge garde la durée exacte.
        val load = TrainingLoad.sessionLoad(SessionLogInput("s2", day, 90L, 8.0))
        assertEquals(12.0, load.au!!, 1e-9)
        // L'affichage arrondit à la minute la plus proche : 1,5 min → « 2 min ».
        assertTrue(load.reasons.single().contains("2 min à l'effort 8 → 12 UA"))
    }

    @Test
    fun missingRpeLeavesLoadUnknown() {
        val load = TrainingLoad.sessionLoad(session("s3", 60, null))
        assertNull(load.au)
        assertTrue(load.counted)
        assertEquals("Charge inconnue : l'effort ressenti n'est pas renseigné.", load.reasons.single())
    }

    @Test
    fun missingDurationLeavesLoadUnknown() {
        val load = TrainingLoad.sessionLoad(SessionLogInput("s4", day, null, 6.0))
        assertNull(load.au)
        assertEquals("Charge inconnue : la durée n'est pas renseignée.", load.reasons.single())
    }

    @Test
    fun outOfBoundsRpeIsDiscardedNeverUsed() {
        val load = TrainingLoad.sessionLoad(session("s5", 60, 12.0))
        assertNull(load.au)
        assertTrue(load.discarded)
        assertEquals("Effort ressenti à 12 sur 10 : valeur impossible, écartée.", load.reasons.single())
    }

    @Test
    fun zeroAndTooLongDurationsAreDiscarded() {
        assertNull(TrainingLoad.sessionLoad(SessionLogInput("s6", day, 0L, 6.0)).au)
        assertTrue(TrainingLoad.sessionLoad(SessionLogInput("s6", day, 0L, 6.0)).discarded)
        val tooLong = TrainingLoad.sessionLoad(SessionLogInput("s7", day, 25L * 3600L, 6.0))
        assertNull(tooLong.au)
        assertTrue(tooLong.discarded)
        assertTrue(tooLong.reasons.single().startsWith("Durée annoncée (25 h 00) : valeur impossible, écartée."))
    }

    @Test
    fun cancelledPlannedAndAbandonedSessionsCarryNoLoad() {
        for (status in listOf(ActivityState.CANCELLED, ActivityState.PLANNED, ActivityState.ABANDONED)) {
            val load = TrainingLoad.sessionLoad(session("s8", 60, 6.0, status))
            assertNull(load.au)
            assertFalse(load.counted)
        }
        // Une séance partiellement réalisée compte : sa durée et son effort déclarés
        // décrivent ce qui a été fait.
        val partial = TrainingLoad.sessionLoad(session("s9", 30, 5.0, ActivityState.PARTIAL))
        assertEquals(150.0, partial.au!!, 1e-9)
    }

    @Test
    fun twoSessionsSameDaySumTheirLoads() {
        // 300 + 240 = 540 UA sur la journée, à la main.
        val days = TrainingLoad.dailyLoads(listOf(session("a", 60, 5.0), session("b", 40, 6.0)))
        assertEquals(1, days.size)
        val d = days.getValue(day)
        assertEquals(540.0, d.au!!, 1e-9)
        assertEquals(2, d.countedSessions)
        assertEquals(0, d.unknownSessions)
    }

    @Test
    fun knownPlusUnknownSessionIsPartialDay() {
        // Une séance connue (300 UA) et une inconnue : le jour vaut 300 UA et porte
        // une séance inconnue — le jour n'est ni un repos ni entièrement connu.
        val days = TrainingLoad.dailyLoads(listOf(session("a", 60, 5.0), session("b", 40, null)))
        val d = days.getValue(day)
        assertEquals(300.0, d.au!!, 1e-9)
        assertEquals(1, d.unknownSessions)
        assertEquals(0, d.discardedSessions)
    }

    @Test
    fun dayWithOnlyUnknownSessionsIsNullNotZero() {
        val days = TrainingLoad.dailyLoads(listOf(session("a", 60, null)))
        val d = days.getValue(day)
        assertNull(d.au)
        assertEquals(1, d.unknownSessions)
    }

    @Test
    fun onlyCountedSessionsOpenADay() {
        // Une séance annulée n'ouvre pas de jour de charge : le jour reste un jour
        // sans séance réalisée (charge 0 pour l'EWMA, jamais « inconnu »).
        val days = TrainingLoad.dailyLoads(listOf(session("a", 60, 6.0, ActivityState.CANCELLED)))
        assertTrue(days.isEmpty())
    }

    @Test
    fun daysAreSortedAcrossMonths() {
        val d1 = LocalDate.of(2026, 10, 30)
        val d2 = LocalDate.of(2026, 11, 2)
        val days = TrainingLoad.dailyLoads(listOf(session("a", 60, 6.0, day = d2), session("b", 60, 6.0, day = d1)))
        assertEquals(listOf(d1, d2), days.keys.toList())
    }
}
