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
 * CW-PLANNING-002 — attribution d'objectif, refus typés, ordre réel.
 *
 * La contre-épreuve [decisionsMatchHeadD22c283a] rejoue les mêmes entrées que sur
 * `d22c283a` et compare créneaux, demandes, étapes (charges, allures), textes
 * `discarded` / `unresolved` / `contradictions`. Les champs nouveaux n'entrent
 * pas dans cette empreinte.
 *
 * Données synthétiques.
 */
class SportPlannerGoalAttributionTest {
    private val pack = ContentPack.load()
    private val paris = ZoneId.of("Europe/Paris")

    private fun at(date: String, time: String): Long =
        ZonedDateTime.of(LocalDate.parse(date), LocalTime.parse(time), paris).toInstant().toEpochMilli()

    private fun midnight(date: String) = LocalDate.parse(date).atStartOfDay(paris).toInstant().toEpochMilli()

    private fun goal(
        id: String, name: String = id, quality: String? = "run", priority: Double = 1.0,
        status: GoalStatus = GoalStatus.ACTIVE, now: Long = 0L, exercise: String? = null,
    ) = Goal(
        id, name, quality, "metric", null, "s", priority, now + 60 * 86_400_000L, status, now, now,
        exerciseTarget = exercise?.let { ExerciseGoalSpec(it, GoalMeasure.SECONDS) },
    )

    private fun input(
        goals: List<Goal>, now: Long, windows: List<String> = listOf("15:00", "23:00"),
        activities: List<Activity> = emptyList(), coachGoalIds: Set<String>? = null,
    ) = Input(
        activities, goals, emptyList(), pack.equipment.map { it.copy(confirmed = true) },
        Settings(easyPace = 390, coachMaxMinutes = 45, windows = windows, timeZoneId = "Europe/Paris", coachGoalIds = coachGoalIds),
        emptyList(), false, false, emptyList(),
    )

    private fun runAct(id: String, atMs: Long) = Activity(
        id = id, sport = "run", at = atMs, zone = "Europe/Paris", duration = 1800, distanceM = 5000.0,
        sources = listOf(Source(Origin.MEASURED, "synthetic-fixture", id, atMs)),
        state = ActivityState.COMPLETED, reviewState = ReviewState.VERIFIED,
    )

    private fun weeklyTimes(dow: DayOfWeek, time: String, weeks: Int = 6, last: String = "2026-11-14"): List<Long> {
        var d = LocalDate.parse(last)
        while (d.dayOfWeek != dow) d = d.minusDays(1)
        return (0 until weeks).map { ZonedDateTime.of(d.minusWeeks(it.toLong()), LocalTime.parse(time), paris).toInstant().toEpochMilli() }
    }

    private fun club(id: String, iso: Int, start: Int, minutes: Int, ex: List<EngagementException> = emptyList()) =
        SportEngagement(id, id, "strength", SportEngagement.Recurrence.RECURRENT, dayIso = iso,
            startMinute = start, minutes = minutes, zoneId = "Europe/Paris", exceptions = ex)

    /** Empreinte de l'API historique, identique à la sonde exécutée sur d22c283a. */
    private fun fingerprint(p: SportPlanner.Plan): String = buildString {
        append("OCC\n")
        p.occurrences.forEach { o ->
            append("${o.engagementId}|${o.startAt}|${o.minutes}|${o.cancelled}|${o.movedTo?.startAt}\n")
        }
        append("PROP\n")
        p.proposals.forEach { s ->
            val plan = s.proposal.plan!!.plan
            val steps = plan.steps.joinToString(";") { st ->
                listOf(st.exercise, st.block, st.sets, st.reps, st.seconds, st.load, st.paceLow, st.paceHigh, st.rest, st.distanceM).joinToString(",")
            }
            append("${s.slot.startAt}|${s.slot.startMinute}|${s.slot.minutes}|${s.proposal.request.at}|${s.proposal.request.kind}|${s.proposal.request.minutes}|${s.proposal.plan!!.estimatedMinutes}|${plan.id}|${plan.sport}|$steps|${s.proposal.plan!!.goalsServed.joinToString(",") { it.id }}|${s.reason}\n")
        }
        append("DISC\n")
        p.discarded.forEach { append(it).append('\n') }
        append("UN\n")
        p.unresolved.forEach { append(it.reason).append('\n') }
        append("CX\n")
        p.contradictions.forEach { append(it.reason).append('\n') }
    }

