package com.programmesport.adaptive

import android.content.Context
import android.view.MotionEvent
import android.widget.FrameLayout

/** Android resets disallow-intercept on DOWN. Renew before native child dispatch each gesture. */
internal class NativeMapGestureHost(context: Context) : FrameLayout(context) {
    var tapAllowed = false
        private set
    private var selecting = false
    private var captured = false
    private var pointers = 0
    private var sequenceOpen = false
    private var cameraSequenceOpen = false
    private var pointerX = 0f
    private var pointerY = 0f
    /** Only a real, still-open Android touch sequence can end a native camera gesture. */
    var onGestureCancelled: (() -> Unit)? = null
    var onSelectionMove: ((Float, Float) -> Unit)? = null
    var onSelectionEnd: ((Boolean) -> Unit)? = null

    /** Called only after the SDK recognises a single-finger long press in explicit pick mode. */
    fun beginSelection(): Boolean {
        if (!sequenceOpen || !tapAllowed || pointers != 1 || !inside()) return false
        tapAllowed = false
        selecting = true
        captured = true
        return true
    }

    private fun inside() = pointerX.isFinite() && pointerY.isFinite() && pointerX >= 0 && pointerY >= 0 && pointerX < width && pointerY < height
    fun cancelSelection() {
        finishSelection(true)
        sequenceOpen = false
        tapAllowed = false
    }
    /** Lifecycle/disposal retires both selection and the native input sequence. */
    fun cancelInput() {
        cancelSelection();cameraSequenceOpen=false;captured=false
        parent?.requestDisallowInterceptTouchEvent(false)
    }
    private fun finishSelection(cancelled: Boolean) {
        if (!selecting) return
        selecting = false
        onSelectionEnd?.invoke(cancelled)
    }

    // ViewGroup sends the native child its normal CANCEL when interception starts. Do not
    // synthesise MotionEvents or replay the sequence through a second gesture recogniser.
    override fun onInterceptTouchEvent(event: MotionEvent): Boolean = captured || super.onInterceptTouchEvent(event)
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!captured) return super.onTouchEvent(event)
        if (selecting) when (event.actionMasked) {
            MotionEvent.ACTION_MOVE -> if (inside()) onSelectionMove?.invoke(pointerX, pointerY) else finishSelection(true)
            MotionEvent.ACTION_UP -> {
                if (inside()) onSelectionMove?.invoke(pointerX, pointerY)
                finishSelection(!inside())
            }
            MotionEvent.ACTION_POINTER_DOWN, MotionEvent.ACTION_CANCEL -> finishSelection(true)
        }
        return true
    }
    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        val cancelledSequence=cameraSequenceOpen && event.actionMasked==MotionEvent.ACTION_CANCEL
        pointerX = event.x; pointerY = event.y; pointers = event.pointerCount
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                cancelSelection(); captured = false
                sequenceOpen = true;cameraSequenceOpen=true
                tapAllowed = true; parent?.requestDisallowInterceptTouchEvent(true)
            }
            MotionEvent.ACTION_POINTER_DOWN, MotionEvent.ACTION_CANCEL -> { tapAllowed = false; cancelSelection() }
        }
        val handled = super.dispatchTouchEvent(event)
        if (event.actionMasked == MotionEvent.ACTION_UP || event.actionMasked == MotionEvent.ACTION_CANCEL) {
            // A stationary long press may finish before the host intercepts a MOVE.
            if (selecting) {
                if (inside()) onSelectionMove?.invoke(pointerX, pointerY)
                finishSelection(event.actionMasked == MotionEvent.ACTION_CANCEL || !inside())
            }
            captured = false
            sequenceOpen = false;cameraSequenceOpen=false
            parent?.requestDisallowInterceptTouchEvent(false)
        }
        // The SDK may consume CANCEL without dispatching camera-idle. Finalize only after
        // the native child has applied it; stale/repeated CANCEL has no sequence to release.
        if(cancelledSequence)onGestureCancelled?.invoke()
        return handled
    }
}
