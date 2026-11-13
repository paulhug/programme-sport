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
    cameraRequest:Long,cameraPadding:MapContentInset,cameraPresentation:NativeMapCameraPresentation,
    requestedTilt:Double?=null, commands:NativeMapCameraCommands?=null, gesturing:Boolean=false, active:Boolean=true,
    foregroundGeneration:Long=0L,admitted:()->Boolean={true},
    perspectiveRevision:Long=0L,styleGeneration:Int=0,
    onTargetReached:(Double)->Unit={},onInterrupted:(Double)->Unit={}) {
    val localCommands = remember(map) { NativeMapCameraCommands() }
    val cameraCommands = commands ?: localCommands
    val currentAdmission = rememberUpdatedState(admitted)
    val currentActive = rememberUpdatedState(active && !gesturing)
    val reached = rememberUpdatedState(onTargetReached)
    val interrupted = rememberUpdatedState(onInterrupted)
    DisposableEffect(map, cameraCommands) { onDispose { cameraCommands.retire() } }
    LaunchedEffect(map, center, zoom, motion, cameraRequest, requestedTilt, gesturing, active,foregroundGeneration,perspectiveRevision,styleGeneration) {
        val current = map ?: return@LaunchedEffect
        if (gesturing || !active || !admitted()) return@LaunchedEffect
        // Every admitted target supersedes native inertia, including a flat request made
        // before an inclined animation paints its first frame. Lifecycle/style cancellation
        // may already have retired our ticket while the SDK still holds that animation.
        cameraCommands.retire()
        current.cancelTransitions()
        val at = current.cameraPosition
        val tilt = requestedTilt?.let(NativeMapPerspective::admittedTilt) ?: at.tilt
        val target = at.target
        if (target != null && abs(target.latitude-center.lat)<1e-7 &&
            abs(target.longitude-center.lon)<1e-7 && abs(at.zoom-zoom)<1e-4 && abs(at.tilt-tilt)<1e-4) {
            cameraCommands.retire()
            reached.value(at.tilt)
            return@LaunchedEffect
        }
        val update = CameraUpdateFactory.newCameraPosition(CameraPosition.Builder(at)
            .target(LatLng(center.lat, center.lon)).zoom(zoom).bearing(at.bearing).tilt(tilt).build())
        if (cameraPresentation.animate(motion)) {
            // Remember the destination: a padding change (place card appearing) issued while
            // this ease runs cancels it natively and must re-land on the same target.
            val command=cameraCommands.begin(center, zoom)
            current.easeCamera(update, 280, object : MapLibreMap.CancelableCallback {
                override fun onFinish() {
                    if (cameraCommands.finish(command) && currentActive.value && currentAdmission.value())
                        reached.value(current.cameraPosition.tilt)
                }
                override fun onCancel() {
                    if (cameraCommands.finish(command) && currentActive.value && currentAdmission.value())
                        interrupted.value(current.cameraPosition.tilt)
                }
            })
        } else {
            cameraCommands.retire()
            current.moveCamera(update)
        }
    }
    // Zero padding must not call the SDK: a padding array of zeros is not the same as an
    // omitted one. Non-zero padding only shifts the focal point of the same target and zoom.
    var paddingApplied by remember(map) { mutableStateOf(false) }
    LaunchedEffect(map, cameraPadding, gesturing, active,foregroundGeneration) {
        val current = map ?: return@LaunchedEffect
        if (gesturing || !active || !admitted()) return@LaunchedEffect
        if (cameraPadding.isZero && !paddingApplied) return@LaunchedEffect
        val pending = cameraCommands.pending
        if (pending != null) {
            // A search/recenter ease is still running: applying padding alone would cancel it
            // and leave the map on the previous place. Land on the requested target with padding.
            cameraCommands.retire()
            val at = current.cameraPosition
            current.moveCamera(CameraUpdateFactory.newCameraPosition(CameraPosition.Builder()
                .target(LatLng(pending.point.lat, pending.point.lon)).zoom(pending.zoom)
                .bearing(at.bearing).tilt(requestedTilt?.let(NativeMapPerspective::admittedTilt) ?: at.tilt)
                .padding(cameraPadding.left.toDouble(), cameraPadding.top.toDouble(),
                    cameraPadding.right.toDouble(), cameraPadding.bottom.toDouble()).build()))
        } else current.moveCamera(CameraUpdateFactory.paddingTo(
            cameraPadding.left.toDouble(), cameraPadding.top.toDouble(),
            cameraPadding.right.toDouble(), cameraPadding.bottom.toDouble()))
        paddingApplied = !cameraPadding.isZero
    }
}
