package com.programmesport

import org.junit.Assert.*
import org.junit.Test

class ExerciseProgressTest {
    private val day = 86400000L
    private val now = 100 * day
    private val load = Load(LoadKind.BAR_TOTAL, 60.0, "bar20", 20.0)
    private val target =
        Step(
            "work",
            "bench",
            Block.MAIN,
            2,
            reps = 10,
            load = load,
            rest = 90,
            tempo = "2/0/1",
            rir = 3,
            instruction = "Test",
            purpose = "Test",
        )
    private val inventory =
        Equipment(
            "bar20",
            "Barre",
            LoadKind.BAR_TOTAL,
            listOf(60.0, 62.5, 65.0),
            20.0,
            confirmed = true,
        )

    private fun activity(id: String, at: Long, step: Step = target, reps: Int = 10): Activity =
        Activity(
            id,
            "strength",
            at,
            "UTC",
            sources = listOf(Source(Origin.MANUAL, "test", at = at)),
            sets =
                (1..step.sets).map { n ->
                    SetResult(
                        "$id-$n",
                        step.id,
                        step.exercise,
                        step.block,
                        n,
                        at + n * 1000,
                        step.load,
                        reps = reps,
                        rir = 3,
                        techniqueOk = true,
                        perSide = step.perSide,
                    )
                },
            targets = listOf(step),
        )

    private fun pair() = listOf(activity("a", now - 4 * day), activity("b", now - day))

    private fun advice(
        history: List<Activity>,
        step: Step = target,
        inv: Equipment? = inventory,
        restricted: Boolean = false,
    ) = Progression.advise(step, history, inv, now, restricted, Policy())

    @Test
    fun oneSessionCrossingMidnightIsStillOnlyOneExposure() {
        val one =
            activity("a", now - 3 * day).let { a ->
                a.copy(sets = a.sets.mapIndexed { i, s -> s.copy(at = a.at + (i + 1) * day) })
            }
        assertEquals(1, ExerciseProgress.exposures(listOf(one), "bench", now).size)
        assertFalse(advice(listOf(one)).changed)
    }

    @Test
    fun twoComparableSessionsAllowOnlyOneConfirmedIncrementAndReplayIsStable() {
        val result = advice(pair())
        assertTrue(result.changed)
        assertEquals(62.5, result.load.kg!!, .0)
        assertEquals(listOf("a", "b"), result.evidence)
        assertEquals(result, advice(pair().reversed()))
        assertEquals(load, target.load) // The prescription and raw history are not rewritten.
    }

    @Test
    fun anotherExerciseCannotSupplyTheMissingSuccess() {
        val history =
            listOf(
                activity("a", now - 4 * day, target.copy(exercise = "squat")),
                activity("b", now - day),
            )
        assertFalse(advice(history).changed)
    }

    @Test
    fun loadMachineSideAndPrescriptionChangesBreakTheComparison() {
        val changes =
            listOf(
                target.copy(load = load.copy(equipment = "other")),
                target.copy(load = load.copy(kg = 55.0)),
                target.copy(perSide = true),
                target.copy(sets = 3),
                target.copy(rest = 180),
                target.copy(tempo = "3/1/1"),
                target.copy(reps = 8),
            )
        for (step in changes) assertFalse(
            step.toString(),
            advice(listOf(activity("a", now - 4 * day, step), activity("b", now - day))).changed,
        )
    }

    @Test
    fun recentLightPainCalibrationAndReturnSessionsAreNotSilentlySkipped() {
        for (context in listOf("light", "pain", "calibration", "return", "illness")) {
            val last = activity("c", now - day / 2).copy(context = context)
            assertFalse(context, advice(pair() + last).changed)
            assertFalse(
                context,
                advice(
                        pair() +
                            last.copy(
                                context = "normal",
                                sets = last.sets.map { it.copy(context = context) },
                            )
                    )
                    .changed,
            )
        }
    }

