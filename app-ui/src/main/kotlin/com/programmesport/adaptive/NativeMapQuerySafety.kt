package com.programmesport.adaptive

/** A renderer callback admits queries only for that exact live view and surface.
 * This is query safety, never geographic evidence or a pixel/readiness verdict. Main-thread owned. */
internal class NativeMapQuerySafety {
    private var frameView: Any? = null
    private var frameSurface: Any? = null
    fun frame(view: Any, surface: Any?) {
        frameView = if (surface != null) view else null
        frameSurface = surface
    }
    fun invalidate() { frameView = null; frameSurface = null }
    fun allows(view: Any, surface: Any?, active: Boolean): Boolean =
        active && surface != null && view === frameView && surface === frameSurface
}
