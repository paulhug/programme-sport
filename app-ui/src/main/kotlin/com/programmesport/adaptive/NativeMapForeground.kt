package com.programmesport.adaptive

import androidx.compose.runtime.*
import androidx.lifecycle.Lifecycle

/** Resume is an event even when Compose never rendered the paused frame. No persistent lifecycle payload. */
internal class NativeMapForeground(initial: Lifecycle.State) {
    var active by mutableStateOf(initial.isAtLeast(Lifecycle.State.RESUMED))
        private set
    var generation by mutableLongStateOf(0L)
        private set
    private var retired=false
    fun event(event: Lifecycle.Event, state: Lifecycle.State) {
        if(retired)return
        active=state.isAtLeast(Lifecycle.State.RESUMED)
        if(event==Lifecycle.Event.ON_RESUME)generation++
    }
    fun retire() {if(!retired){retired=true;active=false;generation++}}
}
