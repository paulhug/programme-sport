package com.programmesport.adaptive

import androidx.compose.runtime.*
import com.programmesport.GeoPoint
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import kotlin.math.abs

/** Native camera effects, shared with the SDK adapter regression harness. */
@Composable
internal fun MapLibreCameraUpdates(map:MapLibreMap?,center:GeoPoint,zoom:Double,motion:Boolean,
    cameraRequest:Long,cameraPadding:MapContentInset,cameraPresentation:NativeMapCameraPresentation) {
    var pendingCameraTarget by remember(map) { mutableStateOf<Pair<GeoPoint, Double>?>(null) }
    var pendingCameraCommand by remember(map) {mutableStateOf<Any?>(null)}
    LaunchedEffect(map, center, zoom, motion, cameraRequest) {
        val current = map ?: return@LaunchedEffect
        // A repeated recenter is a command even if Compose already holds the same
        // target. Stop native inertia/animation before deciding that it is at rest.
        if (cameraRequest > 0L) current.cancelTransitions()
        val at = current.cameraPosition
        val target = at.target
        if (target != null && abs(target.latitude-center.lat)<1e-7 &&
            abs(target.longitude-center.lon)<1e-7 && abs(at.zoom-zoom)<1e-4) {
            pendingCameraTarget=null;pendingCameraCommand=null
            return@LaunchedEffect
        }
        val update = CameraUpdateFactory.newCameraPosition(CameraPosition.Builder()
            .target(LatLng(center.lat, center.lon)).zoom(zoom).bearing(at.bearing).tilt(at.tilt).build())
        if (cameraPresentation.animate(motion)) {
            // Remember the destination: a padding change (place card appearing) issued while
            // this ease runs cancels it natively and must re-land on the same target.
            val requested = center to zoom
            val command=Any()
            pendingCameraCommand=command
            pendingCameraTarget = requested
            current.easeCamera(update, 280, object : MapLibreMap.CancelableCallback {
                private fun release() {
                    // SDK cancellation of the previous ease may arrive after a newer one starts.
                    if(pendingCameraCommand===command) {pendingCameraTarget=null;pendingCameraCommand=null}
                }
                override fun onFinish() {release()}
                override fun onCancel() {release()}
            })
        } else {
            pendingCameraTarget = null
            pendingCameraCommand = null
            current.moveCamera(update)
        }
    }
    // Zero padding must not call the SDK: a padding array of zeros is not the same as an
    // omitted one. Non-zero padding only shifts the focal point of the same target and zoom.
    var paddingApplied by remember(map) { mutableStateOf(false) }
    LaunchedEffect(map, cameraPadding) {
        val current = map ?: return@LaunchedEffect
        if (cameraPadding.isZero && !paddingApplied) return@LaunchedEffect
        val pending = pendingCameraTarget
        if (pending != null) {
            // A search/recenter ease is still running: applying padding alone would cancel it
            // and leave the map on the previous place. Land on the requested target with padding.
            pendingCameraTarget = null
            pendingCameraCommand = null
            val at = current.cameraPosition
            current.moveCamera(CameraUpdateFactory.newCameraPosition(CameraPosition.Builder()
                .target(LatLng(pending.first.lat, pending.first.lon)).zoom(pending.second)
                .bearing(at.bearing).tilt(at.tilt)
                .padding(cameraPadding.left.toDouble(), cameraPadding.top.toDouble(),
                    cameraPadding.right.toDouble(), cameraPadding.bottom.toDouble()).build()))
        } else current.moveCamera(CameraUpdateFactory.paddingTo(
            cameraPadding.left.toDouble(), cameraPadding.top.toDouble(),
            cameraPadding.right.toDouble(), cameraPadding.bottom.toDouble()))
        paddingApplied = !cameraPadding.isZero
    }
}
