package com.programmesport.adaptive

import com.programmesport.GoalFactSource
import com.programmesport.GoalFactSourceType

/** Exact canonical source captured in RAM at the gesture; never a SavedState measurement payload. */
class GoalProgressSourceLease internal constructor(internal val source:ProgressSource?,private val expected:Any?) {
    fun isCurrent(snapshot:Snapshot):Boolean = source?.let {GoalProgressSourceBinding.canonical(it,snapshot)}
        ?.let {it==expected} == true
}
internal object GoalProgressSourceBinding {
    fun lease(proof:GoalFactSource,snapshot:Snapshot):GoalProgressSourceLease {
        val source:ProgressSource?=when(proof.type) {
            GoalFactSourceType.ACTIVITY -> ProgressSource.RecordedActivity(proof.id)
            GoalFactSourceType.SET -> proof.parentId?.takeIf {it.isNotBlank()}?.let {ProgressSource.RecordedSet(proof.id,it)}
            GoalFactSourceType.TEST -> ProgressSource.RecordedTest(proof.id)
            GoalFactSourceType.OBSERVATION -> ProgressSource.RecordedObservation(proof.id)
        }?.takeIf {it.id.isNotBlank() && it.id.length<=200}
        return GoalProgressSourceLease(source,source?.let {canonical(it,snapshot)})
    }
    internal fun canonical(source:ProgressSource,snapshot:Snapshot):Any? = when(source) {
        is ProgressSource.RecordedActivity -> snapshot.activities.singleOrNull {it.id==source.id}
        is ProgressSource.RecordedSet -> snapshot.activities.singleOrNull {it.id==source.activityId}?.let {parent ->
            parent.sets.singleOrNull {it.id==source.id}?.let {parent to it}
        }
        is ProgressSource.RecordedTest -> snapshot.tests.singleOrNull {it.id==source.id}
        is ProgressSource.RecordedObservation -> snapshot.observations.singleOrNull {it.id==source.id}
    }
}
