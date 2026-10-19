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
import java.time.ZoneOffset
import java.time.ZonedDateTime

/**
 * P2 — BUDGETS HEBDOMADAIRES DÉCLARÉS (StructuredAvailability.WeeklyAvailability) dans SportPlanner.plan.
 *
 * Contre-épreuves B1–B9, exécutées via [WeeklyBudgetPlannerAdapter] : « avant » = base #29
 * (budgets ignorés, seule possibilité de la base), « après » = amélioration. Mêmes assertions.
 *
 * Référence moteur MESURÉE (SessionOnDemand.propose, ce jeu synthétique) : course 20 min →
 * refus « Budget de 20 minutes insuffisant » (séance complète la plus courte ≈ 24 min) ;
 * renforcement 20 min → séance complète de 20 min (réduction existante reduceToFit).
 *
 * TOUTES LES DONNÉES SONT SYNTHÉTIQUES (ids « synthetic-* »).
 */
class SportPlannerWeeklyBudgetsTest {
    private val pack = ContentPack.load()
    private val paris = ZoneId.of("Europe/Paris")
    private val day = 86_400_000L

    // Mardi 17/11/2026 08:00 Paris : horizon de 3 jours mardi → jeudi.
    private val tue = at("2026-11-17", "08:00")

    private fun at(date: String, time: String, zone: ZoneId = paris): Long =
        ZonedDateTime.of(LocalDate.parse(date), LocalTime.parse(time), zone).toInstant().toEpochMilli()
    private fun midnight(date: String) = LocalDate.parse(date).atStartOfDay(paris).toInstant().toEpochMilli()

    private fun runGoal(n: Long) = Goal("run", "run", "run", "run_5k_seconds", null, "s", 1.0, n + 60 * day, GoalStatus.ACTIVE, n, n)
    private fun strengthGoal(n: Long) = Goal("str", "str", "strength", "strength_volume", null, "kg", 0.5, n + 60 * day, GoalStatus.ACTIVE, n, n)

    private fun input(goals: List<Goal>, activities: List<Activity> = emptyList(), windows: List<String> = listOf("15:00", "23:00")) = Input(
        activities, goals, emptyList(), pack.equipment.map { it.copy(confirmed = true) },
        Settings(easyPace = 390, coachMaxMinutes = 45, windows = windows, timeZoneId = "Europe/Paris"),
        emptyList(), false, false, emptyList(),
    )

    private fun budgets(vararg d: Pair<Int, Int>) = StructuredAvailability.WeeklyAvailability(mapOf(*d))
    private fun plan(i: Input, n: Long, b: StructuredAvailability.WeeklyAvailability?, horizon: Int = 3, engagements: List<SportEngagement> = emptyList()) =
        WeeklyBudgetPlannerAdapter.plan(pack, i, engagements, n, horizon, b)

    private fun local(ms: Long, zone: ZoneId = paris) =
        Instant.ofEpochMilli(ms).atZone(zone).let { "%s %02d:%02d".format(it.toLocalDate(), it.hour, it.minute) }
    private fun date(ms: Long) = Instant.ofEpochMilli(ms).atZone(paris).toLocalDate()
    private fun of(p: SportPlanner.Plan, goal: String) = p.proposals.filter { it.reason.contains("objectif $goal") }

    /** Invariant central : aucune séance proposée ne dépasse le budget déclaré de SON jour civil (Paris). */
    private fun assertWithinDeclaredBudgets(p: SportPlanner.Plan, b: StructuredAvailability.WeeklyAvailability) = p.proposals.forEach { s ->
        val budget = b.minutesByDay[date(s.slot.startAt).dayOfWeek.value] ?: return@forEach
        val est = s.proposal.plan!!.estimatedMinutes
        assertTrue("séance de $est min le ${date(s.slot.startAt)} > budget déclaré $budget min", est <= budget)
        assertTrue("demande ${s.proposal.request.minutes} min > budget $budget min", (s.proposal.request.minutes ?: Int.MAX_VALUE) <= budget)
        assertEquals(budget, WeeklyBudgetPlannerAdapter.declaredBudget(s))
    }