    private data class Case(val name: String, val input: Input, val engagements: List<SportEngagement>, val now: Long, val horizon: Int, val weekly: StructuredAvailability.WeeklyAvailability? = null, val discipline: (Goal) -> SessionKind? = { null })

    private fun cases(): List<Case> {
        val tue = at("2026-11-17", "08:00")
        val gA = goal("a-run", "Alpha", now = tue)
        val gB = goal("b-run", "Beta", now = tue)
        val late = at("2026-11-17", "22:40")
        val mid = at("2026-11-17", "18:00")
        val sun = at("2026-11-15", "08:00")
        val acts = weeklyTimes(DayOfWeek.TUESDAY, "18:00").mapIndexed { k, t -> runAct("synthetic-pref-$k", t) }
        val autumn = at("2026-10-24", "09:00")
        val spring = at("2027-03-27", "09:00")
        val trans = at("2026-10-25", "00:15")
        val n = at("2026-11-19", "08:00")
        val ex = listOf(
            EngagementException("cx", midnight("2026-11-19"), EngagementException.Kind.CANCELLED),
            EngagementException("mv", midnight("2026-11-19"), EngagementException.Kind.MOVED, movedStartMinute = 18 * 60, movedDay = midnight("2026-11-20")),
        )
        val budgets = StructuredAvailability.WeeklyAvailability(mapOf(2 to 20, 3 to 20, 4 to 60))
        return listOf(
            Case("one-slot", input(listOf(gB, gA), tue, windows = listOf("15:00", "15:30")), emptyList(), tue, 1),
            Case("two-days", input(listOf(goal("b-target", "Tractions", quality = null, exercise = "run", now = tue), goal("a-run", "Alpha", now = tue)), tue), emptyList(), tue, 2),
            Case("aerobic", input(listOf(goal("aero", "Souple", quality = "aerobic", now = tue)), tue), emptyList(), tue, 3),
            Case("budget", input(listOf(goal("run", now = tue)), tue), emptyList(), tue, 3, budgets),
            Case("occupied", input(listOf(goal("run", now = tue)), tue), (1..7).map { club("e$it", it, 15 * 60, 8 * 60) }, tue, 1),
            Case("past", input(listOf(goal("run", now = late)), late), emptyList(), late, 1),
            Case("mixed", input(listOf(goal("run", now = mid)), mid), listOf(club("club", 2, 18 * 60, 5 * 60)), mid, 1),
            Case("short", input(listOf(goal("run", now = tue)), tue), listOf(club("club", 2, 15 * 60 + 20, 8 * 60 - 20)), tue, 1),
            Case("short-only", input(listOf(goal("run", now = tue)), tue, windows = listOf("15:00", "15:30")), listOf(club("club", 2, 15 * 60 + 20, 10)), tue, 1),
            Case("priority", input(listOf(goal("zzz", "Zed", priority = 9.0, now = tue), goal("aaa", "Aaa", quality = "strength", priority = 0.1, now = tue)), tue, windows = listOf("15:00", "15:30")), emptyList(), tue, 1),
            Case("selection", input(listOf(
                goal("aaa", priority = 5.0, now = tue),
                goal("bbb", quality = "strength", priority = 1.0, now = tue),
                goal("mmm", priority = 9.0, now = tue),
                goal("zzz", status = GoalStatus.PAUSED, now = tue),
                goal("yyy", quality = "mobility", now = tue),
            ), tue, coachGoalIds = setOf("mmm", "bbb")), emptyList(), tue, 2),
            Case("pref", input(listOf(goal("run", now = sun)), sun, activities = acts), emptyList(), sun, 7),
            Case("dst-autumn", input(listOf(goal("run", now = autumn)), autumn), listOf(club("night", 7, 2 * 60 + 30, 60)), autumn, 7),
            Case("dst-spring", input(listOf(goal("run", now = spring)), spring), listOf(club("night", 7, 2 * 60 + 30, 60)), spring, 7),
            Case("dst-window", input(listOf(goal("run", now = trans)), trans, windows = listOf("01:00", "06:00")), emptyList(), trans, 1),
            Case("contradiction", input(listOf(goal("run", now = n), goal("str", "str", quality = "strength", priority = 0.5, now = n)), n, windows = listOf("18:00", "19:00")), listOf(club("club", 4, 18 * 60, 60, ex)), n, 2),
            Case("no-goal", input(emptyList(), tue), listOf(club("judo", 2, 18 * 60, 90)), tue, 3),
            Case("climb", input(listOf(goal("run", now = tue)), tue), emptyList(), tue, 1, discipline = { SessionKind.CLIMB }),
        )
    }

