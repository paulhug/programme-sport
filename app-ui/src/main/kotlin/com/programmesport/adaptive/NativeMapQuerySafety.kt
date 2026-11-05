package com.programmesport.adaptive

/** A renderer callback admits queries only for that exact live view and surface.
 * This is query safety, never geographic evidence or a pixel/readiness verdict.
 * Epoch invalidation is immediate even when a native callback must be dispatched to Main. */
internal class NativeMapQuerySafety {
    private var epoch = 0L
    private var frameView: Any? = null
    private var frameSurface: Any? = null
    private var observedSurface: Any? = null
    private var hasObservedSurface = false
    @Synchronized fun observeSurface(surface: Any?) {
        if (!hasObservedSurface) {
            // The first real surface has no predecessor whose queued frames must be retired.
            if (surface != null) { observedSurface = surface; hasObservedSurface = true }
        } else if (surface !== observedSurface) { observedSurface = surface; invalidate() }
    }
    @Synchronized fun generation(): Long = epoch
    @Synchronized fun frame(view: Any, surface: Any?, expectedGeneration: Long = generation()) {
        if (expectedGeneration != epoch) return
        frameView = if (surface != null) view else null
        frameSurface = surface
    }
    @Synchronized fun invalidate() { epoch++; frameView = null; frameSurface = null }
    @Synchronized fun allows(view: Any, surface: Any?, active: Boolean): Boolean =
        active && surface != null && view === frameView && surface === frameSurface
}
