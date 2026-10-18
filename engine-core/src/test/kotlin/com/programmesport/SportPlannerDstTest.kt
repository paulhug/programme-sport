package com.programmesport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * P1 — HEURE CIVILE LOCALE ET CHANGEMENTS D'HEURE (contre-épreuves exécutées
 * directement contre [SportPlanner.plan]).
 *
 * Ce fichier n'utilise QUE l'API publique antérieure au correctif
 * (occurrences, movedTo, propositions, request.at, slot.minutes, discarded) :
 * il a été exécuté tel quel contre la source de base pour démontrer le défaut,
 * puis contre la correction. Transitions Europe/Paris :
 * - dimanche 25/10/2026 : 03:00 CEST → 02:00 CET (jour de 25 h, 02:00–02:59 ambiguës) ;
 * - dimanche 28/03/2027 : 02:00 CET → 03:00 CEST (jour de 23 h, 02:00–02:59 inexistantes).
 * Toutes les données sont synthétiques.
 */
class SportPlannerDstTest {
    private val pack = ContentPack.load()
    private val paris = ZoneId.of("Europe/Paris")

    private fun goal(now: Long) =
        Goal("run", "run", "run", "run_5k_seconds", null, "s", 1.0, now + 60 * 86_400_000L, GoalStatus.ACTIVE, now, now)

    private fun input(now: Long, windows: List<String> = listOf("15:00", "23:00"), zone: String = "Europe/Paris", withGoal: Boolean = true) = Input(
        emptyList(), if (withGoal) listOf(goal(now)) else emptyList(), emptyList(), pack.equipment.map { it.copy(confirmed = true) },
        Settings(easyPace = 390, coachMaxMinutes = 45, windows = windows, timeZoneId = zone),
        emptyList(), false, false, emptyList(),
    )

    private fun at(date: String, time: String, zone: ZoneId = paris): Long =
        ZonedDateTime.of(LocalDate.parse(date), LocalTime.parse(time), zone).toInstant().toEpochMilli()

    private fun midnight(date: String, zone: ZoneId = paris): Long =
        LocalDate.parse(date).atStartOfDay(zone).toInstant().toEpochMilli()

    private fun local(ms: Long, zone: ZoneId = paris): String =
        Instant.ofEpochMilli(ms).atZone(zone).let { "%s %02d:%02d".format(it.toLocalDate(), it.hour, it.minute) }

    private fun weekly(id: String, iso: Int, startMinute: Int, minutes: Int = 60, zone: String = "Europe/Paris", exceptions: List<EngagementException> = emptyList()) =
        SportEngagement(id, id, "strength", SportEngagement.Recurrence.RECURRENT, dayIso = iso,
            startMinute = startMinute, minutes = minutes, zoneId = zone, exceptions = exceptions)

    private fun oneOff(id: String, date: String, startMinute: Int, minutes: Int = 60, zone: String = "Europe/Paris") =
        SportEngagement(id, id, "run", SportEngagement.Recurrence.ONE_OFF, dayAt = midnight(date, ZoneId.of(zone)),
            startMinute = startMinute, minutes = minutes, zoneId = zone)

    private fun occurrenceOf(plan: SportPlanner.Plan, id: String, date: String): SportPlanner.EngagementOccurrence =
        plan.occurrences.single { it.engagementId == id && Instant.ofEpochMilli(it.startAt).atZone(paris).toLocalDate() == LocalDate.parse(date) }

    // — 1. Cours hebdomadaire à 18:00, avant / pendant / après chaque transition —

    @Test
    fun `weekly 18h class stays at 18h around the autumn transition of 2026-10-25`() {
        val now = at("2026-10-24", "09:00")
        val plan = SportPlanner.plan(pack, input(now), listOf(
            weekly("sat", 6, 18 * 60), weekly("sun", 7, 18 * 60), weekly("mon", 1, 18 * 60),
        ), now, 7)
        assertEquals("2026-10-24 18:00", local(occurrenceOf(plan, "sat", "2026-10-24").startAt))
        assertEquals("2026-10-25 18:00", local(occurrenceOf(plan, "sun", "2026-10-25").startAt))
        assertEquals("2026-10-26 18:00", local(occurrenceOf(plan, "mon", "2026-10-26").startAt))
    }

    @Test
    fun `weekly 18h class stays at 18h around the spring transition of 2027-03-28`() {
        val now = at("2027-03-27", "09:00")
        val plan = SportPlanner.plan(pack, input(now), listOf(
            weekly("sat", 6, 18 * 60), weekly("sun", 7, 18 * 60), weekly("mon", 1, 18 * 60),
        ), now, 7)
        assertEquals("2027-03-27 18:00", local(occurrenceOf(plan, "sat", "2027-03-27").startAt))
        assertEquals("2027-03-28 18:00", local(occurrenceOf(plan, "sun", "2027-03-28").startAt))
        assertEquals("2027-03-29 18:00", local(occurrenceOf(plan, "mon", "2027-03-29").startAt))
    }

