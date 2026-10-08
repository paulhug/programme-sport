package com.programmesport.adaptive

import androidx.compose.runtime.*
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner

/** Motion is permitted only while RESUMED. Background frames are never animation elapsed time. */
@Composable internal fun rememberForegroundMotion(): Boolean {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val state by lifecycle.currentStateFlow.collectAsState()
    return rememberSportMotion() && state.isAtLeast(Lifecycle.State.RESUMED)
}

/** Fresh baseline after every stop/pause/reduced-motion transition. This is NOT an exercise/session timer. */
internal class ForegroundFrameClock {
    private var previous: Long? = null
    fun reset() { previous = null }
    fun frame(nanos: Long): Float {
        if (nanos < 0L) { reset(); return 0f }
        val before = previous
        previous = nanos
        if (before == null || nanos <= before) return 0f
        return ((nanos - before) / 1_000_000_000.0).toFloat().takeIf { it.isFinite() } ?: 0f
    }
}
