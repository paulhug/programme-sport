package com.programmesport.adaptive

import android.app.UiAutomation
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.test.platform.app.InstrumentationRegistry

/** AndroidTest only: MapLibre rejects MOVE events with zero pressure (0/0 ratio).
 * Inject actual touchscreen events through Android, never move the camera by API.
 */
internal class NativeMapTestTouchInput(view: View, private val compose: ComposeTestRule) {
    private val automation: UiAutomation = InstrumentationRegistry.getInstrumentation().uiAutomation
    private val origin = IntArray(2).also(view::getLocationOnScreen)
    val width = view.width.toFloat()
    val height = view.height.toFloat()
    private val pointers = linkedMapOf<Int, Pair<Float, Float>>()
    private var downTime = 0L

    init { check(view.isShown && view.hasWindowFocus() && width > 0 && height > 0) }

    fun down(x: Float, y: Float, id: Int = 0) {
        check(id !in pointers)
        if (pointers.isEmpty()) downTime = SystemClock.uptimeMillis()
        pointers[id] = x to y
        val index = pointers.keys.indexOf(id)
        send(if (pointers.size == 1) MotionEvent.ACTION_DOWN else
            MotionEvent.ACTION_POINTER_DOWN or (index shl MotionEvent.ACTION_POINTER_INDEX_SHIFT))
    }

    fun moveBy(dx: Float, dy: Float, id: Int = 0) {
        val previous = pointers.getValue(id)
        moveTo(previous.first + dx, previous.second + dy, id)
    }

    fun moveTo(x: Float, y: Float, id: Int = 0) {
        check(id in pointers)
        pointers[id] = x to y
        send(MotionEvent.ACTION_MOVE)
        compose.mainClock.advanceTimeByFrame()
    }

    private fun up(id: Int) {
        val index = pointers.keys.indexOf(id)
        check(index >= 0)
        send(if (pointers.size == 1) MotionEvent.ACTION_UP else
            MotionEvent.ACTION_POINTER_UP or (index shl MotionEvent.ACTION_POINTER_INDEX_SHIFT))
        pointers.remove(id)
    }

    fun releaseAll() {
        try { while (pointers.isNotEmpty()) up(pointers.keys.last()) }
        catch (failure: Throwable) {
            runCatching { if (pointers.isNotEmpty()) send(MotionEvent.ACTION_CANCEL) }
            throw failure
        } finally { pointers.clear() }
    }

    private fun send(action: Int) {
        check(pointers.isNotEmpty())
        val properties = pointers.keys.map { id -> MotionEvent.PointerProperties().apply {
            this.id = id; toolType = MotionEvent.TOOL_TYPE_FINGER
        } }.toTypedArray()
        val coordinates = pointers.values.map { (localX, localY) ->
            check(localX.isFinite() && localY.isFinite() && localX >= 0 && localX < width && localY >= 0 && localY < height)
            MotionEvent.PointerCoords().apply {
                x = origin[0] + localX; y = origin[1] + localY
                pressure = 1f; size = 1f
            }
        }.toTypedArray()
        val event = MotionEvent.obtain(downTime, SystemClock.uptimeMillis(), action,
            pointers.size, properties, coordinates, 0, 0, 1f, 1f, 0, 0,
            InputDevice.SOURCE_TOUCHSCREEN, 0)
        try { check(automation.injectInputEvent(event, true)) { "NATIVE_TOUCH_INJECTION_FAILED" } }
        finally { event.recycle() }
    }
}
