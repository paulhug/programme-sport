package com.programmesport

import com.programmesport.chemin.*
import com.programmesport.chemin.c4.*
import com.programmesport.chemin.c6.*
import com.programmesport.programme.*
import java.time.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class CompositeAdaptationFactFreshnessJourneyTest {
    private val pack=ContentPack.load()
    private val zone=ZoneId.of("Europe/Paris")
    private val now=Instant.parse("2026-11-13T12:00:00Z").toEpochMilli()
    private val day=86400000L
    private val settings=Settings(timeZoneId=zone.id,easyPace=null,coachMaxMinutes=90,windows=listOf("08:00","22:00"),
        weeklyMinutes=(1..7).associateWith{180},assistantHealthAccess=false)
    private val gear=pack.equipment.map{if(it.id=="dumbbells")it.copy(confirmed=true,values=listOf(10.0625,18.0625,20.125),minKg=null,maxKg=null)else it.copy(confirmed=true)}
    private val phrase="Programme de musculation : Dumbbell bench press 45,125 kg (actuellement 20,125 kg) ; 25 tractions (actuellement 6) ; 100 pompes en 3 min ; améliorer mon grip ; perdre du gras ; améliorer mon cardio"
    private fun entry(kind:String,id:String,payload:String,at:Long=now)=Entry("$kind-$id-${AssistantGateway.digest(payload.toByteArray()).take(12)}",id,kind,at,now,zone.id,payload)
    private val seed by lazy {listOf(entry("settings","preferences",Codec.json.encodeToString(settings)))+gear.map{entry("equipment",it.id,Codec.json.encodeToString(it))}}
    private val goal:Goal by lazy {
        val at=now-3*day;val facts=AmbitionAdoption.facts(pack,seed,at)
        val config=AmbitionProtocols.configure(phrase,pack,emptyList())
        val draft=Goal("draft",phrase,null,"free",null,"",1.0,null,GoalStatus.ACTIVE,at,at,ambitionConfiguration=config)
        val project=CheminProjector.project(AmbitionUnderstanding.understand(phrase),facts,AmbitionProtocols.selections(draft,facts))
        val decision=HeldPathDecision("adopt","proposal",PathDecision.ADOPT,at,"facts",AmbitionProtocols.packFingerprint(pack),"Six cibles relues.")
        AmbitionAdoption.goal(project,0,at).copy(ambitionConfiguration=config,heldPath=HeldPathCodec.capture(project,facts.journal,pack,at,decision))
    }
    private fun facts(activities:List<Activity> = emptyList(),sessions:List<Session> = emptyList()):UserTrajectoryFacts {
        val heads=seed+entry("goal",goal.id,Codec.json.encodeToString(goal),goal.created)+
            activities.map{entry("activity",it.id,Codec.json.encodeToString(it),it.at)}+sessions.map{entry("session",it.id,Codec.json.encodeToString(it),it.started)}
        val snapshot=SportJournalSnapshot.fromCurrent(pack,heads)
        val context=CanonicalProgramContext.read(goal.id,AmbitionAdoption.facts(pack,heads,now),zone)
        assertEquals(6,context.view.sheet.goals.size);assertEquals(goal.heldPath,context.view.sourceGoal.heldPath)
        return UserTrajectoryFacts(snapshot.input,snapshot.tests,snapshot.engagements,plannedActivities=snapshot.plannedActivities)
    }
    private fun play(id:String,plan:Plan,start:Long,partial:Boolean=false):Session {
        val boot="synthetic-$id";var elapsed=0L;var count=0
        var session=SessionReducer.start(id,plan,start,BenchmarkClock(start,0,boot))
        fun action(kind:ActionKind,result:SetResult?=null){count++;session=SessionReducer.apply(session,Action("$id-$count",id,kind,start+elapsed,elapsed,boot,result))}
        while(session.current!=null){
            val step=session.plan.steps.single{it.id==session.current};elapsed+=(step.seconds?.toLong()?:30L)*1000
            val result=SetResult("$id-result-$count",step.id,step.exercise,step.block,session.actual.count{it.step==step.id}+1,
                start+elapsed,step.load,reps=step.reps,seconds=step.seconds,distanceM=step.distanceM,rir=3,rpe=7.0,techniqueOk=true,perSide=step.perSide)
            action(ActionKind.VALIDATE,result)
            if(partial && step.block==Block.MAIN){elapsed++;action(ActionKind.ABORT);return session}
            if(session.current!=null){elapsed+=step.rest*1000L;action(ActionKind.READY)}
        }
        elapsed++;action(ActionKind.FINISH);return session
    }
    private fun report(facts:UserTrajectoryFacts)=TrajectorySimulator.simulate(pack,SimulationRequest(facts,
        listOf(SessionBudgetHypothesis("light","Temps disponible30minutes",30)),now,7))
    private fun card(facts:UserTrajectoryFacts):TrajectoryAdoptionCard {
        val request=SimulationRequest(facts,listOf(SessionBudgetHypothesis("light","Temps disponible30minutes",30)),now,7)
        val report=TrajectorySimulator.simulate(pack,request)
        assertTrue(report.baseline.accepted);assertTrue(report.arms.single().accepted)
        return TrajectoryAdoption.card(request,report,"light")
    }
    private fun activitySource(f:UserTrajectoryFacts)=TrajectoryAdoption.sources(f,now,7).single{it.source==FactSource.ACTIVITIES}.fingerprint

    @Test fun correctingRealPartialWorkChangesObservedFatigueAndInvalidatesThePreviouslyLightenedProposal() {
        val session=play("partial",pack.templates.first{it.id=="foundation"},now-2*day,true)
        val original=SessionReducer.activity(session,zone.id);assertEquals(ActivityState.PARTIAL,original.state)
        val row=original.sets.first{it.block==Block.MAIN};assertNotNull(row.reps)
        val before=facts(listOf(original),listOf(session));val issued=card(before)
        assertTrue(TrajectoryAdoption.verify(issued,before,now,7).matches)
        val correctedRow=row.copy(reps=maxOf(1,row.reps!!/2))
        val correction=SessionReducer.apply(session,Action("correct-reps",session.id,ActionKind.EDIT_RESULT,now-1000,
            now-1000-session.started,"synthetic-${session.id}",correctedRow,target=row.id))
        val revised=SessionReducer.activity(correction,zone.id)
        assertEquals(original.duration,revised.duration);assertEquals(original.sources,revised.sources)
        val after=facts(listOf(revised),listOf(correction))
        val engine=Engine(pack,Clock.fixed(Instant.ofEpochMilli(now),zone))
        assertTrue(engine.contribution(original).fatigue.values.any{it>0})
        assertNotEquals(engine.contribution(original).fatigue,engine.contribution(revised).fatigue)
        assertNotEquals(report(before).baseline.trajectory!!.qualities,report(after).baseline.trajectory!!.qualities)
        val verified=TrajectoryAdoption.verify(issued,after,now,7)
        assertFalse("A changed observed dose cannot reuse the old adjustment card",verified.matches)
        assertEquals(listOf(FactSource.ACTIVITIES),verified.relevantChanges)
        assertTrue(ProgramProgress.read(CanonicalProgramContext.read(goal.id,AmbitionAdoption.facts(pack,
            seed+entry("goal",goal.id,Codec.json.encodeToString(goal)),now),zone).view.sheet,after.input,emptyList(),now,zone=zone).all{it.points.isEmpty()})
    }

    @Test fun loadEffortTechniqueReviewAndPrescribedDoseCorrectionsAllRequireFreshSources() {
        val pair=Load(LoadKind.PAIR,20.125,"dumbbells")
        val plan=CalibrationPlanning(pack).create("db-calibration","db_bench",pair,pair.copy(kg=10.0625),gear,acknowledged=true)
        val session=play("complete-db",plan,now-day);val original=SessionReducer.activity(session,zone.id)
        val before=facts(listOf(original),listOf(session));val issued=card(before)
        val index=original.sets.indexOfFirst{it.block==Block.MAIN}
        fun row(change:(SetResult)->SetResult)=original.copy(sets=original.sets.mapIndexed{i,r->if(i==index)change(r)else r})
        val changes=listOf(row{it.copy(load=it.load.copy(kg=18.0625))},row{it.copy(rpe=9.0)},row{it.copy(rir=1)},
            row{it.copy(techniqueOk=false)},row{it.copy(realRest=120)},row{it.copy(context="pain")},
            original.copy(reviewState=ReviewState.TO_REVIEW),original.copy(conflicts=mapOf("dose" to listOf(1.0,2.0))),
            original.copy(planned=original.planned.mapValues{it.value+1}),
            original.copy(targets=original.targets.map{if(it.block==Block.MAIN)it.copy(reps=it.reps?.plus(1))else it}))
        for(changed in changes){
            assertTrue(changed.sets.all(ResultValidation::valid))
            val fresh=before.copy(input=before.input.copy(activities=listOf(changed)))
            val verification=TrajectoryAdoption.verify(issued,fresh,now,7)
            assertFalse("Correction must invalidate the relevant source: $changed",verification.matches)
            assertEquals(listOf(FactSource.ACTIVITIES),verification.relevantChanges)
        }
    }

    @Test fun inaccessibleTransportAndClinicalMetadataStayOutsideTheNewDoseFingerprintAndNotesStaySeparate() {
        val session=play("private-metadata",pack.templates.first{it.id=="foundation"},now-day,true)
        val base=SessionReducer.activity(session,zone.id).copy(conflicts=mapOf("private-clinical-marker" to listOf(110.0)))
        val before=facts(listOf(base),listOf(session))
        val privateNoise=base.copy(rawObservationIds=setOf("private-health-transport-id"),
            fieldSources=mapOf("clinical-note" to Source(Origin.IMPORTED,"PRIVATE_HEALTH_LABEL","PRIVATE_PATIENT_ID",now,SourceDataDomain.HEALTH)),
            conflicts=mapOf("other-private-marker" to listOf(70.0)),
            targets=base.targets.map{it.copy(instruction="PRIVATE_CLINICAL_INSTRUCTION",purpose="PRIVATE_GPS_COMMENT")})
        val after=before.copy(input=before.input.copy(activities=listOf(privateNoise)))
        assertFalse(before.input.settings.assistantHealthAccess)
        assertEquals(activitySource(before),activitySource(after))
        val noted=before.copy(input=before.input.copy(activities=listOf(base.copy(notes="PRIVATE_NOTE_CHANGED"))))
        assertEquals(activitySource(before),activitySource(noted))
        val changed=TrajectoryAdoption.verify(card(before),noted,now,7)
        assertFalse(changed.matches);assertEquals(listOf(FactSource.ACTIVITY_NOTES),changed.irrelevantChanges)
        assertTrue(changed.relevantChanges.isEmpty())
    }

    @Test fun plannedMissedOrImportedHealthIntentionsDoNotBecomeObservedWorkOrRewriteTheComposite() {
        val empty=facts();val initial=report(empty)
        val world=AssistantWorld(pack,empty.input,listOf(goal),settings=settings,now=now,zone=zone,journalRevisions=listOf("canonical"))
        val planned=WeekActions.prepare(world).activities.single()
        val missed=planned.copy(at=now-14*day)
        val health=Activity("unobserved-health-intent","run",now+day,zone.id,duration=3600,rpe=9.0,
            sources=listOf(Source(Origin.IMPORTED,"Health intent","private-health-id",now,SourceDataDomain.HEALTH)),state=ActivityState.PLANNED)
        val current=facts(listOf(planned,missed.copy(id="legacy-missed",sources=listOf(Source(Origin.MANUAL,"Intention passée",at=now-14*day))),health))
        assertTrue(current.input.activities.isEmpty());assertEquals(3,current.plannedActivities.size)
        val changed=report(current)
        assertEquals(initial.baseline.trajectory!!.qualities,changed.baseline.trajectory!!.qualities)
        assertEquals(listOf(goal.id),changed.baseline.goals.map{it.goalId})
        assertTrue(changed.arms.single().planning!!.proposals.all{it.proposal.plan!!.estimatedMinutes<=30})
        assertTrue(changed.drafts.all{!it.persisted})
        assertEquals(goal,empty.input.goals.single());assertEquals(goal.heldPath,current.input.goals.single().heldPath)
    }

    @Test fun aChangedPaletteOrLoadConventionInvalidatesThePreviouslyPreparedAdaptation() {
        val before=facts();val issued=card(before)
        val dumbbells=before.input.equipment.single{it.id=="dumbbells"}
        val used=Load(LoadKind.PAIR,20.125,"dumbbells")
        assertTrue(dumbbells.allows(used))
        val changes=listOf(
            dumbbells.copy(values=dumbbells.values.filter{it!=20.125}),
            dumbbells.copy(kind=LoadKind.MACHINE),
            dumbbells.copy(values=emptyList(),minKg=5.0,maxKg=18.0),
            dumbbells.copy(confirmed=false))
        for(changed in changes){
            assertTrue(changed.valid());assertFalse(changed.allows(used))
            val fresh=before.copy(input=before.input.copy(equipment=before.input.equipment.map{
                if(it.id==changed.id)changed else it}))
            val verification=TrajectoryAdoption.verify(issued,fresh,now,7)
            assertFalse("Unavailable old load must require a fresh adaptation: $changed",verification.matches)
            assertEquals(listOf(FactSource.EQUIPMENT),verification.relevantChanges)
            assertEquals(goal,fresh.input.goals.single())
        }
    }

    @Test fun changedTareAndBandPaletteAreRelevantButEquipmentSourceNotesStayPrivate() {
        val original=facts()
        val before=original.copy(input=original.input.copy(equipment=original.input.equipment+
            Equipment("synthetic-band","Élastique synthétique",LoadKind.BAND,bands=listOf("light"),confirmed=true)))
        val issued=card(before)
        val bar=before.input.equipment.single{it.id=="bar20"}
        val band=before.input.equipment.first{it.kind==LoadKind.BAND}
        for(changed in listOf(bar.copy(tare=15.0),band.copy(bands=band.bands+"SYNTHETIC_NEW_BAND"))){
            assertTrue(changed.valid())
            val fresh=before.copy(input=before.input.copy(equipment=before.input.equipment.map{
                if(it.id==changed.id)changed else it}))
            val verification=TrajectoryAdoption.verify(issued,fresh,now,7)
            assertFalse(verification.matches)
            assertEquals(listOf(FactSource.EQUIPMENT),verification.relevantChanges)
        }
        val relabeled=before.copy(input=before.input.copy(equipment=before.input.equipment.map{
            it.copy(name="SYNTHETIC_LABEL",source="PRIVATE_SOURCE_NOTE")}))
        assertEquals(TrajectoryAdoption.sources(before,now,7).single{it.source==FactSource.EQUIPMENT},
            TrajectoryAdoption.sources(relabeled,now,7).single{it.source==FactSource.EQUIPMENT})
    }
}
