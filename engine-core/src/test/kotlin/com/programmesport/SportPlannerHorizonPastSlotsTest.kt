package com.programmesport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Limites §8 du contrat de portage (PR #27), contre-épreuves contre [SportPlanner.plan] :
 * 1. une occurrence dont l'ORIGINE est hors horizon mais DÉPLACÉE dans l'horizon doit
 *    apparaître à sa date de déplacement, avec la référence à son origine ;
 * 2. aucune séance complémentaire ne doit être proposée dans un créneau qui commence
 *    avant nowAt — sans faire disparaître les occurrences d'engagements déjà passées.
 * Plus le défaut lié révélé : une cible de déplacement exacte dont l'origine est
 * ambiguë/inexistante doit occuper son créneau. Données synthétiques.
 */
class SportPlannerHorizonPastSlotsTest {
    private val pack = ContentPack.load()
    private val paris = ZoneId.of("Europe/Paris")
    private val ny = ZoneId.of("America/New_York")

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

    private fun local(ms: Long, zone: ZoneId = paris) =
        Instant.ofEpochMilli(ms).atZone(zone).let { "%s %02d:%02d".format(it.toLocalDate(), it.hour, it.minute) }

    private fun moved(originDate: String, targetDate: String, targetMinute: Int, zone: ZoneId = paris, id: String = "mv") =
        EngagementException(id, midnight(originDate, zone), EngagementException.Kind.MOVED,
            movedStartMinute = targetMinute, movedDay = midnight(targetDate, zone))

    private fun weekly(id: String, iso: Int, startMinute: Int, minutes: Int = 60, zone: String = "Europe/Paris",
                       exceptions: List<EngagementException> = emptyList(), untilAt: Long? = null,
                       status: SportEngagement.Status = SportEngagement.Status.ACTIVE) =
        SportEngagement(id, id, "strength", SportEngagement.Recurrence.RECURRENT, dayIso = iso,
            startMinute = startMinute, minutes = minutes, zoneId = zone, exceptions = exceptions, untilAt = untilAt, status = status)

    private fun assertNoDuplicates(plan: SportPlanner.Plan) =
        assertEquals("aucun doublon", plan.occurrences.size, plan.occurrences.map { it.engagementId to it.startAt }.distinct().size)

    private fun assertNoProposalOver(plan: SportPlanner.Plan, from: Long, until: Long) = plan.proposals.forEach { p ->
        val end = p.slot.startAt + p.proposal.plan!!.estimatedMinutes * 60_000L
        assertFalse("séance ${local(p.slot.startAt)} chevauche ${local(from)}–${local(until)}", p.slot.startAt < until && from < end)
    }

    // ===== Contre-épreuve 1 : origine hors horizon, déplacée dans l'horizon =====

    @Test
    fun `occurrence of the following week moved into the 14-day horizon appears at its moved date with its origin`() {
        // Horizon : lundi 19/10/2026 00:00 → lundi 02/11/2026 00:00 (Paris, 14 jours, transition du 25/10 incluse).
        // Le cours du lundi 02/11 18:00 (HORS horizon) est avancé au dimanche 01/11 10:00 (DANS l'horizon).
        val now = at("2026-10-19", "09:00")
        val club = weekly("club", 1, 18 * 60, 60, exceptions = listOf(moved("2026-11-02", "2026-11-01", 10 * 60)))
        val i = input(now)
        val plan = SportPlanner.plan(pack, i, listOf(club), now, 14)
        val movedIn = plan.occurrences.filter { it.movedTo != null }
        assertEquals("occurrence déplacée dans l'horizon : ${plan.occurrences.map { local(it.startAt) }}", 1, movedIn.size)
        assertEquals("origine conservée (hors horizon)", "2026-11-02 18:00", local(movedIn.single().startAt))
        assertEquals("déplacement effectif", "2026-11-01 10:00", local(movedIn.single().movedTo!!.startAt))
        assertFalse(movedIn.single().cancelled)
        // Les lundis de l'horizon restent présents, sans doublon, sans activité réalisée créée.
        assertEquals(listOf("2026-10-19 18:00", "2026-10-26 18:00", "2026-11-02 18:00"), plan.occurrences.map { local(it.startAt) })
        assertNoDuplicates(plan)
        assertTrue(i.activities.isEmpty())
        // Le créneau du déplacement est occupé.
        assertNoProposalOver(plan, at("2026-11-01", "10:00"), at("2026-11-01", "11:00"))
    }

    // ===== Contre-épreuve 2 : aucun créneau proposé avant nowAt =====

    @Test
    fun `no free slot starting before now is proposed while past classes stay in the agenda`() {
        // Mardi 13/10/2026 17:10 Paris, fenêtre 15:00–23:00, cours ce jour 15:30–16:30 (déjà passé).
        val now = at("2026-10-13", "17:10")
        val plan = SportPlanner.plan(pack, input(now), listOf(weekly("past", 2, 15 * 60 + 30)), now, 1)
        val p = plan.proposals.single()
        assertTrue("créneau ${local(p.slot.startAt)} avant maintenant", p.slot.startAt >= now)
        assertEquals("premier créneau futur", "2026-10-13 17:30", local(p.slot.startAt))
        assertEquals(p.slot.startAt, p.proposal.request.at)
        assertEquals("le cours passé reste dans l'agenda", listOf("2026-10-13 15:30"), plan.occurrences.map { local(it.startAt) })
    }

    // ===== Défaut lié révélé : cible exacte d'une origine non résolue =====

    @Test
    fun `exact move target of an ambiguous origin occupies its slot`() {
        // Cours du dimanche 25/10/2026 02:30 (ambigu) déplacé le même jour à 15:00 (exact).
        val now = at("2026-10-25", "08:00")
        val night = weekly("night", 7, 150, 60, exceptions = listOf(moved("2026-10-25", "2026-10-25", 15 * 60)))
        val plan = SportPlanner.plan(pack, input(now), listOf(night), now, 1)
        val u = plan.unresolved.single()
        assertEquals(at("2026-10-25", "15:00"), u.resolvedMovedStartAt)
        assertNoProposalOver(plan, at("2026-10-25", "15:00"), at("2026-10-25", "16:00"))
        assertEquals("2026-10-25 16:00", local(plan.proposals.single().slot.startAt))
    }

    // ===== Cas limites =====

    @Test
    fun `day change - late evening has no future slot so the proposal moves to the next day`() {
        val now = at("2026-10-13", "22:50")
        val plan = SportPlanner.plan(pack, input(now), emptyList(), now, 2)
        assertEquals("2026-10-14 15:00", local(plan.proposals.single().slot.startAt))
    }

    @Test
    fun `past filter on a transition day uses real instants`() {
        // 25/10/2026 15:10 CET : premier créneau 15:30 (pas 15:00, pas un créneau décalé d'une heure).
        val now = at("2026-10-25", "15:10")
        val plan = SportPlanner.plan(pack, input(now), emptyList(), now, 1)
        assertEquals("2026-10-25 15:30", local(plan.proposals.single().slot.startAt))
        // 28/03/2027 15:10 CEST : idem.
        val s = at("2027-03-28", "15:10")
        assertEquals("2027-03-28 15:30", local(SportPlanner.plan(pack, input(s), emptyList(), s, 1).proposals.single().slot.startAt))
    }

    @Test
    fun `horizon edge - target inside is shown, target just outside is not`() {
        val now = at("2026-10-19", "09:00")
        // Origine 02/11 18:00 (hors horizon). Cible 01/11 23:00 (dernière heure de l'horizon) : visible.
        val inside = SportPlanner.plan(pack, input(now), listOf(weekly("c", 1, 18 * 60, 60,
            exceptions = listOf(moved("2026-11-02", "2026-11-01", 23 * 60)))), now, 14)
        assertEquals(listOf("2026-11-01 23:00"), inside.occurrences.mapNotNull { it.movedTo }.map { local(it.startAt) })
        // Cible 02/11 00:30 (après minuit de fin d'horizon) : ni occurrence ni doublon.
        val outside = SportPlanner.plan(pack, input(now), listOf(weekly("c", 1, 18 * 60, 60,
            exceptions = listOf(moved("2026-11-02", "2026-11-02", 30)))), now, 14)
        assertTrue(outside.occurrences.none { it.movedTo != null })
        assertEquals(listOf("2026-10-19 18:00", "2026-10-26 18:00"), outside.occurrences.map { local(it.startAt) })
        // Origine dans l'horizon (dernier jour) déplacée HORS horizon : comportement inchangé (origine + movedTo hors horizon).
        val out = SportPlanner.plan(pack, input(now), listOf(weekly("s", 7, 10 * 60, 60,
            exceptions = listOf(moved("2026-11-01", "2026-11-03", 10 * 60)))), now, 14)
        val o = out.occurrences.single { local(it.startAt) == "2026-11-01 10:00" }
        assertEquals("2026-11-03 10:00", local(o.movedTo!!.startAt))
        assertNoDuplicates(out)
    }

    @Test
    fun `occurrence moved from the previous week into the horizon is shown with its past origin`() {
        val now = at("2026-10-19", "09:00")
        val club = weekly("club", 1, 18 * 60, 60, exceptions = listOf(moved("2026-10-12", "2026-10-21", 19 * 60)))
        val plan = SportPlanner.plan(pack, input(now), listOf(club), now, 14)
        val m = plan.occurrences.single { it.movedTo != null }
        assertEquals("2026-10-12 18:00", local(m.startAt))
        assertEquals("2026-10-21 19:00", local(m.movedTo!!.startAt))
        assertNoDuplicates(plan)
    }

    @Test
    fun `moved-in occurrence of a New York club respects its zone and the US transition`() {
        // Club New York lundi 20:00. Cours du lundi 02/11 (NY) — 03/11 02:00 Paris, hors horizon —
        // avancé au dimanche 01/11 09:00 NY : EST (−5) depuis la transition US du 01/11 02:00 → 15:00 Paris (CET).
        val now = at("2026-10-19", "09:00")
        val club = weekly("nyc", 1, 20 * 60, 60, zone = "America/New_York",
            exceptions = listOf(moved("2026-11-02", "2026-11-01", 9 * 60, zone = ny)))
        val plan = SportPlanner.plan(pack, input(now), listOf(club), now, 14)
        val m = plan.occurrences.single { it.movedTo != null }
        assertEquals("2026-11-02 20:00", local(m.startAt, ny))
        assertEquals("2026-11-01 09:00", local(m.movedTo!!.startAt, ny))
        assertEquals("2026-11-01 15:00", local(m.movedTo.startAt))
        assertNoDuplicates(plan)
    }

    @Test
    fun `moved-in occurrence onto the autumn transition day is at the declared hour`() {
        val now = at("2026-10-19", "09:00")
        val club = weekly("club", 1, 18 * 60, 60, exceptions = listOf(moved("2026-11-02", "2026-10-25", 18 * 60)))
        val plan = SportPlanner.plan(pack, input(now), listOf(club), now, 14)
        assertEquals("2026-10-25 18:00", local(plan.occurrences.single { it.movedTo != null }.movedTo!!.startAt))
    }

    @Test
    fun `moved-in toward an ambiguous hour stays unresolved with its exact origin and no invented time`() {
        val now = at("2026-10-19", "09:00")
        val club = weekly("club", 1, 18 * 60, 60, exceptions = listOf(moved("2026-11-02", "2026-10-25", 150)))
        val plan = SportPlanner.plan(pack, input(now), listOf(club), now, 14)
        assertTrue(plan.occurrences.none { it.movedTo != null })
        val u = plan.unresolved.single()
        assertEquals(SportPlanner.UnresolvedOccurrence.Subject.MOVE_TARGET, u.subject)
        assertEquals(CivilInstant.Issue.AMBIGUOUS, u.issue)
        assertEquals(at("2026-11-02", "18:00"), u.resolvedOriginStartAt)
        assertNotNull(u.blockedFrom)
    }

    @Test
    fun `suspended engagement or origin beyond validity never brings a moved-in occurrence`() {
        val now = at("2026-10-19", "09:00")
        val ex = listOf(moved("2026-11-02", "2026-10-28", 18 * 60))
        val suspended = weekly("s", 1, 18 * 60, 60, exceptions = ex, status = SportEngagement.Status.SUSPENDED)
        assertTrue(SportPlanner.plan(pack, input(now), listOf(suspended), now, 14).occurrences.isEmpty())
        val ended = weekly("e", 1, 18 * 60, 60, exceptions = ex, untilAt = at("2026-10-31", "00:00"))
        val plan = SportPlanner.plan(pack, input(now), listOf(ended), now, 14)
        assertTrue(plan.occurrences.none { it.movedTo != null })
        // Exception posée sur un jour qui ne porte pas l'engagement (mardi 03/11) : ignorée.
        val wrongDay = weekly("w", 1, 18 * 60, 60, exceptions = listOf(moved("2026-11-03", "2026-10-28", 18 * 60)))
        assertTrue(SportPlanner.plan(pack, input(now), listOf(wrongDay), now, 14).occurrences.none { it.movedTo != null })
    }

    @Test
    fun `moved-in occurrence conflicting with another class is reported never hidden`() {
        val now = at("2026-10-19", "09:00")
        val a = weekly("A", 1, 18 * 60, 60, exceptions = listOf(moved("2026-11-02", "2026-10-28", 19 * 60)))
        val b = weekly("B", 3, 19 * 60 + 30, 60)
        val plan = SportPlanner.plan(pack, input(now), listOf(a, b), now, 14)
        assertTrue(plan.discarded.toString(), plan.discarded.any { it.contains("2026-10-28") && (it.contains("A et B") || it.contains("B et A")) })
    }

    @Test
    fun `moved-in target earlier today stays in the agenda even before now`() {
        // Le filtre « avant maintenant » ne touche QUE les propositions nouvelles.
        val now = at("2026-10-19", "20:00")
        val club = weekly("club", 1, 18 * 60, 60, exceptions = listOf(moved("2026-11-02", "2026-10-19", 16 * 60)))
        val plan = SportPlanner.plan(pack, input(now), listOf(club), now, 14)
        assertEquals("2026-10-19 16:00", local(plan.occurrences.single { it.movedTo != null }.movedTo!!.startAt))
        assertTrue(plan.occurrences.any { local(it.startAt) == "2026-10-19 18:00" })
        assertTrue(plan.proposals.all { it.slot.startAt >= now })
    }

    @Test
    fun `duplicate moved exceptions for one origin produce a single occurrence`() {
        val now = at("2026-10-19", "09:00")
        val club = weekly("club", 1, 18 * 60, 60, exceptions = listOf(
            moved("2026-11-02", "2026-10-28", 18 * 60, id = "a"), moved("2026-11-02", "2026-10-29", 18 * 60, id = "b")))
        val plan = SportPlanner.plan(pack, input(now), listOf(club), now, 14)
        // Révisé (PR exceptions contradictoires, P2) : deux déplacements DISTINCTS de la même
        // origine sont contradictoires — l'ancienne règle « la première exception MOVED fait foi »
        // choisissait silencieusement. Aucune occurrence placée, une seule contradiction dite
        // (jamais en double), les deux cibles bloquées.
        assertTrue(plan.occurrences.none { it.movedTo != null })
        assertEquals(1, plan.contradictions.size)
        assertEquals(listOf("2026-10-28 18:00", "2026-10-29 18:00"), plan.contradictions.single().candidates.mapNotNull { it.targetStartAt }.map { local(it) })
        assertNoDuplicates(plan)
        assertNull(plan.unresolved.firstOrNull())
    }
}
