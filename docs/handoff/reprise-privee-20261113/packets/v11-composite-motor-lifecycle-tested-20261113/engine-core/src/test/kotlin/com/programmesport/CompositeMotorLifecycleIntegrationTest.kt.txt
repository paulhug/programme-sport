package com.programmesport

import com.programmesport.chemin.*
import com.programmesport.chemin.c4.*
import com.programmesport.chemin.c6.*
import com.programmesport.programme.*
import com.programmesport.outing.*
import java.time.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class CompositeMotorLifecycleIntegrationTest {
    private val pack=ContentPack.load()
    private val zone=ZoneId.of("Europe/Paris")
    private val initial=Instant.parse("2026-03-22T10:00:00Z").toEpochMilli()
    private val day=86400000L
    private val phrase="Programme de musculation : Dumbbell bench press pas 50 kg mais 45,125 kg (actuellement 20,125 kg) ; " +
        "25 tractions (actuellement 6) ; 100 pompes en 5 min, non plutôt 3 min ; améliorer mon grip ; perdre du gras ; améliorer mon cardio ; échéance le 30/03/2027"
    private val parent=GoalProgram("program","Six axes",defaultPriority=1.4,defaultDeadline=GoalDates.parse("30/04/2026",zone),created=initial-4*day,modified=initial-4*day)
    private val settings=Settings(timeZoneId=zone.id,coachMaxMinutes=45,easyPace=null,windows=listOf("08:00","22:00"),weeklyMinutes=(1..7).associateWith{180})
    private val gear=pack.equipment.map {e->when(e.id) {
        "dumbbells"->e.copy(confirmed=true,values=listOf(10.0625,20.125,22.0),minKg=null,maxKg=null)
        "bar20"->e.copy(confirmed=true,values=listOf(20.0,42.125,60.0),tare=20.0,minKg=null,maxKg=null)
        else->e.copy(confirmed=true)
    }}
    private val pair=Load(LoadKind.PAIR,20.125,"dumbbells")
    private fun e(kind:String,id:String,payload:String,at:Long,version:String="")=Entry(
        "$kind-$id-${AssistantGateway.digest((payload+version).toByteArray()).take(12)}",id,kind,at,at,zone.id,payload)
    private fun baseHeads(at:Long)=listOf(e("settings","preferences",Codec.json.encodeToString(settings),at),
        e("goal_program",parent.id,Codec.json.encodeToString(parent),at))+gear.map{e("equipment",it.id,Codec.json.encodeToString(it),at)}
    private val goal:Goal by lazy {
        val at=initial-3*day;val f=AmbitionAdoption.facts(pack,baseHeads(at),at)
        val config=AmbitionProtocols.configure(phrase,pack,emptyList())
        val draft=Goal("draft",phrase,null,"free",null,"",1.0,null,GoalStatus.ACTIVE,at,at,ambitionConfiguration=config)
        val project=CheminProjector.project(AmbitionUnderstanding.understand(phrase),f,AmbitionProtocols.selections(draft,f))
        val decision=HeldPathDecision("adopt","six-proposal",PathDecision.ADOPT,at,"reviewed",AmbitionProtocols.packFingerprint(pack),"Six cibles relues explicitement.")
        AmbitionAdoption.goal(project,0,at).copy(ambitionConfiguration=config,programId=parent.id,
            inheritProgramDeadline=true,inheritProgramPriority=true,heldPath=HeldPathCodec.capture(project,f.journal,pack,at,decision))
    }
    private inner class State(val at:Long,val heads:List<Entry>) {
        val snapshot by lazy {SportJournalSnapshot.fromCurrent(pack,heads)}
        val facts by lazy {AmbitionAdoption.facts(pack,heads,at)}
        val canonical by lazy {CanonicalProgramContext.read(goal.id,facts,zone)}
        val actuals get()=snapshot.input.activities
        val allActivities get()=heads.filter{it.kind=="activity" && !it.deleted}.map{Codec.json.decodeFromString<Activity>(it.payload)}
        fun time(now:Long)=State(now,heads)
        fun put(head:Entry)=State(at,heads.filterNot{it.kind==head.kind && it.entity==head.entity}+head)
        fun record(session:Session,source:Activity=SessionReducer.activity(session,zone.id)):State =
            put(e("session",session.id,Codec.json.encodeToString(session),session.started)).put(e("activity",source.id,Codec.json.encodeToString(source),source.at))
        fun readings()=ProgramProgress.read(canonical.view.sheet,snapshot.input,snapshot.tests,at,facts.journal.observations,zone)
        fun refs()=ProgramReferences.fromReadings(readings())
        fun world():AssistantWorld {
            val i=snapshot.input.copy(declined=DayRestDecision.declined(snapshot.input.decisions,snapshot.input.activities,at,zone))
            return AssistantWorld(pack,i,listOf(goal),listOfNotNull(canonical.view.program),allActivities,settings=i.settings,
                now=at,zone=zone,journalRevisions=snapshot.revision)
        }
        fun assertSix() {
            val c=canonical.view
            assertEquals(goal,c.sourceGoal);assertEquals(goal.heldPath,c.sourceGoal.heldPath)
            assertEquals(6,c.sheet.goals.size);assertEquals(parent.defaultDeadline,c.effectiveGoal.deadline)
            assertEquals(parent.defaultPriority!!,c.effectiveGoal.priority,0.0)
            assertEquals(listOf(45.125),c.sheet.goals.single{it.exercise=="db_bench"}.targets)
            assertEquals(listOf(25.0),c.sheet.goals.single{it.exercise=="pullup"}.targets)
            val push=c.sheet.goals.single{it.exercise=="pushup"};assertEquals(listOf(100.0),push.targets);assertEquals(180,push.windowSeconds)
            assertEquals(GoalStatus.ACTIVE,c.sourceGoal.status)
        }
    }
    private fun initialState()=State(initial,baseHeads(initial)+e("goal",goal.id,Codec.json.encodeToString(goal),goal.created))
    /** Actual event time includes the measured work and rest, rather than validating timed work instantaneously. */
    private fun play(id:String,plan:Plan,start:Long,push:Int?=null,partial:Boolean=false):Session {
        var s=SessionReducer.start(id,plan,start,BenchmarkClock(start,0,"synthetic-boot-$id"));var elapsed=0L;var action=0
        fun apply(kind:ActionKind,result:SetResult?=null) {
            action++;s=SessionReducer.apply(s,Action("$id-action-$action",id,kind,start+elapsed,elapsed,"synthetic-boot-$id",result))
        }
        while(s.current!=null) {
            val step=s.plan.steps.single{it.id==s.current}
            val count=if(step.exercise=="pushup" && step.seconds==180)push else step.reps
            elapsed+=(step.seconds?.toLong() ?: 30L)*1000
            val result=SetResult("$id-result-$action",step.id,step.exercise,step.block,s.actual.count{it.step==step.id}+1,
                start+elapsed,step.load,reps=count,seconds=step.seconds,distanceM=step.distanceM,rir=4,techniqueOk=true,perSide=step.perSide)
            apply(ActionKind.VALIDATE,result)
            if(partial && step.block==Block.MAIN) {elapsed++;apply(ActionKind.ABORT);return s}
            if(s.current!=null) {elapsed+=step.rest*1000L;apply(ActionKind.READY)}
        }
        elapsed++;apply(ActionKind.FINISH);return s
    }
    private data class Seed(val stateAt:Long,val session:Session)
    private fun calibration(state:State):Pair<State,Session> {
        state.assertSix()
        assertTrue(state.refs().all{it.measured==null && it.measuredAt==null})
        val plan=CalibrationPlanning(pack).create("first-db","db_bench",pair,pair.copy(kg=10.0625),gear,acknowledged=true)
        val session=play("calibration",plan,initial-2*day)
        val result=SessionReducer.activity(session,zone.id)
        assertTrue(CalibrationPlanning.review(plan,result,initial).usable)
        val next=state.record(session)
        assertEquals(20.125*1.2,next.refs().single{it.goal.exercise=="db_bench"}.measured!!,0.0)
        assertTrue(next.readings().filter{it.goal.exercise!="db_bench"}.all{it.points.isEmpty()})
        return next to session
    }
    private fun upper(state:State):Plan {
        val project=CanonicalProgramContext.project(state.canonical,state.facts)
        val coverage=ProgramPreparationCoverage.read(state.canonical,project,state.facts)
        assertEquals(6,coverage.rows.size)
        return project.sessions.first{candidate->candidate.plan.steps.any{it.exercise=="pushup" && it.block==Block.MAIN && it.seconds==180}}.plan
    }
    private fun axisReview(state:State):GoalAnalysis {
        val axis=goal.copy(id=goal.id+"-push",name="100 pompes en 3 min",metric="exercise_pushup_reps",unit="répétitions",target=100.0,
            exerciseTarget=ExerciseGoalSpec("pushup",GoalMeasure.REPS,windowSeconds=180))
        return GoalProgress.analyze(pack,axis,state.snapshot.input,state.snapshot.tests,emptyList(),state.at)
    }
    private fun trajectory(state:State)=TrajectorySimulator.simulate(pack,SimulationRequest(UserTrajectoryFacts(state.snapshot.input,
        state.snapshot.tests,state.snapshot.engagements,plannedActivities=state.snapshot.plannedActivities),now=state.at,horizonDays=7))

    @Test fun adoptedSixAxisProgrammeSurvivesMeasuredCalibrationWeekPartialCompletionCorrectionAndWithdrawal() {
        var state=calibration(initialState()).first
        val before=state.readings();val fatigue=Engine(pack,Clock.fixed(Instant.ofEpochMilli(state.at),zone)).replay(state.snapshot.input)
        val rest=DayRestDecision.rest("rest-sunday",initial-1000)
        state=state.put(e("decision",rest.id,Codec.json.encodeToString(rest),rest.at))
        val adoption=WeekActions.prepare(state.world())
        assertEquals(LocalDate.of(2026,3,23),Instant.ofEpochMilli(adoption.from).atZone(zone).toLocalDate())
        assertEquals(167*3600000L,adoption.until-adoption.from)
        assertTrue(adoption.activities.isNotEmpty());assertTrue(adoption.activities.all{it.state==ActivityState.PLANNED && it.sets.isEmpty() && it.at in adoption.from until adoption.until})
        adoption.activities.forEach{state=state.put(e("activity",it.id,Codec.json.encodeToString(it),it.at))}
        assertEquals(before,state.readings())
        assertEquals(fatigue,Engine(pack,Clock.fixed(Instant.ofEpochMilli(state.at),zone)).replay(state.snapshot.input))
        assertTrue(state.snapshot.plannedActivities.isNotEmpty());assertFalse(state.snapshot.input.activities.any{it.state==ActivityState.PLANNED})
        val partialStart=initial+day
        state=state.time(partialStart)
        val partial=play("partial-body",upper(state),partialStart,96,true)
        val observed=SessionReducer.activity(partial,zone.id)
        assertEquals(ActivityState.PARTIAL,observed.state)
        assertTrue(Engine(pack,Clock.fixed(Instant.ofEpochMilli(partial.finished!!+1),zone)).contribution(observed).fatigue.values.any{it>0})
        state=state.time(partial.finished!!+1).record(partial)
        assertEquals(before,state.readings());assertNull(axisReview(state).achievement)
        val completeStart=initial+3*day
        state=state.time(completeStart)
        val complete=play("complete-body",upper(state),completeStart,96)
        val completeActivity=SessionReducer.activity(complete,zone.id)
        assertTrue(CalibrationPlanning.review(complete.plan,completeActivity,complete.finished!!+1).usable)
        state=state.time(complete.finished!!+1).record(complete)
        val normalStart=initial+6*day
        state=state.time(normalStart)
        val repeated=PrescriptionPlanning(pack,state.at).repeat(complete,completeActivity)
        assertFalse(repeated.calibration)
        val prepared=PrescriptionPlanning(pack,state.at).prepare(repeated,state.snapshot.input)
        assertTrue(prepared.errors.toString(),prepared.errors.isEmpty())
        assertEquals(180,prepared.plan.steps.single{it.exercise=="pushup" && it.block==Block.MAIN}.seconds)
        val normal=play("normal-body",prepared.plan,normalStart,100)
        val normalActivity=SessionReducer.activity(normal,zone.id)
        assertEquals("normal",normalActivity.context)
        state=state.time(normal.finished!!+1).record(normal)
        val pullupResults=(completeActivity.sets+normalActivity.sets).filter{it.exercise=="pullup"}.map{it.id}.toSet()
        assertTrue(state.readings().single{it.goal.kind==ProgramSheet.Kind.GRIP}.points.none{it.sourceId in pullupResults})
        val achieved=axisReview(state).achievement
        assertNotNull(achieved);assertEquals(normal.id,achieved!!.fact.sourceProof!!.parentId)
        assertTrue(state.readings().filter{it.goal.kind in setOf(ProgramSheet.Kind.BODY_WEIGHT,ProgramSheet.Kind.CARDIO)}.all{it.points.isEmpty()})
        val original=state.heads.single{it.kind=="activity" && it.entity==normal.id}
        val corrected=normalActivity.copy(corrected=true,sets=normalActivity.sets.map{if(it.exercise=="pushup" && it.block==Block.MAIN)it.copy(reps=80)else it})
        state=state.put(e("activity",normal.id,Codec.json.encodeToString(corrected),normal.started,"correction").copy(supersedes=original.id))
        assertNull(axisReview(state).achievement)
        assertEquals(80.0,state.refs().single{it.goal.exercise=="pushup"}.measured!!,0.0)
        val current=state.heads.single{it.kind=="activity" && it.entity==normal.id}
        state=state.put(current.copy(id="withdrawn-normal",supersedes=current.id,deleted=true))
        assertNull(axisReview(state).achievement)
        assertTrue(state.readings().flatMap{it.points}.none{it.sourceParentId==normal.id})
        assertTrue(Engine(pack,Clock.fixed(Instant.ofEpochMilli(state.at),zone)).recommend(state.snapshot.input).plans.none{it.id=="repeat-${normal.id}"})
        assertEquals(100,Codec.json.decodeFromString<Activity>(original.payload).sets.single{it.exercise=="pushup" && it.block==Block.MAIN}.reps)
        val follow=PlannedSessionFollowUp.read(pack,state.snapshot,state.at)
        assertEquals(adoption.activities.size,follow.intentions.size)
        assertTrue(follow.requiresPlacementReview)
        assertTrue(state.snapshot.plannedActivities.all{it.state==ActivityState.PLANNED})
        val report=trajectory(state);assertTrue(report.baseline.accepted)
        assertTrue(report.drafts.all{!it.persisted})
        val roadmap=AdaptiveRoadmapEngine.buildForGoal(pack,goal,state.snapshot.input,state.snapshot.tests,emptyList(),report.baseline.trajectory,state.at)
        assertEquals(parent.defaultDeadline,roadmap.deadline)
        state.assertSix()
    }

    private class Memory:OutingPersistence {
        val data=linkedMapOf<String,MutableList<String>>()
        override fun append(id:String,line:String){data.getOrPut(id){mutableListOf()}+=line}
        override fun lines(id:String)=data[id]?.toList().orEmpty()
        override fun ids()=data.keys.toList()
        override fun delete(id:String)=data.remove(id)!=null
    }
    private fun recording(id:String,start:Long,broken:Boolean):OutdoorPublication {
        val store=OutingStore(Memory());store.create(OutingMetadata(id,OutdoorKind.RUN,"Trace synthétique",start,departureZone=zone.id))
        val live=OutdoorUse.Session(id,OutdoorKind.RUN,null,store);fun at(sec:Long)=Instant.ofEpochMilli(start+sec*1000)
        live.start(at(0));live.accept(45.0,6.0,at(0),4.0,null);live.accept(45.0001,6.0,at(10),4.0,null)
        if(broken)live.interruptAcquisition(at(11)) else live.pause(at(11))
        if(!broken)live.resume(at(600))
        live.accept(45.01,6.0,at(601),4.0,null);live.accept(45.0101,6.0,at(611),4.0,null);live.stop(at(612))
        return OutdoorJournal.publication(store,id,false,start+613000)
    }
    private fun State.publish(publication:OutdoorPublication):State {
        val raw=publication.raw;val activity=ActivityFusion.merge(listOf(raw))
        val rawHead=e("raw_activity",raw.id,Codec.json.encodeToString(raw),raw.receivedAt).copy(source="outdoor",sourceId=raw.id)
        return put(rawHead).put(e("activity",activity.id,Codec.json.encodeToString(activity),activity.at))
    }

    @Test fun recordedOutdoorVolumeAcrossDstAndItsCorrectionRemainSeparateFromTheSixCapacityTargets() {
        var state=calibration(initialState()).first
        val adoption=WeekActions.prepare(state.world())
        adoption.activities.forEach{state=state.put(e("activity",it.id,Codec.json.encodeToString(it),it.at))}
        val start=Instant.parse("2026-03-29T00:59:50Z").toEpochMilli()
        val publication=recording("paused",start,false);assertTrue(publication.qualified)
        val recorded=publication.raw.activity
        assertEquals(612L,recorded.duration);assertEquals(20L,recorded.activeDuration)
        assertEquals(EffortContinuity.PAUSES_DECLARED,recorded.effortContinuity)
        state=state.time(start+614000).publish(publication)
        val actual=state.snapshot.input.activities.single{it.id==recorded.id}
        assertEquals(20L,ActiveDuration.admissibleSeconds(actual))
        val review=EnduranceProgress.build(state.snapshot.input.activities,"run",state.at)
        assertEquals(20L,review.latest!!.durationSeconds)
        assertEquals(20*1000.0/actual.distanceM!!,review.latest!!.paceSecondsPerKm!!,0.0)
        assertFalse(ActiveDuration.demonstratesContinuousRun(actual));assertNull(review.comparable)
        assertTrue(state.readings().filter{it.goal.kind in setOf(ProgramSheet.Kind.GRIP,ProgramSheet.Kind.CARDIO,ProgramSheet.Kind.BODY_WEIGHT)}.all{it.points.isEmpty()})
        assertNull(RunTrainingZones.select(pack,state.snapshot.tests,state.at).reference)
        val previous=state.heads.single{it.kind=="activity" && it.entity==actual.id}
        val corrected=actual.copy(activeDuration=30,corrected=true,fieldSources=actual.fieldSources+
            ("activeDuration" to Source(Origin.MANUAL,"Correction déclarée",actual.id,state.at)))
        state=state.put(e("activity",actual.id,Codec.json.encodeToString(corrected),actual.at,"correction").copy(supersedes=previous.id))
        assertEquals(30L,EnduranceProgress.build(state.snapshot.input.activities,"run",state.at).latest!!.durationSeconds)
        assertEquals(20L,Codec.json.decodeFromString<Activity>(previous.payload).activeDuration)
        val broken=recording("interrupted",start+day,true);assertFalse(broken.qualified)
        state=state.time(start+day+614000).publish(broken)
        assertTrue(state.allActivities.any{it.id==broken.raw.activity.id && it.state==ActivityState.PARTIAL})
        assertFalse(state.snapshot.input.activities.any{it.id==broken.raw.activity.id})
        val allReview=EnduranceProgress.build(state.allActivities,"run",state.at)
        assertTrue(allReview.latest!!.reviewRequired);assertNull(allReview.latest!!.paceSecondsPerKm)
        val current=state.heads.single{it.kind=="activity" && it.entity==actual.id}
        state=state.put(current.copy(id="withdrawn-outdoor",supersedes=current.id,deleted=true))
        assertFalse(state.snapshot.input.activities.any{it.id==actual.id})
        assertTrue(state.heads.any{it.kind=="raw_activity" && it.entity==publication.raw.id})
        val follow=PlannedSessionFollowUp.read(pack,state.snapshot,state.at)
        assertEquals(adoption.activities.size,follow.intentions.size);assertTrue(follow.requiresPlacementReview)
        assertTrue(trajectory(state).baseline.accepted)
        state.assertSix()
    }

    private fun recipe(steps:List<Step>)=steps.map{listOf(it.exercise,it.block,it.sets,it.reps,it.seconds,it.distanceM,it.load,it.rest,it.tempo,it.rir,it.perSide,it.paceLow,it.paceHigh,it.hard)}
    @Test fun rereviewingTheSameWeekDoesNotAddAnIdenticalRecipeAlreadyAdoptedForTheComposite() {
        var state=calibration(initialState()).first
        val adopted=WeekActions.prepare(state.world())
        val before=state.readings()
        adopted.activities.forEach{state=state.put(e("activity",it.id,Codec.json.encodeToString(it),it.at))}
        assertEquals(before,state.readings())
        val again=try{WeekActions.prepare(state.world())}catch(error:IllegalArgumentException){
            assertTrue(error.message.orEmpty(),error.message.orEmpty().contains("Aucune proposition datée"));null
        }
        assertTrue("The same unchanged programme week cannot accumulate identical recipes on every review",
            again?.activities.orEmpty().none{candidate->adopted.activities.any{recipe(it.targets)==recipe(candidate.targets)}})
        state.assertSix()

        // A different dose sharing every exercise remains a different proposition.
        val original = adopted.activities.first()
        val changed = original.copy(targets = original.targets.map { step ->
            if (step.block == Block.MAIN) step.copy(sets = step.sets + 1) else step
        })
        val differentDose = calibration(initialState()).first.put(e("activity", changed.id, Codec.json.encodeToString(changed), changed.at))
        val differentBefore = differentDose.heads
        assertTrue(WeekActions.prepare(differentDose.world()).activities.isNotEmpty())
        assertEquals(differentBefore, differentDose.heads)

        // A user/source outside the planner cannot be attributed to this composite.
        val otherSource = original.copy(id = "explicit-user-session", sources = listOf(Source(Origin.MANUAL, "Séance choisie", recordId = "user-session", at = initial)))
        val manual = calibration(initialState()).first.put(e("activity", otherSource.id, Codec.json.encodeToString(otherSource), otherSource.at))
        assertTrue(WeekActions.prepare(manual.world()).activities.isNotEmpty())

        // Legacy planner sources have no goal ID: never absorb another programme by a shared recipe.
        val otherGoal = goal.copy(id = "ambition-00000000-0000-4000-8000-000000000002")
        val twoGoals = state.put(e("goal", otherGoal.id, Codec.json.encodeToString(otherGoal), otherGoal.created))
        assertEquals(2, twoGoals.snapshot.input.goals.size)
        assertTrue(WeekActions.prepare(twoGoals.world()).activities.isNotEmpty())

        // Re-review is read-only and preserves an explicitly adopted multiplicity.
        val second = original.copy(id = "explicit-second-occurrence", at = original.at + day)
        val repeated = state.put(e("activity", second.id, Codec.json.encodeToString(second), second.at))
        val headsBefore = repeated.heads
        runCatching { WeekActions.prepare(repeated.world()) }
        assertEquals(headsBefore, repeated.heads)
        assertTrue(repeated.snapshot.plannedActivities.any { it.id == original.id })
        assertTrue(repeated.snapshot.plannedActivities.any { it.id == second.id })
    }
}