    private fun plan(c: Case) = SportPlanner.plan(pack, c.input, c.engagements, c.now, c.horizon, c.weekly, c.discipline)

    private fun capturedText(): String {
        val body = buildString {
            cases().forEach { c ->
                append("===== ${c.name} =====\n")
                append(fingerprint(plan(c)))
                append('\n')
            }
        }
        val tue = at("2026-11-17", "08:00")
        val stableInput = input(listOf(goal("a-run", "Alpha", now = tue), goal("b-run", "Beta", now = tue)), tue)
        val again = SportPlanner.plan(pack, stableInput, emptyList(), tue, 3)
        val twice = SportPlanner.plan(pack, stableInput, emptyList(), tue, 3)
        return body + "STABLE ${fingerprint(again) == fingerprint(twice)}\n"
    }

    @Test
    fun decisionsKeepTheD22c283aTraceExceptTheObsoleteClimbTemplateSentence() {
        // CW-ENGINES-002, déjà sur #112 : « Aucun template » ne s'ajoute plus après une cause réelle.
        // L'empreinte de d22c283a portait encore cette phrase après le refus d'escalade.
        val expected = javaClass.getResource("/sportplanner-decisions-d22c283a.txt")!!.readText()
        // La trace historique n'est pas réécrite : la correction (k) remplace les phrases converties.
        assertEquals(Tutoiement.apply(expected), capturedText())
    }

