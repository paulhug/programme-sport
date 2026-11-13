package com.programmesport

import com.programmesport.chemin.c6.AmbitionAdoption
import com.programmesport.programme.CanonicalProgramContext
import java.time.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class RoadmapCanonicalDeadlineJourneyTest {
    private val pack=ContentPack.load()
    private val zone=ZoneId.of("America/New_York")
    private val now=Instant.parse("2026-03-08T16:00:00Z").toEpochMilli()
    private val day=86400000L
    private fun date(day:String)=LocalDate.parse(day).atStartOfDay(zone).toInstant().toEpochMilli()
    private val rawDate=date("2027-01-15")
    private val parent=GoalProgram("programme","Six axes",defaultPriority=1.5,defaultDeadline=null,created=now-60*day,modified=now)
    private fun child(id:String,metric:String,target:Double,unit:String,spec:ExerciseGoalSpec?=null,quality:String?=null)=
        Goal(id,"$id · échéance citée le 20/03/2028",quality,metric,target,unit,0.5,rawDate,GoalStatus.ACTIVE,now-60*day,now,
            exerciseTarget=spec,programId=parent.id,inheritProgramDeadline=true,inheritProgramPriority=true)
    private val children=listOf(child("bench","exercise_bench_load",140.0,"kg",ExerciseGoalSpec("bench",GoalMeasure.LOAD,
        Load(LoadKind.BAR_TOTAL,60.0,"bar20",20.0),reps=5)),child("pull","exercise_pullup_reps",25.0,"répétitions",ExerciseGoalSpec("pullup",GoalMeasure.REPS)),
        child("push","exercise_pushup_reps",100.0,"répétitions",ExerciseGoalSpec("pushup",GoalMeasure.REPS,windowSeconds=180)),
        child("grip","exercise_dead_hang_seconds",60.0,"s",ExerciseGoalSpec("dead_hang",GoalMeasure.SECONDS)),
        child("composition","fat_pct",15.0,"%").copy(lowerIsBetter=true),
        RunningGoals.timedGoal(pack,RunningGoalRequest(5000.0,1500.0,rawDate),now-60*day,"cardio").copy(programId=parent.id,
            inheritProgramPriority=true,inheritProgramDeadline=true,priority=0.5))
    private fun heads(p:GoalProgram=parent,goals:List<Goal> = children,activities:List<Activity> = emptyList()):List<Entry> {
        fun e(kind:String,id:String,value:String)=Entry("head-$kind-$id",id,kind,now,now,zone.id,value)
        return listOf(e("goal_program",p.id,Codec.json.encodeToString(p)),e("settings","preferences",Codec.json.encodeToString(Settings(timeZoneId=zone.id))))+
            goals.map {e("goal",it.id,Codec.json.encodeToString(it))}+activities.map {e("activity",it.id,Codec.json.encodeToString(it))}
    }
    private fun input(p:GoalProgram=parent,goals:List<Goal> = children,activities:List<Activity> = emptyList())=
        SportJournalSnapshot.fromCurrent(pack,heads(p,goals,activities)).input
    private fun roadmap(p:GoalProgram=parent,goals:List<Goal> = children,activities:List<Activity> = emptyList())=
        AdaptiveRoadmapEngine.buildForProgram(pack,p,goals,input(p,goals,activities),emptyList(),emptyList(),null,now)
    private fun work(id:String,reps:Int,at:Long)=Activity(id,"strength",at,zone.id,sources=listOf(Source(Origin.MANUAL,"Saisie sportive",at=at)),sets=listOf(
        SetResult("$id-result","push","pushup",Block.MAIN,1,at+1000,Load(LoadKind.BODYWEIGHT),reps=reps,seconds=180,rir=0,rpe=10.0,techniqueOk=true)))
    private fun history()=(0..5).map {i->work("history-$i",50+i*5,now-(36-i*7)*day)}

    @Test fun removingTheInheritedDateDoesNotReviveSixRawDeadlinesOrTheirPhrase() {
        val effective=input().goals
        assertEquals(6,effective.size);assertTrue(effective.all {it.deadline==null && it.priority==1.5})
        assertTrue(effective.all {CoachPeriodization.review(it,now,zone).phase==CoachPhase.CONTINUOUS})
        val result=roadmap()
        assertNull("Retrait explicite du programme : aucune échéance RAW n’est réactivée.",result.deadline)
        assertEquals(6.0,result.target.value!!,0.0)
        assertEquals(children.map {it.deadline},List(6){rawDate})
        val phrase="Programme de musculation : développé couché 140 kg ; 25 tractions ; 100 pompes en 3 min ; améliorer mon grip ; perdre du gras ; améliorer mon cardio ; échéance le 20/03/2028"
        val composite=children.first().copy(id="ambition-123e4567-e89b-12d3-a456-426614174020",name=phrase,metric="free",target=null,exerciseTarget=null)
        val f=AmbitionAdoption.facts(pack,heads(goals=listOf(composite)),now)
        val context=CanonicalProgramContext.read(composite.id,f,zone)
        assertEquals(6,context.view.sheet.goals.size);assertNull(context.view.sheet.deadline)
        assertEquals(listOf(LocalDate.of(2028,3,20)),context.view.citedDates)
        assertNull(roadmap(goals=listOf(composite)).deadline)
    }
    @Test fun eachChildForecastUsesTheInheritedExpiredCalendarRatherThanItsRawFutureDate() {
        val expired=parent.copy(defaultDeadline=date("2026-03-07"))
        val actual=history();val effective=input(expired,activities=actual).goals.single {it.id=="push"}
        val direct=AdaptiveRoadmapEngine.buildForGoal(pack,effective,input(expired,activities=actual),emptyList(),emptyList(),null,now)
        val coordinated=roadmap(expired,activities=actual)
        assertFalse(direct.canAdvanceMilestone)
        assertEquals(direct.trajectoryAppreciation,coordinated.trajectoryAppreciation)
        assertEquals(expired.defaultDeadline,coordinated.deadline)
    }
    @Test fun aPastDeadlineKeepsRealAchievementButCannotClaimAdvanceAfterCorrectionOrRetraction() {
        val g=children.single {it.id=="push"}.copy(deadline=date("2026-03-07"),inheritProgramDeadline=false)
        val real=work("measured",100,now-day)
        fun read(a:List<Activity>)=AdaptiveRoadmapEngine.buildForGoal(pack,g,input(goals=listOf(g),activities=a),emptyList(),emptyList(),null,now)
        val historical=read(listOf(real))
        assertTrue(historical.trajectoryExplanation.contains("Cible atteinte"))
        assertFalse("Réussite datée conservée, mais l’échéance passée doit être relue.",historical.canAdvanceMilestone)
        val corrected=real.copy(corrected=true,sets=real.sets.map {it.copy(reps=80)})
        for(r in listOf(read(listOf(corrected)),read(emptyList()))) {
            assertFalse(r.canAdvanceMilestone);assertFalse(r.trajectoryExplanation.contains("Cible atteinte"))
            assertTrue(r.trajectoryExplanation,r.trajectoryExplanation.contains("échéance",true))
        }
        assertEquals(GoalStatus.ACTIVE,g.status)
    }
    @Test fun eventDayUsesTheDeclaredCivilZoneAcrossTheSpringGapWithoutInventingTimeLeft() {
        val g=children.single {it.id=="push"}.copy(deadline=date("2026-03-08"),inheritProgramDeadline=false)
        assertEquals(CoachPhase.EVENT_DAY,CoachPeriodization.review(g,now,zone).phase)
        val result=AdaptiveRoadmapEngine.buildForGoal(pack,g,input(goals=listOf(g),activities=history()),emptyList(),emptyList(),null,now)
        assertTrue(result.trajectoryExplanation,result.trajectoryExplanation.contains("aujourd’hui"))
        assertFalse(result.trajectoryExplanation.contains("dépassée"));assertFalse(result.canAdvanceMilestone)
        assertEquals(23*3600000L,date("2026-03-09")-date("2026-03-08"))
    }
    @Test fun aRawIndividualCallUsesOnlyItsMatchingCanonicalInheritedMetadata() {
        val raw=children.single {it.id=="push"}
        val canonical=input()
        val result=AdaptiveRoadmapEngine.buildForGoal(pack,raw,canonical,emptyList(),emptyList(),null,now)
        assertNull(result.deadline);assertEquals(ProgrammingPriority.HIGH,result.priority)
        fun rejects(goal:Goal,projection:Input) {
            try {AdaptiveRoadmapEngine.buildForGoal(pack,goal,projection,emptyList(),emptyList(),null,now);fail("Une source périmée ou absente doit être relue.")}
            catch(_:IllegalArgumentException) {}
        }
        rejects(raw,canonical.copy(goals=emptyList()))
        val changed=canonical.copy(goals=canonical.goals.map {if(it.id==raw.id) it.copy(target=200.0) else it})
        rejects(raw,changed)
        val own=raw.copy(inheritProgramDeadline=false,inheritProgramPriority=false)
        rejects(own,canonical.copy(goals=listOf(own.copy(deadline=null))))
        rejects(own,canonical.copy(goals=listOf(own.copy(priority=1.5))))
    }
    @Test fun anExplicitIndividualDateSurvivesRemovalOfTheProgramDefault() {
        val own=children.first().copy(deadline=date("2026-03-09"),inheritProgramDeadline=false)
        val goals=children.map {if(it.id==own.id) own else it.copy(deadline=date("2026-03-07"))}
        val result=roadmap(goals=goals)
        assertEquals(own.deadline,result.deadline)
        assertEquals(own.deadline,input(goals=goals).goals.single {it.id==own.id}.deadline)
        assertEquals(6,result.chapters.first().milestones.size)
    }
}
