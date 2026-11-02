package com.programmesport

import com.programmesport.chemin.c5.*
import java.time.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

/** Synthetic canonical history, real EASY solver; no physiological readiness or dose is inferred. */
class RunSessionsOnDemandD37Test {
    private val pack = ContentPack.load()
    private val zone = ZoneId.of("Europe/Paris")
    private val now = Instant.parse("2026-11-02T10:00:00Z").toEpochMilli()
    private val start = Instant.parse("2026-11-02T19:00:00Z").toEpochMilli()
    private val date = LocalDate.of(2026, 11, 2)
    private fun journal() = SelfJournal(Input(emptyList(), emptyList(), emptyList(),
        pack.equipment.map { it.copy(confirmed = true) }, Settings(timeZoneId = zone.id, easyPace = 390)))
    private fun base() = D37ExistingEasyOuting.from(RunSessionsOnDemand.explain(pack, journal().input, emptyList(), now,
        RunSessionsOnDemand.Kind.EASY, 45))!!
    private fun technical(base: D37ExistingEasyOuting) = TechnicalDescent.Request(start, zone.id,
        base.plan.steps.single { it.block == Block.MAIN }.id, "SYNTHETIC-marked-trail", true, true, true,
        TechnicalDescent.TerrainStage.DRY_ROLLING, true, false)
    private fun night() = NightRehearsal.Request(start, zone.id, "SYNTHETIC-known-route", date, true,
        NightRehearsal.Checklist(true, true, true, true), NightRehearsal.Fatigue.NOT_STRONG)
    private fun put(journal: SelfJournal, activity: Activity): SelfJournal = journal.copy(
        input = journal.input.copy(activities = journal.input.activities + activity), entries = journal.entries +
            Entry("revision-${activity.id}", activity.id, "activity", activity.at, now, zone.id, Codec.json.encodeToString(activity)))
    private fun activity(id: String, at: Long, steps: List<Step>, state: ActivityState = ActivityState.PLANNED) =
        Activity(id, "run", at, zone.id, sources = listOf(Source(Origin.MANUAL, "SYNTHETIC declaration", at = at)),
            targets = steps, state = state)
    private fun at(day: LocalDate) = day.atTime(20, 0).atZone(zone).toInstant().toEpochMilli()
    private fun volume(plan: Plan) = plan.steps.map { listOf(it.exercise, it.block, it.sets, it.reps, it.seconds,
        it.distanceM, it.load, it.rest, it.tempo, it.rir, it.perSide, it.hard) }

    @Test fun technicalDescentReplacesSegmentWithoutVolume() {
        val base = base(); val original = base.plan
        val result = RunSessionsOnDemand.technicalDescent(base, journal(), now, technical(base))
        assertTrue(result.blockers.toString(), result.applied)
        val changed = result.plan!!
        assertEquals(original.id, changed.id)
        assertEquals(volume(original), volume(changed))
        assertEquals(original.steps.size, changed.steps.size)
        assertEquals(Coach.estimateMinutes(original), Coach.estimateMinutes(changed))
        val segment = changed.steps.single { it.id.startsWith("d37-technical-v1/") }
        assertNull(segment.paceLow); assertNull(segment.paceHigh); assertNull(segment.presentation!!.pace)
        assertEquals(5, segment.instruction.lines().size)
        assertEquals(original.steps.filter { it.block != Block.MAIN }, changed.steps.filter { it.block != Block.MAIN })
        assertSame(original, result.original)
        assertFalse(result.writes)
    }