    // B1 — Mardi 20 min / jeudi 60 min, séance de course (plus courte séance complète ≈ 24 min) :
    // jamais forcée le mardi (ni le mercredi à 20 min) → jeudi, dans les 60 min.
    @Test
    fun `B1 Tuesday 20 min and Thursday 60 min - a run is not forced on Tuesday`() {
        val b = budgets(2 to 20, 3 to 20, 4 to 60)
        val p = plan(input(listOf(runGoal(tue))), tue, b)
        val run = of(p, "run").single()
        assertEquals("2026-11-19 15:00", local(run.proposal.request.at))
        assertWithinDeclaredBudgets(p, b)
        assertTrue(run.reason, run.reason.contains("budget déclaré"))
    }

    // B2 — Budget inconnu : null, carte vide, ou budgets seulement hors horizon → plan STRICTEMENT
    // identique à l'appel historique ; un jour non déclaré n'est jamais « indisponible ».
    @Test
    fun `B2 unknown budgets keep the historic plan exactly`() {
        val i = input(listOf(runGoal(tue), strengthGoal(tue)))
        val historic = SportPlanner.plan(pack, i, emptyList(), tue, 3)
        for (b in listOf(null, budgets(), budgets(6 to 20, 7 to 15))) {
            val p = plan(i, tue, b)
            assertEquals(historic.proposals.map { it.slot to it.proposal.request }, p.proposals.map { it.slot to it.proposal.request })
            assertEquals(historic.proposals.map { it.reason }, p.proposals.map { it.reason })
            assertEquals(historic.discarded, p.discarded)
            p.proposals.forEach { assertNull(WeeklyBudgetPlannerAdapter.declaredBudget(it)) }
        }
    }

    // B2b — Seul mardi est déclaré (20 min) : mercredi est INCONNU → la course y est placée avec
    // le budget historique (45 min), jamais écartée comme « indisponible ».
    @Test
    fun `B2b an undeclared day is unknown not unavailable`() {
        val b = budgets(2 to 20)
        val p = plan(input(listOf(runGoal(tue))), tue, b)
        val run = of(p, "run").single()
        assertEquals("2026-11-18 15:00", local(run.proposal.request.at))
        assertEquals(45, run.proposal.request.minutes)
        assertNull(WeeklyBudgetPlannerAdapter.declaredBudget(run))
    }

    /** Course SYNTHÉTIQUE réalisée, mesurée, 5 km en 30 min. */
    private fun done(id: String, atMs: Long) = Activity(
        id = "synthetic-$id", sport = "run", at = atMs, zone = "Europe/Paris", duration = 1800, distanceM = 5000.0,
        sources = listOf(Source(Origin.MEASURED, "synthetic-fixture", "synthetic-$id", atMs)),
        state = ActivityState.COMPLETED, reviewState = ReviewState.VERIFIED,
    )
    private fun weekly(dow: DayOfWeek, time: String, weeks: Int = 6): List<Long> {
        var d = LocalDate.parse("2026-11-14")
        while (d.dayOfWeek != dow) d = d.minusDays(1)
        return (0 until weeks).map { ZonedDateTime.of(d.minusWeeks(it.toLong()), LocalTime.parse(time), paris).toInstant().toEpochMilli() }.reversed()
    }

