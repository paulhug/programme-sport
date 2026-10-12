package com.programmesport.adaptive

import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Android dispatch and lifecycle seams. The child is deliberately not a MapLibre/JNI view. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34,36],application=TestSportApplication::class)
class OutdoorPlatformBoundaryTest {
    @Test fun pointerUpAndCancelKeepTapSuppressedUntilANewDownAndReleaseTheParent() {
        val context=ApplicationProvider.getApplicationContext<TestSportApplication>()
        val interception=mutableListOf<Boolean>()
        val parent=object:FrameLayout(context) {
            override fun requestDisallowInterceptTouchEvent(disallowIntercept:Boolean) {
                interception+=disallowIntercept
                super.requestDisallowInterceptTouchEvent(disallowIntercept)
            }
        }
        val host=NativeMapGestureHost(context)
        val delivered=mutableListOf<Pair<Int,List<Int>>>()
        host.addView(object:View(context) {
            override fun onTouchEvent(event:MotionEvent):Boolean {
                assertTrue(interception.last()) // release happens only after the child dispatch
                delivered+=event.action to (0 until event.pointerCount).map { event.getPointerId(it) }
                return true
            }
        },FrameLayout.LayoutParams(200,200))
        parent.addView(host,FrameLayout.LayoutParams(200,200))
        parent.measure(View.MeasureSpec.makeMeasureSpec(200,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(200,View.MeasureSpec.EXACTLY))
        parent.layout(0,0,200,200)
        fun send(action:Int,ids:List<Int>) {
            val properties=ids.map { id->MotionEvent.PointerProperties().apply { this.id=id;toolType=MotionEvent.TOOL_TYPE_FINGER } }.toTypedArray()
            val coordinates=ids.mapIndexed { i,_->MotionEvent.PointerCoords().apply { x=50f+i*30;y=50f;pressure=1f;size=1f } }.toTypedArray()
            val event=MotionEvent.obtain(100,110,action,ids.size,properties,coordinates,0,0,1f,1f,0,0,0,0)
            try { assertTrue(host.dispatchTouchEvent(event)) } finally {event.recycle()}
            assertEquals(action to ids,delivered.last()) // original action/index/pointer IDs retained
        }
        send(MotionEvent.ACTION_DOWN,listOf(3));assertTrue(host.tapAllowed)
        send(MotionEvent.ACTION_POINTER_DOWN or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT),listOf(3,7))
        assertFalse(host.tapAllowed)
        send(MotionEvent.ACTION_MOVE,listOf(3,7))
        send(MotionEvent.ACTION_POINTER_UP,listOf(3,7));assertFalse(host.tapAllowed)
        send(MotionEvent.ACTION_CANCEL,listOf(7));assertFalse(host.tapAllowed);assertFalse(interception.last())
        send(MotionEvent.ACTION_DOWN,listOf(9));assertTrue(host.tapAllowed)
        send(MotionEvent.ACTION_UP,listOf(9));assertFalse(interception.last())
    }

    @Test fun repeatedMapAttachDetachDestroysEachOwnerOnceAndIgnoresLateLifecycleCalls() {
        repeat(100) {
            val calls=mutableListOf<String>()
            val owner=NativeMapLifecycle()
            owner.bind({calls+="start"},{calls+="resume"},{calls+="pause"},{calls+="stop"},{calls+="destroy"},{calls+="memory"})
            owner.event(Lifecycle.Event.ON_START);owner.event(Lifecycle.Event.ON_START)
            owner.event(Lifecycle.Event.ON_RESUME);owner.event(Lifecycle.Event.ON_RESUME)
            owner.lowMemory()
            owner.event(Lifecycle.Event.ON_STOP) // handles pause even without a preceding pause event
            owner.event(Lifecycle.Event.ON_DESTROY);owner.destroy()
            owner.event(Lifecycle.Event.ON_START);owner.event(Lifecycle.Event.ON_RESUME);owner.lowMemory()
            assertFalse(owner.alive)
            assertEquals(listOf("start","resume","memory","pause","stop","destroy"),calls)
        }
    }
}
