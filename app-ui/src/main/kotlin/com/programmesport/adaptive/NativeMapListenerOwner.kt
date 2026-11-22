package com.programmesport.adaptive

/** Single Main-thread owner for SDK listeners. Retirement drops captured map/Compose references even on failure. */
internal class NativeMapListenerOwner {
    private val removals = mutableListOf<() -> Unit>()
    private var retired = false
    fun register(add: () -> Unit, remove: () -> Unit) {
        if (retired) return
        removals += remove
        try { add() } catch (failure: Exception) {
            removals.remove(remove)
            try { remove() } catch (cleanup: Exception) { if (cleanup !== failure) failure.addSuppressed(cleanup) }
            throw failure
        }
    }
    fun retire() {
        if (retired) return
        retired = true
        val owned = removals.toTypedArray()
        removals.clear()
        detachNativeMapOwner(*owned)
    }
}