    @Test fun nightRehearsalKeepsDoseAndRequiresChecklist() {
        val base = base(); val original = base.plan
        val missing = RunSessionsOnDemand.nightRehearsal(base, journal(), now, night().copy(checklist = NightRehearsal.Checklist()))
        assertFalse(missing.applied); assertSame(original, missing.plan)
        val result = RunSessionsOnDemand.nightRehearsal(base, journal(), now, night())
        assertTrue(result.blockers.toString(), result.applied)
        assertEquals(original.id, result.plan!!.id)
        assertEquals(volume(original), volume(result.plan!!))
        original.steps.zip(result.plan!!.steps).forEach { (old, changed) ->
            assertEquals(old.paceLow, changed.paceLow); assertEquals(old.paceHigh, changed.paceHigh)
        }
        assertEquals(Coach.estimateMinutes(original), Coach.estimateMinutes(result.plan!!))
        assertFalse(result.writes)
    }

    @Test fun cadenceUsesDeclaredCivilNightsAndCanonicalPlansWithoutCountingThemAsCompleted() {
        val base = base()
        val marked = RunSessionsOnDemand.nightRehearsal(base, journal(), now, night()).plan!!
        val priorDate = date.minusDays(13)
        val priorSteps = marked.steps.map { if (it.id.startsWith("d37-night-v1/")) it.copy(id = it.id.replace(date.toString(), priorDate.toString())) else it }
        val prior = activity("prior-night", at(priorDate), priorSteps)
        val j = put(journal(), prior)
        // Canonical PLANNED heads reserve cadence even though training inputs exclude them.
        val withoutIntentsInTraining = j.copy(input = j.input.copy(activities = emptyList()))
        assertEquals(listOf(prior), D37PracticeHistory.canonical(withoutIntentsInTraining, now))
        assertFalse(RunSessionsOnDemand.nightRehearsal(base, withoutIntentsInTraining, now, night()).applied)
        assertFalse(RunSessionsOnDemand.nightRehearsal(base, j, now, night()).applied)
        assertTrue(RunSessionsOnDemand.nightRehearsal(base, j, now, night().copy(deadline = date.plusWeeks(7))).applied)
        assertEquals(14, NightRehearsal.cadenceDays(date, date.plusWeeks(8)))
        assertEquals(7, NightRehearsal.cadenceDays(date, date.plusDays(55)))
        assertEquals(14, NightRehearsal.cadenceDays(date, date.minusDays(1)))
        assertEquals(0, NightRehearsal.completedCount(j, now))
        val tombstone = j.copy(input = j.input.copy(activities = emptyList()), entries = listOf(
            Entry("deleted", prior.id, "activity", now, now, zone.id, "null", deleted = true)))
        assertTrue(RunSessionsOnDemand.nightRehearsal(base, tombstone, now, night()).applied)
    }

    @Test fun technicalCadenceWetUnknownTerrainAndPainRefuseWithoutChangingOriginal() {
        val base = base(); val request = technical(base)
        val marked = RunSessionsOnDemand.technicalDescent(base, journal(), now, request).plan!!
        val recent = put(journal(), activity("prior-descent", at(date.minusDays(6)), marked.steps))
        assertFalse(RunSessionsOnDemand.technicalDescent(base, recent, now, request).applied)
        val old = put(journal(), activity("prior-descent", at(date.minusDays(7)), marked.steps))
        assertTrue(RunSessionsOnDemand.technicalDescent(base, old, now, request).applied)
        listOf(request.copy(dry = false), request.copy(dry = null), request.copy(markedTrail = false),
            request.copy(markedTrail = null), request.copy(existingDescentDeclared = null),
            request.copy(stage = null), request.copy(stageExplicitlyConfirmed = false)).forEach {
            val report = RunSessionsOnDemand.technicalDescent(base, journal(), now, it)
            assertFalse(report.applied); assertNull(report.plan); assertSame(base.plan, report.original)
        }
        for (location in listOf("cheville", "genou")) {
            val j = journal().let { it.copy(input = it.input.copy(pain = listOf(Pain("pain", location, "gauche", 3,
                now - 1, "SYNTHETIC active", emptySet())))) }
            assertFalse(RunSessionsOnDemand.technicalDescent(base, j, now, request).applied)
        }
    }

