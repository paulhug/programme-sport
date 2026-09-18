package com.programmesport

import org.junit.Assert.*
import org.junit.Test

class PerformanceReviewTest {
    private val day = 86400000L
    private val now = 100 * day
    private val load = Load(LoadKind.MACHINE, 52.5, "pulley")
    private val key = ExerciseLoad(load, false)
    private val target =
        Step(
            "work",
            "lat_pulldown",
            Block.MAIN,
            2,
            reps = 8,
            load = load,
            rest = 90,
            tempo = "2/0/1",
            rir = 3,
            instruction = "Test",
            purpose = "Test",
        )

    private fun activity(id: String, ago: Int, reps: Int = 8, step: Step = target): Activity {
        val at = now - ago * day
        return Activity(
            id,
            "strength",
            at,
            "UTC",
            sources = listOf(Source(Origin.MANUAL, "test", at = at)),
            targets = listOf(step),
            sets =
                (1..step.sets).map { n ->
                    SetResult(
                        "$id-$n",
                        step.id,
                        step.exercise,
                        step.block,
                        n,
                        at + n,
                        step.load,
                        reps = reps,
                        rir = 3,
                        techniqueOk = true,
                        realRest = 90,
                        perSide = step.perSide,
                    )
                },
        )
    }

    private fun history() =
        listOf(
            activity("old", 60, 15),
            activity("a", 6, 8),
            activity("b", 4, 9),
            activity("c", 2, 10),
        )

    private fun review(a: List<Activity>, metric: PerformanceMetric = PerformanceMetric.REPS) =
        PerformanceReview.build(a, target.exercise, key, metric, now)

    @Test
    fun distinctDatedRecordsAndRecentMedianDoNotTreatAnOldRecordAsCurrent() {
        val result = review(history())
        assertEquals(20.0, result.latest!!.value!!, 0.0)
        assertEquals("old", result.bestHistorical!!.activity)
        assertEquals("c", result.bestRecent!!.activity)
        assertEquals(18.0, result.comparable!!.median, 0.0)
        assertEquals(4.0, result.comparable!!.change, 0.0)
        assertEquals(listOf("a", "b", "c"), result.comparable!!.points.map { it.activity })
        assertEquals(result, review(history().reversed()))
        assertEquals(result, review(history() + history().last()))
    }

    @Test
    fun currentUnknownStaysUnknownAndBlocksTheComparisonWithoutDiscardingHistory() {
        val unknown =
            activity("unknown", 1).let {
                it.copy(sets = it.sets.map { s -> s.copy(reps = null, seconds = 30) })
            }
        assertTrue(unknown.sets.all(ResultValidation::valid))
        val result = review(history() + unknown)
        assertEquals("unknown", result.latest!!.activity)
        assertNull(result.latest!!.value)
        assertNull(result.comparable)
        assertEquals("old", result.bestHistorical!!.activity)
        assertEquals("c", result.workingReference!!.activity)
    }

    @Test
    fun latestModifiedContextsTechniqueOrIncompletePrescriptionPreventTrend() {
        val a = activity("latest", 1)
        val variants =
            listOf(
                a.copy(context = "pain"),
                a.copy(context = "light"),
                a.copy(context = "calibration"),
                a.copy(sets = a.sets.take(1)),
                a.copy(sets = a.sets.map { it.copy(techniqueOk = null) }),
                a.copy(targets = emptyList()),
                a.copy(sets = a.sets.map { it.copy(context = "return") }),
            )
        variants.forEach { assertNull(it.toString(), review(history() + it).comparable) }
    }

    @Test
    fun movementLoadSideEquipmentAndPrescriptionRemainSeparate() {
        val variations =
            listOf(
                target.copy(exercise = "bench"),
                target.copy(load = load.copy(kg = 50.0)),
                target.copy(load = load.copy(equipment = "other")),
                target.copy(perSide = true),
            )
        val base = listOf(activity("a", 2))
        variations.forEach { step ->
            assertEquals(review(base), review(base + activity("other", 1, 100, step)))
        }
        for (step in
            listOf(
                target.copy(rest = 120),
                target.copy(tempo = "3/1/1"),
                target.copy(sets = 3),
                target.copy(reps = 6),
                target.copy(rir = 4),
            )) {
            assertNull(review(history() + activity("changed", 1, 8, step)).comparable)
        }
    }

    @Test
    fun recentWindowIsBoundedAndFutureResultsAndWarmupsCannotSupplyEvidence() {
        val old = listOf(activity("a", 31), activity("b", 30), activity("c", 29))
        assertNull(review(old).comparable)
        assertNull(review(old).bestRecent)
        assertNotNull(review(old).bestHistorical)
        assertEquals(
            review(old),
            review(
                old +
                    activity("future", -1, 100) +
                    activity("warmup", 1, 100, target.copy(block = Block.WARMUP))
            ),
        )
    }

    @Test
    fun partialUnknownDoesNotCreateMeanOrFalseBestSeries() {
        val a =
            activity("a", 1).let {
                it.copy(
                    sets = listOf(it.sets.first(), it.sets.last().copy(reps = null, seconds = 30))
                )
            }
        for (metric in
            listOf(
                PerformanceMetric.MEAN_REPS,
                PerformanceMetric.BEST_REPS,
                PerformanceMetric.REPS,
            )) {
            assertNull(review(listOf(a), metric).latest!!.value)
            assertNull(review(listOf(a), metric).bestHistorical)
        }
        assertEquals(10.0, review(history(), PerformanceMetric.MEAN_REPS).latest!!.value!!, 0.0)
    }

    @Test
    fun historicalEstimateIsDatedAndSeparateFromWorkingReference() {
        val a =
            activity("effort", 10, 8).let { it.copy(sets = it.sets.map { s -> s.copy(rir = 1) }) }
        val r = review(listOf(a))
        assertEquals(66.5, r.e1rm!!.value, 0.0001)
        assertEquals(a.sets.last().at, r.e1rm!!.set.at)
        assertNull(r.workingReference)
        assertNull(review(listOf(a.copy(sets = a.sets.map { it.copy(rir = null) }))).e1rm)
    }

    @Test
    fun unknownRestsAreLabelledAndDifferentKnownRestsAreNotMerged() {
        val h = history().map { it.copy(sets = it.sets.map { s -> s.copy(realRest = null) }) }
        assertFalse(review(h).comparable!!.restsKnown)
        val changed =
            history().last().let { it.copy(sets = it.sets.map { s -> s.copy(realRest = 100) }) }
        assertNull(review(history().dropLast(1) + changed).comparable)
    }
}