    // B3 — Jour privilégié (#29 : historique régulier du mardi) mais budget du mardi insuffisant :
    // la préférence ne contourne jamais le budget → autre moment, préférence non revendiquée.
    @Test
    fun `B3 a preferred day with an insufficient budget yields another time`() {
        val sun = at("2026-11-15", "08:00")
        val acts = weekly(DayOfWeek.TUESDAY, "18:00").mapIndexed { k, t -> done("b3-$k", t) }
        val i = input(listOf(runGoal(sun)), acts)
        // Témoin : sans budget, la préférence (#29) place la course le mardi.
        val witness = of(SportPlanner.plan(pack, i, emptyList(), sun, 7), "run").single()
        assertEquals("2026-11-17 15:00", local(witness.proposal.request.at))
        assertNotNull(WeeklyBudgetPlannerAdapter.dayPreference(witness))
        val b = budgets(2 to 20)
        val p = plan(i, sun, b, horizon = 7)
        val run = of(p, "run").single()
        assertFalse("jamais le mardi à 20 min", date(run.proposal.request.at).dayOfWeek == DayOfWeek.TUESDAY)
        assertEquals("2026-11-15 15:00", local(run.proposal.request.at))
        assertNull("préférence non revendiquée hors jour privilégié", WeeklyBudgetPlannerAdapter.dayPreference(run))
        assertWithinDeclaredBudgets(p, b)
    }

    // B4a — Séance ADAPTABLE (renforcement : séance complète de 20 min selon le moteur) :
    // placée le mardi, réduite par la logique existante au budget déclaré, et dite.
    @Test
    fun `B4a an adaptable session is shortened by the engine to the declared budget`() {
        val b = budgets(2 to 20)
        val p = plan(input(listOf(strengthGoal(tue))), tue, b, horizon = 1)
        val s = of(p, "str").single()
        assertEquals("2026-11-17 15:00", local(s.proposal.request.at))
        assertEquals(20, s.proposal.request.minutes)
        assertWithinDeclaredBudgets(p, b)
        assertTrue(s.reason, s.reason.contains("ajustée à votre budget déclaré de 20 min"))
    }

    // B4b — Séance NON RACCOURCISSABLE à 20 min (course : le moteur refuse) : aucune séance
    // au-delà du budget, refus explicite qui cite le budget et le refus du moteur.
    @Test
    fun `B4b a non-shortenable session is refused explicitly not stretched over the budget`() {
        val b = budgets(2 to 20)
        val p = plan(input(listOf(runGoal(tue))), tue, b, horizon = 1)
        assertTrue(p.proposals.toString(), of(p, "run").isEmpty())
        assertTrue(p.discarded.toString(), p.discarded.any { it.contains("aucune séance complète ne tient dans vos budgets déclarés") && it.contains("Budget de 20 minutes insuffisant") })
    }

    private fun club(id: String, iso: Int, startMinute: Int, minutes: Int, exceptions: List<EngagementException> = emptyList()) =
        SportEngagement(id, id, "strength", SportEngagement.Recurrence.RECURRENT, dayIso = iso,
            startMinute = startMinute, minutes = minutes, zoneId = "Europe/Paris", exceptions = exceptions)
    private fun assertNoDuplicates(p: SportPlanner.Plan) =
        assertEquals("aucun doublon", p.occurrences.size, p.occurrences.map { it.engagementId to it.startAt }.distinct().size)

