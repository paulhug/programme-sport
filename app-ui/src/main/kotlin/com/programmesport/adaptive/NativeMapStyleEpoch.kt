package com.programmesport.adaptive

/** Reinstalling an identical style after a consent change still invalidates its old callback. */
internal class NativeMapStyleEpoch {
    private var generation=0L
    fun next():Long=++generation
    fun current(value:Long)=generation==value
}
