package com.programmesport.adaptive

/** A first view has no earlier geography to animate from. Only a completed frame of
 * its admitted style establishes that earlier view; user camera commands then retain
 * the ordinary motion policy. One instance belongs to one native MapView lifetime.
 */
internal class NativeMapCameraPresentation {
    private var presented=false
    fun frame(styleReady:Boolean,complete:Boolean) {
        if(styleReady && complete)presented=true
    }
    fun animate(motion:Boolean)=motion && presented
}
