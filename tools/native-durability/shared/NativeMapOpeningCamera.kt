package com.programmesport.adaptive

import kotlin.math.abs

/** A closed, explicit public fixture camera. It never moves a native map or reads GPS. */
internal data class NativeMapOpeningCamera(val latitude:Double,val longitude:Double,
    val zoom:Double,val bearing:Double,val tilt:Double=0.0) {
    fun valid()=latitude.isFinite() && latitude in -85.05112878..85.05112878 &&
        longitude.isFinite() && longitude in -180.0..180.0 && zoom.isFinite() && zoom in 3.0..18.0 &&
        bearing.isFinite() && bearing in -360.0..360.0 && tilt.isFinite() && tilt in 0.0..60.0
    /** Authenticated stored data must retain every numeric value, without camera epsilon. */
    fun exactNumbers(other:NativeMapOpeningCamera)=valid() && other.valid() && latitude==other.latitude &&
        longitude==other.longitude && zoom==other.zoom && bearing==other.bearing && tilt==other.tilt
    fun matches(actualLatitude:Double?,actualLongitude:Double?,actualZoom:Double,actualBearing:Double,
        actualTilt:Double,isOsm:Boolean):Boolean {
        if(!valid() || !isOsm || actualLatitude==null || actualLongitude==null ||
            !actualLatitude.isFinite() || !actualLongitude.isFinite() || !actualZoom.isFinite() ||
            !actualBearing.isFinite() || !actualTilt.isFinite())return false
        val angle=((actualBearing-bearing)%360+540)%360-180
        return abs(actualLatitude-latitude)<1e-7 && abs(actualLongitude-longitude)<1e-7 &&
            abs(actualZoom-zoom)<1e-4 && abs(angle)<1e-4 && abs(actualTilt-tilt)<1e-4
    }
    companion object {
        const val CONTRACT="cw080-exact-last-camera-v1"
        const val PIXEL_FIXTURE="omt-cw080-public-restored-camera-background-geography-v1"
        // Deliberately differs from the default (45,6,z15,north): falling back to
        // defaults after process death cannot pass a true last-camera replay.
        val PUBLIC_LAST_CAMERA=NativeMapOpeningCamera(45.0007,6.0014,14.25,37.0)
    }
}
