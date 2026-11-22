package com.programmesport.adaptive

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlin.coroutines.cancellation.CancellationException

/** Scheduling or a transient archive read must not stop observing a durable import. */
internal suspend fun observeHealthManualImport(
    changes: Flow<Long>,
    resume: suspend () -> Unit,
    read: suspend () -> HealthManualImportState?,
    publish: (HealthManualImportState?) -> Unit,
    refreshTerminal: suspend (HealthManualImportState) -> Unit,
    failure: (Throwable) -> Unit,
) {
    suspend fun attempt(operation:suspend ()->Unit):Boolean = try {
        operation()
        currentCoroutineContext().ensureActive()
        true
    } catch(cancelled:CancellationException) {throw cancelled}
      catch(error:Throwable) {
        if(com.programmesport.ScreenFailures.fatal(error))throw error
        currentCoroutineContext().ensureActive()
        failure(error)
        false
    }
    attempt(resume)
    var refreshed:HealthManualImportState?=null
    changes.collectLatest {
        attempt {
            val latest=read()
            currentCoroutineContext().ensureActive()
            publish(latest)
            if(latest!=null && latest.phase in setOf(HealthManualImportPhase.SUCCEEDED,
                    HealthManualImportPhase.FAILED,HealthManualImportPhase.CANCELLED) && latest!=refreshed) {
                // Record success only after the complete refresh. A concurrent archive update
                // may retire that view; the next emission must be allowed to retry it.
                refreshTerminal(latest)
                currentCoroutineContext().ensureActive()
                refreshed=latest
            }
        }
    }
}
