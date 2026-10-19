package com.programmesport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * P2 — données STRUCTURÉES de préférence ([SportPlanner.ProposedSession.dayPreference]),
 * seuils documentés, explication honnête, non-persistance. DONNÉES SYNTHÉTIQUES.
 */
class SportPlannerPreferredDaysEvidenceTest {
    private val pack = ContentPack.load()
    private val paris = ZoneId.of("Europe/Paris")
    private val day = 86_400_000L
    private val now = at("2026-11-15", "08:00") // dimanche

    private fun at(date: String, time: String, zone: ZoneId = paris): Long =
        ZonedDateTime.of(LocalDate.parse(date), LocalTime.parse(time), zone).toInstant().toEpochMilli()

    private fun goal(quality: String = "run", n: Long = now) =
        Goal("run", "run", quality, "run_5k_seconds", null, "s", 1.0, n + 60 * day, GoalStatus.ACTIVE, n, n)

    private fun input(activities: List<Activity>, goals: List<Goal> = listOf(goal()), windows: List<String> = listOf("15:00", "23:00")) = Input(
        activities, goals, emptyList(), pack.equipment.map { it.copy(confirmed = true) },
        Settings(easyPace = 390, coachMaxMinutes = 45, windows = windows, timeZoneId = "Europe/Paris"),
        emptyList(), false, false, emptyList(),
    )

    private fun run(id: String, atMs: Long) = Activity(
        id = "synthetic-$id", sport = "run", at = atMs, zone = "Europe/Paris", duration = 1800, distanceM = 5000.0,
        sources = listOf(Source(Origin.MEASURED, "synthetic-fixture", "synthetic-$id", atMs)),
    )

    /** n dates du jour donné, en remontant depuis lastOnOrBefore. */
    private fun dates(dow: DayOfWeek, n: Int, lastOnOrBefore: String = "2026-11-14"): List<LocalDate> {
        var d = LocalDate.parse(lastOnOrBefore)
        while (d.dayOfWeek != dow) d = d.minusDays(1)
        return (0 until n).map { d.minusWeeks(it.toLong()) }.reversed()
    }

    private fun runs(tag: String, ds: List<LocalDate>, time: String = "18:00") =
        ds.mapIndexed { k, d -> run("$tag-$k", ZonedDateTime.of(d, LocalTime.parse(time), paris).toInstant().toEpochMilli()) }

    private fun proposal(i: Input, n: Long = now) = SportPlanner.plan(pack, i, emptyList(), n, 7).proposals.single()

    @Test
    fun `applied preference exposes exactly the facts used`() {
        val acts = runs("tue", dates(DayOfWeek.TUESDAY, 6)) + runs("thu", dates(DayOfWeek.THURSDAY, 6))
        val p = proposal(input(acts))
        val pref = assertNotNull(p.dayPreference).let { p.dayPreference!! }
        assertEquals("run", pref.goalId)
        assertEquals(listOf(2, 4), pref.weekdays)
        assertEquals(mapOf(2 to 6, 4 to 6), pref.sessionsByWeekday)
        assertEquals(12, pref.relevantSessions)
        assertEquals(42, pref.windowDays)
        assertEquals(now, pref.windowEnd)
        assertEquals(now - 42 * day, pref.windowStart)
        assertEquals(acts.map { it.id }.sorted(), pref.evidenceActivityIds)
        assertEquals(listOf(LocalDate.parse("2026-11-17"), LocalDate.parse("2026-11-19")), pref.dates)
        assertTrue(p.reason, p.reason.contains("6 séances pertinentes réalisées le mardi sur les 42 derniers jours"))
    }

    @Test
    fun `no history means no preference data and no history wording`() {
        val p = proposal(input(emptyList()))
        assertNull(p.dayPreference)
        assertTrue(p.reason, p.reason.endsWith("créneau libre en dehors de vos engagements."))
    }

    @Test
    fun `preferred day unavailable falls back with null preference data`() {
        val acts = runs("tue", dates(DayOfWeek.TUESDAY, 6))
        val club = SportEngagement("club", "Club", "strength", SportEngagement.Recurrence.RECURRENT, dayIso = 2,
            startMinute = 15 * 60, minutes = 8 * 60, zoneId = "Europe/Paris")
        val p = SportPlanner.plan(pack, input(acts), listOf(club), now, 7).proposals.single()
        assertNull(p.dayPreference)
        assertEquals(LocalDate.parse("2026-11-15"), Instant.ofEpochMilli(p.slot.startAt).atZone(paris).toLocalDate())
        assertFalse(p.reason.contains("historique"))
    }