    @Test fun hardTomorrowPreventsDescentAndHardDayBeforeTheDeclaredNightPreventsNightEvenAfterMidnight() {
        val base = base(); val hard = base.plan.steps.map { if (it.block == Block.MAIN) it.copy(hard = true) else it }
        val tomorrow = put(journal(), activity("hard-tomorrow", at(date.plusDays(1)), hard))
        assertFalse(RunSessionsOnDemand.technicalDescent(base, tomorrow, now, technical(base)).applied)
        val today = put(journal(), activity("hard-today", now - 1000, hard, ActivityState.COMPLETED))
        assertFalse(RunSessionsOnDemand.nightRehearsal(base, today, now, night()).applied)
        assertFalse(RunSessionsOnDemand.nightRehearsal(base, today, now,
            night().copy(startAt = date.plusDays(1).atTime(0, 30).atZone(zone).toInstant().toEpochMilli())).applied)
    }

    @Test fun strongFatigueAndOnlyAlreadyReadAuthorizedShortSleepWithdrawNightWithoutAnyNewHealthRead() {
        val base = base()
        assertFalse(RunSessionsOnDemand.nightRehearsal(base, journal(), now, night().copy(fatigue = NightRehearsal.Fatigue.STRONG)).applied)
        val signal = D37ShortSleepSignal(now - 1000, date, true, true)
        val request = night().copy(sleep = signal)
        assertTrue(RunSessionsOnDemand.nightRehearsal(base, journal(), now, request).applied)
        val authorized = journal().let { it.copy(input = it.input.copy(settings = it.input.settings.copy(assistantHealthAccess = true)),
            health = HealthReadGrant.window(0, now + 1)) }
        assertFalse(RunSessionsOnDemand.nightRehearsal(base, authorized, now, request).applied)
        assertTrue(RunSessionsOnDemand.nightRehearsal(base, authorized, now, request.copy(sleep = signal.copy(alreadyRead = false))).applied)
        assertTrue(RunSessionsOnDemand.nightRehearsal(base, authorized, now, request.copy(sleep = signal.copy(at = now + 1))).applied)
    }

    @Test fun inconsistentHeadsAndNonEasyIntentNeverBecomeAUsablePractice() {
        val easy = RunSessionsOnDemand.explain(pack, journal().input, emptyList(), now, RunSessionsOnDemand.Kind.EASY, 45)
        val changedIntents = easy.copy(intents = easy.intents.mapValues { (_, value) -> value.copy(effort = StepPrescriptions.Effort.HARD) })
        assertNull(D37ExistingEasyOuting.from(changedIntents))
        val base = base()
        val ghost = activity("ghost", now - 1, base.plan.steps)
        val inconsistent = journal().copy(input = journal().input.copy(activities = listOf(ghost)))
        assertFalse(RunSessionsOnDemand.nightRehearsal(base, inconsistent, now, night()).applied)
        assertFalse(RunSessionsOnDemand.technicalDescent(base, inconsistent, now, technical(base)).applied)
    }

    @Test fun technicalPracticeAlsoHonoursTheCanonicalD35RecoveryReservationWithoutInventingDose() {
        val base = base()
        val step = base.plan.steps.single { it.block == Block.MAIN }.copy(id = D35Downhill.SEGMENT, seconds = 600)
        fun reserved(days: Long) = put(journal(), activity("SYNTHETIC-D35-reservation", at(date.minusDays(days)), listOf(step)))
            .let { it.copy(input = it.input.copy(activities = emptyList())) }
        val tooClose = RunSessionsOnDemand.technicalDescent(base, reserved(6), now, technical(base))
        assertFalse(tooClose.applied)
        assertTrue(tooClose.blockers.toString(), tooClose.blockers.any { "7 jours" in it })
        val spaced = RunSessionsOnDemand.technicalDescent(base, reserved(7), now, technical(base))
        assertTrue(spaced.blockers.toString(), spaced.applied)
        assertEquals(volume(base.plan), volume(spaced.plan!!))
        assertTrue(reserved(6).tests.isEmpty()) // Reservation is not a new measurement or a dosing reference.
    }
}
