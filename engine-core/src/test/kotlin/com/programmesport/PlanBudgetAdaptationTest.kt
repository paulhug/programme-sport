package com.programmesport

import org.junit.Assert.*
import org.junit.Test

class PlanBudgetAdaptationTest {
    private val pack=ContentPack.load()
    private val input=Input(emptyList(),emptyList(),emptyList(),pack.equipment.map { it.copy(confirmed=true) },Settings(easyPace=420))
    private val now=1_800_000_000_000L
    private val plan=pack.templates.first { it.id=="foundation" }
    private fun prepare(p: Plan=plan, minutes: Int=Coach.estimateMinutes(p)-2, i: Input=input) =
        PlanBudgetAdaptation.prepare(pack,i,p,minutes,now)

    @Test fun shorterPlanPreservesEveryMovementMandatoryBlockAndLoadWithoutIncreasingAnyDose() {
        val budget=Coach.estimateMinutes(plan)-2
        val result=prepare(minutes=budget)
        assertNull(result.unavailableFr)
        val short=requireNotNull(result.plan)
        assertEquals(plan.steps.map { it.id },short.steps.map { it.id })
        assertTrue(result.estimatedMinutes!!<=budget)
        assertTrue(short.id.startsWith("custom-budget-"))
        plan.steps.zip(short.steps).forEach { (a,b) ->
            assertEquals(a.exercise,b.exercise)
            assertEquals(a.dependsOn,b.dependsOn)
            assertEquals(a.load,b.load)
            assertEquals(a.rest,b.rest)
            assertTrue(b.sets<=a.sets)
            if(a.block in setOf(Block.WARMUP,Block.COOLDOWN)) assertEquals(a,b)
            b.reps?.let { assertTrue(it<=a.reps!!) }
            b.seconds?.let { assertTrue(it<=a.seconds!!) }
            b.distanceM?.let { assertTrue(it<=a.distanceM!!) }
        }
        val prepared=PrescriptionPlanning(pack,now).prepare(short,input)
        assertTrue(prepared.errors.toString(),prepared.errors.isEmpty())
        assertEquals(short.steps.map { it.sets },prepared.plan.steps.map { it.sets })
    }

    @Test fun continuousRunningCanBeShortenedWithoutRemovingItsWarmup() {
        val run=Step("run","run",Block.MAIN,1,seconds=1200,rest=0,paceLow=420,paceHigh=450,
            instruction="Facile",purpose="Endurance")
        val p=Plan("easy","Course facile","run",listOf(
            run.copy(id="warm",block=Block.WARMUP,seconds=300),run,
            run.copy(id="cool",block=Block.COOLDOWN,seconds=300)))
        val result=prepare(p,20)
        assertNull(result.unavailableFr)
        val short=requireNotNull(result.plan)
        assertEquals(600,short.steps.first { it.block==Block.MAIN }.seconds)
        assertEquals(p.steps.filter { it.block!=Block.MAIN },short.steps.filter { it.block!=Block.MAIN })
        assertEquals(20,result.estimatedMinutes)
    }

    @Test fun impossibleBudgetGivesAnHonestRefusalAndNeverTrimsMandatoryPreparation() {
        val step=plan.steps.first { it.block==Block.MAIN }.copy(sets=1,reps=1)
        val p=plan.copy(steps=listOf(step.copy(id="warm",block=Block.WARMUP,reps=null,seconds=600),step,
            step.copy(id="cool",block=Block.COOLDOWN,reps=null,seconds=600)))
        val result=prepare(p,5)
        assertNull(result.plan)
        assertNotNull(result.unavailableFr)
        assertTrue(result.estimatedMinutes!!>5)
    }

    @Test fun liveSessionsRestAndSafetyRestrictionsCannotBeBypassedByAShorterBudget() {
        assertNull(prepare(i=input.copy(live=true)).plan)
        assertNull(prepare(i=input.copy(declined=true)).plan)
        val pain=Pain("p","lower","both",4,now-1000,"test",setOf("zone"),redFlag=true)
        assertNull(prepare(i=input.copy(pain=listOf(pain))).plan)
        assertNull(prepare(minutes=0).plan)
        val unchanged=prepare(minutes=Coach.estimateMinutes(plan)+10)
        assertEquals(plan,unchanged.plan)
    }
}
