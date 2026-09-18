package com.programmesport

import org.junit.Assert.*
import org.junit.Test
import kotlinx.serialization.encodeToString

class CoachExtensionTest {
    private val pack=ContentPack.load()
    private val now=1800000000000L
    private val day=86400000L
    private fun goal(id:String="run",quality:String="run",priority:Double=1.5)=Goal(id,id,quality,if(quality=="run") "run_5k_seconds" else "general_$quality",null,if(quality=="run") "s" else "qualité",priority,null,GoalStatus.ACTIVE,now,now)
    private fun input(goals:List<Goal> = listOf(goal()))=Input(emptyList(),goals,emptyList(),pack.equipment,Settings(easyPace=390))
    private fun build(i:Input)=Coach.build(pack,i,emptyList(),now)

    @Test fun MergedHorizonServesSeveralGoalsWithoutDuplicatingRunningProgramsOrWritingFacts() {
        val a=goal();val b=goal("10k").copy(metric="run_10k_seconds")
        val i=input(listOf(a,b,goal("mobility","mobility",0.5)))
        val report=build(i)
        assertEquals(5,report.sessions.size)
        assertTrue(report.candidates.all { p -> p.steps.map { it.block }.containsAll(Block.entries) })
        assertEquals(1,report.candidates.count {it.id.startsWith("custom-running-easy-")})
        assertTrue(report.sessions.any {it.goals.map {g->g.id}.containsAll(listOf(a.id,b.id))})
        assertTrue(report.sessions.zipWithNext().all {it.first.plan.id!=it.second.plan.id})
        assertTrue(i.activities.isEmpty());assertTrue(i.decisions.isEmpty());assertTrue(i.sessions.isEmpty())
        assertEquals(report,build(i.copy(goals=i.goals.reversed())))
        assertEquals(report,Coach.build(pack,i,emptyList(),now+1000))
    }
    @Test fun ExplicitSelectionKeepsSeveralExerciseAndQualityGoalsInOneTrajectory() {
        val pull=goal("pull","pull").copy(metric="exercise_pullup_reps",unit="répétitions",exerciseTarget=ExerciseGoalSpec("pullup",GoalMeasure.REPS),target=15.0)
        val grip=goal("grip","grip")
        val run=goal("run","run")
        val all=input(listOf(pull,grip,run))
        val selected=all.copy(settings=all.settings.copy(coachGoalIds=setOf(pull.id,grip.id)))
        assertEquals(listOf(grip.id,pull.id),Coach.focusedGoals(selected).map {it.id})
        val report=build(selected)
        assertTrue(report.sessions.flatMap {it.goals}.map {it.id}.all {it in setOf(pull.id,grip.id)})
        assertTrue(report.relationships.any {it.startsWith("grip + pull")})
        assertFalse(report.relationships.any {it.contains("run")})
        assertEquals(all.goals,selected.goals)
    }
    @Test fun DeadlinePhasesAreContinuousAndNeverInferAResult() {
        fun phase(days:Long?)=CoachPeriodization.review(goal().copy(deadline=days?.let {now+it*day}),now)
        assertEquals(CoachPhase.CONTINUOUS,phase(null).phase)
        assertEquals(CoachPhase.DEVELOPMENT,phase(22).phase)
        assertEquals(CoachPhase.SPECIFIC,phase(21).phase)
        assertEquals(CoachPhase.TAPER,phase(7).phase)
        assertEquals(CoachPhase.FRESHNESS,phase(3).phase)
        assertEquals(CoachPhase.EVENT_DAY,phase(0).phase)
        val past=phase(-1)
        assertEquals(CoachPhase.REVIEW,past.phase);assertTrue(past.explanation.contains("jamais déduits"))
        assertEquals(GoalStatus.ACTIVE,past.goal.status);assertNull(past.goal.baseline)
    }
    @Test fun NearDeadlineBlocksOnlyDirectHardWorkAndKeepsSeparateGoalPhases() {
        val soon=goal("soon","run").copy(deadline=now+2*day)
        val later=goal("later","mobility").copy(deadline=now+30*day)
        val i=input(listOf(soon,later))
        val report=build(i)
        assertEquals(CoachPhase.FRESHNESS,report.periodization.first {it.goal.id=="soon"}.phase)
        assertEquals(CoachPhase.DEVELOPMENT,report.periodization.first {it.goal.id=="later"}.phase)
        assertTrue(report.sessions.filter {soon in it.goals}.none {it.plan.steps.any {s->s.hard}})
        assertEquals(listOf(soon,later),i.goals)
    }
    @Test fun CompetingDeadlinesAreExplainedWithoutMutatingOrPausingEitherGoal() {
        val urgent=goal("urgent","grip").copy(deadline=now+5*day,priority=1.0)
        val later=goal("later","mobility").copy(deadline=now+30*day,priority=1.5)
        val i=input(listOf(urgent,later))
        val report=build(i)
        val row=report.arbitrations.single()
        assertEquals(ArbitrationKind.ORDERED,row.kind)
        assertEquals(urgent.id,row.leadingGoalId)
        assertTrue(row.label.contains(urgent.name))
        assertTrue(row.explanation.contains("reste actif"))
        assertEquals(listOf(urgent,later),i.goals)
        assertTrue(i.goals.all {it.status==GoalStatus.ACTIVE})
    }
    @Test fun SharedAndEqualGoalsDoNotInventAConflictOrWinner() {
        val first=goal("five","run").copy(metric="run_5k_seconds",deadline=now+14*day)
        val second=goal("ten","run").copy(metric="run_10k_seconds",deadline=now+14*day)
        val shared=build(input(listOf(first,second))).arbitrations.single()
        assertEquals(ArbitrationKind.SHARED,shared.kind);assertNull(shared.leadingGoalId)
        val a=CoachPeriodization.review(first.copy(quality="grip"),now)
        val b=CoachPeriodization.review(second.copy(quality="mobility"),now)
        val balanced=CoachPeriodization.arbitrate(a,b,false)
        assertEquals(ArbitrationKind.BALANCED,balanced.kind);assertNull(balanced.leadingGoalId)
        assertTrue(balanced.explanation.contains("Aucun motif déclaré"))
    }
    @Test fun LegacyNullSelectionUsesAllActiveGoalsAndExplicitEmptySelectionInventsNone() {
        val active=goal("active","grip")
        val paused=goal("paused","mobility").copy(status=GoalStatus.PAUSED)
        val legacy=input(listOf(active,paused))
        assertEquals(listOf(active),Coach.focusedGoals(legacy))
        val none=legacy.copy(settings=legacy.settings.copy(coachGoalIds=emptySet()))
        assertTrue(Coach.focusedGoals(none).isEmpty())
        assertTrue(build(none).sessions.all {it.goals.isEmpty()})
    }
    @Test fun PriorityIsIndependentFromIntensityAndNeverOverridesRestrictions() {
        val i=input(listOf(goal("mobility","mobility")))
        val r=build(i)
        assertTrue(r.sessions.any {it.priority==ProgrammingPriority.HIGH && it.intensity=="Facile"})
        val red=Pain("p","dos","bilateral",7,now,"effort",setOf("zone"),redFlag=true)
        assertTrue(build(i.copy(pain=listOf(red))).sessions.isEmpty())
        assertTrue(build(i.copy(live=true)).sessions.isEmpty())
        assertTrue(build(i.copy(declined=true)).sessions.isEmpty())
        assertTrue(build(input().copy(pain=listOf(red.copy(redFlag=false,rules=setOf("no_run"))))).sessions.none {it.plan.sport=="run"})
    }
    @Test fun DeclineRemovesTheCandidateWithoutMovingItTomorrowAndExpiresAfterNewActivity() {
        val i=input();val first=build(i).sessions.first().plan
        val d=Decision("decline",now-1000,null,listOf("Pas aujourd’hui"),deferredPlan=first.id)
        val changed=build(i.copy(decisions=listOf(d)))
        assertTrue(changed.candidates.none {it.id==first.id})
        assertTrue(changed.notices.any {it.contains("aucune dette")})
        val a=Activity("climbing","climb",now-500,"UTC",duration=3600,rpe=6.0,sources=emptyList())
        val after=build(i.copy(decisions=listOf(d),activities=listOf(a)))
        assertTrue(after.candidates.any {it.id==first.id})
        assertTrue(after.qualities.getValue("grip").coverage>changed.qualities.getValue("grip").coverage)
        assertTrue(after.candidates.any {it.sport=="run"})
        assertEquals(0,after.qualities.getValue("run").opportunities)
    }
    @Test fun ChangedTargetsNeverCreateFasterPacesAndPausedGoalsDoNotServeTheHorizon() {
        val g=goal();val original=build(input(listOf(g)))
        val changed=build(input(listOf(g.copy(target=1.0))))
        assertEquals(original.candidates.map {it.steps},changed.candidates.map {it.steps})
        assertTrue(build(input(listOf(g.copy(status=GoalStatus.PAUSED)))).sessions.all {it.goals.isEmpty()})
        val gearless=Coach.build(pack,input(),emptyList(),now,true)
        assertTrue(gearless.candidates.flatMap {it.steps}.all {s->s.load.kind==LoadKind.BODYWEIGHT && pack.exercises.first {it.id==s.exercise}.equipment.isEmpty()})
        assertTrue(gearless.candidates.all {Validator(pack).errors(it,pack.equipment).isEmpty()})
    }
    @Test fun ExerciseFactsKeepTimedSetsLoadAndSideSeparateFromObjectivesAndWarmups() {
        val spec=ExerciseGoalSpec("pushup",GoalMeasure.REPS,windowSeconds=120)
        val g=goal("push","push").copy(metric="exercise_pushup_reps",unit="répétitions",target=70.0,exerciseTarget=spec)
        fun row(id:String,reps:Int,seconds:Int,load:Load=Load(LoadKind.BODYWEIGHT),block:Block=Block.MAIN)=
            SetResult(id,id,"pushup",block,1,now-1000,load,reps=reps,seconds=seconds,rir=0,techniqueOk=true)
        val a=Activity("a","strength",now-1000,"UTC",sources=emptyList(),sets=listOf(row("correct",40,120),row("wrong-time",100,60),row("warmup",150,120,block=Block.WARMUP),row("weighted",80,120,Load(LoadKind.BODYWEIGHT_PLUS,20.0))))
        val r=GoalProgress.analyze(pack,g,input(listOf(g)).copy(activities=listOf(a)),emptyList(),emptyList(),now)
        assertEquals(40.0,r.latest!!.value,0.0);assertEquals("correct",r.facts.single().evidence);assertNull(r.forecast)
        assertEquals(r.latest,GoalProgress.analyze(pack,g.copy(target=700.0),input().copy(activities=listOf(a)),emptyList(),emptyList(),now).latest)
    }
    @Test fun ForecastUsesComparableObservedHistoryAndRejectsFutureEstimatedAndStaleFacts() {
        val g=goal("weight", "aerobic").copy(metric="weight",unit="kg",target=72.0,deadline=now+100*day)
        val rows=(0..7).map {n->Observation("o$n","weight",81.0-n,"kg",now-(7-n)*7*day,"UTC",Source(Origin.MANUAL,"balance",at=now))}
        fun analyze(o:List<Observation>)=GoalProgress.analyze(pack,g,input(),emptyList(),o,now)
        val base=analyze(rows)
        assertNotNull(base.forecast);assertEquals("Moyenne",base.confidence);assertTrue(base.trend.contains("favorable"))
        val future=rows.last().copy(id="future",value=1.0,at=now+day)
        val estimated=rows.last().copy(id="estimated",value=2.0,source=Source(Origin.ESTIMATED,"BIA",at=now))
        assertEquals(base,analyze(rows+future+estimated))
        assertNull(analyze(rows.map {it.copy(at=it.at-29*day)}).forecast)
        assertNull(analyze(rows+rows.last().copy(id="zzz-other",at=now,value=74.0,source=Source(Origin.MANUAL,"autre",at=now))).forecast)
    }
    @Test fun OldGoalsDecodeWithDefaultsAndStructuredGoalsRoundTripWithoutInventingBaseline() {
        val old="""{"id":"g","name":"grip","quality":"grip","metric":"general_grip","target":null,"unit":"qualité","priority":1.0,"deadline":null,"status":"ACTIVE","created":0,"modified":0}"""
        val decoded=Codec.json.decodeFromString<Goal>(old)
        assertNull(decoded.exerciseTarget);assertNull(decoded.lowerIsBetter)
        val structured=decoded.copy(status=GoalStatus.ABANDONED,exerciseTarget=ExerciseGoalSpec("pullup",GoalMeasure.REPS,Load(LoadKind.BODYWEIGHT_PLUS,20.0)))
        assertEquals(structured,Codec.json.decodeFromString<Goal>(Codec.json.encodeToString(structured)))
        assertNull(structured.baseline)
        assertFalse(ExerciseGoalSpec("pushup",GoalMeasure.REPS,windowSeconds=-1).valid())
        assertFalse(ExerciseGoalSpec("bench",GoalMeasure.LOAD).valid())
    }
    @Test fun OldSettingsDecodeWithAllGoalsSelectedAndMalformedSelectionsAreRejected() {
        val old="""{"theme":"system","keepScreen":true,"haptics":true,"availability":{},"windows":["15:00","23:00"]}"""
        assertNull(Codec.json.decodeFromString<Settings>(old).coachGoalIds)
        fun valid(ids:Set<String>?)=CoachPreferences.valid(Settings(coachGoalIds=ids))
        assertTrue(valid(setOf("pull","grip")));assertTrue(valid(emptySet()))
        assertFalse(valid(setOf(" ")));assertFalse(valid(setOf("x".repeat(201))))
        assertFalse(valid((0..100).map {"g$it"}.toSet()))
    }
    @Test fun InvalidStructuredGoalAndDeferredDecisionCannotEnterABackup() {
        val g=goal("structured","pull").copy(metric="exercise_pullup_reps",unit="répétitions",exerciseTarget=ExerciseGoalSpec("pullup",GoalMeasure.REPS),target=15.0)
        fun entry(goal:Goal)=Entry("e",goal.id,"goal",now,now,"UTC",Codec.json.encodeToString(goal),null,false)
        assertTrue(Journal.validate(listOf(entry(g))).isEmpty())
        assertTrue(Journal.validate(listOf(entry(g.copy(target=15.5)))).isNotEmpty())
        assertTrue(Journal.validate(listOf(entry(g.copy(unit="kg")))).isNotEmpty())
        assertTrue(Journal.validate(listOf(entry(g.copy(deadline=Long.MAX_VALUE)))).isNotEmpty())
        val d=Decision("d",now,"chosen",emptyList(),applied=true,deferredPlan="postponed")
        assertTrue(Journal.validate(listOf(Entry("e",d.id,"decision",now,now,"UTC",Codec.json.encodeToString(d),null,false))).isNotEmpty())
    }

