package com.programmesport.adaptive

import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34,36],qualifiers="fr-rFR-w411dp-h891dp",application=TestSportApplication::class)
class NativeMapGestureHostTest {
    @get:Rule val compose=createComposeRule()
    @Test fun nativeChildReceivesPanAndBothPinchesWithoutParentCancelOrAccidentalTap() {
        val events=mutableListOf<Pair<Int,Int>>()
        lateinit var host:NativeMapGestureHost
        var scroll:androidx.compose.foundation.ScrollState?=null
        compose.setContent { MaterialTheme {
            scroll=rememberScrollState()
            Column(Modifier.verticalScroll(scroll!!)) {
                AndroidView(factory={ context -> NativeMapGestureHost(context).also { parent ->
                    host=parent
                    parent.addView(object:View(context) {
                        override fun onTouchEvent(event:MotionEvent):Boolean { events.add(event.actionMasked to event.pointerCount);return true }
                    },FrameLayout.LayoutParams(-1,-1))
                } },modifier=Modifier.fillMaxWidth().height(360.dp).testTag("native-gesture-test"))
                Spacer(Modifier.height(1200.dp))
            }
        } }
        val node=compose.onNodeWithTag("native-gesture-test")
        fun pinch(expand:Boolean) { node.performTouchInput {
            val c=Offset(width*.5f,height*.5f)
            val first=if(expand)25f else 90f
            down(0,c-Offset(first,0f));down(1,c+Offset(first,0f))
            repeat(8) { i -> val d=if(expand)first+(i+1)*8 else first-(i+1)*8
                updatePointerTo(0,c-Offset(d,0f));updatePointerTo(1,c+Offset(d,0f));move(16) }
            up(0);up(1)
        } }
        pinch(true);pinch(false)
        compose.runOnIdle {
            assertTrue(events.any { it.first==MotionEvent.ACTION_MOVE && it.second==2 })
            assertFalse(events.any { it.first==MotionEvent.ACTION_CANCEL });assertFalse(host.tapAllowed)
            assertEquals(0,scroll!!.value)
        }
        node.performTouchInput { swipe(center,center+Offset(0f,100f),240) }
        compose.runOnIdle { assertFalse(events.any { it.first==MotionEvent.ACTION_CANCEL });assertEquals(0,scroll!!.value) }
        node.performTouchInput { click() }
        compose.runOnIdle { assertTrue(host.tapAllowed) }
    }
    @Test fun capturedLongPressMovesTheDraftWithoutPanningAndFinishesOnce() {
        lateinit var host: NativeMapGestureHost
        val nativeEvents = mutableListOf<Int>()
        val moves = mutableListOf<Pair<Float, Float>>()
        val ends = mutableListOf<Boolean>()
        compose.setContent { MaterialTheme {
            AndroidView(factory = { context -> NativeMapGestureHost(context).also { h ->
                host = h; h.onSelectionMove = { x, y -> moves += x to y }; h.onSelectionEnd = { ends += it }
                h.addView(object : View(context) {
                    override fun onTouchEvent(e: MotionEvent): Boolean { nativeEvents += e.actionMasked; return true }
                }, FrameLayout.LayoutParams(-1, -1))
            } }, modifier = Modifier.size(300.dp).testTag("draft-map"))
        } }
        val node = compose.onNodeWithTag("draft-map")
        node.performTouchInput { down(center) }
        compose.runOnIdle { assertTrue(host.beginSelection()) }
        node.performTouchInput { moveBy(Offset(40f, 30f)); up() }
        compose.runOnIdle {
            assertTrue(moves.isNotEmpty()); assertEquals(listOf(false), ends)
            assertEquals(1, nativeEvents.count { it == MotionEvent.ACTION_CANCEL })
            assertFalse(nativeEvents.contains(MotionEvent.ACTION_MOVE)); assertFalse(host.tapAllowed)
        }
        node.performTouchInput { swipe(center, center + Offset(50f, 0f)) }
        compose.runOnIdle { assertTrue(nativeEvents.contains(MotionEvent.ACTION_MOVE)); assertEquals(listOf(false), ends) }
    }

    @Test fun aSecondFingerCancelsTheDraftWithoutPublishingOrEnablingATap() {
        lateinit var host: NativeMapGestureHost
        val ends = mutableListOf<Boolean>()
        compose.setContent { MaterialTheme {
            AndroidView(factory = { context -> NativeMapGestureHost(context).also { h ->
                host = h; h.onSelectionEnd = { ends += it }
                h.addView(object : View(context) { override fun onTouchEvent(e: MotionEvent) = true }, FrameLayout.LayoutParams(-1, -1))
            } }, modifier = Modifier.size(300.dp).testTag("cancel-map"))
        } }
        val node = compose.onNodeWithTag("cancel-map")
        node.performTouchInput { down(0, center) }
        compose.runOnIdle { assertTrue(host.beginSelection()) }
        node.performTouchInput { down(1, center + Offset(30f, 0f)); moveBy(Offset(10f, 0f)); up(1); up(0) }
        compose.runOnIdle { assertEquals(listOf(true), ends); assertFalse(host.tapAllowed); assertFalse(host.beginSelection()) }
        node.performTouchInput { click() }
        compose.runOnIdle { assertTrue(host.tapAllowed); assertEquals(listOf(true), ends) }
        node.performTouchInput { down(center) }
        compose.runOnIdle {
            assertTrue(host.beginSelection())
            host.cancelSelection() // The owner pauses while the finger is still down.
            assertFalse("a late SDK long press must not reopen a retired sequence", host.beginSelection())
        }
        node.performTouchInput { moveBy(Offset(20f, 0f)); up() }
        compose.runOnIdle { assertEquals(listOf(true, true), ends); assertFalse(host.tapAllowed) }
    }
}
