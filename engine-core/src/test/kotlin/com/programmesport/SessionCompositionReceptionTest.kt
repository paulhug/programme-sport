package com.programmesport

import org.junit.Assert.*
import org.junit.Test

/** Counterexamples for reception #274; synthetic qualities isolate the ordering rule. */
class SessionCompositionReceptionTest {
    private val pack = ContentPack.load()
    private val skeleton = pack.templates.first { it.id == "push" }
    private fun volume(plan: Plan) = plan.steps.filter { it.block == Block.MAIN }
        .groupBy { it.exercise }.mapValues { (_, steps) -> steps.sumOf { it.sets } }

    @Test fun missingQualitiesPrecedeAlreadyCoveredQualitiesIncludingMixedTransfers() {
        val base = pack.exercises.first().copy(type = "mobility", equipment = emptyList())
        val exercises = listOf(
            base.copy(id = "existing", transfers = mapOf("covered" to 1.0)),
            base.copy(id = "covered-only", transfers = mapOf("covered" to 1.0)),
            base.copy(id = "missing-only", transfers = mapOf("missing" to 1.0)),
            base.copy(id = "mixed", transfers = mapOf("covered" to 0.5, "missing" to 0.5)),
        )
        val steps = exercises.map { Step(it.id, it.id, Block.MOBILITY, 1, seconds = 30, rest = 0, instruction = "fixture", purpose = "fixture") }
        val fixture = pack.copy(exercises = exercises, templates = listOf(skeleton.copy(steps = steps)))
        val input = Input(emptyList(), emptyList(), emptyList(), emptyList(), Settings())
        val result = SessionOnDemand.cataloguePool(fixture, input, 0, steps.take(1), emptySet(), true,
            false, null, { true }, true)
        assertEquals(listOf("missing-only", "mixed", "covered-only"), result.map { it.exercise })
    }

    @Test fun catalogueAdditionsNeverSacrificeTheChosenMainVolume() {
        val extra = skeleton.steps.first { it.block == Block.MAIN }.copy(id = "od-cat-extra", exercise = "extra", sets = 3)
        val caps = skeleton.steps.filter { it.block == Block.MAIN }.associate { it.exercise to 3 }
        for (budget in 20..120) {
            val base = SessionOnDemand.compose(pack, skeleton, budget, caps, { true }, SportReasons.Trace())
            val added = SessionOnDemand.compose(pack, skeleton, budget, caps, { true }, SportReasons.Trace(), listOf(extra))
            for ((exercise, sets) in volume(base)) assertTrue(
                "budget=$budget $exercise main sets $sets -> ${volume(added)[exercise]}",
                (volume(added)[exercise] ?: 0) >= sets)
        }
    }

    @Test fun increasingTheBudgetDoesNotRemovePriorityMainVolume() {
        val caps = skeleton.steps.filter { it.block == Block.MAIN }.associate { it.exercise to 3 }
        var previous = emptyMap<String, Int>()
        for (budget in 20..120) {
            val result = SessionOnDemand.compose(pack, skeleton, budget, caps, { true }, SportReasons.Trace())
            val current = volume(result)
            previous.forEach { (exercise, sets) -> assertTrue(
                "budget=$budget $exercise main sets $sets -> ${current[exercise]}", (current[exercise] ?: 0) >= sets) }
            assertTrue(Coach.estimateMinutes(result) <= budget)
            previous = current
        }
    }
}