    @Test
    fun attributionIsStructuredAndDoesNotReadSentences() {
        val plans = cases().associate { it.name to plan(it) }

        val one = plans.getValue("one-slot")
        assertEquals(listOf("a-run", "b-run"), one.examinedGoalIds)
        assertEquals(listOf("a-run", "b-run"), Coach.focusedGoals(cases().first { it.name == "one-slot" }.input).map { it.id })
        val placed = one.proposals.single()
        assertEquals("a-run", placed.placedForGoalId)
        assertFalse(placed.reason.contains("a-run"))
        assertEquals(listOf("a-run", "b-run"), placed.proposal.plan!!.goalsServed.map { it.id })
        val refused = one.refusals.single()
        assertEquals("b-run", refused.goalId)
        assertEquals(SportPlanner.PlanningRefusal.Code.NO_USABLE_SLOT, refused.code)
        assertEquals(true, refused.terminal)
        assertEquals(listOf(LocalDate.parse("2026-11-17")), refused.facts.holdingDays)
        assertEquals(listOf("a-run"), refused.facts.holdingGoalIds)
        assertNull(refused.facts.provenSubject)

        val two = plans.getValue("two-days")
        assertEquals(listOf("a-run", "b-target"), two.examinedGoalIds)
        assertEquals("a-run", two.proposals[0].placedForGoalId)
        assertTrue(two.proposals[0].proposal.plan!!.goalsServed.map { it.id }.containsAll(listOf("a-run", "b-target")))
        assertEquals("b-target", two.proposals[1].placedForGoalId)
        assertTrue(two.proposals[1].proposal.plan!!.goalsServed.none { it.id == "b-target" })
        assertTrue(two.refusals.isEmpty())

        val aero = plans.getValue("aerobic")
        assertTrue(aero.proposals.isEmpty())
        val aeroRefusal = aero.refusals.single()
        assertEquals("aero", aeroRefusal.goalId)
        assertEquals(SportPlanner.PlanningRefusal.Code.NO_COMPATIBLE_DISCIPLINE, aeroRefusal.code)
        assertEquals("aerobic", aeroRefusal.facts.quality)
        assertEquals(true, aeroRefusal.terminal)

        val budget = plans.getValue("budget")
        assertEquals("run", budget.proposals.single().placedForGoalId)
        assertEquals(LocalDate.parse("2026-11-19"), Instant.ofEpochMilli(budget.proposals.single().slot.startAt).atZone(paris).toLocalDate())
        assertTrue(budget.discarded.isEmpty())
        val budgetRefusals = budget.refusals
        assertEquals(2, budgetRefusals.size)
        assertTrue(budgetRefusals.all { it.goalId == "run" && it.code == SportPlanner.PlanningRefusal.Code.DECLARED_BUDGET_INSUFFICIENT && it.terminal == false })
        assertEquals(listOf(LocalDate.parse("2026-11-17"), LocalDate.parse("2026-11-18")), budgetRefusals.map { it.facts.slotDay })
        assertTrue(budgetRefusals.all { it.facts.declaredBudgetMinutes == 20 })
        assertTrue(budgetRefusals.all { it.facts.sessionOnDemandBlockers.orEmpty().any { b -> b.contains("Budget de 20 minutes insuffisant") } })

        val occupied = plans.getValue("occupied").refusals.single()
        assertEquals(SportPlanner.PlanningRefusal.Code.NO_USABLE_SLOT, occupied.code)
        assertEquals(16, occupied.facts.occupiedSlotStarts)
        assertNull(occupied.facts.pastSlotStarts)
        assertEquals("run", occupied.goalId)

        val past = plans.getValue("past").refusals.single()
        assertEquals(SportPlanner.PlanningRefusal.Code.SLOTS_ALREADY_PAST, past.code)
        assertEquals(16, past.facts.pastSlotStarts)
        assertNull(past.facts.occupiedSlotStarts)
        assertEquals(true, past.terminal)

        val mixed = plans.getValue("mixed").refusals.single()
        assertEquals(SportPlanner.PlanningRefusal.Code.OTHER, mixed.code)
        assertEquals(6, mixed.facts.pastSlotStarts)
        assertEquals(10, mixed.facts.occupiedSlotStarts)
        assertNull(mixed.facts.provenSubject)

        val short = plans.getValue("short").refusals.single()
        assertEquals(SportPlanner.PlanningRefusal.Code.OTHER, short.code)
        assertEquals(listOf(20), short.facts.observedGapMinutes)
        assertTrue((short.facts.occupiedSlotStarts ?: 0) > 0)

        val only = plans.getValue("short-only")
        assertTrue(only.proposals.isEmpty())
        assertTrue(only.discarded.single().contains("aucun créneau libre"))
        assertFalse(only.discarded.single().contains("trop court"))
        val onlyRefusal = only.refusals.single()
        assertEquals(SportPlanner.PlanningRefusal.Code.SLOT_TOO_SHORT, onlyRefusal.code)
        assertEquals(30, onlyRefusal.facts.minimumMinutes)
        assertEquals(listOf(20), onlyRefusal.facts.observedGapMinutes)

        val priority = plans.getValue("priority")
        assertEquals(listOf("aaa", "zzz"), priority.examinedGoalIds)
        assertTrue(cases().first { it.name == "priority" }.input.goals.first { it.id == "zzz" }.priority > cases().first { it.name == "priority" }.input.goals.first { it.id == "aaa" }.priority)
        assertEquals("aaa", priority.proposals.single().placedForGoalId)
        assertEquals("zzz", priority.refusals.single().goalId)
        assertEquals(listOf("aaa"), priority.refusals.single().facts.holdingGoalIds)

        val selection = cases().first { it.name == "selection" }
        val selected = plans.getValue("selection")
        assertEquals(listOf("bbb", "mmm"), selected.examinedGoalIds)
        assertEquals(selected.examinedGoalIds, Coach.focusedGoals(selection.input).map { it.id })
        assertEquals(listOf("bbb", "mmm"), selected.proposals.map { it.placedForGoalId })
        assertTrue(selected.refusals.isEmpty())

        val pref = plans.getValue("pref")
        assertEquals("run", pref.proposals.single().placedForGoalId)
        assertEquals("run", pref.proposals.single().dayPreference?.goalId)
        assertEquals(listOf(2), pref.proposals.single().dayPreference?.weekdays)

        listOf("dst-autumn", "dst-spring", "dst-window").forEach { name ->
            val p = plans.getValue(name)
            assertEquals("run", p.proposals.single().placedForGoalId)
            assertTrue(name, p.refusals.none { it.goalId != null })
        }
        val autumn = plans.getValue("dst-autumn").refusals.single()
        assertEquals(SportPlanner.PlanningRefusal.UnscopedSubject.CIVIL_TIME_UNRESOLVED, autumn.facts.provenSubject)
        assertEquals("AMBIGUOUS", autumn.facts.civilIssue)
        assertEquals(LocalDate.parse("2026-10-25"), autumn.facts.localDate)
        assertEquals(150, autumn.facts.localStartMinute)
        assertEquals(listOf("night"), autumn.facts.engagementIds)
        val springR = plans.getValue("dst-spring").refusals.single()
        assertEquals("NONEXISTENT", springR.facts.civilIssue)
        assertEquals(LocalDate.parse("2027-03-28"), springR.facts.localDate)
        val window = plans.getValue("dst-window").refusals.single()
        assertEquals(SportPlanner.PlanningRefusal.UnscopedSubject.CIVIL_WINDOW_HOUR_SKIPPED, window.facts.provenSubject)
        assertEquals(listOf("02:00", "02:30"), window.facts.skippedCivilHours)

        val contradiction = plans.getValue("contradiction")
        val global = contradiction.refusals.filter { it.goalId == null }.single()
        assertEquals(SportPlanner.PlanningRefusal.UnscopedSubject.CONTRADICTORY_EXCEPTIONS, global.facts.provenSubject)
        assertEquals(listOf("cx", "mv"), global.facts.exceptionIds)
        val byGoal = contradiction.refusals.filter { it.goalId != null }
        assertEquals(listOf("run", "str"), byGoal.map { it.goalId })
        assertTrue(byGoal.all { it.code == SportPlanner.PlanningRefusal.Code.NO_USABLE_SLOT && it.facts.provenSubject == null && it.facts.exceptionIds == null })

        val none = plans.getValue("no-goal")
        assertTrue(none.examinedGoalIds.isEmpty())
        assertTrue(none.proposals.isEmpty())
        assertTrue(none.refusals.isEmpty())
        assertTrue(none.discarded.isEmpty())
        assertEquals(1, none.occurrences.size)

        val climb = plans.getValue("climb")
        assertTrue(climb.proposals.isEmpty())
        val climbRefusal = climb.refusals.single()
        assertEquals("run", climbRefusal.goalId)
        assertEquals(SportPlanner.PlanningRefusal.Code.SESSION_ON_DEMAND_REFUSED, climbRefusal.code)
        assertEquals(true, climbRefusal.terminal)
        val blockers = climbRefusal.facts.sessionOnDemandBlockers!!
        assertEquals(listOf("Escalade : le catalogue ne définit aucune fiche technique d'escalade permettant une prescription structurée sûre (aucune compétence d'escalade supposée). La pratique libre d'escalade reste enregistrable dans le journal ; une prescription structurée exigerait des fiches techniques réelles au catalogue."), blockers)
        assertEquals(blockers.map { "Objectif run : $it" }, climb.discarded)
    }

