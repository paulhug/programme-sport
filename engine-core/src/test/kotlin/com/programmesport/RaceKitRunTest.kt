package com.programmesport

import com.programmesport.chemin.c5.D37ExistingEasyOuting
import java.time.Instant
import java.time.ZoneId
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class RaceKitRunTest {
    private val f = LoadedCarryFixture()
    private fun goal(deadline: Long? = f.now + 40 * f.day) = Goal("SYNTHETIC-race-goal", "SYNTHETIC declared race", "run",
        "run_5k_seconds", null, "s", 1.0, deadline, GoalStatus.ACTIVE, f.now - 1000, f.now - 1000)
    private fun journal(extra: List<Activity> = emptyList(), goal: Goal = goal(), pain: List<Pain> = emptyList()) =
        f.journal(listOf(f.walk("SYNTHETIC-real-run", 2400, at = f.now - 2 * f.day, sport = "run")) + extra, goals = listOf(goal), pain = pain)
    private fun base(j: SelfJournal) = requireNotNull(D37ExistingEasyOuting.from(
        RunSessionsOnDemand.explain(f.pack, j.input, emptyList(), f.now, RunSessionsOnDemand.Kind.EASY, 45)))
    private fun request(j: SelfJournal, kg: Double? = 3.0): RaceKitRequest {
        val head = j.entries.single { it.kind == "goal" }
        return RaceKitRequest(kg, SourceRef("goal", head.entity, head.id, head.at), f.heat())
    }
    private fun apply(j: SelfJournal, base: D37ExistingEasyOuting, r: RaceKitRequest = request(j)) =
        RaceKitRun.apply(f.pack, base, j, f.now, f.now, r)

    @Test fun raceKitRunKeepsDoseAndCaps3kg() {
        val j = journal(); val base = base(j); val original = base.plan
        val bytes = Codec.json.encodeToString(original)
        val before = j.toString()
        val report = apply(j, base)
        assertTrue(report.blockers.toString(), report.applied)
        assertSame(original, report.plan); assertSame(original, report.original)
        assertEquals(bytes, Codec.json.encodeToString(report.plan!!))
        assertEquals(3.0, report.carriedKg!!, 0.0)
        assertEquals(Coach.estimateMinutes(original), Coach.estimateMinutes(report.plan!!))
        for (kg in listOf(null, 0.0, -1.0, 3.0001, Double.NaN)) {
            val blocked = apply(j, base, request(j, kg))
            assertFalse(blocked.applied); assertNull(blocked.plan)
        }
        assertFalse(report.writes); assertEquals(before, j.toString())
        assertTrue(report.sources.any { it.kind == "goal" && it.revision == "revision-goal-SYNTHETIC-race-goal" })
    }

    @Test fun anExactFutureCanonicalDeadlineIsRequiredStrictlyInsideTwelveWeeks() {
        for (deadline in listOf<Long?>(null, f.now - 1, f.now, f.now + 84 * f.day)) {
            val j = journal(goal = goal(deadline))
            assertFalse(apply(j, base(j)).applied)
        }
        val close = journal(goal = goal(f.now + 84 * f.day - 1))
        assertTrue(apply(close, base(close)).blockers.toString(), apply(close, base(close)).applied)
        val j = journal(); val b = base(j)
        assertFalse(apply(j, b, request(j).copy(deadline = null)).applied)
        assertFalse(apply(j, b, request(j).copy(deadline = request(j).deadline!!.copy(revision = "stale"))).applied)
        val prose = journal(goal = goal(null).copy(notes = "Course dans six semaines"))
        assertFalse(apply(prose, base(prose)).applied)
    }

    @Test fun plannedAndActualCarriedRunsUseSevenDaySpacingButFutureCompletionsAreNotHistory() {
        val planned = f.walk("SYNTHETIC-planned-kit", 2400, 2.0, f.now + 6 * f.day, "run", ActivityState.PLANNED)
        val plannedJournal = journal(listOf(planned))
        assertTrue(plannedJournal.input.activities.none { it.id == planned.id })
        assertFalse(apply(plannedJournal, base(plannedJournal)).applied)
        val actual = planned.copy(at = f.now - 6 * f.day, state = ActivityState.COMPLETED)
        val actualJournal = journal(listOf(actual))
        assertFalse(apply(actualJournal, base(actualJournal)).applied)
        val boundary = actual.copy(at = f.now - 7 * f.day)
        val boundaryJournal = journal(listOf(boundary))
        assertTrue(apply(boundaryJournal, base(boundaryJournal)).blockers.toString(), apply(boundaryJournal, base(boundaryJournal)).applied)
        val future = journal(listOf(planned.copy(state = ActivityState.COMPLETED)))
        assertTrue(apply(future, base(journal())).blockers.toString(), apply(future, base(journal())).applied)
    }

    @Test fun currentPainHeatUnknownAndChangedSourceWithdrawTheKitWithoutEditingTheExistingRun() {
        val j = journal(); val base = base(j)
        val strong = request(j).copy(heat = f.heat().copy(heat = LoadedHeat.STRONG))
        assertFalse(apply(j, base, strong).applied)
        assertFalse(apply(j, base, request(j).copy(heat = null)).applied)
        for (zone in listOf("dos", "hanche", "genou", "pied")) {
            val pain = Pain("SYNTHETIC-kit-pain", zone, "left", 1, f.now - 100, "effort", emptySet())
            assertFalse(zone, apply(journal(pain = listOf(pain)), base).applied)
        }
        val revoked = j.copy(entries = j.entries.map { if (it.kind == "goal") it.copy(id = "new-goal-head") else it })
        assertFalse(apply(revoked, base, request(j)).applied)
        assertSame(base.plan, apply(j, base, strong).original)
    }

    @Test fun theTransformNeverManufacturesAnEasyBaseOrConvertsStrengthCarryingIntoARun() {
        val j = journal()
        val missing = RunSessionsOnDemand.explain(f.pack, j.input, emptyList(), f.now, RunSessionsOnDemand.Kind.TEMPO, 45)
        assertNull(D37ExistingEasyOuting.from(missing))
        val farmer = f.walk("SYNTHETIC-farmer", 3600, 30.0, f.now - f.day, "strength")
        val withStrength = journal(listOf(farmer))
        val before = withStrength.toString()
        val report = apply(withStrength, base(withStrength), request(withStrength, 3.1))
        assertFalse(report.applied); assertNull(report.plan)
        assertEquals(before, withStrength.toString())
    }

    @Test fun absentZoneUsesThePhoneDayWhileADeclaredZoneAndUnknownConditionsStayExact() {
        val phone = ZoneId.of("Pacific/Kiritimati")
        val initial = journal()
        val settings = initial.input.settings.copy(timeZoneId = null)
        val j = initial.copy(input = initial.input.copy(settings = settings), entries = initial.entries.map {
            if (it.kind == "settings") it.copy(payload = Codec.json.encodeToString(settings)) else it })
        val b = base(j)
        val heat = LoadedHeatSignal(Instant.ofEpochMilli(f.now).atZone(phone).toLocalDate(), LoadedHeat.NOT_STRONG)
        val report = RaceKitRun.apply(f.pack, b, j, f.now, f.now, request(j).copy(heat = heat), phone)
        assertTrue(report.blockers.toString(), report.applied); assertSame(b.plan, report.plan)
        assertNull(j.input.settings.timeZoneId)
        assertFalse(RaceKitRun.apply(f.pack, b, j, f.now, f.now, request(j).copy(heat = f.heat()), phone).applied)
        assertFalse(RaceKitRun.apply(f.pack, b, j, f.now, f.now, request(j).copy(heat = null), phone).applied)
        assertTrue(RaceKitRun.apply(f.pack, base(initial), initial, f.now, f.now, request(initial), phone).applied)
    }

    @Test fun theNextKitDateChainsActualAndPlannedRunsAndIgnoresFutureCompletions() {
        val actual = f.walk("SYNTHETIC-kit-actual", 2400, 2.0, f.now - 6 * f.day, "run")
        val first = f.walk("SYNTHETIC-kit-first", 2400, 2.0, f.now + 7 * f.day, "run", ActivityState.PLANNED)
        val second = f.walk("SYNTHETIC-kit-second", 2400, 2.0, f.now + 20 * f.day, "run", ActivityState.PLANNED)
        val future = f.walk("SYNTHETIC-kit-future-completed", 2400, 2.0, f.now + 30 * f.day, "run")
        val j = journal(listOf(actual, first, second, future)); val b = base(j)
        val report = apply(j, b)
        assertFalse(report.applied)
        assertEquals("Prochaine sortie avec sac possible le 13 décembre 2026 à 12:00.", report.blockers.single())
        assertTrue(report.sources.any { it.id == second.id }); assertFalse(report.sources.any { it.id == future.id })
        val nextAt = f.now + 27 * f.day
        val next = RaceKitRun.apply(f.pack, b, j, f.now, nextAt, request(j).copy(heat = f.heat(nextAt)))
        assertTrue(next.blockers.toString(), next.applied); assertSame(b.plan, next.plan)
    }
}
