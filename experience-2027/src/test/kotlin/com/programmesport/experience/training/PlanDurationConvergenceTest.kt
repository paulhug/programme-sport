package com.programmesport.experience.training

import com.programmesport.*
import org.junit.Assert.*
import org.junit.Test

/** Display convergence only: no change to Coach sporting estimates, rules or scheduling. */
class PlanDurationConvergenceTest {
    @Test fun tempoSidesIntervalsAndRestsUseOneDurationAcrossPreviewsAndAssistantText() {
        val steps=listOf(
            Step("a","pushup",Block.MAIN,3,reps=10,rest=90,tempo="3-1-1-0",instruction="",purpose=""),
            Step("b","lunge",Block.MAIN,2,reps=6,rest=60,perSide=true,instruction="",purpose=""),
            Step("c","run",Block.MAIN,2,distanceM=1000.0,paceLow=300,paceHigh=360,rest=120,instruction="",purpose=""),
            Step("d","plank",Block.COOLDOWN,1,seconds=45,rest=0,instruction="",purpose=""))
        val plan=Plan("SYNTHETIC-duration","SYNTHETIC","strength",steps)
        assertEquals(390,PlanDurationPresentation.stepSeconds(steps[0]))
        assertEquals(204,PlanDurationPresentation.stepSeconds(steps[1]))
        assertEquals(840,PlanDurationPresentation.stepSeconds(steps[2]))
        assertEquals(75,PlanDurationPresentation.stepSeconds(steps[3]))
        assertEquals(1509,PlanDurations.seconds(plan));assertEquals(25,PlanDurationPresentation.minutes(plan))
        val preview=PlanPreviews.of(plan,TrainingDemo.exercises)
        assertEquals(PlanDurationPresentation.seconds(plan),preview.blocks.flatMap {it.steps}.sumOf {it.prescription.estimatedSeconds})
        assertEquals(PlanDurationPresentation.minutes(plan),PlanDurations.minutes(plan))
        assertEquals(steps,plan.steps) // prescriptions remain original facts
    }
}