    @Test
    fun theSameInputsProduceTheSameAttribution() {
        val c = cases().first { it.name == "budget" }
        assertEquals(plan(c), plan(c))
        val mixed = cases().first { it.name == "contradiction" }
        assertEquals(plan(mixed), plan(mixed))
    }

    @Test
    fun correctingOrRemovingTheActivityThatCreatedAPreferenceKeepsTheGoalAndChangesOnlyTheDay() {
        val sun = at("2026-11-15", "08:00")
        val day = 86_400_000L
        fun entry(id: String, a: Activity, recorded: Long, supersedes: String? = null, deleted: Boolean = false) =
            Entry(id, a.id, "activity", a.at, recorded, a.zone, Codec.json.encodeToString(Activity.serializer(), a), supersedes, deleted, "synthetic-fixture")
        val entries = mutableListOf<Entry>()
        weeklyTimes(DayOfWeek.TUESDAY, "18:00").forEachIndexed { k, tue ->
            val original = runAct("synthetic-fix-$k", tue - day)
            entries += entry("e-o-$k", original, original.at)
            entries += entry("e-c-$k", original.copy(at = tue), original.at + 1000, supersedes = "e-o-$k")
        }
        val corrected = Journal.visible(entries).filter { it.kind == "activity" }
            .map { Codec.json.decodeFromString(Activity.serializer(), it.payload) }
        val withPreference = SportPlanner.plan(pack, input(listOf(goal("run", now = sun)), sun, activities = corrected), emptyList(), sun, 7)
        val placed = withPreference.proposals.single()
        assertEquals("run", placed.placedForGoalId)
        assertEquals(listOf(2), placed.dayPreference?.weekdays)
        assertEquals(LocalDate.parse("2026-11-17"), Instant.ofEpochMilli(placed.slot.startAt).atZone(paris).toLocalDate())
        assertEquals(listOf("run"), withPreference.examinedGoalIds)

        corrected.forEachIndexed { k, a ->
            entries += entry("e-d-$k", a, a.at + 2000, supersedes = "e-c-$k", deleted = true)
        }
        val removed = Journal.visible(entries).filter { it.kind == "activity" }
            .map { Codec.json.decodeFromString(Activity.serializer(), it.payload) }
        assertTrue(removed.isEmpty())
        val before = input(listOf(goal("run", now = sun)), sun, activities = removed)
        val decisions = before.decisions.toList()
        val without = SportPlanner.plan(pack, before, emptyList(), sun, 7)
        assertEquals(decisions, before.decisions)
        assertEquals(removed, before.activities)
        val fallback = without.proposals.single()
        assertEquals("run", fallback.placedForGoalId)
        assertNull(fallback.dayPreference)
        assertEquals(LocalDate.parse("2026-11-15"), Instant.ofEpochMilli(fallback.slot.startAt).atZone(paris).toLocalDate())
        val fresh = SportPlanner.plan(pack, input(listOf(goal("run", now = sun)), sun), emptyList(), sun, 7)
        assertEquals(fingerprint(fresh), fingerprint(without))
        assertEquals(fresh.examinedGoalIds, without.examinedGoalIds)
        assertEquals(fresh.refusals, without.refusals)
    }

