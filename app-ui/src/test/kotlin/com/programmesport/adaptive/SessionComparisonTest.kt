package com.programmesport.adaptive

import com.programmesport.*
import com.programmesport.experience.training.*
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class SessionComparisonTest {
    private val work = Step("work", "bench", Block.MAIN, 3, reps = 8,
        load = Load(LoadKind.OBJECT, 20.0, "object"), rest = 60, instruction = "", purpose = "")
    private val warm = work.copy(id = "warm", block = Block.WARMUP, sets = 1, reps = 5, load = Load(LoadKind.BODYWEIGHT))
    private val preparation = work.copy(id = "preparation", sets = 1, reps = 5, load = work.load.copy(kg = 5.0), prepares = work.id)
    private val plan = Plan("plan", "Séance synthétique", "strength", listOf(warm, preparation, work))
    private val exercise = Exercise("bench", "Développé couché", "Développé couché", emptyList(), "strength", emptySet(),
        emptyMap(), emptyMap(), emptySet(), Technique("", "", "", "", "", "", ""))
    private val exercises = mapOf(exercise.id to exercise)
    private fun result(step: Step, id: String, ordinal: Int = 1) = SetResult(id, step.id, step.exercise, step.block,
        ordinal, 1_100 + ordinal.toLong(), step.load, reps = step.reps)
    private fun session(results: List<SetResult>) = SessionReducer.start("session", plan, 1_000).copy(
        actual = results, finished = 2_000, stage = Stage.ABORTED)
    private fun compare(session: Session, now: Long = 2_000) = sessionComparison(session, TrainingReports.of(session, exercises,
        DurationView.Unknown("sans mesure"), ZoneId.of("Europe/Paris")), now)

    @Test fun warmupAndSpecificPreparationStaySeparateFromWorkAndUnknownBodyMass() {
        val s = session(listOf(result(warm, "warm-result"), result(preparation, "preparation-result"), result(work, "work-result")))
        val blocks = compare(s)
        val warmup = blocks.single { it.role == ComparisonRole.WARMUP }
        val main = blocks.single { it.role == ComparisonRole.WORK }
        assertEquals(2, warmup.validatedSets)
        assertEquals(2, warmup.initialSets)
        assertEquals(1, main.validatedSets)
        assertEquals(3, main.retainedSets)
        val bodyweight = warmup.rows.single { it.stepId == warm.id }.actualFactsFr.joinToString("\n")
        assertTrue(bodyweight.contains("poids du corps n’est pas chiffré"))
        assertFalse(bodyweight.contains("100 kg"))
        assertTrue(warmup.rows.all { it.askPrompt.startsWith("Explique le rôle") })
    }

    @Test fun correctedPartialWorkUsesItsCurrentDoseAndDeclaredEffortWithoutClaimingARecord() {
        val recorded = result(work, "corrected").copy(reps = 6, rpe = 9.0, techniqueOk = false, context = "fatigue")
        val s = session(listOf(recorded)).copy(corrections = listOf(SessionCorrection("edit", ActionKind.EDIT_RESULT.name, 1_500, recorded.id)))
        val row = compare(s).single { it.role == ComparisonRole.WORK }.rows.single()
        assertTrue(row.statusFr.startsWith("Partiel"))
        assertTrue(row.actualFactsFr.any { it.contains("Répétitions cumulées : 6") })
        assertTrue(row.actualFactsFr.any { it == "RPE déclarés : 9/10." })
        assertTrue(row.signalsFr.any { it.contains("corrigée") })
        assertTrue(row.signalsFr.any { it.contains("Effort élevé déclaré") })
        assertTrue(row.signalsFr.any { it.contains("fatigue déclarée") })
        assertEquals(listOf(recorded.id), row.sourceResultIds)
        assertFalse(row.askPrompt.contains("20"))
        assertFalse(row.askPrompt.contains("minutes"))
        assertFalse(row.actualFactsFr.any { it.contains("record", ignoreCase = true) })
        assertEquals(listOf(recorded), s.actual)
    }

    @Test fun changedEquipmentAndSideConventionsNeverProduceOneMixedCumulativeDose() {
        val a = result(work, "object").copy(reps = 8)
        val b = result(work, "pair", 2).copy(reps = 10, perSide = true,
            load = Load(LoadKind.PAIR, 20.0, "pair"))
        val row = compare(session(listOf(a, b))).single { it.role == ComparisonRole.WORK }.rows.single()
        assertTrue(row.actualFactsFr.any { it.contains("Répétitions cumulées : 8") })
        assertTrue(row.actualFactsFr.any { it.contains("Répétitions cumulées par côté : 10") })
        assertFalse(row.actualFactsFr.any { it.contains("18") })
        assertTrue(row.signalsFr.any { it.contains("cumuls restent séparés") })
    }

    @Test fun anAdaptationKeepsInitialRetainedAndRecordedSetsDistinct() {
        val original = result(work, "before")
        val replacement = work.copy(id = "replacement", sets = 1, reps = 6)
        val initial = plan.copy(steps = listOf(work))
        val s = session(listOf(original, result(replacement, "after"))).copy(
            initialPlan = initial, plan = initial.copy(steps = listOf(work, replacement)), retired = setOf(work.id),
            done = setOf(replacement.id), stage = Stage.COMPLETE)
        val block = compare(s).single()
        assertEquals(3, block.initialSets)
        assertEquals(2, block.retainedSets)
        assertEquals(2, block.validatedSets)
        assertEquals("Prévu au départ", block.rows.first().plannedLabelFr)
        assertEquals("Prévu après adaptation", block.rows.last().plannedLabelFr)
        assertEquals(listOf(original.id), block.rows.first().sourceResultIds)
    }

    @Test fun unknownAndInvalidFactsDoNotBecomeMeasuredCumulativeValues() {
        val invalid = result(work, "invalid").copy(load = Load(LoadKind.EQUIPMENT_UNKNOWN, equipment = "object"))
        val incomplete = result(work, "incomplete", 2).copy(reps = null, seconds = null, distanceM = null)
        val row = compare(session(listOf(invalid, incomplete))).single { it.role == ComparisonRole.WORK }.rows.single()
        assertTrue(row.sourceResultIds.isEmpty())
        assertEquals(listOf("Aucune série validée exploitable."), row.actualFactsFr)
        assertFalse(row.actualFactsFr.any { it.contains("99") || it.contains("20 kg") })
    }

    @Test fun partialQuantityAndEffortCoverageAreExplicitInsteadOfFilledWithZeroes() {
        val a = result(work, "reps").copy(reps = 8)
        val b = result(work, "time", 2).copy(reps = null, seconds = 30, rpe = 9.0)
        val row = compare(session(listOf(a, b))).single { it.role == ComparisonRole.WORK }.rows.single()
        assertTrue(row.actualFactsFr.any { it == "Répétitions cumulées : 8 (1 série renseignée sur 2)." })
        assertTrue(row.actualFactsFr.any { it.contains("Durée cumulée déclarée : 30 s (1 série renseignée sur 2)") })
        assertTrue(row.actualFactsFr.any { it == "RPE déclarés : 9/10 (1 série renseignée sur 2)." })
        assertFalse(row.actualFactsFr.any { it.contains("RPE déclarés : 0") })
    }

    @Test fun exactRecordedDecimalsAreNotRoundedIntoDifferentLoadsEffortOrDistances() {
        val a = result(work, "precise-a").copy(load = work.load.copy(kg = 20.0001), distanceM = 1000.0001, rpe = 7.555)
        val b = result(work, "precise-b", 2).copy(load = a.load, distanceM = 0.0001, rpe = 7.555)
        val row = compare(session(listOf(a, b))).single { it.role == ComparisonRole.WORK }.rows.single()
        assertTrue(row.actualFactsFr.any { it.contains("20,0001 kg") })
        assertTrue(row.actualFactsFr.any { it == "RPE déclarés : 7,555/10." })
        assertTrue(row.actualFactsFr.any { it == "Distance cumulée déclarée : 1000,0002 m." })
        assertEquals(listOf(a.id, b.id), row.sourceResultIds)
    }

    @Test fun setsOutsideTheSessionIntervalStayInTheirSourceButCannotBecomeComparedWork() {
        val before = result(work, "before").copy(at = 999, reps = 99, rpe = 10.0)
        val inside = result(work, "inside", 2).copy(at = 1_500, reps = 6)
        val after = result(work, "after", 3).copy(at = 2_001, reps = 88, rpe = 10.0)
        val source = session(listOf(before, inside, after))
        val row = compare(source).single { it.role == ComparisonRole.WORK }.rows.single()
        assertEquals(listOf(inside.id), row.sourceResultIds)
        assertTrue(row.actualFactsFr.any { it == "Répétitions cumulées : 6." })
        assertFalse(row.signalsFr.any { it.contains("Effort élevé déclaré") })
        assertTrue(row.signalsFr.any { it.contains("date") })
        assertEquals(listOf(before, inside, after), source.actual)
    }

    @Test fun aFutureClosingTimeCannotAdmitFutureSetsAndReturningToTheirSourceDoesNotWriteAnything() {
        val observed = result(work, "observed").copy(at = 1_100, reps = 7)
        val future = result(work, "future", 2).copy(at = 1_900, reps = 99)
        val source = session(listOf(observed, future))
        val blocks = compare(source, now = 1_500)
        val row = blocks.single { it.role == ComparisonRole.WORK }.rows.single()
        assertEquals(1, blocks.single { it.role == ComparisonRole.WORK }.validatedSets)
        assertEquals(listOf(observed.id), row.sourceResultIds)
        assertTrue(row.actualFactsFr.any { it == "Répétitions cumulées : 7." })
        assertEquals(listOf(observed, future), source.actual)
    }
}