    @Test
    fun `classes just before and just after the transition hour keep their declared local time`() {
        // 01:30 (avant la zone de transition) et 03:30 (après) existent et sont
        // uniques les deux dimanches : ils doivent être exacts.
        val autumn = at("2026-10-24", "09:00")
        val pa = SportPlanner.plan(pack, input(autumn), listOf(weekly("early", 7, 90), weekly("late", 7, 210)), autumn, 7)
        assertEquals("2026-10-25 01:30", local(occurrenceOf(pa, "early", "2026-10-25").startAt))
        assertEquals("2026-10-25 03:30", local(occurrenceOf(pa, "late", "2026-10-25").startAt))
        val spring = at("2027-03-27", "09:00")
        val ps = SportPlanner.plan(pack, input(spring), listOf(weekly("early", 7, 90), weekly("late", 7, 210)), spring, 7)
        assertEquals("2027-03-28 01:30", local(occurrenceOf(ps, "early", "2027-03-28").startAt))
        assertEquals("2027-03-28 03:30", local(occurrenceOf(ps, "late", "2027-03-28").startAt))
    }

    // — 2. Engagement ponctuel le jour de la transition —

    @Test
    fun `one-off 18h event on both transition days is at 18h local`() {
        val a = at("2026-10-25", "08:00")
        val pa = SportPlanner.plan(pack, input(a), listOf(oneOff("race", "2026-10-25", 18 * 60)), a, 7)
        assertEquals("2026-10-25 18:00", local(pa.occurrences.single().startAt))
        val s = at("2027-03-28", "08:00")
        val ps = SportPlanner.plan(pack, input(s), listOf(oneOff("race", "2027-03-28", 18 * 60)), s, 7)
        assertEquals("2027-03-28 18:00", local(ps.occurrences.single().startAt))
    }

    // — 3. Déplacement : startAt = occurrence d'origine, movedTo = déplacement effectif —

    @Test
    fun `move onto a transition day lands at the declared local hour and keeps the origin`() {
        val now = at("2026-10-24", "08:00")
        // Cours du samedi 24/10 10:00 déplacé au dimanche 25/10 18:00.
        val sat = weekly("judo", 6, 10 * 60, 90, exceptions = listOf(
            EngagementException("mv", midnight("2026-10-24"), EngagementException.Kind.MOVED,
                movedStartMinute = 18 * 60, movedDay = midnight("2026-10-25")),
        ))
        val plan = SportPlanner.plan(pack, input(now), listOf(sat), now, 7)
        val occ = occurrenceOf(plan, "judo", "2026-10-24")
        assertEquals("origine conservée", "2026-10-24 10:00", local(occ.startAt))
        assertNotNull(occ.movedTo)
        assertEquals("déplacement effectif", "2026-10-25 18:00", local(occ.movedTo!!.startAt))
    }

    @Test
    fun `same-day hour change on the spring transition day is at the declared local hour`() {
        val now = at("2027-03-27", "08:00")
        // Cours du dimanche 28/03 18:00 avancé à 19:30 le même jour (movedDay absent).
        val sun = weekly("swim", 7, 18 * 60, 60, exceptions = listOf(
            EngagementException("mv", midnight("2027-03-28"), EngagementException.Kind.MOVED, movedStartMinute = 19 * 60 + 30),
        ))
        val plan = SportPlanner.plan(pack, input(now), listOf(sun), now, 7)
        val occ = occurrenceOf(plan, "swim", "2027-03-28")
        assertEquals("2027-03-28 18:00", local(occ.startAt))
        assertEquals("2027-03-28 19:30", local(occ.movedTo!!.startAt))
    }

    @Test
    fun `move away from a transition day keeps the transition-day origin exact`() {
        val now = at("2026-10-24", "08:00")
        val sun = weekly("yoga", 7, 18 * 60, 60, exceptions = listOf(
            EngagementException("mv", midnight("2026-10-25"), EngagementException.Kind.MOVED,
                movedStartMinute = 19 * 60, movedDay = midnight("2026-10-26")),
        ))
        val plan = SportPlanner.plan(pack, input(now), listOf(sun), now, 7)
        val occ = occurrenceOf(plan, "yoga", "2026-10-25")
        assertEquals("2026-10-25 18:00", local(occ.startAt))
        assertEquals("2026-10-26 19:00", local(occ.movedTo!!.startAt))
    }

    // — 4. Créneaux proposés : l'instant de la séance = l'heure affichée —

