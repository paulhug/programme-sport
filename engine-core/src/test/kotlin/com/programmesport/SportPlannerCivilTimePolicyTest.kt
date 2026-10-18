package com.programmesport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Politique explicite des heures civiles (correctif P1) : conversion commune
 * [CivilInstant], heures inexistantes / ambiguës, [SportPlanner.FreeSlot.startAt],
 * et invariant du garde Android (heure affichée = heure déclarée) sur un horizon
 * de 31 jours traversant chaque transition. Données synthétiques.
 */
class SportPlannerCivilTimePolicyTest {
    private val pack = ContentPack.load()
    private val paris = ZoneId.of("Europe/Paris")

    private fun goal(now: Long) =
        Goal("run", "run", "run", "run_5k_seconds", null, "s", 1.0, now + 60 * 86_400_000L, GoalStatus.ACTIVE, now, now)

    private fun input(now: Long, windows: List<String> = listOf("15:00", "23:00")) = Input(
        emptyList(), listOf(goal(now)), emptyList(), pack.equipment.map { it.copy(confirmed = true) },
        Settings(easyPace = 390, coachMaxMinutes = 45, windows = windows, timeZoneId = "Europe/Paris"),
        emptyList(), false, false, emptyList(),
    )

    private fun at(date: String, time: String, zone: ZoneId = paris): Long =
        ZonedDateTime.of(LocalDate.parse(date), LocalTime.parse(time), zone).toInstant().toEpochMilli()

    private fun midnight(date: String, zone: ZoneId = paris) = LocalDate.parse(date).atStartOfDay(zone).toInstant().toEpochMilli()

    private fun weekly(id: String, iso: Int, startMinute: Int, minutes: Int = 60, zone: String = "Europe/Paris", exceptions: List<EngagementException> = emptyList()) =
        SportEngagement(id, id, "strength", SportEngagement.Recurrence.RECURRENT, dayIso = iso,
            startMinute = startMinute, minutes = minutes, zoneId = zone, exceptions = exceptions)

    private fun hm(ms: Long, zone: ZoneId) = Instant.ofEpochMilli(ms).atZone(zone).let { it.hour * 60 + it.minute }

    // — Conversion commune —

    @Test
    fun `civil instant resolves exact ambiguous and nonexistent hours without choosing`() {
        val d1 = LocalDate.parse("2026-10-25")
        val d2 = LocalDate.parse("2027-03-28")
        assertEquals(CivilInstant.Resolution.Exact(Instant.parse("2026-10-25T17:00:00Z").toEpochMilli()), CivilInstant.resolve(d1, 18 * 60, paris))
        assertEquals(CivilInstant.Resolution.Exact(Instant.parse("2027-03-28T16:00:00Z").toEpochMilli()), CivilInstant.resolve(d2, 18 * 60, paris))
        val amb = CivilInstant.resolve(d1, 150, paris) as CivilInstant.Resolution.Ambiguous
        assertEquals(Instant.parse("2026-10-25T00:30:00Z").toEpochMilli(), amb.earlier) // 02:30 CEST
        assertEquals(Instant.parse("2026-10-25T01:30:00Z").toEpochMilli(), amb.later)   // 02:30 CET
        val gap = CivilInstant.resolve(d2, 150, paris) as CivilInstant.Resolution.Nonexistent
        assertEquals(Instant.parse("2027-03-28T01:00:00Z").toEpochMilli(), gap.transitionAt)
        assertEquals(Instant.parse("2027-03-28T00:30:00Z").toEpochMilli(), gap.earliest)
        assertEquals(Instant.parse("2027-03-28T01:30:00Z").toEpochMilli(), gap.latest)
        assertNull(CivilInstant.exactOrNull(d1, 150, paris))
        assertNull(CivilInstant.exactOrNull(d2, 150, paris))
        // Bornes : 02:00 est ambiguë le 25/10 et inexistante le 28/03 ; 03:00 est exacte les deux jours.
        assertTrue(CivilInstant.resolve(d1, 120, paris) is CivilInstant.Resolution.Ambiguous)
        assertTrue(CivilInstant.resolve(d1, 180, paris) is CivilInstant.Resolution.Exact)
        assertTrue(CivilInstant.resolve(d2, 120, paris) is CivilInstant.Resolution.Nonexistent)
        assertTrue(CivilInstant.resolve(d2, 180, paris) is CivilInstant.Resolution.Exact)
        // Jour ordinaire : identique à minuit + minutes (comportement historique).
        val d0 = LocalDate.parse("2026-10-14")
        assertEquals(CivilInstant.Resolution.Exact(d0.atStartOfDay(paris).toInstant().toEpochMilli() + 1110 * 60_000L), CivilInstant.resolve(d0, 1110, paris))
    }

