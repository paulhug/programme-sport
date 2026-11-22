package com.programmesport.adaptive

import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

/** Registering the observer never constructs a runtime, encrypted store or Android voice output. */
internal fun bindOutdoorProgramRevisions(scope:CoroutineScope,runtimes:StateFlow<OutdoorRecordingRuntime?>,snapshots:StateFlow<Snapshot>):Job = scope.launch {
    runtimes.filterNotNull().collectLatest {runtime ->coroutineScope {bindOutdoorProgramRevisions(this,runtime,snapshots).join()}}
}

/** Application-model scope, not a map composition: live edits remain observed while Routes is closed. */
internal fun bindOutdoorProgramRevisions(scope:CoroutineScope,runtime:OutdoorRecordingRuntime,snapshots:StateFlow<Snapshot>):Job = scope.launch {
    combine(runtime.guidanceChanges,runtime.state.map {it.metadata?.id}.distinctUntilChanged()) {guidance,id->guidance to id}
        .distinctUntilChanged().collectLatest {(attached,_) ->
        val guidance=attached ?: return@collectLatest
        val owner=Any()
        guidance.installProgramSource(owner) {id ->
            OutdoorProgramSessions.find(snapshots.value,id)
        }
        try {
            guidance.programPace.state.map {it.sourceSessionId}.distinctUntilChanged().collectLatest source@{bound ->
                if(bound==null)return@source
                // Keep the canonical model subscribed only while a source-bound programme needs it.
                snapshots.filter {it.loaded}.map {snapshot ->OutdoorProgramSessions.find(snapshot,bound)}
                    .distinctUntilChanged().collect {plan ->guidance.observeProgramRevision(plan,bound)}
            }
        } finally {guidance.removeProgramSource(owner)}
    }
}
