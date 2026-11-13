package com.programmesport.adaptive

import com.programmesport.GeoPoint

/** Main-thread, ephemeral native animation ownership. A gesture retires even an unacknowledged destination. */
internal class NativeMapCameraCommands {
    data class Target(val point: GeoPoint, val zoom: Double)
    var pending: Target? = null
        private set
    private var owner: Any? = null
    fun begin(point: GeoPoint, zoom: Double): Any = Any().also { owner = it; pending = Target(point, zoom) }
    fun finish(command: Any): Boolean {
        if (owner !== command) return false
        retire(); return true
    }
    fun retire() { owner = null; pending = null }
}
