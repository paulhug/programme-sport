package com.programmesport

import java.time.*
import org.junit.Assert.*
import org.junit.Test

class GoalAchievementJourneyTest {
    @Test fun guidedAchievementRetainsItsSourceCivilDateAndBecomesHistoricalAfterAPartial() {
        val pack=ContentPack.load()
        val sourceZone=ZoneId.of("Pacific/Auckland")
        val started=Instant.parse("2026-03-08T11:30:00Z").toEpochMilli()
        val now=started+2*86400000L
        fun recorded(id:String,at:Long,reps:Int,partial:Boolean):Activity {
            val step=Step("work","pushup",Block.MAIN,if(partial) 2 else 1,seconds=180,rest=120,
                instruction="Compte réellement saisi dans la fenêtre.",purpose="Réalisation explicite.")
            var session=SessionReducer.start(id,Plan("timed","Pompes","strength",listOf(step)),at)
            fun apply(kind:ActionKind,offset:Long,result:SetResult?=null) {
                session=SessionReducer.apply(session,Action("$id-$kind",id,kind,at+offset,offset,"boot",result))
            }
            apply(ActionKind.VALIDATE,1000,SetResult("$id-count",step.id,"pushup",Block.MAIN,1,at+1000,
                Load(LoadKind.BODYWEIGHT),reps=reps,seconds=180,rir=0,rpe=10.0,techniqueOk=true))
            if(partial) apply(ActionKind.ABORT,2000) else {
                apply(ActionKind.READY,2000);apply(ActionKind.FINISH,3000)
            }
            return SessionReducer.activity(session,sourceZone.id)
        }
        val actual=recorded("actual",started,100,false)
        val partial=recorded("partial",started+86400000L,50,true)
        assertEquals(ActivityState.PARTIAL,partial.state)
        val goal=Goal("push","100 pompes en 3 minutes","push","exercise_pushup_reps",100.0,"répétitions",1.0,null,
            GoalStatus.ACTIVE,started,started,exerciseTarget=ExerciseGoalSpec("pushup",GoalMeasure.REPS,windowSeconds=180))
        fun review(a:List<Activity>)=GoalProgress.analyze(pack,goal,
            Input(a,emptyList(),emptyList(),emptyList(),Settings(timeZoneId="America/New_York")),emptyList(),emptyList(),now)
        val current=review(listOf(actual))
        assertTrue(current.achievement!!.currentComparable)
        val historical=review(listOf(actual,partial))
        assertEquals("actual-count",historical.achievement!!.fact.evidence)
        assertFalse(historical.achievement!!.currentComparable)
        assertTrue(historical.projection,historical.projection.contains("09/03/2026"))
        assertTrue(historical.projection.contains("Pacific/Auckland"))
        assertFalse(historical.projection.contains("08/03/2026"))
        assertNull(historical.forecast)
        val roadmap=AdaptiveRoadmapEngine.buildForGoal(pack,goal,
            Input(listOf(actual,partial),emptyList(),emptyList(),emptyList(),Settings(timeZoneId="America/New_York")),
            emptyList(),emptyList(),null,now)
        assertFalse("Une réussite historique ne confirme pas la trajectoire actuelle.",roadmap.canAdvanceMilestone)
        assertEquals(TrajectoryAppreciation.DONNEES_INSUFFISANTES,roadmap.trajectoryAppreciation)
        assertTrue(roadmap.trajectoryExplanation.contains("historique"))
        val corrected=actual.copy(corrected=true,sets=actual.sets.map {it.copy(reps=80)})
        assertNull(review(listOf(corrected,partial)).achievement)
        assertNull(review(listOf(partial)).achievement)
    }
}
