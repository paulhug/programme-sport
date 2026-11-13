package com.programmesport.chemin.c5

import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.*
import com.programmesport.chemin.c6.*
import com.programmesport.programme.*
import java.time.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

/** Synthetic explicit user facts, from the original phrase through real placement and guided results. */
class CompositeProgramJourneyTest {
    private val pack = ContentPack.load()
    private val now = Instant.parse("2026-11-13T00:00:00Z").toEpochMilli()
    private val phrase = "Programme de musculation : développé couché 140 kg (actuellement 60 kg) ; " +
        "25 tractions (actuellement 6) ; 100 pompes en 3 min ; améliorer mon grip ; perdre du gras ; " +
        "améliorer mon cardio ; échéance le 20/03/2027"
    private val settings = Settings(timeZoneId="UTC",easyPace=null,coachMaxMinutes=180,
        weeklyMinutes=(1..7).associateWith { 180 }, windows=listOf("00:00","23:59"))
    private fun entry(kind:String,id:String,payload:String,at:Long=now) =
        Entry("head-$kind-$id",id,kind,at,at,"UTC",payload)
    private fun facts(extra:List<Entry> = emptyList(),at:Long=now):PathFacts {
        val g=Goal("ambition-123e4567-e89b-12d3-a456-426614174020",phrase,null,"free",null,"",1.0,null,
            GoalStatus.ACTIVE,now-1000,now-1000,ambitionConfiguration=AmbitionProtocols.configure(phrase,pack,emptyList()))
        return AmbitionAdoption.facts(pack,listOf(entry("settings","preferences",Codec.json.encodeToString(settings)),
            entry("goal",g.id,Codec.json.encodeToString(g)))+pack.equipment.map {
            entry("equipment",it.id,Codec.json.encodeToString(it.copy(confirmed=true))) }+extra,at)
    }
    private fun project(f:PathFacts):PathProject {
        val g=f.journal.input.goals.single()
        return CheminProjector.project(AmbitionUnderstanding.understand(phrase),f,AmbitionProtocols.selections(g,f))
    }
    private fun finish(plan:Plan,at:Long):Activity {
        var s=SessionReducer.start("SYNTHETIC-guided",plan,at)
        var tick=0
        fun act(kind:ActionKind,result:SetResult?=null) {
            tick++
            s=SessionReducer.apply(s,Action("action-$tick",s.id,kind,at+tick*1000L,tick*1000L,"boot",result))
        }
        while(s.current!=null) {
            val st=s.plan.steps.single { it.id==s.current }
            val ordinal=s.actual.count { it.step==st.id }+1
            act(ActionKind.VALIDATE,SetResult("actual-$tick",st.id,st.exercise,st.block,ordinal,at+tick*1000L,
                st.load,reps=if(st.exercise=="pushup" && st.seconds==180) 96 else st.reps,
                seconds=st.seconds,distanceM=st.distanceM,rir=3,techniqueOk=true,perSide=st.perSide))
            act(ActionKind.READY)
        }
        act(ActionKind.FINISH)
        return SessionReducer.activity(s,"UTC")
    }