    @Test
    fun `proposed session on a transition day starts at the displayed local hour`() {
        for (date in listOf("2026-10-25", "2027-03-28")) {
            val now = at(date, "08:00")
            val plan = SportPlanner.plan(pack, input(now), emptyList(), now, 1)
            val p = plan.proposals.single()
            assertEquals(LocalDate.parse(date), Instant.ofEpochMilli(p.slot.dayAt).atZone(paris).toLocalDate())
            assertEquals(15 * 60, p.slot.startMinute)
            assertTrue(p.reason, p.reason.contains("à 15:00"))
            assertEquals("instant réel de la séance $date", "$date 15:00", local(p.proposal.request.at))
        }
    }

    @Test
    fun `free slot duration is the real elapsed time when the window spans the transition`() {
        // Fenêtre 01:00–04:00 : 4 h réelles le 25/10/2026, 2 h réelles le 28/03/2027.
        val autumn = at("2026-10-25", "00:30")
        val pa = SportPlanner.plan(pack, input(autumn, listOf("01:00", "04:00")), emptyList(), autumn, 1)
        val sa = pa.proposals.single().slot
        assertEquals(60, sa.startMinute)
        assertEquals("25/10/2026 : 01:00 → 04:00 = 240 min réelles", 240, sa.minutes)
        val spring = at("2027-03-28", "00:30")
        val ps = SportPlanner.plan(pack, input(spring, listOf("01:00", "04:00")), emptyList(), spring, 1)
        val ss = ps.proposals.single().slot
        assertEquals(60, ss.startMinute)
        assertEquals("28/03/2027 : 01:00 → 04:00 = 120 min réelles", 120, ss.minutes)
    }

    @Test
    fun `proposal never overlaps a class on a transition day`() {
        // Cours le dimanche 15:00–16:30 ; fenêtre 15:00–23:00. La séance proposée
        // ce dimanche (instant réel) ne doit jamais chevaucher le cours (instant réel).
        for (date in listOf("2026-10-25", "2027-03-28")) {
            val now = at(date, "08:00")
            val plan = SportPlanner.plan(pack, input(now), listOf(weekly("club", 7, 15 * 60, 90)), now, 1)
            val classStart = at(date, "15:00")
            val classEnd = classStart + 90 * 60_000L
            val p = plan.proposals.single()
            val start = p.proposal.request.at
            val end = start + (p.proposal.request.minutes ?: 45) * 60_000L
            assertFalse("$date : séance ${local(start)} chevauche le cours", start < classEnd && classStart < end)
            assertEquals("$date : premier créneau libre réel après le cours", "$date 16:30", local(start))
        }
    }

    // — 5. Chevauchements : sur instants réels, et sur l'occurrence EFFECTIVE —

    @Test
    fun `conflict between a Paris class and a New York class is detected on the autumn transition day`() {
        // 25/10/2026 : Paris passe en CET (+1), New York reste en EDT (−4) jusqu'au 01/11.
        // Cours Paris 18:00–19:00 et cours New York 13:00–14:00 = même instant (17:00Z).
        val now = at("2026-10-25", "08:00")
        val paris18 = oneOff("paris", "2026-10-25", 18 * 60)
        val ny13 = oneOff("ny", "2026-10-25", 13 * 60, zone = "America/New_York")
        val plan = SportPlanner.plan(pack, input(now), listOf(paris18, ny13), now, 1)
        assertTrue("conflit attendu : ${plan.discarded}", plan.discarded.any { it.contains("Conflit de créneaux") && it.contains("paris") && it.contains("ny") })
    }

    @Test
    fun `overlap check uses the effective moved occurrence not the vacated origin`() {
        // Ordinaire (14–18/10/2026) : A mercredi 18:00 déplacé jeudi 19:00.
        // B jeudi 19:00 (conflit réel avec A déplacé) ; C mercredi 18:00 (A est parti : aucun conflit).
        val now = at("2026-10-13", "09:00")
        val a = weekly("A", 3, 18 * 60, 60, exceptions = listOf(
            EngagementException("mv", midnight("2026-10-14"), EngagementException.Kind.MOVED,
                movedStartMinute = 19 * 60, movedDay = midnight("2026-10-15")),
        ))
        val plan = SportPlanner.plan(pack, input(now), listOf(a, weekly("B", 4, 19 * 60), weekly("C", 3, 18 * 60)), now, 7)
        assertTrue("A déplacé chevauche B : ${plan.discarded}", plan.discarded.any { it.contains("A et B") || it.contains("B et A") })
        assertFalse("A a quitté le créneau de C : ${plan.discarded}", plan.discarded.any { it.contains("A et C") || it.contains("C et A") })
    }

