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
    fun recenter(point: GeoPoint) {
        if (!point.valid()) return
        latitude = point.lat; longitude = point.lon
        recenterPending = true
        request++ // A deliberate action still matters when the coordinates did not change.
    }
    fun freeCamera() { recenterPending = false }
    fun rendererIdle(point: GeoPoint, zoom: Double, gpsOwnsTarget: Boolean, acceptZoom: (Double) -> Unit) {
        if (gpsOwnsTarget || !point.valid() || !zoom.isFinite()) return
        // Cancelling the previous native animation can emit its old idle before the
        // requested one-shot centre has arrived. A real gesture releases this guard.
        if (recenterPending && (kotlin.math.abs(point.lat-latitude)>1e-7 || kotlin.math.abs(point.lon-longitude)>1e-7)) return
        recenterPending = false
        latitude = point.lat; longitude = point.lon; acceptZoom(zoom)
    }
}