    @Test fun sixGoalsKeepTheirMeaningThroughWeekPlacementActualSetsAndNextPrescription() {
        val sheet=ProgramSheet.parse(phrase,LocalDate.of(2026,11,13),pack.exercises)
        assertEquals(sheet.goals.toString(),6,sheet.goals.size)
        assertEquals(LocalDate.of(2027,3,20),sheet.deadline)
        val benchGoal=sheet.goals.single { it.exercise=="bench" }
        assertEquals(60.0,benchGoal.start!!,0.0);assertEquals(listOf(140.0),benchGoal.targets)
        val pullupGoal=sheet.goals.single { it.exercise=="pullup" }
        assertEquals(6.0,pullupGoal.start!!,0.0);assertEquals(listOf(25.0),pullupGoal.targets)
        val pushupGoal=sheet.goals.single { it.exercise=="pushup" }
        assertEquals(180,pushupGoal.windowSeconds);assertEquals(listOf(100.0),pushupGoal.targets)
        assertTrue(ProgramSheet.lineFr(pushupGoal).contains("3 min"))
        assertTrue(sheet.goals.single { it.kind==ProgramSheet.Kind.BODY_WEIGHT }.targets.isEmpty())
        val f=facts();val p=project(f)
        assertEquals(p.sessions.toString(),PathSeal.BUILT,p.seal)
        assertEquals(p.sessions.size,p.sessions.map { it.plan.name }.distinct().size)
        assertTrue(p.sessions.any { it.plan.sport=="run" })
        val decision=HeldPathDecision("synthetic-adoption","synthetic-proposal",PathDecision.ADOPT,now,
            "synthetic-facts",AmbitionProtocols.packFingerprint(pack),"Programme relu explicitement.")
        val frozen=HeldPathCodec.capture(p,f.journal,pack,now,decision)
        val restored=HeldPathCodec.readProject(Codec.json.decodeFromString<HeldAmbitionPath>(Codec.json.encodeToString(frozen)))
        assertEquals(p,restored)
        assertTrue(restored.requirements.any { it.selection.conditions["upper"]?.contains("pushup:100::r:180")==true })
        val legacyRequirement=p.requirements.first { "upper" in it.selection.conditions }
        for(legacy in listOf("pullup:25:6","pullup:25:6:r")) {
            val old=legacyRequirement.copy(selection=legacyRequirement.selection.copy(
                conditions=legacyRequirement.selection.conditions+("upper" to legacy)))
            val offer=V11GeneralMethods.evaluate(old,f)
            assertNotNull(legacy,offer.method)
            assertEquals(3,offer.plans.flatMap { it.steps }.single { it.exercise=="pullup" }.reps)
        }
        val upper=p.sessions.single { it.plan.steps.any { st -> st.exercise=="pullup" } }
        assertEquals(3,upper.plan.steps.single { it.exercise=="pullup" }.reps)
        assertEquals(180,upper.plan.steps.single { it.exercise=="pushup" }.seconds)
        assertNull(upper.plan.steps.single { it.exercise=="pushup" }.reps)
        assertTrue(upper.plan.steps.any { it.exercise=="dead_hang" && it.seconds!=null })
        // Each review is independent and immutable: no candidate is silently adopted by composing the week.
        for(candidate in p.sessions) {
            val envelope=requireNotNull(candidate.envelope)
            val result=PathPlacement.prepare(p,f,candidate.id,PathPlacement.Choice(LocalDate.parse(envelope.civilDay),
                LocalTime.of(10,17),envelope.zoneId,now),f.journal.entries.map { it.id })
            assertTrue("${candidate.plan.name}: $result",result is PathPlacement.Result.Ready)
            val ready=(result as PathPlacement.Result.Ready).review
            val intended=ready.adoption.activities.single()
            assertEquals(ActivityState.PLANNED,intended.state)
            assertEquals(candidate.plan.steps,WeekActions.adoptedPlan(intended).steps)
            assertEquals(candidate.sources,ready.sources)
            assertTrue(intended.sets.isEmpty())
        }
        val actual=finish(upper.plan,now+86_400_000L)
        assertEquals(ActivityState.COMPLETED,actual.state)
        assertEquals(upper.plan.steps.sumOf { it.sets },actual.sets.size)
        val after=facts(listOf(entry("activity",actual.id,Codec.json.encodeToString(actual),actual.at)),actual.at+3600000)
        val readings=ProgramProgress.read(sheet,after.journal.input,emptyList(),after.at,zone=ZoneId.of("UTC"))
        assertEquals(96.0,readings.single { it.goal.exercise=="pushup" }.points.single().value,0.0)
        assertEquals("s",readings.single { it.goal.kind==ProgramSheet.Kind.GRIP }.unitFr)
        assertTrue(readings.single { it.goal.kind==ProgramSheet.Kind.GRIP }.points.isNotEmpty())
        assertTrue(readings.none { it.forecastFr.contains("Estimation conditionnelle") })
        val references=ProgramReferences.read(sheet,after.journal.input,emptyList(),after.at)
        assertEquals(6.0,references.single { it.goal.exercise=="pullup" }.declared!!,0.0)
        assertEquals(3.0,references.single { it.goal.exercise=="pullup" }.measured!!,0.0)
        val next=project(after).sessions.single { it.plan.steps.any { st -> st.exercise=="pullup" } }.plan
        assertEquals(3,next.steps.single { it.exercise=="pullup" }.reps)
        assertEquals(20,next.steps.single { it.exercise=="dead_hang" }.seconds)
        assertEquals(180,next.steps.single { it.exercise=="pushup" }.seconds)
        val partial=actual.copy(state=ActivityState.PARTIAL)
        assertTrue(ProgramProgress.read(sheet,after.journal.input.copy(activities=listOf(partial)),emptyList(),after.at)
            .all { it.points.isEmpty() })
        val wrongWindow=actual.copy(sets=actual.sets.map { if(it.exercise=="pushup") it.copy(seconds=120) else it })
        assertTrue(ProgramProgress.read(sheet,after.journal.input.copy(activities=listOf(wrongWindow)),emptyList(),after.at)
            .single { it.goal.exercise=="pushup" }.points.isEmpty())
    }
}
