package com.programmesport.experience.outdoor

import com.programmesport.GeoPoint
import java.util.concurrent.atomic.AtomicLong

/** Private camera data belongs only to its explicit Outdoor document owner, never SavedState. */
data class OutdoorCameraPose(val center:GeoPoint,val zoom:Double,val bearing:Double,val tilt:Double=0.0) {
    fun valid()=center.valid() && center.lat in -85.05112878..85.05112878 && zoom.isFinite() && zoom in 3.0..18.0 &&
        bearing.isFinite() && bearing in -360.0..360.0 && tilt.isFinite() && tilt in 0.0..60.0
}
data class OutdoorCameraSnapshot(val pose:OutdoorCameraPose,val privateViewport:Boolean)

/** A new owner or canonical purge invalidates older callbacks, including queued IO writes. */
class OutdoorCameraAccess internal constructor(internal val store:OutdoorUniverseStore,
    internal val documentId:String,internal val context:String,val snapshot:OutdoorCameraSnapshot?) {
    private val latest=AtomicLong()
    fun reserveWrite():Long=latest.incrementAndGet()
    internal fun current(sequence:Long)=sequence>0 && latest.get()==sequence
}
