package com.programmesport.adaptive

import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.Box
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Closed until Root receives the separate retirement/late-callback qualification. */
internal const val D52_MANUAL_RETRY_QUALIFIED=false

/** App ownership/Java retirement only. This does not attest GPU teardown or geographic rendering. */
internal class NativeMapReopenCoordinator {
    internal class Generation internal constructor(val ordinal:Long)
    internal enum class Phase {ACTIVE,RETIRING,RETIRED,BLOCKED}
    internal data class State(val generation:Generation,val phase:Phase,val initialized:Boolean=false)
    private val mutable=MutableStateFlow(State(Generation(0),Phase.ACTIVE))
    val state=mutable.asStateFlow()
    private var constructionClaimed=false
    private var ownedLifetime:NativeMapLifecycle?=null

    @Synchronized fun claimConstruction(generation:Generation,lifetime:NativeMapLifecycle):Boolean {
        val current=mutable.value
        if(current.generation!==generation || current.phase!=Phase.ACTIVE || constructionClaimed)return false
        constructionClaimed=true
        ownedLifetime=lifetime
        return true
    }
    @Synchronized fun acceptInitialization(generation:Generation):Boolean {
        val current=mutable.value
        if(current.generation!==generation || current.phase!=Phase.ACTIVE || !constructionClaimed || ownedLifetime?.alive!=true)return false
        if(!current.initialized)mutable.value=current.copy(initialized=true)
        return true
    }
    @Synchronized fun requestRetry(generation:Generation):Boolean {
        val current=mutable.value
        if(current.generation!==generation || current.phase!=Phase.ACTIVE || current.initialized || !constructionClaimed)return false
        val lifetime=ownedLifetime?.takeIf {it.alive} ?: return false
        mutable.value=current.copy(phase=Phase.RETIRING)
        // Pure guard invalidation only; never invoke SDK/user callbacks under this monitor.
        lifetime.retire()
        return true
    }
    @Synchronized fun retiring(generation:Generation)=mutable.value.let {
        it.generation===generation && it.phase==Phase.RETIRING
    }
    @Synchronized fun retirementFinished(generation:Generation,detached:Boolean,cleanupSucceeded:Boolean):Boolean {
        val current=mutable.value
        if(current.generation!==generation || current.phase!=Phase.RETIRING)return false
        mutable.value=current.copy(phase=if(detached && cleanupSucceeded && ownedLifetime?.destructionFinished==true)Phase.RETIRED else Phase.BLOCKED)
        return true
    }
    /** Real renderer disposal boundary. No next factory is admitted before both callbacks return. */
    fun disposeGeneration(
        generation:Generation,
        cleanup:()->Unit,
        detachAndCheck:(retryRetirement:Boolean)->Boolean,
    ) {
        val retryRetirement=retiring(generation)
        var cleanupSucceeded=false
        try {
            cleanup()
            cleanupSucceeded=true
        } finally {
            var detached=false
            try {
                detached=detachAndCheck(retryRetirement)
            } finally {
                retirementFinished(generation,detached,cleanupSucceeded)
            }
        }
    }
    @Synchronized fun activateAfterRetirement(generation:Generation):Generation? {
        val current=mutable.value
        if(current.generation!==generation || current.phase!=Phase.RETIRED || generation.ordinal==Long.MAX_VALUE)return null
        val next=Generation(generation.ordinal+1)
        constructionClaimed=false
        ownedLifetime=null
        mutable.value=State(next,Phase.ACTIVE)
        return next
    }
    @Synchronized fun close() {
        // Full navigation keeps the existing stop/idle handoff; only a retry invalidates early.
        mutable.value=mutable.value.copy(phase=Phase.BLOCKED)
    }
}

/** Removing an old subtree and receiving its retirement ack are different compositions from creating the next. */
@Composable
internal fun NativeMapGenerationHost(
    coordinator:NativeMapReopenCoordinator,
    modifier:Modifier=Modifier,
    waiting:@Composable ()->Unit,
    content:@Composable (NativeMapReopenCoordinator.Generation)->Unit,
) {
    val state by coordinator.state.collectAsState()
    if(state.phase==NativeMapReopenCoordinator.Phase.ACTIVE) {
        key(state.generation) {content(state.generation)}
    } else {
        Box(modifier) {waiting()}
        if(state.phase==NativeMapReopenCoordinator.Phase.RETIRED)LaunchedEffect(state.generation) {
            coordinator.activateAfterRetirement(state.generation)
        }
    }
}
