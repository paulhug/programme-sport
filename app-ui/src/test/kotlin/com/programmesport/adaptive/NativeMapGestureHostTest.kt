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
}
