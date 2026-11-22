package com.programmesport.experience.ambition

import com.programmesport.*
import com.programmesport.chemin.c6.*
import com.programmesport.programme.*
import java.time.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class ProgramPreparationCoverageJourneyTest {
    private val pack=ContentPack.load()
    private val zone=ZoneId.of("Europe/Paris")
    private val now=Instant.parse("2026-11-13T12:00:00Z").toEpochMilli()
    private val day=86_400_000L
    private val phrase="Programme de musculation : développé couché 140 kg (actuellement 60 kg) ; " +
        "25 tractions (actuellement 6) ; 100 pompes en 3 min ; améliorer mon grip ; perdre du gras ; améliorer mon cardio"
    private val goal:Goal by lazy {
        val at=now-day
        val configuration=AmbitionProtocols.configure(phrase,pack,emptyList())
        val draft=Goal("ambition-123e4567-e89b-12d3-a456-426614174020",phrase,null,"free",null,"",1.0,null,
            GoalStatus.ACTIVE,at,at,ambitionConfiguration=configuration)
        fun entry(kind:String,id:String,payload:String)=Entry("adoption-$kind-$id",id,kind,at,at,zone.id,payload)
        val heads=listOf(entry("settings","preferences",Codec.json.encodeToString(Settings(timeZoneId=zone.id,
            coachMaxMinutes=180,weeklyMinutes=(1..7).associateWith{180},windows=listOf("00:00","23:59")))))+
            pack.equipment.map{entry("equipment",it.id,Codec.json.encodeToString(it.copy(confirmed=true)))}
        val facts=AmbitionAdoption.facts(pack,heads,at)
        val initial=com.programmesport.chemin.c4.CheminProjector.project(
            com.programmesport.chemin.AmbitionUnderstanding.understand(phrase),facts,AmbitionProtocols.selections(draft,facts))
        val decision=HeldPathDecision("equipment-adoption","equipment-proposal",
            PathDecision.ADOPT,at,"equipment-facts",AmbitionProtocols.packFingerprint(pack),"Programme relu explicitement.")
        val held=com.programmesport.chemin.c6.HeldPathCodec.capture(initial,facts.journal,pack,at,decision)
        AmbitionAdoption.goal(initial,0,at).copy(deadline=now+60*day,ambitionConfiguration=configuration,heldPath=held)
    }
    private val bar=pack.equipment.single{it.id=="bar20"}.copy(confirmed=true,values=listOf(20.0,42.125,60.0),tare=20.0)
    private fun measured(load:Load=Load(LoadKind.BAR_TOTAL,60.0,"bar20",20.0)) = Activity("measured","strength",now-day,zone.id,
        sources=emptyList(),sets=listOf(SetResult("measured-set","bench-work","bench",Block.MAIN,1,now-day+1000,
            load,reps=5,rir=3,techniqueOk=true)))
    private fun project(gear:Equipment,activities:List<Activity> = emptyList(),sourceGoal:Goal=goal,minutes:Int=180,windows:List<String> = listOf("00:00","23:59")):Pair<com.programmesport.chemin.c4.PathProject,com.programmesport.chemin.c4.PathFacts> {
        fun entry(kind:String,id:String,payload:String)=Entry("head-$kind-$id-${AssistantGateway.digest(payload.toByteArray())}",id,kind,now,now,zone.id,payload)
        val settings=Settings(timeZoneId=zone.id,easyPace=null,coachMaxMinutes=180,
            weeklyMinutes=(1..7).associateWith{minutes},windows=windows)
        val inventory=pack.equipment.map{if(it.id==gear.id)gear else it.copy(confirmed=true)}
        val heads=listOf(entry("goal",sourceGoal.id,Codec.json.encodeToString(sourceGoal)),entry("settings","preferences",Codec.json.encodeToString(settings)))+
            inventory.map{entry("equipment",it.id,Codec.json.encodeToString(it))}+
            activities.map{entry("activity",it.id,Codec.json.encodeToString(it))}
        val f=AmbitionAdoption.facts(pack,heads,now);val c=CanonicalProgramContext.read(sourceGoal.id,f,zone)
        assertEquals(6,c.view.sheet.goals.size)
        assertEquals(listOf(140.0),c.view.sheet.goals.single{it.exercise=="bench"}.targets)
        assertEquals(listOf(25.0),c.view.sheet.goals.single{it.exercise=="pullup"}.targets)
        val push=c.view.sheet.goals.single{it.exercise=="pushup"}
        assertEquals(listOf(100.0),push.targets);assertEquals(180,push.windowSeconds)
        assertEquals(sourceGoal,c.view.sourceGoal)
        assertEquals(sourceGoal.heldPath,c.view.sourceGoal.heldPath)
        assertTrue(c.view.sourceGoal.notes!!.startsWith(AmbitionAdoption.NOTES_PREFIX))
        val projected=CanonicalProgramContext.project(c,f)
        assertTrue(projected.capacities.states.filter{it.selection.capacityId=="muscle.grip_endurance"}.all{it.value==null})
        val progress=ProgramProgress.read(c.view.sheet,f.journal.input,f.journal.tests,now,zone=zone)
        assertTrue("One bench result never measures the other five goals",progress.filter{it.goal.exercise!="bench"}.all{it.points.isEmpty()})
        return projected to f
    }
    private fun bench(p:com.programmesport.chemin.c4.PathProject)=p.sessions.flatMap{it.plan.steps}.first{it.exercise=="bench" && it.block==Block.MAIN}

    private fun read(p:com.programmesport.chemin.c4.PathProject?,f:com.programmesport.chemin.c4.PathFacts)=
        ProgramPreparationCoverage.read(CanonicalProgramContext.read(goal.id,f,zone),p,f)

    @Test fun noCurrentSessionKeepsAllSixTargetsAndTheAdoptedDocumentWithoutClaimingPreparation() {
        val (p,f)=project(bar,minutes=10,windows=emptyList())
        val reading=read(p,f)
        assertEquals(0,reading.availability.candidateCount)
        assertEquals(0,reading.preparedGoalCount);assertEquals(6,reading.rows.size)
        assertTrue(reading.rows.all{it.state==ProgramPreparationCoverage.State.NO_CURRENT_PREPARATION && it.steps.isEmpty() && it.sources.isEmpty()})
        val scene=AmbitionScenes.atelier(p.ambitions.single(),p,AtelierStep.PATH,true,preparation=reading)
        assertEquals(reading.rows,scene.path.componentPreparation)
        assertEquals("Aucune séance proposée",scene.path.currentPreparationLabelFr)
        assertTrue(scene.path.coverage.filter{it.seal==CoverageSeal.BUILT}.all{it.methodLabelFr=="Méthode disponible"})
        assertEquals(goal.heldPath,CanonicalProgramContext.read(goal.id,f,zone).view.sourceGoal.heldPath)
        assertEquals(com.programmesport.chemin.c4.PathSeal.BUILT,p.seal)
    }

    @Test fun actualSharedExerciseReferencesKeepGripAndTheTimedPushupConditionDistinct() {
        val (p,f)=project(bar)
        val reading=read(p,f)
        assertEquals(6,reading.rows.size)
        fun resolve(ref:ProgramPreparationCoverage.StepReference):Step {
            val candidate=p.sessions.single{it.id==ref.candidateId}
            assertEquals(candidate.plan.id,ref.planId)
            return candidate.plan.steps.single{it.id==ref.stepId && it.exercise==ref.exerciseId}
        }
        val grip=reading.rows.single{it.goal.kind==ProgramSheet.Kind.GRIP}
        assertTrue(grip.steps.isNotEmpty())
        assertTrue(grip.steps.all{resolve(it).exercise=="dead_hang"})
        assertTrue(grip.steps.none{resolve(it).exercise=="pullup"})
        val push=reading.rows.single{it.goal.exercise=="pushup"}
        assertTrue(push.steps.isNotEmpty())
        assertTrue(push.steps.all{resolve(it).seconds==180 && resolve(it).sets==1 && !resolve(it).perSide})
        assertTrue(push.steps.all{resolve(it).reps==null}) // desired 100 is not today's compulsory dose
        val pull=reading.rows.single{it.goal.exercise=="pullup"}
        assertTrue(pull.steps.isNotEmpty())
        assertTrue(pull.steps.any{a->grip.steps.any{it.candidateId==a.candidateId}}) // one shared real session, not stacked programmes
        assertEquals(p.sessions.size,reading.availability.candidateCount)
        reading.rows.flatMap{it.steps}.forEach{resolve(it)}
        assertTrue(reading.rows.single{it.goal.kind==ProgramSheet.Kind.BODY_WEIGHT}.limitationFr.contains("Aucune mesure"))
        assertTrue(reading.rows.single{it.goal.kind==ProgramSheet.Kind.CARDIO}.limitationFr.contains("ne mesure pas"))
        assertTrue(p.capacities.states.filter{it.selection.capacityId=="muscle.grip_endurance"}.all{it.value==null})
    }

    @Test fun aRealReducedBudgetKeepsUnpreparedAxesInsteadOfDeletingThemOrCallingThemMeasured() {
        val (p,f)=project(bar,minutes=20)
        val reading=read(p,f)
        assertTrue(p.sessions.isNotEmpty())
        assertTrue("actual partial preparation: $reading",reading.preparedGoalCount in 1..5)
        assertEquals(6,reading.rows.size)
        val push=reading.rows.single{it.goal.exercise=="pushup"}
        if(push.steps.isNotEmpty() && push.state==ProgramPreparationCoverage.State.GENERAL_PREPARATION)
            assertTrue(push.limitationFr.contains("pas dans la fenêtre"))
        assertEquals(goal,f.journal.input.goals.single())
        assertEquals(p.sessions,reading.project!!.sessions)
        assertTrue(reading.rows.any{it.state==ProgramPreparationCoverage.State.NO_CURRENT_PREPARATION})
    }

    @Test fun staleProjectAndTamperedPrescriptionCannotBecomeCurrentCoverageFacts() {
        val (old,oldFacts)=project(bar)
        val (_,changed)=project(bar,minutes=20)
        val fresh=CanonicalProgramContext.read(goal.id,changed,zone)
        assertThrows(IllegalArgumentException::class.java){ProgramPreparationCoverage.read(fresh,old,changed)}
        val first=old.sessions.first()
        val forged=first.copy(plan=first.plan.copy(steps=first.plan.steps.mapIndexed{i,t->if(i==0)t.copy(seconds=(t.seconds?:1)+1) else t}))
        assertThrows(IllegalArgumentException::class.java){read(old.copy(sessions=listOf(forged)+old.sessions.drop(1)),oldFacts)}
    }

    @Test fun pausedParentLeavesMetadataAndSixGoalsReadableButNeverRetainsOldCandidates() {
        val (p,f)=project(bar)
        val child=goal.copy(programId="parent")
        val parent=GoalProgram("parent","Programme",status=GoalProgramStatus.PAUSED,created=now-day,modified=now)
        val goalEntry=f.journal.entries.single{it.kind=="goal"}.copy(id="paused-child",payload=Codec.json.encodeToString(child))
        val parentEntry=Entry("parent-head",parent.id,"goal_program",now,now,zone.id,Codec.json.encodeToString(parent))
        val heads=f.journal.entries.filterNot{it.kind=="goal"}+goalEntry+parentEntry
        val paused=AmbitionAdoption.facts(pack,heads,now)
        val c=CanonicalProgramContext.read(goal.id,paused,zone)
        val reading=ProgramPreparationCoverage.read(c,p,paused)
        assertNull(reading.project);assertEquals(6,reading.rows.size)
        assertEquals(0,reading.preparedGoalCount)
        assertEquals(child,c.view.sourceGoal);assertEquals(goal.heldPath,child.heldPath)
        assertEquals("parent-head",reading.programHeadId)
    }
}