    // — Créneaux : startAt réel —

    @Test
    fun `free slot startAt is the real instant of the displayed hour and feeds the proposal`() {
        for (date in listOf("2026-10-25", "2027-03-28", "2026-10-14")) {
            val now = at(date, "08:00")
            val p = SportPlanner.plan(pack, input(now), emptyList(), now, 1).proposals.single()
            assertEquals(at(date, "15:00"), p.slot.startAt)
            assertEquals(p.slot.startAt, p.proposal.request.at)
        }
    }

    // — Heure ambiguë —

    @Test
    fun `ambiguous class is listed unresolved with both real candidates and blocks its uncertainty`() {
        val now = at("2026-10-25", "00:15")
        val night = weekly("night", 7, 150, 60)
        val plan = SportPlanner.plan(pack, input(now, listOf("01:00", "06:00")), listOf(night), now, 1)
        assertTrue(plan.occurrences.isEmpty())
        val u = plan.unresolved.single()
        assertEquals(CivilInstant.Issue.AMBIGUOUS, u.issue)
        assertEquals(SportPlanner.UnresolvedOccurrence.Subject.ORIGIN, u.subject)
        assertEquals(LocalDate.parse("2026-10-25"), u.localDate)
        assertEquals(150, u.localStartMinute)
        assertEquals(listOf(Instant.parse("2026-10-25T00:30:00Z").toEpochMilli(), Instant.parse("2026-10-25T01:30:00Z").toEpochMilli()), u.candidateStarts)
        assertEquals(Instant.parse("2026-10-25T00:30:00Z").toEpochMilli(), u.blockedFrom)
        assertEquals(Instant.parse("2026-10-25T02:30:00Z").toEpochMilli(), u.blockedUntil)
        // Aucune séance proposée dans l'intervalle d'incertitude ; créneau de 01:00 CEST réduit à 90 min.
        val p = plan.proposals.single()
        assertEquals(60, p.slot.startMinute)
        assertEquals(90, p.slot.minutes)
        val end = p.slot.startAt + p.proposal.plan!!.estimatedMinutes * 60_000L
        assertFalse(p.slot.startAt < u.blockedUntil!! && u.blockedFrom!! < end)
        // Les débuts de créneau ambigus (02:00, 02:30) ne sont pas proposés et c'est dit.
        assertTrue(plan.discarded.toString(), plan.discarded.any { it.contains("2026-10-25") && it.contains("02:00, 02:30") })
    }

    @Test
    fun `cancelled ambiguous class is reported but occupies nothing`() {
        val now = at("2026-10-24", "09:00")
        val night = weekly("night", 7, 150, 60, exceptions = listOf(
            EngagementException("c", midnight("2026-10-25"), EngagementException.Kind.CANCELLED)))
        val u = SportPlanner.plan(pack, input(now), listOf(night), now, 7).unresolved.single()
        assertTrue(u.cancelled)
        assertNull(u.blockedFrom)
        assertNull(u.blockedUntil)
    }

    // — Heure inexistante —

    @Test
    fun `nonexistent class is unresolved with no candidate and no invented start`() {
        val now = at("2027-03-27", "09:00")
        val plan = SportPlanner.plan(pack, input(now), listOf(weekly("night", 7, 150)), now, 7)
        val u = plan.unresolved.single()
        assertEquals(CivilInstant.Issue.NONEXISTENT, u.issue)
        assertTrue(u.candidateStarts.isEmpty())
        assertNull(u.resolvedOriginStartAt)
        assertTrue(u.reason.contains("n'existe pas"))
        // Les autres semaines restent planifiées normalement (aucune autre occurrence le 28/03).
        assertTrue(plan.occurrences.none { Instant.ofEpochMilli(it.startAt).atZone(paris).toLocalDate() == LocalDate.parse("2027-03-28") })
    }

