package com.programmesport.adaptive

import androidx.compose.runtime.*
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.programmesport.FactNarrator
import com.programmesport.Goal
import kotlinx.coroutines.CancellationException

/** Exact-content authorization, outside the pinned legacy host. Every owner gets a fresh
 * RAM slot synchronously: late non-cooperative replies can only write their retired slot. */
@Composable internal fun rememberScopedNarration(scene:FactNarrator.Scene,facts:List<String>,lead:String,
    enabled:Boolean=true,goals:List<Goal>?=null):String? {
    val narrator=LocalNarrate.current
    val policy=LocalNarrationPolicy.current
    val worldGoals=LocalSelfWorld.current?.goals.orEmpty()
    val request=FactNarrator.request(scene,facts,lead,goals ?: worldGoals)
    val lifecycle=LocalLifecycleOwner.current.lifecycle
    val lifecycleState by lifecycle.currentStateFlow.collectAsState()
    var lifecycleEpoch by remember(lifecycle) {mutableLongStateOf(0L)}
    DisposableEffect(lifecycle) {
        val observer=LifecycleEventObserver {_,event->
            if(event==Lifecycle.Event.ON_PAUSE || event==Lifecycle.Event.ON_STOP || event==Lifecycle.Event.ON_DESTROY)lifecycleEpoch++
        }
        lifecycle.addObserver(observer)
        onDispose {lifecycle.removeObserver(observer)}
    }
    val allowed=enabled && narrator!=null && request.facts.isNotEmpty() && policy.allows(request) &&
        lifecycleState.isAtLeast(Lifecycle.State.RESUMED)
    val slot=remember(request,allowed,narrator,policy.revision,lifecycleEpoch) {mutableStateOf<String?>(null)}
    val stillAllowed by rememberUpdatedState(allowed)
    LaunchedEffect(slot) {
        if(allowed && narrator!=null) {
            val reply=try {narrator(scene,request.facts,request.lead)}
                catch(error:CancellationException) {throw error}
                catch(_:Exception) {null}
            if(stillAllowed)slot.value=reply
        }
    }
    return if(allowed)slot.value else null
}

/** Observe lifecycle even when no screen requests a fresh narration after resume. */
@Composable internal fun ObserveNarrationPresentation(vm:AppModel) {
    val lifecycle=LocalLifecycleOwner.current.lifecycle
    DisposableEffect(vm,lifecycle) {
        val observer=LifecycleEventObserver {_,event->
            if(event==Lifecycle.Event.ON_RESUME || event==Lifecycle.Event.ON_PAUSE ||
                event==Lifecycle.Event.ON_STOP || event==Lifecycle.Event.ON_DESTROY)vm.refreshNarrationPresentation()
        }
        lifecycle.addObserver(observer)
        vm.refreshNarrationPresentation()
        onDispose {lifecycle.removeObserver(observer);vm.refreshNarrationPresentation()}
    }
}
