package com.programmesport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/** P2 — sortie structurée [SportPlanner.Plan.contradictions] (absente de la base #31). Données synthétiques. */
class SportPlannerContradictionsStructureTest {
    private val pack = ContentPack.load()
    private val paris = ZoneId.of("Europe/Paris")
    private fun at(d: String, t: String) = ZonedDateTime.of(LocalDate.parse(d), LocalTime.parse(t), paris).toInstant().toEpochMilli()
    private fun midnight(d: String) = LocalDate.parse(d).atStartOfDay(paris).toInstant().toEpochMilli()
    private fun input(n: Long) = Input(emptyList(), listOf(Goal("run", "run", "run", "run_5k_seconds", null, "s", 1.0, n + 5_184_000_000L, GoalStatus.ACTIVE, n, n)),
        emptyList(), pack.equipment.map { it.copy(confirmed = true) },
        Settings(easyPace = 390, coachMaxMinutes = 45, windows = listOf("18:00", "19:00"), timeZoneId = "Europe/Paris"), emptyList(), false, false, emptyList())
    private fun cancel(id: String, o: String) = EngagementException(id, midnight(o), EngagementException.Kind.CANCELLED)
    private fun move(id: String, o: String, t: String, m: Int) = EngagementException(id, midnight(o), EngagementException.Kind.MOVED, movedStartMinute = m, movedDay = midnight(t))
    private fun club(iso: Int, vararg ex: EngagementException) = SportEngagement("club", "Cours synthétique", "strength",
        SportEngagement.Recurrence.RECURRENT, dayIso = iso, startMinute = 18 * 60, minutes = 60, zoneId = "Europe/Paris", exceptions = ex.toList())

    @Test
    fun `cancel plus move - one contradiction with both readings, duplicates grouped, origin and target blocked`() {
        val n = at("2026-11-19", "08:00")
        val p = SportPlanner.plan(pack, input(n), listOf(club(4, cancel("c1", "2026-11-19"), cancel("c2", "2026-11-19"), move("mv", "2026-11-19", "2026-11-20", 18 * 60))), n, 7)
        val c = p.contradictions.single()
        assertEquals(LocalDate.parse("2026-11-19"), c.localDate)
        assertEquals(at("2026-11-19", "18:00"), c.originStartAt)
        assertEquals(listOf(EngagementException.Kind.CANCELLED, EngagementException.Kind.MOVED), c.candidates.map { it.kind })
        assertEquals(listOf("c1", "c2"), c.candidates[0].exceptionIds)
        assertEquals(at("2026-11-20", "18:00"), c.candidates[1].targetStartAt)
        assertNull(c.candidates[1].targetIssue)
        assertEquals(listOf(at("2026-11-19", "18:00") to at("2026-11-19", "19:00"), at("2026-11-20", "18:00") to at("2026-11-20", "19:00")), c.blocked)
        assertTrue(p.discarded.contains(c.reason))
        assertTrue(p.occurrences.none { it.startAt == at("2026-11-19", "18:00") })
        assertTrue(p.occurrences.none { it.engagementId == "club" }) // horizon de 7 j : seul jeudi = le jour contradictoire
    }

    @Test
    fun `out-of-horizon origin - reported once, DST target issue carried`() {
        val n = at("2026-11-19", "00:30")
        val p = SportPlanner.plan(pack, input(n), listOf(club(3, cancel("cx", "2026-11-18"), move("mv", "2026-11-18", "2026-11-19", 18 * 60))), n, 1)
        assertEquals(1, p.contradictions.size)
        val n2 = at("2026-10-24", "08:00")
        val q = SportPlanner.plan(pack, input(n2), listOf(club(6, cancel("cx", "2026-10-24"), move("mv", "2026-10-24", "2026-10-25", 150))), n2, 2)
        val c = q.contradictions.single()
        assertEquals(CivilInstant.Issue.AMBIGUOUS, c.candidates.single { it.kind == EngagementException.Kind.MOVED }.targetIssue)
        assertTrue(c.blocked.contains(Instant.parse("2026-10-25T00:30:00Z").toEpochMilli() to Instant.parse("2026-10-25T02:30:00Z").toEpochMilli()))
        assertTrue(q.unresolved.isEmpty()) // pas de double signalement
    }

    @Test
    fun `no contradiction for single or identical exceptions`() {
        val n = at("2026-11-19", "08:00")
        for (ex in listOf(listOf(cancel("a", "2026-11-19")), listOf(cancel("a", "2026-11-19"), cancel("b", "2026-11-19")),
                listOf(move("a", "2026-11-19", "2026-11-20", 1080), move("b", "2026-11-19", "2026-11-20", 1080)))) {
            assertTrue(SportPlanner.plan(pack, input(n), listOf(club(4, *ex.toTypedArray())), n, 2).contradictions.isEmpty())
        }
    }
}
