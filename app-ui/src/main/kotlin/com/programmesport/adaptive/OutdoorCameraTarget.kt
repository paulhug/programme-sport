package com.programmesport.adaptive

import androidx.compose.runtime.*
import com.programmesport.GeoPoint

/** Ephemeral camera target, never saved with position. A gesture frees the camera before
 * renderer idle feedback is accepted; cancelled programmatic transitions do not rewind GPS. */
internal class OutdoorCameraTarget(point: GeoPoint) {
    var latitude by mutableDoubleStateOf(point.lat)
    var longitude by mutableDoubleStateOf(point.lon)
    fun rendererIdle(point: GeoPoint, zoom: Double, gpsOwnsTarget: Boolean, acceptZoom: (Double) -> Unit) {
        if (gpsOwnsTarget || !point.valid() || !zoom.isFinite()) return
        latitude = point.lat; longitude = point.lon; acceptZoom(zoom)
    }
}
