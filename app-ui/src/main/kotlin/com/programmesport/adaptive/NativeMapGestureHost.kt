package com.programmesport.adaptive

import android.content.Context
import android.view.MotionEvent
import android.widget.FrameLayout

/** Android resets disallow-intercept on DOWN. Renew before native child dispatch each gesture. */
internal class NativeMapGestureHost(context: Context) : FrameLayout(context) {
    var tapAllowed = false
        private set
    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> { tapAllowed = true; parent?.requestDisallowInterceptTouchEvent(true) }
            MotionEvent.ACTION_POINTER_DOWN, MotionEvent.ACTION_CANCEL -> tapAllowed = false
        }
        val handled = super.dispatchTouchEvent(event)
        if (event.actionMasked == MotionEvent.ACTION_UP || event.actionMasked == MotionEvent.ACTION_CANCEL)
            parent?.requestDisallowInterceptTouchEvent(false)
        return handled
    }
}