    @Test fun TimedAndUntimedRepetitionsCannotCreateOneTrend() {
        val g=goal("push","push").copy(metric="exercise_pushup_reps",unit="répétitions",target=70.0,exerciseTarget=ExerciseGoalSpec("pushup",GoalMeasure.REPS))
        val activities=(0..7).map { n ->
            val at=now-(7-n)*7*day
            val set=SetResult("s$n","step","pushup",Block.MAIN,1,at,Load(LoadKind.BODYWEIGHT),reps=20+n,seconds=if(n<7) null else 120,rir=0,techniqueOk=true)
            Activity("a$n","strength",at,"UTC",sources=emptyList(),sets=listOf(set))
        }
        val review=GoalProgress.analyze(pack,g,input().copy(activities=activities),emptyList(),emptyList(),now)
        assertEquals(1,review.facts.size);assertNull(review.forecast)
    }

    @Test fun ANewUnreliableExerciseResultCannotLeaveAnOldPositiveForecastActive() {
        val g=goal("push","push").copy(metric="exercise_pushup_reps",unit="répétitions",target=35.0,exerciseTarget=ExerciseGoalSpec("pushup",GoalMeasure.REPS))
        val activities=(0..7).map { n ->
            val at=now-(7-n)*7*day-1000
            Activity("a$n","strength",at,"UTC",sources=emptyList(),sets=listOf(
                SetResult("s$n","step","pushup",Block.MAIN,1,at,Load(LoadKind.BODYWEIGHT),reps=20+n,rir=0,techniqueOk=true)))
        }
        fun analyze(a:List<Activity>)=GoalProgress.analyze(pack,g,input().copy(activities=a),emptyList(),emptyList(),now)
        assertNotNull(analyze(activities).forecast)
        val unknown=activities.last().copy(id="unknown",at=now,sets=listOf(activities.last().sets.single().copy(id="unknown",at=now,techniqueOk=null,rir=null)))
        assertNull(analyze(activities+unknown).forecast)
        assertEquals("Faible",analyze(activities+unknown).confidence)
    }