    // B5 — Cours de club le jeudi (seul jour à budget suffisant) : présent → aucun placement par-dessus ;
    // annulé → jeudi recalculé ; déplacé → recalculé sans chevauchement ni faux doublon.
    @Test
    fun `B5 a club class moved or cancelled is recomputed without false duplicate`() {
        val b = budgets(2 to 20, 3 to 20, 4 to 60)
        val i = input(listOf(runGoal(tue)))
        // Présent : jeudi 15:00–23:00 occupé → aucune course (mardi/mercredi trop courts), refus explicite.
        val busy = plan(i, tue, b, engagements = listOf(club("club", 4, 15 * 60, 8 * 60)))
        assertTrue(busy.proposals.toString(), of(busy, "run").isEmpty())
        assertTrue(busy.discarded.toString(), busy.discarded.any { it.contains("budgets déclarés") })
        assertNoDuplicates(busy)
        // Annulé ce jeudi : créneau libéré → course jeudi 15:00 dans les 60 min.
        val cancelled = plan(i, tue, b, engagements = listOf(club("club", 4, 15 * 60, 8 * 60,
            listOf(EngagementException("cx", midnight("2026-11-19"), EngagementException.Kind.CANCELLED)))))
        assertEquals("2026-11-19 15:00", local(of(cancelled, "run").single().proposal.request.at))
        assertWithinDeclaredBudgets(cancelled, b)
        assertNoDuplicates(cancelled)
        // Déplacé : cours du jeudi 15:00 (60 min) déplacé à 16:30 le même jeudi.
        val moved = plan(i, tue, b, engagements = listOf(club("club", 4, 15 * 60, 60,
            listOf(EngagementException("mv", midnight("2026-11-19"), EngagementException.Kind.MOVED,
                movedStartMinute = 16 * 60 + 30, movedDay = midnight("2026-11-19"))))))
        assertNoDuplicates(moved)
        assertEquals(1, moved.occurrences.size)
        val run = of(moved, "run").single()
        assertEquals("2026-11-19", date(run.proposal.request.at).toString())
        val classStart = at("2026-11-19", "16:30")
        val end = run.slot.startAt + run.proposal.plan!!.estimatedMinutes * 60_000L
        assertTrue("aucun chevauchement avec le cours déplacé", end <= classStart || run.slot.startAt >= classStart + 60 * 60_000L)
        assertWithinDeclaredBudgets(moved, b)
    }

    // B6 — Jour UTC ≠ jour civil Paris : mardi 17/11 00:30 Paris = lundi 16/11 23:30 UTC.
    // Budget lundi 60 / mardi 20 → c'est MARDI qui s'applique (course refusée) ; miroir lundi 20 /
    // mardi 60 → course mardi 00:30 dans les 60 min.
    @Test
    fun `B6 the budget weekday is the local civil day in Europe-Paris not the UTC day`() {
        val now = at("2026-11-17", "00:05")
        val slot = at("2026-11-17", "00:30")
        assertEquals(1, StructuredAvailability.dayOfWeek(slot))            // UTC : lundi (fonction historique, conservée)
        assertEquals(2, Instant.ofEpochMilli(slot).atZone(paris).dayOfWeek.value) // civil Paris : mardi
        assertEquals("2026-11-16 23:30", local(slot, ZoneOffset.UTC))
        val i = input(listOf(runGoal(now)), windows = listOf("00:30", "02:00"))
        val p = plan(i, now, budgets(1 to 60, 2 to 20), horizon = 1)
        assertTrue(p.proposals.toString(), of(p, "run").isEmpty())
        assertTrue(p.discarded.toString(), p.discarded.any { it.contains("mardi") && it.contains("20 min") })
        val b = budgets(1 to 20, 2 to 60)
        val mirror = plan(i, now, b, horizon = 1)
        assertEquals("2026-11-17 00:30", local(of(mirror, "run").single().proposal.request.at))
        assertWithinDeclaredBudgets(mirror, b)
    }

    // B7a — Dimanche 25/10/2026 (retour à l'heure d'hiver) : samedi 20 min, dimanche 60 min →
    // course dimanche 15:00 Paris = 14:00 UTC exact, dans le budget.
    @Test
    fun `B7a 25 October 2026 fall back keeps exact times and the Sunday budget`() {
        val now = at("2026-10-24", "08:00")
        val b = budgets(6 to 20, 7 to 60)
        val p = plan(input(listOf(runGoal(now))), now, b, horizon = 2)
        val run = of(p, "run").single()
        assertEquals("2026-10-25 15:00", local(run.proposal.request.at))
        assertEquals(Instant.parse("2026-10-25T14:00:00Z").toEpochMilli(), run.proposal.request.at)
        assertWithinDeclaredBudgets(p, b)
    }

