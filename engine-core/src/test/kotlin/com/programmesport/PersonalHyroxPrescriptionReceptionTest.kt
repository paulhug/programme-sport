package com.programmesport

import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

/** Independent transport proof: actual owner plans, no substitute prescription or allocator. */
class PersonalHyroxPrescriptionReceptionTest {
    @Test fun exactStationDosesAndEveryPlanStepSurvivePrescriptionAndChainProjection() {
        val pack = ContentPack.load()
        val now = 1_800_000_000_000L
        val goal = Goal("reception-hyrox-transport", "Enchaînement personnel", "hybrid", "general_hybrid",
            null, "", 1.0, null, GoalStatus.ACTIVE, now, now)
        val history = (1..3).map { day -> Activity("SYNTHETIC-hyrox-$day", "hyrox", now - day * 86_400_000L,
            "UTC", duration = 1800, sources = emptyList()) }
        assertTrue(history.all { it.sets.isEmpty() }) // No station dose or progression reference fabricated.
        for ((exercise, equipmentId, kg) in listOf(Triple("burpee", null, null),
            Triple("farmer", "dumbbells", 12.0), Triple("wall_ball", "wallball", 6.0))) {
            val equipment = pack.equipment.map { item ->
                if (item.id == equipmentId) item.copy(confirmed = true, values = listOf(requireNotNull(kg)), minKg = null, maxKg = null)
                else item.copy(confirmed = false)
            }
            val input = Input(history, listOf(goal), emptyList(), equipment, Settings(easyPace = 390))
            assertFalse(CoachRecovery.review(pack, input, goal, now).blocksHardWork)
            val explained = HyroxPrograms.explain(pack, input, now, goal.id, listOf("run", exercise, "run"))
            val plan = requireNotNull(explained.report.plan) { explained.report.blockers.toString() }
            val original = Codec.json.encodeToString(plan)
            val station = plan.steps.single { it.block == Block.MAIN && it.exercise == exercise }
            // These are the unchanged solver defaults for the explicit no-station-exposure fixture.
            assertEquals(exercise, 3, station.sets)
            assertEquals(exercise, 75, station.rest)
            assertEquals(exercise, if (exercise == "farmer") null else 10, station.reps)
            assertEquals(exercise, if (exercise == "farmer") 45 else null, station.seconds)

            val prescriptions = explained.prescriptions
            assertEquals(plan.steps.map { it.id }, prescriptions.map { it.stepId })
            plan.steps.zip(prescriptions).forEach { (step, prescription) ->
                assertEquals(step.exercise, prescription.exerciseId)
                assertEquals(step.block, prescription.block)
                assertEquals(step.sets, prescription.sets)
                assertEquals(step.reps, prescription.reps)
                assertEquals(step.seconds, prescription.seconds)
                assertEquals(step.distanceM, prescription.distanceM)
                assertEquals(step.perSide, prescription.perSide)
                assertEquals(step.rest, prescription.restSeconds)
                assertEquals(step.tempo, prescription.tempo)
                assertEquals(step.rir, prescription.rir)
                assertEquals(step.load, prescription.load.load)
                assertEquals(step.hard, prescription.hard)
                assertEquals(step.paceLow, prescription.pace?.lowSecondsPerKm)
                assertEquals(step.paceLow?.let { step.paceHigh ?: it }, prescription.pace?.highSecondsPerKm)
            }
            val stationPrescription = prescriptions.single { it.stepId == station.id }
            assertEquals(if (exercise == "farmer") StepPrescriptions.DoseKind.TIMED_SETS else StepPrescriptions.DoseKind.REPETITIONS,
                stationPrescription.dose)

            val chain = requireNotNull(HyroxChain.of(explained))
            assertEquals(plan.id, chain.planId)
            val resolved = chain.phases.flatMap { it.stepIds }.map { id -> plan.steps.single { it.id == id } }
            assertEquals(plan.steps, resolved) // Full Step equality: instructions, load, rests and every dose.
            chain.phases.filter { it.kind == HyroxChain.PhaseKind.RUN }.forEach { phase ->
                assertEquals(prescriptions.single { it.stepId == phase.stepIds.single() }.pace, phase.pace)
            }
            assertTrue(chain.transitions.all { it.plannedSeconds == null && it.basis == null })
            assertEquals(original, Codec.json.encodeToString(plan))
        }
    }
}