    /**
     * (k) Tutoiement des phrases moteur (CW-UX27-019) — la trace d22c283a est une base
     * HISTORIQUE : elle n'est pas réécrite. Chaque phrase convertie par le moteur est
     * remplacée explicitement, une à une ; rien d'autre n'est touché.
     */
    private object Tutoiement {
        private val REPLACEMENTS: List<Pair<String, String>> = listOf(
            "déplacement. Rétablissez cette" to "déplacement. Rétablis cette",
            "; élargissez l'horizon" to "; élargis l'horizon",
            "de vos modifications" to "de tes modifications",
            "que votre historique" to "que ton historique",
            "; confirmez l'heure" to "; confirme l'heure",
            "de vos engagements," to "de tes engagements,",
            "de vos engagements." to "de tes engagements.",
            "par vos engagements" to "par tes engagements",
            "de vos engagements" to "de tes engagements",
            "puis annulez-la ou" to "puis annule-la ou",
            "dans votre budget" to "dans ton budget",
            "ou élargissez les" to "ou élargis les",
            "ou déplacez-la à" to "ou déplace-la à",
            "de vos fenêtres" to "de tes fenêtres",
            "et vos fenêtres" to "et tes fenêtres",
            "; suspendez un" to "; suspends un",
        )

        fun apply(text: String): String {
            var out = text
            for ((from, to) in REPLACEMENTS) if (from in out) out = out.replace(from, to)
            return out
        }
    }
}
