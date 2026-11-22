package com.programmesport.adaptive

/** D-50: process death is cold; only a return in a living app uses the hot target. */
enum class NativeMapOpeningTarget(val deadlineMs:Long) {
    COLD(1_000L), HOT_RETURN(300L);
    fun accepts(firstVisibleCallbackMs:Long?):Boolean=
        firstVisibleCallbackMs!=null && firstVisibleCallbackMs>=0 && firstVisibleCallbackMs<deadlineMs
}
