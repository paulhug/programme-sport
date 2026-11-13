package com.programmesport.experience.training

import com.programmesport.*
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class NextSessionComparisonTest {
    private val pack = ContentPack.load()
    private val exercises = pack.exercises.associateBy { it.id }
    private val work = Step("work", "wall_pushup", Block.MAIN, 2, reps = 8, rest = 60,
        load = Load(LoadKind.OBJECT, 20.0, "object"), instruction = "", purpose = "")
    private val warm = work.copy(id = "warm", block = Block.WARMUP, sets = 1, load = work.load.copy(kg = 5.0))
    private val prep = warm.copy(id = "prep", block = Block.MAIN, prepares = work.id)
    private val plan = Plan("source-plan", "Source synthétique", "strength", listOf(warm, prep, work))
    private fun result(step: Step, id: String = step.id, ordinal: Int = 1) = SetResult(id, step.id, step.exercise,
        step.block, ordinal, 1100 + ordinal.toLong(), step.load, reps = step.reps)
    private fun source(records: List<SetResult>) = Session("source", plan, 1000, null, stage = Stage.COMPLETE,
        actual = records, finished = 2000)
    private fun compare(s: Session, next: Step = work.copy(id = "proposed", sets = 3), now: Long = 2_000) =
        NextSessionComparison.of(s, Plan("next", "Proposition", "strength", listOf(next)), exercises, now)

    @Test fun warmupsAndSpecificPreparationNeverBecomeTheRealizedWorkBaseline() {
        val a = result(work, "work-a").copy(reps = 8)
        val b = result(work, "work-b", 2).copy(reps = 6, load = work.load.copy(kg = 25.0), rpe = 8.5)
        val s = source(listOf(result(warm), result(prep), a, b))
        val row = compare(s).single()
        assertEquals(work.id, row.sourceStepId)
        assertEquals(listOf(a.id, b.id), row.sourceResultIds)
        assertTrue(row.beforeFr, row.beforeFr.contains("8 rép.") && row.beforeFr.contains("20 kg"))
        assertTrue(row.beforeFr, row.beforeFr.contains("6 rép.") && row.beforeFr.contains("25 kg"))
        assertFalse(row.beforeFr, row.beforeFr.contains("· 5 kg"))
        assertFalse(row.beforeFr, row.beforeFr.contains("2 × 6"))
        assertEquals(listOf(result(warm), result(prep), a, b), s.actual)
    }

    @Test fun fullLoadAndSideConventionsStayVisibleAndCannotBeCalledComparable() {
        val pair = result(work).copy(load = Load(LoadKind.PAIR, 10.0, "pair"), perSide = true)
        val row = compare(source(listOf(pair)), work.copy(load = Load(LoadKind.BAR_TOTAL, 20.0, "bar", 15.0))).single()
        assertTrue(row.beforeFr, row.beforeFr.contains("par main") && row.beforeFr.contains("par côté"))
        assertTrue(row.afterFr, row.afterFr.contains("barre comprise"))
        assertTrue(requireNotNull(row.noticeFr), requireNotNull(row.noticeFr).contains("non comparables"))
        assertFalse(row.beforeFr.contains("+"))
    }

    @Test fun repCountsFromDifferentWindowsNeverAcquireAnInventedCadence() {
        val r = result(work).copy(reps = 20, seconds = 180)
        val row = compare(source(listOf(r)), work.copy(seconds = 120)).single()
        assertTrue(requireNotNull(row.noticeFr), requireNotNull(row.noticeFr).contains("Fenêtres de durée différentes"))
        assertTrue(row.beforeFr.contains("20 rép."))
        assertFalse(row.beforeFr.contains("/min"))
        val absent = compare(source(listOf(r.copy(seconds = null))), work.copy(seconds = 120)).single()
        assertTrue(absent.noticeFr!!.contains("Durée réalisée absente"))
    }

    @Test fun correctionWithdrawalPartialAndCalibrationUseCurrentSourcesWithoutCreditingAGain() {
        val retained = result(work, "retained").copy(reps = 5, context = "calibration")
        val s = source(listOf(retained)).copy(stage = Stage.ABORTED, plan = plan.copy(calibration = true),
            corrections = listOf(SessionCorrection("edit", ActionKind.EDIT_RESULT.name, 1500, retained.id),
                SessionCorrection("undo", ActionKind.UNDO_LAST.name, 1600, "removed")))
        val row = compare(s).single()
        assertEquals(listOf(retained.id), row.sourceResultIds)
        assertTrue(row.beforeFr.contains("5 rép."))
        assertTrue(requireNotNull(row.noticeFr).contains("partielle"))
        assertTrue(requireNotNull(row.noticeFr).contains("aucun record"))
        assertTrue(requireNotNull(row.noticeFr).contains("aucun gain"))
        assertEquals(s, s.copy())
    }

    @Test fun invalidOrOutOfSessionRecordsExposeTheirSourceWithoutInventingAMeasure() {
        val outside = result(work, "outside").copy(at = 999, reps = 999)
        val row = compare(source(listOf(outside))).single()
        assertEquals(listOf(outside.id), row.sourceResultIds)
        assertFalse(row.beforeFr.contains("999"))
        assertTrue(requireNotNull(row.noticeFr).contains("date non exploitables"))
        assertTrue(compare(source(listOf(outside)).copy(finished = null)).isEmpty())
    }

    @Test fun aFutureFinishedTimeDoesNotTurnFutureRecordsIntoComparisonFacts() {
        val future = result(work, "future").copy(at = 1_900, reps = 99)
        val row = compare(source(listOf(future)), now = 1_500).single()
        assertEquals(listOf(future.id), row.sourceResultIds)
        assertEquals("Aucune série exploitable pour cette comparaison.", row.beforeFr)
        assertTrue(requireNotNull(row.noticeFr).contains("date non exploitables"))
    }

    @Test fun reportDeltasRetainSmallExactDecimalsAndRefuseLoadConventionChanges() {
        val prescribed = work.copy(load = Load(LoadKind.OBJECT, 0.1, "object"), distanceM = 0.1)
        val actual = result(prescribed).copy(load = prescribed.load.copy(kg = 0.1001), distanceM = 0.3)
        val delta = TrainingReports.delta(prescribed, actual)!!
        assertTrue(delta, delta.contains("+0,0001 kg"))
        assertTrue(delta, delta.contains("+0,2 m"))
        val incompatible = TrainingReports.delta(prescribed, actual.copy(load = Load(LoadKind.PAIR, 0.1001, "pair")))!!
        assertTrue(incompatible.contains("non comparable"))
        assertFalse(incompatible.contains("+0,0001 kg"))
        assertTrue(requireNotNull(TrainingReports.delta(prescribed, actual.copy(distanceM = Double.NaN))).contains("non exploitable"))
    }

    @Test fun retiredWorkStillCountsInTheSummaryAndRirIsNotConvertedIntoRpe() {
        val replacement = work.copy(id = "replacement", sets = 1)
        val original = result(work).copy(rir = 3)
        val replacementResult = result(replacement).copy(rir = 2)
        val s = source(listOf(original, replacementResult)).copy(plan = plan.copy(steps = listOf(work, replacement)),
            retired = setOf(work.id), initialPlan = plan.copy(steps = listOf(work)))
        val scene = NextSportSessionBinding.of(pack, Input(emptyList(), emptyList(), emptyList(), emptyList(), Settings()),
            3000, s, 45, zone = ZoneId.of("Europe/Paris"))
        val summary = requireNotNull(scene.doneSummaryFr)
        assertTrue(summary, summary.contains("2 séries faites sur 2"))
        assertTrue(summary, summary.contains("effort ressenti non noté") && summary.contains("RPE"))
        assertTrue(summary, summary.contains("réserve déclarée (RIR) sur 2 séries"))
        assertTrue(s.actual.all { it.rpe == null })
    }

    @Test fun anUnrelatedFirstPlanAndAnIncompatibleReferenceDoNotBecomeInventedGains() {
        val zone = ZoneId.of("Europe/Paris")
        val upcoming = Upcoming("Prochaine séance", 4000, "next")
        val plain = Plan("next", "Proposition", "strength", listOf(work))
        val first = NextAfterSession.of("source", true, false, upcoming, plain, { it }, zone, 3000)
        assertEquals(NextChange.UNCHANGED, first.change)
        assertTrue(first.changeFr.contains("aucun ajustement"))
        assertFalse(first.changeFr.contains("part de ce que tu viens de faire"))
        val incompatible = work.copy(load = Load(LoadKind.PAIR, 20.0, "pair"), perSide = true,
            adjustment = PrescriptionAdjustment("increase", "Différence synthétique", listOf("source"),
                DoseReference(2, 8, load = Load(LoadKind.BAR_TOTAL, 10.0, "bar", 5.0), rest = 60)))
        val related = NextAfterSession.of("source", false, false, upcoming, plain.copy(steps = listOf(incompatible)), { it }, zone, 3000)
        assertEquals(NextChange.CHANGED, related.change)
        assertTrue(related.changeFr, related.changeFr.contains("convention"))
        assertFalse(related.changeFr, related.changeFr.contains("+10"))
        val preview = PlanPreviews.of(plain.copy(steps = listOf(incompatible)), exercises, zone).blocks.flatMap { it.steps }.single()
        assertNull(preview.whyFr)
        assertTrue(requireNotNull(preview.changeFr).contains("convention"))
        assertFalse(requireNotNull(preview.changeFr).contains("+10"))
    }
}