    @Test
    fun unknownMarginUnknownTechniqueExtendedRestAndPartialWorkCannotRaiseLoad() {
        val last = pair().last()
        val variants =
            listOf(
                last.copy(sets = last.sets.map { it.copy(rir = null) }),
                last.copy(sets = last.sets.map { it.copy(techniqueOk = null) }),
                last.copy(sets = last.sets.map { it.copy(realRest = 180) }),
                last.copy(sets = last.sets.take(1)),
                last.copy(targets = emptyList()),
            )
        variants.forEach { assertFalse(advice(listOf(pair().first(), it)).changed) }
        assertFalse(
            advice(
                    pair().map { it.copy(targets = listOf(target.copy(rir = 4))) },
                    target.copy(rir = 4),
                )
                .changed
        )
    }

    @Test
    fun oldEvidenceAndActiveRestrictionsBlockAnIncrease() {
        assertFalse(advice(pair(), restricted = true).changed)
        assertFalse(
            advice(listOf(activity("a", now - 11 * day), activity("b", now - 8 * day))).changed
        )
        assertFalse(advice(listOf(activity("a", now - 12 * day), activity("b", now - day))).changed)
        assertFalse(advice(listOf(activity("a", now + day), activity("b", now + 2 * day))).changed)
    }

    @Test
    fun unconfirmedOrOversizedEquipmentStepsNeverCreateACharge() {
        assertFalse(advice(pair(), inv = inventory.copy(confirmed = false)).changed)
        assertFalse(advice(pair(), inv = inventory.copy(values = listOf(60.0, 70.0))).changed)
        assertFalse(advice(pair(), inv = null).changed)
    }

    @Test
    fun repeatedShortfallsRequestReviewButOneBadSessionDoesNotLowerTheTarget() {
        val history =
            (0..3).map { activity("a$it", now - (4 - it) * day, reps = if (it == 0) 10 else 8) }
        val result = advice(history)
        assertFalse(result.changed)
        assertEquals(load, result.load)
        assertTrue(result.reason.contains("Trois séances"))
        assertFalse(
            advice(pair().dropLast(1) + activity("b", now - day, reps = 8))
                .reason
                .contains("Trois séances")
        )
    }

    @Test
    fun volumeCanRiseWhileBestSetStaysFlatAndWarmupDoesNotInflateEither() {
        val first =
            activity("a", now - 4 * day).let { a ->
                a.copy(sets = a.sets.mapIndexed { i, s -> s.copy(reps = if (i == 0) 10 else 8) })
            }
        val second =
            activity("b", now - day).let { a ->
                a.copy(
                    sets =
                        a.sets + a.sets.first().copy(id = "warm", block = Block.WARMUP, reps = 100)
                )
            }
        val rows = ExerciseProgress.exposures(listOf(first, second), "bench", now)
        assertEquals(listOf(18L, 20L), rows.map { it.totalReps })
        assertEquals(listOf(10, 10), rows.map { it.bestReps })
    }

    @Test
    fun unknownDosesAreNotSummedAsZeroAndDifferentLoadsRemainSeparate() {
        val a = activity("a", now - day)
        val mixed =
            a.copy(
                sets =
                    a.sets +
                        a.sets.first().copy(id = "other", ordinal = 3, load = load.copy(kg = 40.0))
            )
        assertEquals(2, ExerciseProgress.exposures(listOf(mixed), "bench", now).size)
        val incomplete =
            a.copy(sets = listOf(a.sets.first(), a.sets.last().copy(reps = null, seconds = 30)))
        val row = ExerciseProgress.exposures(listOf(incomplete), "bench", now).single()
        assertNull(row.totalReps)
        assertNull(row.totalSeconds)
        assertEquals(10, row.bestReps)
    }

    @Test
    fun medianRequiresThreeMatchingExposuresAndKeepsTheRecordSeparate() {
        val rows =
            ExerciseProgress.exposures(
                listOf(
                    activity("a", now - 5 * day, reps = 9),
                    activity("b", now - 3 * day, reps = 12),
                    activity("c", now - day, reps = 10),
                ),
                "bench",
                now,
            )
        assertNull(ExerciseProgress.recentMedian(rows.take(2)) { it.totalReps?.toDouble() })
        assertEquals(20.0 to 3, ExerciseProgress.recentMedian(rows) { it.totalReps?.toDouble() })
        assertEquals(12, rows.maxOf { it.bestReps!! })
    }
}
