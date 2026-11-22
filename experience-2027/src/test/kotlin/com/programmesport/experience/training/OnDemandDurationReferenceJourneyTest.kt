package com.programmesport.experience.training

import com.programmesport.*
import org.junit.Assert.*
import org.junit.Test
import java.time.ZoneId

class OnDemandDurationReferenceJourneyTest {
    private val pack = ContentPack.load()
    private val zone = ZoneId.of("Europe/Paris")

    @Test fun strengthTempoKeepsEightMinuteCompositionAndNineMinutePreviewInAgreement() {
        checkPlan(Step("work", "bench", Block.MAIN, 4, reps=5, tempo="3-1-1", rest=120,
            instruction="", purpose=""), "strength", SessionKind.STRENGTH, 8, 9)
    }

    @Test fun runningUsesTheSameSevenMinuteEstimateInHeaderAndBudgetExplanation() {
        checkPlan(Step("run", "run", Block.MAIN, 1, distanceM=1000.0, paceLow=300, paceHigh=360,
            rest=0, instruction="", purpose=""), "run", SessionKind.RUN, 6, 7)
    }

    @Test fun matchingDisplayedBudgetDoesNotFallBackToTheDifferentCompositionEstimate() {
        // Same source plan: 1km at 4–5 min/km + preparation = 6 display minutes, 5 composition minutes.
        val step=Step("run", "run", Block.MAIN, 1, distanceM=1000.0, paceLow=240, paceHigh=300,
            rest=0, instruction="", purpose="")
        val plan=Plan("same-budget", "Séance", "run", listOf(step))
        val bridge=bridge(plan,SessionKind.RUN,6)
        assertEquals(5,bridge.report.estimatedMinutes)
        assertEquals(6,PlanDurations.minutes(plan))
        val lines=OnDemandWords.lines(bridge.report,zone,0)
        assertTrue(lines.linesFr.isEmpty())
        assertNull(SessionSwitch.ready(PlanPreviews.of(plan,pack.exercises.associateBy{it.id}).copy(know=lines),6).gapFr)
    }

    @Test fun unknownPaceAndLoadRemainUnknownAndTimeIsNeverReportedAsMeasured() {
        val step=Step("unknown", "run", Block.MAIN, 1, distanceM=1000.0, rest=0, instruction="", purpose="")
        val plan=Plan("unknown", "Course", "run",listOf(step))
        val bridge=bridge(plan,SessionKind.RUN,30)
        assertSame(plan,bridge.plan)
        assertNull(bridge.plan!!.steps.single().paceLow)
        assertNull(bridge.plan!!.steps.single().paceHigh)
        assertEquals(step.load,bridge.plan!!.steps.single().load)
        assertNull(bridge.plan!!.steps.single().load.kg)
        val line=OnDemandWords.lines(bridge.report,zone,0).linesFr.single()
        assertTrue(line.contains("estim"))
        assertFalse(line.contains("historique"))
        assertFalse(line.contains("mesurée"))
    }

    @Test fun mobilitySideAndRestDoseUsesTheExistingDisplayReference() {
        val step=Step("mobility", "lunge", Block.MAIN, 2, seconds=30, rest=30, perSide=true,
            instruction="", purpose="")
        checkPlan(step,"mobility",SessionKind.MOBILITY,3,4)
    }