    // — 6. Fuseaux différents et passage de date utilisateur ↔ club —

    @Test
    fun `club in another zone is planned on the user's real horizon across the date line`() {
        // Utilisateur à Paris, horizon lundi 19/10 00:00 → lundi 26/10 00:00 (Paris).
        // Club à Auckland, lundi 08:00 heure d'Auckland (NZDT +13) :
        //  - lundi 19/10 08:00 NZDT = dimanche 18/10 21:00 Paris → AVANT l'horizon (déjà passé) ;
        //  - lundi 26/10 08:00 NZDT = dimanche 25/10 20:00 Paris (CET) → DANS l'horizon.
        val now = at("2026-10-19", "09:00")
        val club = weekly("akl", 1, 8 * 60, 60, zone = "Pacific/Auckland")
        val plan = SportPlanner.plan(pack, input(now), listOf(club), now, 7)
        assertEquals(listOf("2026-10-25 20:00"), plan.occurrences.map { local(it.startAt) })
        assertEquals("heure locale du club", "2026-10-26 08:00", local(plan.occurrences.single().startAt, ZoneId.of("Pacific/Auckland")))
    }

    @Test
    fun `new york evening class rolls over to the next Paris day at the declared New York hour`() {
        // Lundi 20:00 New York : 02:00 Paris le mardi 20/10 (EDT/CEST), puis 01:00 Paris
        // le mardi 27/10 (EDT/CET, semaine décalée entre les deux transitions).
        val now = at("2026-10-19", "09:00")
        val club = weekly("nyc", 1, 20 * 60, 60, zone = "America/New_York")
        val plan = SportPlanner.plan(pack, input(now), listOf(club), now, 14)
        val ny = ZoneId.of("America/New_York")
        assertTrue(plan.occurrences.isNotEmpty())
        plan.occurrences.forEach { assertEquals("20:00", local(it.startAt, ny).takeLast(5)) }
        assertEquals(listOf("2026-10-20 02:00", "2026-10-27 01:00"), plan.occurrences.map { local(it.startAt) })
    }

    // — 7. Heures inexistantes et ambiguës : jamais d'instant inventé en silence —

    @Test
    fun `ambiguous 02h30 class on 2026-10-25 is not silently placed and is reported`() {
        val now = at("2026-10-24", "09:00")
        val plan = SportPlanner.plan(pack, input(now), listOf(weekly("night", 7, 2 * 60 + 30)), now, 7)
        val onTransition = plan.occurrences.filter { Instant.ofEpochMilli(it.startAt).atZone(paris).toLocalDate() == LocalDate.parse("2026-10-25") }
        assertTrue("aucune occurrence choisie arbitrairement : ${onTransition.map { local(it.startAt) }}", onTransition.isEmpty())
        assertTrue("ambiguïté dite : ${plan.discarded}", plan.discarded.any { it.contains("night") && it.contains("ambiguë") && it.contains("2026-10-25") })
    }

    @Test
    fun `nonexistent 02h30 class on 2027-03-28 is not silently shifted and is reported`() {
        val now = at("2027-03-27", "09:00")
        val plan = SportPlanner.plan(pack, input(now), listOf(weekly("night", 7, 2 * 60 + 30)), now, 7)
        val onTransition = plan.occurrences.filter { Instant.ofEpochMilli(it.startAt).atZone(paris).toLocalDate() == LocalDate.parse("2027-03-28") }
        assertTrue("aucune heure inventée : ${onTransition.map { local(it.startAt) }}", onTransition.isEmpty())
        assertTrue("inexistence dite : ${plan.discarded}", plan.discarded.any { it.contains("night") && it.contains("n'existe pas") && it.contains("2027-03-28") })
    }

    // — 8. Jours ordinaires : comportement historique strictement préservé —

    @Test
    fun `ordinary week keeps the historic start-of-day plus minutes result`() {
        val now = at("2026-10-13", "09:00")
        val engagements = (1..7).map { weekly("d$it", it, 17 * 60 + it * 10, 45) } +
            oneOff("race", "2026-10-18", 9 * 60, 75)
        val plan = SportPlanner.plan(pack, input(now), engagements, now, 6)
        assertEquals(7, plan.occurrences.size)
        plan.occurrences.forEach { o ->
            val d = Instant.ofEpochMilli(o.startAt).atZone(paris).toLocalDate()
            val e = engagements.single { it.id == o.engagementId }
            assertEquals(d.atStartOfDay(paris).toInstant().toEpochMilli() + e.startMinute * 60_000L, o.startAt)
        }
        plan.proposals.forEach { p -> assertEquals(p.slot.dayAt + p.slot.startMinute * 60_000L, p.proposal.request.at) }
    }
}
