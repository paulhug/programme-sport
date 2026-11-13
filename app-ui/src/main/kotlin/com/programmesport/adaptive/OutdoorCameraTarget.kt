package com.programmesport.adaptive

import androidx.compose.runtime.*
import com.programmesport.GeoPoint

/** Ephemeral camera target, never saved with position. A gesture frees the camera before
 * renderer idle feedback is accepted; cancelled programmatic transitions do not rewind GPS. */
internal class OutdoorCameraTarget(point: GeoPoint) {
    var latitude by mutableDoubleStateOf(point.lat)
    var longitude by mutableDoubleStateOf(point.lon)
    var request by mutableLongStateOf(0L)
        private set
    private var recenterPending = false
    private var pendingZoom: Double? = null
    fun recenter(point: GeoPoint, requestedZoom: Double? = null) {
        if (!point.valid()) return
        latitude = point.lat; longitude = point.lon
        recenterPending = true
        pendingZoom = requestedZoom?.takeIf { it.isFinite() }
        request++ // A deliberate action still matters when the coordinates did not change.
    }
    /** Initial/explicit fit owns both centre and zoom until the matching native idle. */
    fun expectViewport(zoom: Double) {
        if (!zoom.isFinite()) return
        recenterPending = true
        pendingZoom = zoom
    }
    fun freeCamera() { recenterPending = false; pendingZoom = null }
    fun rendererIdle(point: GeoPoint, zoom: Double, gpsOwnsTarget: Boolean, acceptZoom: (Double) -> Unit): Boolean {
        if (gpsOwnsTarget || !point.valid() || !zoom.isFinite()) return false
        // Cancelling the previous native animation can emit its old idle before the
        // requested one-shot centre has arrived. A real gesture releases this guard.
        if (recenterPending && (kotlin.math.abs(point.lat-latitude)>1e-7 || kotlin.math.abs(point.lon-longitude)>1e-7 ||
                pendingZoom?.let { kotlin.math.abs(zoom-it)>1e-4 }==true)) return false
        recenterPending = false
        pendingZoom = null
        latitude = point.lat; longitude = point.lon; acceptZoom(zoom)
        return true
    }
}
