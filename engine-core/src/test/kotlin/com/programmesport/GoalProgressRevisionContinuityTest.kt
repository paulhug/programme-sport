package com.programmesport

import java.time.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class GoalProgressRevisionContinuityTest {
    private val pack=ContentPack.load()
    private val zone=ZoneId.of("Europe/Paris")
    private val now=Instant.parse("2026-11-13T12:00:00Z").toEpochMilli()
    private val day=86400000L
    private val goal=Goal("push","100 pompes en 3 minutes","push","exercise_pushup_reps",100.0,"répétitions",1.0,null,
        GoalStatus.ACTIVE,now-60*day,now-60*day,exerciseTarget=ExerciseGoalSpec("pushup",GoalMeasure.REPS,windowSeconds=180))
    private fun activity(id:String="valid",reps:Int=100,days:Int=2,state:ActivityState=ActivityState.COMPLETED)=
        Activity(id,"strength",now-days*day,zone.id,sources=emptyList(),state=state,sets=listOf(
            SetResult("$id-set","step","pushup",Block.MAIN,1,now-days*day+1000,Load(LoadKind.BODYWEIGHT),
                reps=reps,seconds=180,rir=0,rpe=10.0,techniqueOk=true)))
    private fun read(activities:List<Activity>,g:Goal=goal,tests:List<TestResult> = emptyList())=GoalProgress.analyze(pack,g,
        Input(activities,emptyList(),emptyList(),emptyList(),Settings(timeZoneId=zone.id)),tests,emptyList(),now)
    private fun heads(a:Activity?,deleted:Boolean=false):SportJournalSnapshot {
        val entries=listOf(Entry("goal-head",goal.id,"goal",now,now,zone.id,Codec.json.encodeToString(goal)))+
            listOfNotNull(a?.let { Entry("activity-head",it.id,"activity",it.at,now,zone.id,Codec.json.encodeToString(it),deleted=deleted) })
        return SportJournalSnapshot.fromCurrent(pack,entries)
    }
    @Test fun aPartialDoesNotEraseHistoricalSuccessOrLeaveItPresentedAsCurrentConfirmation() {
        val actual=activity();val partial=activity("partial",50,1,ActivityState.PARTIAL)
        assertTrue(read(listOf(actual)).projection.contains("Cible atteinte"))
        val r=read(listOf(actual,partial))
        assertEquals(listOf("valid-set"),r.facts.map {it.evidence})
        assertEquals(actual.sets.single().at,r.latest!!.at);assertNull(r.forecast)
        assertTrue(r.projection,r.projection.contains("historique"))
        assertEquals("valid-set",r.achievement!!.fact.evidence)
        assertTrue(r.projection,r.projection.contains("actuel non confirmé"))
    }
    @Test fun correctionAndCanonicalRetractionRemoveOnlyTheActualAchievementSource() {
        val actual=activity();val corrected=actual.copy(corrected=true,sets=actual.sets.map {it.copy(reps=80)})
        val c=heads(corrected)
        val r=read(c.input.activities)
        assertEquals(80.0,r.latest!!.value,0.0);assertFalse(r.projection.contains("Cible atteinte"))
        val removed=heads(actual,true)
        val none=read(removed.input.activities)
        assertTrue(none.facts.isEmpty());assertNull(none.forecast)
        assertFalse(none.projection.contains("Cible atteinte"))
    }
    @Test fun aLowerCurrentResultAndAnOldReferenceRetainOnlyDatedHistoricalAchievement() {
        val old=activity(days=40);val current=activity("current",80,1)
        for(history in listOf(listOf(old),listOf(old,current))) {
            val r=read(history)
            assertNull(r.forecast)
            assertTrue(r.projection,r.projection.contains("historique"))
            assertEquals("valid-set",r.achievement!!.fact.evidence)
            assertTrue(r.projection,r.projection.contains(GoalDates.display(old.sets.single().at,zone)))
        }
    }
    @Test fun contradictoryNativeTestIdentityCannotKeepAChosenFirstAchievement() {
        val p=pack.tests.single {it.id=="pullup_max"}
        val g=goal.copy(id="pull",name="25 tractions",target=25.0,exerciseTarget=ExerciseGoalSpec("pullup",GoalMeasure.REPS))
        val score=TestResult("same-id",p.id,30.0,now-day,true,true,context="standardized",version=p.version,attempt="same-id",
            conditions=BenchmarkConditions("pronation",WeightContext(80.0,now-day-1000,false,"mesure"),1))
        val other=score.copy(value=10.0)
        assertEquals(30.0,read(emptyList(),g,listOf(score,score)).latest!!.value,0.0)
        for(tests in listOf(listOf(score,other),listOf(other,score))) {
            val r=read(emptyList(),g,tests)
            assertFalse(r.projection.contains("Cible atteinte"));assertNull(r.forecast)
            assertTrue(r.facts.none {it.evidence==score.id})
            assertTrue(r.dataIssues.any {it.contains("contradictoires")})
            assertTrue(GoalProgress.series(pack,g,Input(emptyList(),emptyList(),emptyList(),emptyList(),Settings()),tests,emptyList(),now)
                .all {row->row.review.facts.none {it.evidence==score.id}})
        }
    }
    @Test fun windowSideAndLoadConventionCannotTransplantAnAchievement() {
        val actual=activity()
        for(set in listOf(actual.sets.single().copy(seconds=181),actual.sets.single().copy(perSide=true),
            actual.sets.single().copy(load=Load(LoadKind.BODYWEIGHT_PLUS,5.0)))) {
            val r=read(listOf(actual.copy(sets=listOf(set))))
            assertTrue(r.facts.isEmpty());assertFalse(r.projection.contains("Cible atteinte"))
        }
        val load=Load(LoadKind.BAR_TOTAL,60.0,"bar20",20.0)
        val g=goal.copy(target=60.0,unit="kg",exerciseTarget=ExerciseGoalSpec("bench",GoalMeasure.LOAD,load,reps=5))
        for(other in listOf(Load(LoadKind.PAIR,60.0,"dumbbells"),load.copy(tare=10.0))) {
            val a=actual.copy(sets=listOf(actual.sets.single().copy(exercise="bench",load=other,reps=5,seconds=null)))
            assertTrue(read(listOf(a),g).facts.isEmpty())
        }
    }
}
