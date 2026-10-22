package com.programmesport.adaptive

import com.programmesport.*
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import kotlinx.serialization.encodeToString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Raccord du binding : le budget des réglages borne la proposition, sans deuxième écran ni activité. */
class WeeklyBudgetsBindingTest {
    private val pack = ContentPack.load()
    private val paris = ZoneId.of("Europe/Paris")

    private fun at(date: String, time: String) =
        ZonedDateTime.of(LocalDate.parse(date), LocalTime.parse(time), paris).toInstant().toEpochMilli()

    private fun goal(now: Long) =
        Goal("run", "run", "run", "run_5k_seconds", null, "s", 1.0, now + 60L * 86_400_000, GoalStatus.ACTIVE, now, now)

    private fun club() = SportEngagement(
        "club", "SYNTHETIC", "swim", SportEngagement.Recurrence.RECURRENT,
        dayIso = 1, startMinute = 8 * 60, minutes = 45, zoneId = paris.id,
    )

    private fun settings(minutes: Map<Int, Int>?, windows: List<String> = listOf("15:00", "23:00")) =
        Settings(easyPace = 390, coachMaxMinutes = 45, windows = windows, timeZoneId = paris.id, weeklyMinutes = minutes)

    private fun snapshot(now: Long, minutes: Map<Int, Int>?, windows: List<String> = listOf("15:00", "23:00"),
        withClub: Boolean = true): SportJournalSnapshot {
        val g = goal(now)
        val prefs = settings(minutes, windows)
        val entries = mutableListOf(
            Entry("goal", g.id, "goal", now, now, "UTC", Codec.json.encodeToString(g)),
            Entry("prefs", "preferences", "settings", now, now, "UTC", Codec.json.encodeToString(prefs)),
        )
        if (withClub) {
            val c = club()
            entries += Entry("club", c.id, "sport_engagement", now, now, "UTC", Codec.json.encodeToString(c))
        }
        return SportJournalSnapshot.fromCurrent(pack, entries)
    }

    private fun local(ms: Long) = Instant.ofEpochMilli(ms).atZone(paris).let { "%s %02d:%02d".format(it.toLocalDate(), it.hour, it.minute) }

    private fun proposalsOf(now: Long, minutes: Map<Int, Int>?, windows: List<String> = listOf("15:00", "23:00"), withClub: Boolean = true) =
        SportPlanningBinding.input(pack, snapshot(now, minutes, windows, withClub), now, paris.id).second

    @Test fun bindingCapsTheProposalAndTheFallbackPathDoesToo() {
        val tue = at("2026-11-17", "08:00")
        for (withClub in listOf(true, false)) {
            val moved = proposalsOf(tue, mapOf(2 to 20, 3 to 60), withClub = withClub)
            val run = moved.proposals.single()
            assertEquals("2026-11-18 15:00", local(run.slot.startAt))
            assertEquals(60, SportPlanningBinding.facts(moved).proposals.single().declaredDayBudgetMinutes)
            assertTrue(run.proposal.plan!!.estimatedMinutes <= 60)
            assertNull(run.dayPreference)
            val saved = snapshot(tue, mapOf(2 to 20, 3 to 60), withClub = withClub)
            assertTrue(saved.input.activities.isEmpty())
            assertTrue(saved.engagements.all { it.exceptions.isEmpty() })
        }
        val impossible = proposalsOf(tue, (1..7).associateWith { 20 })
        assertTrue(impossible.proposals.isEmpty())
        assertTrue(impossible.discarded.any { it.contains("budgets déclarés") })
        val cleared = WeeklyBudgets.clearAll(settings(mapOf(2 to 20, 3 to 60))).settings.weeklyMinutes
        assertEquals(
            proposalsOf(tue, null).proposals.map { it.slot to it.reason },
            proposalsOf(tue, cleared).proposals.map { it.slot to it.reason },
        )
        val dropped = WeeklyBudgets.clearDay(settings(mapOf(2 to 20, 3 to 20, 4 to 60)), 4).settings.weeklyMinutes
        val after = proposalsOf(tue, dropped)
        assertEquals("2026-11-19 15:00", local(after.proposals.single().slot.startAt))
        assertNull(after.proposals.single().declaredDayBudgetMinutes)
    }

    @Test fun bindingUsesTheCivilDayNearMidnightOnBothDstTransitions() {
        val windows = listOf("00:30", "02:00")
        for (date in listOf("2026-10-25", "2027-03-28")) {
            val now = at(date, "00:05")
            val plan = proposalsOf(now, mapOf(6 to 20, 7 to 60), windows)
            val run = plan.proposals.single()
            assertEquals("$date 00:30", local(run.slot.startAt))
            assertEquals(7, Instant.ofEpochMilli(run.slot.startAt).atZone(paris).dayOfWeek.value)
            assertEquals(6, Instant.ofEpochMilli(run.slot.startAt).atZone(ZoneOffset.UTC).dayOfWeek.value)
            assertEquals(60, run.declaredDayBudgetMinutes)
            assertTrue(run.proposal.plan!!.estimatedMinutes <= 60)
            val saved = snapshot(now, mapOf(6 to 20, 7 to 60), windows)
            assertTrue(saved.input.activities.isEmpty())
            saved.engagements.forEach { assertTrue(it.exceptions.isEmpty()) }
        }
    }
}