    @Test fun GuidedStrengthTestsServeOnlyMatchingBodyweightAndTimeWindowGoals() {
        val protocol=pack.tests.first {it.id=="pushup_120"}
        val spec=ExerciseGoalSpec("pushup",GoalMeasure.REPS,windowSeconds=120)
        val g=goal("push","push").copy(metric="exercise_pushup_reps",unit="répétitions",target=70.0,exerciseTarget=spec)
        val score=TestResult("result",protocol.id,40.0,now-1000,true,true,context="standardized",version=protocol.version,attempt="result",seconds=120.0,
            conditions=BenchmarkConditions("Mêmes appuis",WeightContext(80.0,now-2000,false,"récente"),3))
        fun review(goal:Goal,result:TestResult=score)=GoalProgress.analyze(pack,goal,input(),listOf(result),emptyList(),now)
        assertEquals(40.0,review(g).latest!!.value,0.0)
        assertTrue(review(g).facts.single().source.contains("Test standardisé"))
        assertNull(review(g.copy(exerciseTarget=spec.copy(windowSeconds=60))).latest)
        assertNull(review(g.copy(exerciseTarget=spec.copy(load=Load(LoadKind.BODYWEIGHT_PLUS,20.0)))).latest)
        assertNull(review(g,score.copy(context="free")).latest)
        assertNull(review(g,score.copy(value=40.5)).latest)
        assertNull(review(g,score.copy(conditions=score.conditions!!.copy(bodyWeight=null))).latest)
    }

}
