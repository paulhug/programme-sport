package com.programmesport.adaptive

import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

/** Route and programme-only panels share the same output. A hidden host grants no view-haptic lease. */
@Composable
internal fun OutdoorGuidanceOutputHost(guidance:OutdoorGuidanceRuntime) {
    val output=guidance.output as? AndroidGuidanceOutput ?: return
    val view=LocalView.current
    val lifecycle=LocalLifecycleOwner.current.lifecycle
    val token=remember(output,view,lifecycle) {Any()}
    DisposableEffect(token) {
        fun refresh() {output.attach(token,view.takeIf {lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)})}
        val observer=LifecycleEventObserver {_,_->refresh()}
        lifecycle.addObserver(observer);refresh()
        onDispose {lifecycle.removeObserver(observer);output.attach(token,null)}
    }
}
