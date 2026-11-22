package com.programmesport.adaptive

import androidx.compose.runtime.*
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.programmesport.outing.MeasuredTrace
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/** Source-bound display read only. This never resumes acquisition or writes the outing. */
@Composable
internal fun rememberOutdoorMeasuredTrace(runtime:OutdoorRecordingRuntime,id:String?,view:OutdoorRecordedView,
    read:suspend (String)->MeasuredTrace.Reading=runtime::measuredReading):MeasuredTrace.Reading? {
    val owner=LocalLifecycleOwner.current
    var resumed by remember(runtime,owner) {mutableStateOf(owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))}
    var foregroundRevision by remember(runtime,owner) {mutableLongStateOf(0L)}
    DisposableEffect(runtime,owner) {
        var wasResumed=owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        val observer=LifecycleEventObserver {_,event->when(event) {
            Lifecycle.Event.ON_RESUME -> {
                if(!wasResumed)foregroundRevision++
                wasResumed=true;resumed=true
            }
            Lifecycle.Event.ON_PAUSE,Lifecycle.Event.ON_STOP,Lifecycle.Event.ON_DESTROY -> {
                wasResumed=false;resumed=false
            }
            else -> Unit
        }}
        owner.lifecycle.addObserver(observer)
        onDispose {owner.lifecycle.removeObserver(observer)}
    }
    // A refused fix or pause changes the measured source without adding an accepted point.
    // Conversely, live outing A must not reload an explicitly consulted historical trace B.
    val source=view.takeIf {id!=null && it.metadata?.id==id}
    val ticket=runtime.commandTicket()
    val request=remember(runtime,id,source,resumed,foregroundRevision,ticket) {Any()}
    val reader by rememberUpdatedState(read)
    var publication by remember {mutableStateOf<Pair<Any,MeasuredTrace.Reading>?>(null)}
    LaunchedEffect(request) {
        if(id==null || !resumed || ticket==null)return@LaunchedEffect
        val reading=try {reader(id)}
            catch(cancelled:CancellationException) {throw cancelled}
            catch(_:Exception) {MeasuredTrace.unreadable(id)}
        currentCoroutineContext().ensureActive()
        if(runtime.commandTicket()==ticket && owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))publication=request to reading
    }
    return publication?.takeIf {resumed && ticket!=null && runtime.commandTicket()==ticket && it.first===request && it.second.outingId==id}?.second
}