    @Test
    fun `thresholds - fewer than four sessions never qualifies`() {
        assertNull(proposal(input(runs("tue", dates(DayOfWeek.TUESDAY, 3)))).dayPreference)
    }

    @Test
    fun `thresholds - three tuesdays out of four sessions qualify`() {
        val acts = runs("tue", dates(DayOfWeek.TUESDAY, 3)) + runs("fri", dates(DayOfWeek.FRIDAY, 1))
        val pref = proposal(input(acts)).dayPreference
        assertEquals(listOf(2), pref?.weekdays)
    }

    @Test
    fun `thresholds - a weekday below one third of sessions does not qualify`() {
        // 3 mardis sur 10 séances (< 1/3) ; 7 autres réparties sur des jours sans répétition suffisante.
        val others = listOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY, DayOfWeek.SATURDAY).flatMap { dates(it, 2).take(2) }.take(7)
            .mapIndexed { k, d -> run("o-$k", ZonedDateTime.of(d, LocalTime.parse("07:00"), paris).toInstant().toEpochMilli()) }
        assertEquals(7, others.size)
        assertNull(proposal(input(runs("tue", dates(DayOfWeek.TUESDAY, 3)) + others)).dayPreference)
        // 3 mardis sur 9 séances (= 1/3) : qualifie.
        assertEquals(listOf(2), proposal(input(runs("tue", dates(DayOfWeek.TUESDAY, 3)) + others.take(6))).dayPreference?.weekdays)
    }

    @Test
    fun `thresholds - a weekday without a session in the last 21 days does not qualify`() {
        // 4 mardis, le dernier le 20/10 (26 jours) ; 2 jeudis récents (12/11, 05/11) : aucun jour ne qualifie.
        val acts = runs("tue", dates(DayOfWeek.TUESDAY, 4, "2026-10-20")) + runs("thu", dates(DayOfWeek.THURSDAY, 2))
        assertNull(proposal(input(acts)).dayPreference)
    }

    @Test
    fun `two sessions on the same civil day count once`() {
        // 3 mardis dont chacun porte 2 séances : 3 dates distinctes < 4 → aucune préférence.
        val ds = dates(DayOfWeek.TUESDAY, 3)
        val acts = runs("am", ds, "07:00") + runs("pm", ds, "19:00")
        assertNull(proposal(input(acts)).dayPreference)
    }

    @Test
    fun `coach refusal stays a refusal - history never creates a proposal`() {
        // Objectif « aerobic » : le moteur ne choisit pas de discipline → aucune proposition, même avec historique.
        val acts = runs("tue", dates(DayOfWeek.TUESDAY, 6))
        val pl = SportPlanner.plan(pack, input(acts, goals = listOf(goal("aerobic"))), emptyList(), now, 7)
        assertTrue(pl.proposals.isEmpty())
        assertTrue(pl.discarded.any { it.contains("aucune proposition inventée") })
    }

    @Test
    fun `ambiguous hours are never chosen on a preferred transition day`() {
        val n = at("2026-10-25", "00:15")
        val acts = runs("sun", dates(DayOfWeek.SUNDAY, 6, "2026-10-18"), "10:00")
        val p = SportPlanner.plan(pack, input(acts, goals = listOf(goal(n = n)), windows = listOf("01:00", "04:00")), emptyList(), n, 1).proposals.single()
        assertNotNull(p.dayPreference)
        assertFalse(p.slot.startMinute in 120..179)
        assertEquals(CivilInstant.Resolution.Exact(p.slot.startAt), CivilInstant.resolve(LocalDate.parse("2026-10-25"), p.slot.startMinute, paris))
    }

    @Test
    fun `preference is computed not persisted and is deterministic`() {
        val acts = runs("tue", dates(DayOfWeek.TUESDAY, 6))
        val i = input(acts)
        val snapshot = i.copy()
        val a = proposal(i)
        val b = proposal(i)
        assertEquals(snapshot, i)
        assertEquals(a.dayPreference, b.dayPreference)
        assertEquals(a.slot, b.slot)
        assertTrue(i.sessions.isEmpty() && i.decisions.isEmpty())
    }
}
