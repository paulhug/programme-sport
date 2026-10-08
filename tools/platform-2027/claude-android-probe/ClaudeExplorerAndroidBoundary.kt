package com.programmesport.adaptive

import com.programmesport.anatomy.Point
import com.programmesport.visual.explorer.ExplorerEvent

/** Candidate native boundary only; no shipped dependency or creative reducer modification.
 * Drop corrupt Android coordinates before they can reach shaders/path math. */
internal fun finiteNativeExplorerEvent(event: ExplorerEvent): ExplorerEvent? {
    fun Point.finite() = x.isFinite() && y.isFinite()
    val valid = when (event) {
        is ExplorerEvent.Tick -> event.dtS.isFinite() && event.dtS >= 0f
        is ExplorerEvent.ScrubStart -> event.fraction.isFinite()
        is ExplorerEvent.Scrub -> event.fraction.isFinite()
        is ExplorerEvent.Tap -> event.at.finite()
        is ExplorerEvent.DoubleTap -> event.at.finite()
        is ExplorerEvent.Pinch -> event.factor.isFinite() && event.factor > 0f && event.focus.finite()
        is ExplorerEvent.Pan -> event.dx.isFinite() && event.dy.isFinite()
        else -> true
    }
    return event.takeIf { valid }
}
