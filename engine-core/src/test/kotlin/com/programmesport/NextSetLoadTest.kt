package com.programmesport

import org.junit.Assert.*
import org.junit.Test

class NextSetLoadTest {
    private val load = Load(LoadKind.BAR_TOTAL,60.0,"bar",20.0)
    private val step = Step("step","bench",Block.MAIN,3,reps=5,load=load,rest=180,
        tempo="2-0-1-0",rir=2,instruction="test",purpose="test")
    private val gear = Equipment("bar","Barre",LoadKind.BAR_TOTAL,values=listOf(20.0,40.0,50.0,60.0,65.0),tare=20.0,confirmed=true)
    private fun result(rir: Int? = 2, rpe: Double? = null, technique: Boolean? = true) =
        SetResult("result",step.id,step.exercise,step.block,1,1000,load,reps=5,rir=rir,rpe=rpe,techniqueOk=technique)
    private fun propose(r: SetResult = result(), s: Step = step, g: Equipment = gear) = NextSetLoad.propose(r,s,listOf(g))

    @Test fun highEffortUsesOnlyAnActuallyAvailableLowerLoad() {
        for(r in listOf(result(rir=1),result(rir=null,rpe=9.0),result(technique=false),result().copy(reps=3))) {
            val proposal=propose(r)
            assertNull(proposal.unavailableFr)
            assertEquals(load.copy(kg=50.0),proposal.load)
            assertTrue(proposal.factsFr.any { it.contains("inférieure disponible") })
            assertEquals(load,r.load)
        }
    }

    @Test fun oneSetDoesNotInventAProgressionOrGuessAnUnknownLoad() {
        assertEquals(load,propose(result(rir=5)).load)
        assertNull(propose(result(rir=null,rpe=null)).load)
        assertNull(propose(result().copy(load=Load(LoadKind.EQUIPMENT_UNKNOWN,equipment="bar"))).load)
        assertNull(propose(result(rir=1),g=gear.copy(values=emptyList())).load)
        assertNull(propose(result(rir=1),g=gear.copy(confirmed=false)).load)
    }

    @Test fun sourcesMustMatchTheCurrentExerciseConventionAndRemainingSeries() {
        assertNull(propose(result().copy(exercise="squat")).load)
        assertNull(propose(result().copy(step="other")).load)
        assertNull(propose(result().copy(ordinal=3)).load)
        assertNull(propose(result().copy(perSide=true)).load)
        assertNull(propose(result().copy(load=load.copy(equipment="machine"))).load)
        assertNull(propose(result(rir=1),g=gear.copy(tare=15.0)).load)
        assertNull(propose(result(rir=11)).load)
        assertNull(propose(result(rpe=Double.NaN)).load)
    }

    @Test fun unknownPrescriptionCanUseTheSameEquipmentChargeActuallyRecorded() {
        val unknown=step.copy(load=Load(LoadKind.EQUIPMENT_UNKNOWN,equipment="bar"))
        assertEquals(load.copy(kg=50.0),propose(result(rir=1),unknown).load)
    }

    @Test fun aMissingPrescribedMeasureIsUnknownRatherThanASuccessfulDose() {
        val missingReps = result(rir=null,rpe=6.0).copy(reps=null,seconds=30)
        assertTrue(ResultValidation.valid(missingReps))
        assertNull(propose(missingReps).load)
        assertNotNull(propose(missingReps).unavailableFr)
        val timed = step.copy(reps=null,seconds=30)
        assertNull(propose(result(),timed).load)
        val distance = step.copy(reps=null,distanceM=20.0)
        assertNull(propose(result(),distance).load)
        val mixed = step.copy(seconds=30)
        assertNull(propose(result(),mixed).load)
    }

    @Test fun painIllnessOrAnUnconfirmedContextCannotSeedTheNextLoad() {
        for (context in listOf("pain", "illness", "light", "unknown")) {
            for (rir in listOf(1, 3)) {
                val previous = result(rir=rir).copy(context=context)
                assertTrue(ResultValidation.valid(previous))
                assertNull("$context / RIR $rir",propose(previous).load)
                assertNotNull(propose(previous).unavailableFr)
            }
        }
    }
}