    @Test fun everySessionOfTheRealSixAxisProgramKeepsItsDoseAndItsDisplayReference() {
        val phrase="Programme de musculation : développé couché 140 kg (actuellement 60 kg) ; " +
            "25 tractions (actuellement 6) ; 100 pompes en 3 min ; améliorer mon grip ; perdre du gras ; " +
            "améliorer mon cardio ; échéance le 20/03/2027"
        val now=java.time.Instant.parse("2026-11-13T00:00:00Z").toEpochMilli()
        val goal=Goal("synthetic-duration-composite",phrase,null,"free",null,"",1.0,null,
            GoalStatus.ACTIVE,now,now,ambitionConfiguration=com.programmesport.chemin.c6.AmbitionProtocols.configure(phrase,pack,emptyList()))
        fun entry(kind:String,id:String,payload:String)=Entry("duration-$kind-$id",id,kind,now,now,"UTC",payload)
        val settings=Settings(timeZoneId="UTC",easyPace=null,coachMaxMinutes=180,
            weeklyMinutes=(1..7).associateWith{180},windows=listOf("00:00","23:59"))
        val entries=listOf(entry("goal",goal.id,Codec.json.encodeToString(Goal.serializer(),goal)),
            entry("settings","preferences",Codec.json.encodeToString(Settings.serializer(),settings)))+
            pack.equipment.map{entry("equipment",it.id,Codec.json.encodeToString(Equipment.serializer(),it.copy(confirmed=true)))}
        val facts=com.programmesport.chemin.c6.AmbitionAdoption.facts(pack,entries,now)
        val project=com.programmesport.chemin.c4.CheminProjector.project(
            com.programmesport.chemin.AmbitionUnderstanding.understand(phrase),facts,
            com.programmesport.chemin.c6.AmbitionProtocols.selections(goal,facts))
        assertEquals(com.programmesport.chemin.c4.PathSeal.BUILT,project.seal)
        assertTrue(project.sessions.isNotEmpty())
        for (session in project.sessions) {
            val plan=session.plan
            val bridge=bridge(plan,if(plan.sport=="run")SessionKind.RUN else SessionKind.STRENGTH,180)
            assertSame(plan,bridge.plan)
            assertEquals(plan.steps,bridge.plan!!.steps)
            assertEquals(Coach.estimateMinutes(plan),bridge.report.estimatedMinutes)
            val lines=OnDemandWords.lines(bridge.report,zone,now)
            val preview=PlanPreviews.of(plan,pack.exercises.associateBy{it.id}).copy(know=lines)
            assertEquals(PlanDurationPresentation.minutes(plan),preview.minutes)
            assertEquals(PlanDurationPresentation.seconds(plan),preview.blocks.flatMap{it.steps}.sumOf{it.prescription.estimatedSeconds})
            assertNull(SessionSwitch.ready(preview,180).gapFr)
        }
    }

    private fun checkPlan(step:Step,sport:String,kind:SessionKind,composition:Int,display:Int) {
        val plan=Plan("duration-$sport", "Séance", sport,listOf(step))
        val bridge=bridge(plan,kind,30)
        assertSame(plan,bridge.plan)
        assertEquals(listOf(step),bridge.plan!!.steps)
        assertEquals(composition,bridge.report.estimatedMinutes)
        val lines=OnDemandWords.lines(bridge.report,zone,0)
        val preview=PlanPreviews.of(plan,pack.exercises.associateBy{it.id}).copy(know=lines)
        assertEquals(display,preview.minutes)
        assertTrue(preview.estimatedFr.contains("$display min"))
        val gap=lines.linesFr.single()
        assertTrue("Budget line should use preview's $display minutes: $gap",gap.contains("$display min"))
        assertTrue(gap.contains("estim"))
        assertFalse("No unproved historical cause",gap.contains("historique"))
        val ready=SessionSwitch.ready(preview,30)
        assertEquals(display,ready.minutes)
        assertNull("The same gap must not be repeated",ready.gapFr)
    }

    private fun bridge(plan:Plan,kind:SessionKind,requested:Int):OnDemandTypedAdapter.OnDemandBridge {
        val request=SessionOnDemandRequest(kind=kind,minutes=requested,at=0)
        val proposal=SessionOnDemandProposal(request,SessionOnDemandPlan(plan,Coach.estimateMinutes(plan),emptyList(),emptyList(),emptyList()),emptyList(),emptyList())
        return OnDemandTypedAdapter.from(SessionOnDemand.ExplainedProposal(proposal,emptyList(),emptyList(),emptyMap()),pack,0)
    }
}