    @Test
    fun `move toward a nonexistent hour is unresolved and keeps the exact origin`() {
        val now = at("2027-03-27", "09:00")
        val sat = weekly("judo", 6, 18 * 60, 60, exceptions = listOf(
            EngagementException("mv", midnight("2027-03-27"), EngagementException.Kind.MOVED,
                movedStartMinute = 150, movedDay = midnight("2027-03-28"))))
        val plan = SportPlanner.plan(pack, input(now), listOf(sat), now, 7)
        assertTrue("aucune occurrence à déplacement inventé", plan.occurrences.none { it.engagementId == "judo" && Instant.ofEpochMilli(it.startAt).atZone(paris).toLocalDate() == LocalDate.parse("2027-03-27") })
        val u = plan.unresolved.single()
        assertEquals(SportPlanner.UnresolvedOccurrence.Subject.MOVE_TARGET, u.subject)
        assertEquals(at("2027-03-27", "18:00"), u.resolvedOriginStartAt)
        assertEquals(LocalDate.parse("2027-03-28"), u.localDate)
        assertTrue(plan.discarded.any { it.contains("le déplacement de judo") })
    }

    @Test
    fun `move from an ambiguous origin to an exact hour exposes the exact target only`() {
        val now = at("2026-10-24", "09:00")
        val sun = weekly("night", 7, 150, 60, exceptions = listOf(
            EngagementException("mv", midnight("2026-10-25"), EngagementException.Kind.MOVED, movedStartMinute = 18 * 60)))
        val plan = SportPlanner.plan(pack, input(now), listOf(sun), now, 7)
        val u = plan.unresolved.single()
        assertEquals(SportPlanner.UnresolvedOccurrence.Subject.ORIGIN, u.subject)
        assertEquals(at("2026-10-25", "18:00"), u.resolvedMovedStartAt)
        assertNull("l'origine déplacée n'occupe plus rien", u.blockedFrom)
        // La cible exacte (18:00) reste occupée : aucune séance proposée par-dessus le 25/10.
        plan.proposals.filter { it.slot.dayAt == midnight("2026-10-25") }.forEach { p ->
            val end = p.slot.startAt + p.proposal.plan!!.estimatedMinutes * 60_000L
            assertFalse(p.slot.startAt < at("2026-10-25", "19:00") && at("2026-10-25", "18:00") < end)
        }
    }

    // — Invariant du garde Android, sur 31 jours traversant chaque transition —

    @Test
    fun `every placed time equals its declared local hour across both transitions`() {
        for (start in listOf("2026-10-20", "2027-03-23")) {
            val now = at(start, "07:00")
            val engagements = listOf(
                weekly("paris-sun", 7, 18 * 60, 60),
                weekly("paris-mon", 1, 7 * 60 + 15, 45),
                weekly("paris-night", 7, 150, 60),
                weekly("ny-mon", 1, 20 * 60, 60, zone = "America/New_York"),
                weekly("akl-sat", 6, 9 * 60, 60, zone = "Pacific/Auckland"),
                weekly("moved", 6, 10 * 60, 60, exceptions = listOf(
                    EngagementException("mv", midnight(if (start.startsWith("2026")) "2026-10-24" else "2027-03-27"), EngagementException.Kind.MOVED,
                        movedStartMinute = 18 * 60 + 30, movedDay = midnight(if (start.startsWith("2026")) "2026-10-25" else "2027-03-28")))),
            )
            val plan = SportPlanner.plan(pack, input(now), engagements, now, 31)
            assertTrue(plan.occurrences.size > 10)
            plan.occurrences.forEach { o ->
                val e = engagements.single { it.id == o.engagementId }
                val z = ZoneId.of(e.zoneId)
                assertEquals("${e.id} ${Instant.ofEpochMilli(o.startAt).atZone(z)}", e.startMinute, hm(o.startAt, z))
                o.movedTo?.let { m -> assertEquals(e.exceptions.single().movedStartMinute, hm(m.startAt, z)) }
            }
            plan.proposals.forEach { p ->
                assertEquals(p.slot.startMinute, hm(p.slot.startAt, paris))
                assertEquals(p.slot.dayAt, Instant.ofEpochMilli(p.slot.startAt).atZone(paris).toLocalDate().atStartOfDay(paris).toInstant().toEpochMilli())
            }
            // Exactement une heure non résolue par horizon : « paris-night » le jour de transition.
            assertEquals(listOf("paris-night"), plan.unresolved.map { it.engagementId })
        }
    }
}
