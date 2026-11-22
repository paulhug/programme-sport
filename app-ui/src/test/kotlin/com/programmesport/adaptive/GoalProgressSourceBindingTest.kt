package com.programmesport.adaptive

import com.programmesport.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

/** Canonical app source admission. Authored for grouped app qualification, not executed locally. */
class GoalProgressSourceBindingTest {
    private inline fun <reified T> head(kind:String,id:String,value:T)=Entry("head-$kind-$id",id,kind,1000,1000,"UTC",Codec.json.encodeToString(value))
    private fun snapshot(activities:List<Activity> = emptyList(),observations:List<Observation> = emptyList())=Snapshot(
        activities.map {head("activity",it.id,it)}+observations.map {head("observation",it.id,it)},true)
    private fun activity(id:String,reps:Int)=Activity(id,"strength",1000,"UTC",sources=emptyList(),sets=listOf(
        SetResult("same-set","step","pushup",Block.MAIN,1,2000,Load(LoadKind.BODYWEIGHT),reps=reps,techniqueOk=true)))
    @Test fun setParentIsRequiredAndAChangedCanonicalSourceCannotReuseAnOldLease() {
        val parent=activity("parent-real",20);val neighbour=activity("neighbour",30)
        val original=snapshot(listOf(parent,neighbour))
        val lease=GoalProgressSourceBinding.lease(GoalFactSource(GoalFactSourceType.SET,"same-set",parent.id),original)
        assertTrue(lease.isCurrent(original))
        assertEquals(ProgressSource.RecordedSet("same-set",parent.id),lease.source)
        assertFalse(lease.isCurrent(snapshot(listOf(parent.copy(sets=parent.sets.map {it.copy(reps=18)}),neighbour))))
        assertFalse(lease.isCurrent(snapshot(listOf(neighbour))))
        assertFalse(GoalProgressSourceBinding.lease(GoalFactSource(GoalFactSourceType.SET,"same-set"),original).isCurrent(original))
    }
    @Test fun observationCorrectionRemovalAndSameTimeReplacementNeedTheirOwnCurrentLease() {
        val observation=Observation("actual-observation","weight",80.25,"kg",1000,"UTC",Source(Origin.MANUAL,"Saisie",at=1000))
        val original=snapshot(observations=listOf(observation))
        val lease=GoalProgressSourceBinding.lease(GoalFactSource(GoalFactSourceType.OBSERVATION,observation.id),original)
        assertTrue(lease.isCurrent(original))
        val corrected=observation.copy(value=81.25)
        val fresh=snapshot(observations=listOf(corrected))
        assertFalse(lease.isCurrent(fresh));assertFalse(lease.isCurrent(snapshot()))
        assertFalse(lease.isCurrent(snapshot(observations=listOf(observation.copy(id="same-time-different-source")))))
        val current=GoalProgressSourceBinding.lease(GoalFactSource(GoalFactSourceType.OBSERVATION,corrected.id),fresh)
        assertTrue(current.isCurrent(fresh))
        assertEquals("actual-observation",ProgressSources.resolve(current.source!!,fresh)!!.navigation.id)
        assertTrue(lease.isCurrent(snapshot(observations=listOf(observation.copy(id="backfill",at=500),observation))))
    }
    @Test fun realizedActivityOpensItsActualRecordAndCorrectionOrDeletionRetiresTheLease() {
        val pack=ContentPack.load();val now=1_800_000_000_000L
        val goal=RunningGoals.timedGoal(pack,RunningGoalRequest(17400.0,5400.0,now+90*86400000L),now,"real-run")
        val run=Activity("actual-activity","run",now-86400000L,"UTC",duration=6300,distanceM=17400.0,
            sources=listOf(Source(Origin.MEASURED,"GPS","external-trace-record",at=now-86400000L)),
            activeDuration=6300,effortContinuity=EffortContinuity.CONTINUOUS)
        val input=Input(listOf(run),emptyList(),emptyList(),emptyList(),Settings())
        val proof=GoalProgress.series(pack,goal,input,emptyList(),emptyList(),now)
            .single {it.id=="realized:run"}.review.facts.single().sourceProof!!
        val original=snapshot(listOf(run));val lease=GoalProgressSourceBinding.lease(proof,original)
        assertTrue(lease.isCurrent(original))
        assertEquals("actual-activity",ProgressSources.resolve(lease.source!!,original)!!.navigation.id)
        assertFalse(lease.isCurrent(snapshot(listOf(run.copy(corrected=true,activeDuration=6200)))))
        assertFalse(lease.isCurrent(snapshot()))
    }
}
