package com.programmesport.chemin.c5

import com.programmesport.*
import com.programmesport.chemin.c6.*
import com.programmesport.programme.*
import java.time.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class CompositeTemporalRealizationJourneyTest {
    private val pack=ContentPack.load()
    private val zone=ZoneId.of("Europe/Paris")
    private val now=Instant.parse("2026-10-25T01:15:00Z").toEpochMilli()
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
    private fun project(gear:Equipment,activities:List<Activity> = emptyList(),sourceGoal:Goal=goal):Pair<com.programmesport.chemin.c4.PathProject,com.programmesport.chemin.c4.PathFacts> {
        fun entry(kind:String,id:String,payload:String)=Entry("head-$kind-$id-${AssistantGateway.digest(payload.toByteArray())}",id,kind,now,now,zone.id,payload)
        val settings=Settings(timeZoneId=zone.id,easyPace=null,coachMaxMinutes=180,
            weeklyMinutes=(1..7).associateWith{180},windows=listOf("00:00","23:59"))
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
        return projected to f
    }
    private fun bench(p:com.programmesport.chemin.c4.PathProject)=p.sessions.flatMap{it.plan.steps}.first{it.exercise=="bench" && it.block==Block.MAIN}


    private fun engine(at:Long=now)=Engine(pack,Clock.fixed(Instant.ofEpochMilli(at),zone))
    private fun guided(id:String,days:Int=1):Activity {
        val plan=project(bar).first.sessions.first{p->p.plan.steps.any{it.exercise=="pullup" && it.block==Block.MAIN}}.plan
        val start=now-days*day
        var s=SessionReducer.start(id,plan,start);var tick=0L
        fun act(kind:ActionKind,result:SetResult?=null) {
            tick++
            s=SessionReducer.apply(s,Action("$id-$tick",id,kind,start+tick*1000,tick*1000,"boot",result))
        }
        while(s.current!=null) {
            val t=s.plan.steps.single{it.id==s.current}
            val ordinal=s.actual.count{it.step==t.id}+1
            act(ActionKind.VALIDATE,SetResult("$id-r$tick",t.id,t.exercise,t.block,ordinal,start+tick*1000,t.load,
                reps=if(t.exercise=="pushup" && t.seconds==180)50 else t.reps,seconds=t.seconds,distanceM=t.distanceM,
                rir=4,techniqueOk=true,perSide=t.perSide))
            act(ActionKind.READY)
        }
        act(ActionKind.FINISH)
        val a=SessionReducer.activity(s,zone.id)
        return a.copy(corrected=true,sets=a.sets.filter{it.exercise=="pullup"})
    }
    // Ephemeral specification of the named component, never another persisted ambition.
    private val pullReading:Goal get()=goal.copy(quality="pull",metric="exercise_pullup_reps",target=25.0,unit="reps",
        exerciseTarget=ExerciseGoalSpec("pullup",GoalMeasure.REPS),lowerIsBetter=false)

    @Test fun futureSetsInAPastPartialNeverInflateCurrentFatigueOrRenormalizeTheObservedDose() {
        val source=guided("mixed")
        val past=source.sets.first().copy(at=now-1000)
        val future=source.sets[1].copy(at=now+1000)
        val mixed=source.copy(state=ActivityState.PARTIAL,sets=listOf(past,future))
        val visible=mixed.copy(sets=listOf(past))
        val (_,facts)=project(bar,listOf(mixed))
        assertEquals(goal,facts.journal.input.goals.single())
        assertEquals(mixed,facts.journal.input.activities.single())
        assertEquals(engine().contribution(visible),engine().contribution(mixed))
        assertTrue(engine().contribution(mixed).fatigue.values.any{it>0})
        assertEquals(engine().replay(facts.journal.input.copy(activities=listOf(visible))),engine().replay(facts.journal.input))
        assertEquals(source.planned,mixed.planned) // no normalization to a falsely completed smaller prescription
        val anchor=guided("anchor",20)
        val completed=mixed.copy(state=ActivityState.COMPLETED)
        val (_,context)=project(bar,listOf(anchor,completed))
        val recovering=CoachRecovery.review(pack,context.journal.input,pullReading,now)
        assertEquals(0,recovering.confirmedExposures)
        assertEquals(70,recovering.volumePercent);assertTrue(recovering.blocksHardWork)
    }

    @Test fun anAllFutureCorrectionCannotDateARecoveryOrFallBackToTheActivityDuration() {
        val anchor=guided("anchor",20)
        val future=guided("corrected-future").let{a->a.copy(duration=1800,sets=a.sets.map{it.copy(at=now+60_000)})}
        val (_,facts)=project(bar,listOf(anchor,future))
        val review=CoachRecovery.review(pack,facts.journal.input,pullReading,now)
        assertEquals(anchor.at,review.lastRelevantAt)
        assertEquals(0,review.confirmedExposures);assertTrue(review.blocksHardWork)
        assertTrue(engine().contribution(future).stimulus.isEmpty())
        assertTrue(engine().contribution(future).fatigue.isEmpty())
        assertEquals(engine().replay(facts.journal.input.copy(activities=listOf(anchor))),engine().replay(facts.journal.input))
        assertTrue(CoachRecovery.occurrences(pack,facts.journal.input,pullReading,now).none{
            it.activityId==future.id && it.relevance==CoachRecovery.Relevance.COUNTED})
    }

    @Test fun threeFutureDatedReturnsCannotReleaseHardWorkButBecomeAdmissibleAtTheirRealInstant() {
        val anchor=guided("anchor",20)
        val future=(4 downTo 2).map{day->guided("return-$day",day).let{a->a.copy(sets=a.sets.map{it.copy(at=now+60_000)})}}
        val (_,facts)=project(bar,listOf(anchor)+future)
        val before=CoachRecovery.review(pack,facts.journal.input,pullReading,now)
        assertTrue(before.blocksHardWork);assertEquals(anchor.at,before.lastRelevantAt)
        val after=CoachRecovery.review(pack,facts.journal.input,pullReading,now+60_000)
        assertFalse(after.blocksHardWork);assertEquals(100,after.volumePercent)
    }

    @Test fun repeatedParisCivilHourUsesExactInstantsForMixedFactsAndTheInclusiveCutoff() {
        val source=guided("fall-back")
        val pastAt=Instant.parse("2026-10-25T00:30:00Z").toEpochMilli()
        val futureAt=Instant.parse("2026-10-25T01:30:00Z").toEpochMilli()
        assertEquals(Instant.ofEpochMilli(pastAt).atZone(zone).toLocalDateTime(),Instant.ofEpochMilli(futureAt).atZone(zone).toLocalDateTime())
        val past=source.sets[0].copy(at=pastAt);val future=source.sets[1].copy(at=futureAt)
        val current=source.copy(state=ActivityState.PARTIAL,sets=listOf(past,future))
        val (_,facts)=project(bar,listOf(current))
        assertEquals(engine().contribution(current.copy(sets=listOf(past))),engine().contribution(current))
        assertEquals(current.at,CoachRecovery.review(pack,facts.journal.input,pullReading,now).lastRelevantAt)
        val atBoundary=engine(futureAt).contribution(current)
        assertEquals(atBoundary,engine(futureAt+1).contribution(current))
        assertTrue(atBoundary.fatigue.any{(id,value)->value>(engine().contribution(current).fatigue[id]?:0.0)})
    }

    @Test fun correctedAndDeletedCurrentHeadsNeverResurrectTheOldPastRowsOrTheOldBaseline() {
        val original=measured()
        val corrected=original.copy(corrected=true,sets=original.sets.map{it.copy(at=now+1000)})
        fun entry(id:String,a:Activity,at:Long,supersedes:String?=null,deleted:Boolean=false)=
            Entry(id,a.id,"activity",a.at,at,zone.id,Codec.json.encodeToString(a),supersedes=supersedes,deleted=deleted)
        val old=entry("old-measure",original,now-1000)
        val edited=entry("new-measure",corrected,now,old.id)
        assertTrue(Journal.validate(listOf(old,edited)).toString(),Journal.validate(listOf(old,edited)).isEmpty())
        val selected=Journal.visibleIncludingDeleted(listOf(old,edited)).single()
        assertEquals(edited,selected)
        val (_,before)=project(bar,listOf(original));val (_,after)=project(bar,listOf(Codec.json.decodeFromString<Activity>(selected.payload)))
        assertNotNull(V11GeneralMethods.estimatedMax(before.journal.input,"bench",now))
        assertNull(V11GeneralMethods.estimatedMax(after.journal.input,"bench",now))
        assertTrue(engine().contribution(after.journal.input.activities.single()).stimulus.isEmpty())
        val deleted=edited.copy(id="deleted-measure",supersedes=edited.id,recorded=now+1,deleted=true)
        assertTrue(Journal.visible(listOf(old,edited,deleted)).isEmpty())
        assertEquals(original.sets.first().at,now-day+1000) // immutable historical source untouched
    }
}