    // B7b — Dimanche 28/03/2027 (passage à l'heure d'été), fenêtre 00:00–04:00 : 02:00/02:30
    // inexistantes jamais proposées ; course dimanche 00:00 Paris = samedi 23:00 UTC, budget DIMANCHE.
    @Test
    fun `B7b 28 March 2027 spring forward keeps exact times and the local Sunday budget`() {
        val now = at("2027-03-27", "08:00")
        val i = input(listOf(runGoal(now)), windows = listOf("00:00", "04:00"))
        val b = budgets(6 to 20, 7 to 60)
        val p = plan(i, now, b, horizon = 2)
        val run = of(p, "run").single()
        assertEquals("2027-03-28 00:00", local(run.proposal.request.at))
        assertEquals(Instant.parse("2027-03-27T23:00:00Z").toEpochMilli(), run.proposal.request.at)
        assertWithinDeclaredBudgets(p, b)
        // Miroir : dimanche 20 min (jour UTC = samedi 60 min ignoré) → aucune course, refus explicite.
        val refused = plan(i, now, budgets(6 to 60, 7 to 20), horizon = 2)
        assertTrue(refused.proposals.toString(), of(refused, "run").isEmpty())
        assertTrue(refused.discarded.toString(), refused.discarded.any { it.contains("budgets déclarés") })
    }

    // B8 — Plusieurs objectifs : course + renforcement, mardi 20 / mercredi 20 / jeudi 60 →
    // renforcement mardi (adapté à 20 min), course jeudi ; une séance par objectif au plus,
    // jours distincts, aucune séance artificielle. Sans jour suffisant pour la course : refus,
    // et le recalcul du lendemain n'émet aucun rattrapage (aucune dette).
    @Test
    fun `B8 several goals - no debt and no artificial session`() {
        val i = input(listOf(runGoal(tue), strengthGoal(tue)))
        val b = budgets(2 to 20, 3 to 20, 4 to 60)
        val p = plan(i, tue, b)
        assertEquals(2, p.proposals.size)
        assertEquals("2026-11-19", date(of(p, "run").single().proposal.request.at).toString())
        assertEquals("2026-11-17", date(of(p, "str").single().proposal.request.at).toString())
        assertEquals(p.proposals.size, p.proposals.map { date(it.slot.startAt) }.distinct().size)
        assertWithinDeclaredBudgets(p, b)
        val tight = budgets(2 to 20, 3 to 20, 4 to 20)
        val t = plan(i, tue, tight)
        assertTrue(of(t, "run").isEmpty())
        assertEquals(1, t.proposals.size)
        assertWithinDeclaredBudgets(t, tight)
        val wed = at("2026-11-18", "08:00")
        // Recalcul le mercredi sur mercredi–jeudi (mêmes budgets) : la course manquée n'est pas due,
        // aucun objectif n'a plus d'une séance, aucune séance au-delà d'un budget.
        val next = plan(input(listOf(runGoal(wed), strengthGoal(wed))), wed, tight, horizon = 2)
        assertTrue("aucun rattrapage", next.proposals.size <= 1)
        assertTrue(of(next, "run").isEmpty())
        assertTrue(of(next, "str").size <= 1)
        assertWithinDeclaredBudgets(next, tight)
    }

    // B9 — Priorités conservées : créneaux passés du jour à budget déclaré → refus honnête
    // « déjà passés » (#28), jamais un placement dans le passé pour honorer le budget.
    @Test
    fun `B9 past slots keep priority over a declared budget`() {
        val late = at("2026-11-17", "22:45")
        val p = plan(input(listOf(runGoal(late))), late, budgets(2 to 60), horizon = 1)
        assertTrue(p.proposals.isEmpty())
        assertTrue(p.discarded.toString(), p.discarded.any { it.contains("déjà passés") })
    }
}
