package com.programmesport.chemin.c5

import com.programmesport.*
import java.time.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

/** Integration boundary only: actual D35 solver and guards, synthetic canonical facts. */
class D37DownhillBoundaryTest {
    private val pack = ContentPack.load()
    private val now = Instant.parse("2026-11-02T10:00:00Z").toEpochMilli()
    private val start = now + 3600000
    private val condition = ManualProtocolConditions("run_continuous_minutes", terrain = "road")
    private fun journal(): SelfJournal {
        val result = TestResult("SYNTHETIC-continuous", condition.protocol, 60.0, now - 1000, true, true,
            context = "standardized", version = D35ManualProtocols.VERSION, conditions = D35ManualProtocols.benchmarkConditions(condition))
        val head = Entry("SYNTHETIC-test-head", result.id, "test", result.at, result.at, "UTC", Codec.json.encodeToString(result))
        return SelfJournal(Input(emptyList(), emptyList(), emptyList(), pack.equipment.map { it.copy(confirmed = true) },
            Settings(timeZoneId = "UTC", easyPace = 390, coachMaxMinutes = 60)), tests = listOf(result), entries = listOf(head))
    }
    private fun existing(journal: SelfJournal): D37ExistingEasyOuting = requireNotNull(D37ExistingEasyOuting.fromDownhill(
        RunSessionsOnDemand.downhillExposure(pack, journal, now, D35Downhill.Request("road", 8.0, false))))
    private fun technical(base: D37ExistingEasyOuting, journal: SelfJournal) = RunSessionsOnDemand.technicalDescent(base, journal, now,
        TechnicalDescent.Request(start, "UTC", D35Downhill.SEGMENT, "SYNTHETIC-marked-descent", true, true, true,
            TechnicalDescent.TerrainStage.DRY_ROLLING, true, false)).also { assertTrue(it.blockers.toString(), it.applied) }.plan!!

    @Test fun transformedExistingD35SegmentStillPassesItsExactLegacyPlacementGuard() {
        val journal = journal(); val base = existing(journal)
        val technical = technical(base, journal)
        val night = RunSessionsOnDemand.nightRehearsal(base, journal, now, NightRehearsal.Request(start, "UTC",
            "SYNTHETIC-known-route", LocalDate.of(2026, 11, 2), true, NightRehearsal.Checklist(true, true, true, true),
            NightRehearsal.Fatigue.UNKNOWN)).also { assertTrue(it.blockers.toString(), it.applied) }.plan!!
        val plans = listOf(technical, night)
        val before = Codec.json.encodeToString(plans)
        val failures = plans.flatMap { D35Downhill.placementBlockers(it, journal, now, start) }
        assertEquals(failures.toString(), emptyList<String>(), failures)
        assertEquals(before, Codec.json.encodeToString(plans))
        for (plan in plans) {
            val step = plan.steps.single { D37PracticeMarkers.read(it.id)?.originalStepId == D35Downhill.SEGMENT }
            val wrongDose = plan.copy(steps = plan.steps.map { if (it === step) it.copy(seconds = 601) else it })
            assertTrue(D35Downhill.placementBlockers(wrongDose, journal, now, start).isNotEmpty())
            val unknownVersion = plan.copy(steps = plan.steps.map { if (it === step) it.copy(id = it.id.replace("-v1/", "-v2/")) else it })
            assertTrue(D35Downhill.placementBlockers(unknownVersion, journal, now, start).isNotEmpty())
            val ambiguous = plan.copy(steps = plan.steps + step.copy(id = D35Downhill.SEGMENT))
            assertTrue(D35Downhill.placementBlockers(ambiguous, journal, now, start).isNotEmpty())
        }
    }

    @Test fun canonicalPlannedTechnicalDescentStillReservesD35SpacingWithoutProvingAnyLevel() {
        val journal = journal(); val plan = technical(existing(journal), journal)
        val intent = Activity("SYNTHETIC-planned-technical", "run", start, "UTC", duration = Coach.estimateMinutes(plan) * 60L,
            sources = listOf(Source(Origin.MANUAL, "SYNTHETIC-explicit", at = now)), targets = plan.steps, state = ActivityState.PLANNED)
        val head = Entry("SYNTHETIC-planned-head", intent.id, "activity", intent.at, now, "UTC", Codec.json.encodeToString(intent))
        val canonical = journal.copy(entries = journal.entries + head) // PLANNED intentionally absent from training inputs.
        val next = RunSessionsOnDemand.downhillExposure(pack, canonical, now, D35Downhill.Request("road", 8.0, false))
        assertNull("A future technical exposure must reserve the existing D35 recovery spacing.", next.plan)
        assertTrue(next.blockers.any { "7 jours" in it })
        assertTrue(D35Downhill.spacingBlockers(canonical, now, start).any { "7 jours" in it })
        assertTrue(canonical.tests.single().protocol == "run_continuous_minutes")
    }

    @Test fun observedTechnicalWorkAndAdmissibleJ2NeverBecomeAStrictD35ProgressionReference() {
        val journal = journal()
        val plan = technical(existing(journal), journal)
        val step = plan.steps.single { D37PracticeMarkers.read(it.id)?.originalStepId == D35Downhill.SEGMENT }
        val at = now - 8 * 86_400_000L
        val activity = Activity("SYNTHETIC-observed-technical", "run", at, "UTC", duration = 3000,
            sources = listOf(Source(Origin.MANUAL, "SYNTHETIC actual report", at = at)), targets = listOf(step),
            sets = listOf(SetResult("SYNTHETIC-done", step.id, "run", Block.MAIN, 1, at + 1000,
                step.load, seconds = 600, techniqueOk = true)), state = ActivityState.COMPLETED,
            reviewState = ReviewState.VERIFIED)
        val j2 = D35Downhill.j2Observation("SYNTHETIC-j2", activity.id, 2.0, at + 2 * 86_400_000L, "UTC", "SYNTHETIC voluntary score")
        fun facts(a: Activity) = journal.copy(input = journal.input.copy(activities = listOf(a)), observations = listOf(j2),
            entries = journal.entries + Entry("SYNTHETIC-observed-head", a.id, "activity", a.at, a.at, "UTC", Codec.json.encodeToString(a)) +
                Entry("SYNTHETIC-j2-head", j2.id, "observation", j2.at, j2.at, "UTC", Codec.json.encodeToString(j2)),
            health = HealthReadGrant.window(0, now + 1))
        val technicalFacts = facts(activity)
        val next = RunSessionsOnDemand.downhillExposure(pack, technicalFacts, now, D35Downhill.Request("road", 8.0, false))
        assertNotNull(next.blockers.toString(), next.plan)
        assertEquals(600, next.plan!!.steps.single { it.id == D35Downhill.SEGMENT }.seconds)
        assertFalse(next.sources.any { it.kind == "observation" && it.id == j2.id })
        // Positive control: the original, strict D35 identity can still use this exact J2 and progress.
        val strict = activity.copy(targets = listOf(step.copy(id = D35Downhill.SEGMENT)),
            sets = activity.sets.map { it.copy(step = D35Downhill.SEGMENT) })
        val progressed = RunSessionsOnDemand.downhillExposure(pack, facts(strict), now, D35Downhill.Request("road", 8.0, false))
        assertNotNull(progressed.blockers.toString(), progressed.plan)
        assertEquals(900, progressed.plan!!.steps.single { it.id == D35Downhill.SEGMENT }.seconds)
        assertTrue(progressed.sources.any { it.kind == "observation" && it.id == j2.id })
    }
}
