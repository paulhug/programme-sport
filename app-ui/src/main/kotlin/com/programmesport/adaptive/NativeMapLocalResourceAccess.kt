package com.programmesport.adaptive

/** MapLibre's HTTP resource backend can read private disk/bundled content without Internet.
 * This is SDK resource reachability only; OS connectivity and per-view network consent stay separate. */
internal class NativeMapLocalResourceAccess(private val setSdkConnected:(Boolean?)->Unit) {
    private enum class Published {SYSTEM,LOCAL,UNKNOWN}
    private var published=Published.SYSTEM
    private fun publish(target:Published) {
        // The SDK may change its state and then throw while notifying listeners.
        // Conversely it may fail before changing state: neither failure is an acknowledgment.
        published=Published.UNKNOWN
        setSdkConnected(if(target==Published.LOCAL)true else null)
        published=target
    }
    @Synchronized fun update(factoryInstalled:Boolean,hasOwner:Boolean,purging:Boolean) {
        // Always retry an uncertain restoration, even if the desired owner state is unchanged.
        if(published==Published.UNKNOWN)publish(Published.SYSTEM)
        val target=if(factoryInstalled && hasOwner && !purging)Published.LOCAL else Published.SYSTEM
        if(target!=published)publish(target)
    }
}
