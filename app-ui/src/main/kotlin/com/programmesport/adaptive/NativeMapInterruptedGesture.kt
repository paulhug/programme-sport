package com.programmesport.adaptive

import com.programmesport.GeoPoint
import com.programmesport.experience.outdoor.OutdoorCameraPose
import org.maplibre.android.camera.CameraPosition

/** Final observed native pose, never a planned centre or an invented idle/animation completion. */
internal fun interruptedMapGesture(at:CameraPosition,commands:NativeMapCameraCommands,
    perspective:NativeMapPerspectiveCamera):OutdoorCameraPose? {
    commands.retire()
    val target=at.target ?: return null
    val pose=OutdoorCameraPose(GeoPoint(target.latitude,target.longitude),at.zoom,at.bearing,at.tilt)
    if(!pose.valid())return null
    perspective.gesture(pose.tilt)
    return pose
}
