package com.programmesport

import org.junit.Assert.*
import org.junit.Test

class CombatTrainingTest {
    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private val input = Input(emptyList(), emptyList(), emptyList(), pack.equipment.map { it.copy(confirmed = true) },
        Settings(), emptyList(), false, false, emptyList())
    private val step = Step("rounds",CombatTraining.EXERCISE,Block.MAIN,3,seconds=60,rest=60,
        instruction=pack.exercises.single { it.id==CombatTraining.EXERCISE }.technique.execution,purpose="Rounds personnels sans contact.")
    private val model = WorkoutTemplate("combat","Boxe personnelle",steps=listOf(step))
    @Test fun ordinaryRoundsAreCanonicalAndCannotStartWithoutTheSpecificConfirmation() {
        assertTrue(runCatching { WorkoutStudio.prepare(model,pack,input,now) }.isFailure)
        val plan=WorkoutStudio.prepare(model,pack,input,now,confirmation=WorkoutStudio.Confirmation(nonContactCombat=true))
        assertEquals("combat",plan.sport)
        assertTrue(plan.steps.first().block==Block.WARMUP)
        assertTrue(plan.steps.last().block==Block.COOLDOWN)
        val rounds=plan.steps.single { it.exercise==CombatTraining.EXERCISE }
        assertEquals(3,rounds.sets)
        assertEquals(60,rounds.seconds)
        assertEquals(LoadKind.BODYWEIGHT,rounds.load.kind)
        assertTrue(runCatching { WorkoutStudio.prepare(model,pack,input.copy(settings=Settings(availability=mapOf("combat" to "paused"))),
            now,confirmation=WorkoutStudio.Confirmation(nonContactCombat=true)) }.isFailure)
    }
    @Test fun limitsRejectLoadedUnknownOrUnboundedRoundsWithoutCreatingAnOfficialProtocol() {
        CombatTraining.check(listOf(step.copy(sets=12,seconds=120)),true)
        for (bad in listOf(step.copy(load=Load(LoadKind.PAIR,2.0)),step.copy(seconds=181),
            step.copy(rest=0),step.copy(reps=10),step.copy(sets=13))) {
            assertTrue(runCatching { CombatTraining.check(listOf(bad),true) }.isFailure)
        }
        assertTrue(runCatching { CombatTraining.check(listOf(step.copy(id="a",sets=12,seconds=120),
            step.copy(id="b",sets=12,seconds=120)),true) }.isFailure)
    }
}
