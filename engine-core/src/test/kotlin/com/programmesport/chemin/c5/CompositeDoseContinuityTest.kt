package com.programmesport.chemin.c5

import com.programmesport.*
import com.programmesport.chemin.c6.*
import com.programmesport.programme.*
import java.time.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class CompositeDoseContinuityTest {
    private val pack=ContentPack.load()
    private val zone=ZoneId.of("Europe/Paris")
    private val now=Instant.parse("2026-11-13T12:00:00Z").toEpochMilli()
    private val day=86400000L
    private val phrase="Programme de musculation : développé couché 140 kg (actuellement 60 kg) ; 25 tractions (actuellement 6) ; 100 pompes en 3 min ; améliorer mon grip ; perdre du gras ; améliorer mon cardio"
    private val goal=Goal("ambition-123e4567-e89b-12d3-a456-426614174020",phrase,null,"free",null,"",1.0,
        LocalDate.of(2027,3,20).atStartOfDay(zone).toInstant().toEpochMilli(),GoalStatus.ACTIVE,now-day,now-day,
        ambitionConfiguration=AmbitionProtocols.configure(phrase,pack,emptyList()))
    private fun facts(activities:List<Activity>) : com.programmesport.chemin.c4.PathFacts {
        fun e(kind:String,id:String,payload:String)=Entry("$kind-$id",id,kind,now,now,zone.id,payload)
        return AmbitionAdoption.facts(pack,listOf(e("goal",goal.id,Codec.json.encodeToString(goal)),
            e("settings","preferences",Codec.json.encodeToString(Settings(timeZoneId=zone.id))))+
            pack.equipment.map {e("equipment",it.id,Codec.json.encodeToString(it.copy(confirmed=true)))}+
            activities.map {e("activity",it.id,Codec.json.encodeToString(it))},now)
    }
    private fun work(id:String="baseline",days:Int=4,reps:Int=3,sets:Int=2):Activity {
        val at=now-days*day
        val target=Step("$id-pull","pullup",Block.MAIN,sets,reps=reps,rest=180,rir=4,tempo="2-0-1",
            instruction="Dose sous-maximale explicitement prescrite.",purpose="Travail observé.")
        return Activity(id,"strength",at,zone.id,sources=emptyList(),state=ActivityState.COMPLETED,
            targets=listOf(target),sets=(1..sets).map {n->SetResult("$id-$n",target.id,"pullup",Block.MAIN,n,at+n*1000,
                Load(LoadKind.BODYWEIGHT),reps=reps,rir=4,rpe=6.0,techniqueOk=true,realRest=180)})
    }
    private fun isolated(id:String="single",state:ActivityState=ActivityState.COMPLETED,reps:Int=20):Activity =
        work(id,1,reps,1).copy(state=state,targets=emptyList())
    private fun project(activities:List<Activity>):Pair<CanonicalProgramContext.Reading,com.programmesport.chemin.c4.PathProject> {
        val f=facts(activities);val c=CanonicalProgramContext.read(goal.id,f,zone)
        return c to CanonicalProgramContext.project(c,f)
    }
    private fun pull(activities:List<Activity>):Step = project(activities).second.sessions.flatMap {it.plan.steps}
        .first {it.exercise=="pullup" && it.block==Block.MAIN}

    @Test fun anEstablishedWorkingDoseDoesNotSilentlyGainSetsOrLoseItsConditions() {
        val next=pull(listOf(work()))
        assertEquals(2,next.sets);assertEquals(3,next.reps)
        assertEquals(180,next.rest);assertEquals(4,next.rir);assertEquals("2-0-1",next.tempo)
    }
    @Test fun anIsolatedHighSetAndAPartialDoNotReplaceTheCompositeWorkingDose() {
        val partial=isolated("partial",ActivityState.PARTIAL,1)
        val activities=listOf(work(),isolated(),partial)
        val next=pull(activities)
        assertEquals(3,next.reps);assertEquals(2,next.sets)
        val (context,project)=project(activities)
        assertEquals(6,context.view.sheet.goals.size)
        assertEquals(LocalDate.of(2027,3,20),context.view.sheet.deadline)
        assertTrue("hang_max" in project.measurementProtocolIds)
        assertTrue(project.capacities.states.filter {it.selection.capacityId=="muscle.grip_endurance"}.all {it.value==null})
        val f=facts(activities)
        assertEquals(partial,f.journal.input.activities.single {it.id=="partial"})
        val progression=ProgramProgress.read(context.view.sheet,f.journal.input,f.journal.tests,now,zone=zone)
        assertFalse(progression.single {it.goal.exercise=="pullup"}.points.any {it.sourceParentId==partial.id})
    }
    @Test fun correctedWorkingFactsAreReadAgainAndAWeakerLatestObservationIsNotHidden() {
        val corrected=work(reps=2).copy(corrected=true)
        assertEquals(2,pull(listOf(corrected,isolated())).reps)
        val weak=isolated(reps=2)
        assertEquals(1,pull(listOf(work(),weak)).reps)
    }
    @Test fun absentOrExpiredWorkingDoseStillAllowsTheExistingFirstMeasurementPath() {
        assertEquals(6,pull(listOf(isolated(reps=10))).reps)
        assertEquals(6,pull(listOf(work(days=57),isolated(reps=10))).reps)
        assertEquals(3,pull(listOf(isolated(state=ActivityState.PARTIAL,reps=20))).reps)
    }
}
