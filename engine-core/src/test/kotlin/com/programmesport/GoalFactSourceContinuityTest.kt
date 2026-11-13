package com.programmesport

import java.time.Instant
import org.junit.Assert.*
import org.junit.Test

class GoalFactSourceContinuityTest {
    private val pack=ContentPack.load()
    private val now=Instant.parse("2026-11-13T12:00:00Z").toEpochMilli()
    private val day=86400000L
    private val goal=Goal("push","Pompes","push","exercise_pushup_reps",100.0,"répétitions",1.0,null,
        GoalStatus.ACTIVE,now-60*day,now-60*day,exerciseTarget=ExerciseGoalSpec("pushup",GoalMeasure.REPS,windowSeconds=180))
    private fun activity(id:String,reps:Int,days:Int)=Activity(id,"strength",now-days*day,"UTC",sources=emptyList(),
        sets=listOf(SetResult("same-set-id","step","pushup",Block.MAIN,1,now-days*day+1000,Load(LoadKind.BODYWEIGHT),
            reps=reps,seconds=180,rir=0,rpe=10.0,techniqueOk=true)))
    private fun input(activities:List<Activity>)=Input(activities,emptyList(),emptyList(),emptyList(),Settings())
    private fun read(activities:List<Activity>)=GoalProgress.analyze(pack,goal,input(activities),emptyList(),emptyList(),now)
    @Test fun workFactRetainsActualSetAndParentRatherThanOnlyDisplayEvidence() {
        val first=activity("activity-first",20,2)
        val other=activity("activity-other",25,1)
        val facts=read(listOf(first,other)).facts
        assertEquals(2,facts.size)
        assertEquals(GoalFactSource(GoalFactSourceType.SET,"same-set-id","activity-first"),facts[0].sourceProof)
        assertEquals(GoalFactSource(GoalFactSourceType.SET,"same-set-id","activity-other"),facts[1].sourceProof)
        assertNotEquals(facts[0].sourceProof!!.identity(),facts[1].sourceProof!!.identity())
    }
    @Test fun backfillAndValueCorrectionKeepTheActualProofWhileRemovalDoesNotRetargetIt() {
        val chosen=activity("chosen",20,2)
        val proof=read(listOf(chosen)).facts.single().sourceProof
        assertNotNull(proof)
        val corrected=chosen.copy(corrected=true,sets=chosen.sets.map {it.copy(reps=18)})
        val withBackfill=read(listOf(activity("backfill",10,5),corrected)).facts
        assertEquals(proof,withBackfill.last().sourceProof)
        assertEquals(18.0,withBackfill.last().point.value,0.0)
        assertTrue(read(listOf(activity("replacement",20,2))).facts.none {it.sourceProof==proof})
        assertTrue(read(emptyList()).facts.isEmpty())
    }
    @Test fun observationProofUsesItsRealIdAndChangesAtSameDateWhenTheSourceIsReplaced() {
        val weight=goal.copy(id="weight",name="Poids",metric="weight",unit="kg",target=70.0,exerciseTarget=null,lowerIsBetter=true)
        fun read(observations:List<Observation>)=GoalProgress.analyze(pack,weight,input(emptyList()),emptyList(),observations,now)
        val a=Observation("observation-a","weight",80.25,"kg",now-day,"UTC",Source(Origin.MANUAL,"Saisie",at=now-day))
        val proof=read(listOf(a)).facts.single().sourceProof
        assertEquals(GoalFactSource(GoalFactSourceType.OBSERVATION,a.id),proof)
        val b=a.copy(id="observation-b")
        assertNotEquals(proof,read(listOf(b)).facts.single().sourceProof)
        assertEquals(80.25,read(listOf(a)).latest!!.value,0.0)
    }
    @Test fun standardizedResultKeepsTheTestIdentityRatherThanItsProtocolOrAttemptDate() {
        val p=pack.tests.single {it.id=="pullup_max"}
        val g=goal.copy(id="pull",name="Tractions",target=25.0,exerciseTarget=ExerciseGoalSpec("pullup",GoalMeasure.REPS))
        val result=TestResult("actual-test",p.id,12.0,now-day,true,true,context="standardized",version=p.version,attempt="actual-test",
            conditions=BenchmarkConditions("pronation",WeightContext(80.0,now-day-1000,false,"mesure"),1))
        val fact=GoalProgress.analyze(pack,g,input(emptyList()),listOf(result),emptyList(),now).facts.single()
        assertEquals(GoalFactSource(GoalFactSourceType.TEST,result.id),fact.sourceProof)
    }
    @Test fun legacyEvidenceTextNeverBecomesAClaimedProofOrSyntheticLink() {
        val fact=GoalFact(Point(now,20.0),"Série saisie","looks-like-an-id")
        assertNull(fact.sourceProof)
    }
    @Test fun realizedRunCapturesTheOriginalActivityWithoutParsingSyntheticObservationIdentity() {
        val g=RunningGoals.timedGoal(pack,RunningGoalRequest(17400.0,5400.0,now+90*day),now,"goal-real-run")
        val activity=Activity("actual-realized-source","run",now-day,"UTC",duration=6300,distanceM=17400.0,
            sources=listOf(Source(Origin.MEASURED,"GPS","external-trace-record",at=now-day)),
            activeDuration=6300,effortContinuity=EffortContinuity.CONTINUOUS)
        val captured=mutableListOf<Pair<Observation,Activity>>()
        val original=RunningGoals.realizedObservations(pack,listOf(activity),g,now)
        val observed=RunningGoals.realizedObservations(pack,listOf(activity),g,now) {o,a ->captured+=o to a}
        assertEquals(original,observed)
        assertSame(activity,captured.single().second)
        fun facts(rows:List<Activity>)=GoalProgress.series(pack,g,input(rows),emptyList(),emptyList(),now)
            .firstOrNull {it.id=="realized:run"}?.review?.facts.orEmpty()
        val proof=facts(listOf(activity)).single().sourceProof
        assertEquals(GoalFactSource(GoalFactSourceType.ACTIVITY,activity.id),proof)
        assertNotEquals(activity.sources.single().recordId,proof!!.id)
        val corrected=activity.copy(corrected=true,duration=6200,activeDuration=6200)
        assertEquals(proof,facts(listOf(corrected)).single().sourceProof)
        assertEquals(6200.0,facts(listOf(corrected)).single().point.value,0.0)
        assertTrue(facts(emptyList()).isEmpty())
        val replacement=activity.copy(id="same-date-other-activity")
        assertNotEquals(proof,facts(listOf(replacement)).single().sourceProof)
    }
}
