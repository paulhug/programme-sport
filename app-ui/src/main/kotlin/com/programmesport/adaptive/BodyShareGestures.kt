package com.programmesport.adaptive

/** A removed sheet can still deliver its old dismiss/cancel callback. Like preparation and
 * chooser return, that gesture belongs to its exact RAM owner and lifecycle revision. */
internal fun bodyShareGestureCurrent(owner:PrivateImageShareOwner,expected:PrivateImageShareOwner.Gesture?):Boolean {
    val current=owner.capture() ?: return false
    return expected!=null && current.owner===expected.owner && current.epoch==expected.epoch
}
