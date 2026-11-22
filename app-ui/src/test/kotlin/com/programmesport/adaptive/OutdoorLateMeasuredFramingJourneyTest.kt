package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import com.programmesport.GeoPoint
import com.programmesport.experience.outdoor.OutdoorCameraPose
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.atomic.AtomicReference

/** Actual NativeRouteMap effects/controls on its offline Canvas path. No JNI/GPU assertion. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class OutdoorLateMeasuredFramingJourneyTest {
    @get:Rule val compose=createComposeRule()
    private val previous=GeoPoint(44.668,6.777)
    private val chosen=GeoPoint(49.2583,4.0317)
    private val history=listOf(listOf(previous,GeoPoint(44.670,6.781)))
    private val memory=RoutePlannerMapState()
    private val controls=OutdoorMapControls()
    private val actual=AtomicReference<OutdoorCameraPose?>()
    private var mounted by mutableStateOf(true)
    private var source by mutableStateOf("recording-A")
    private var geometry by mutableStateOf<List<List<GeoPoint>>>(emptyList())
    private var restored=OutdoorCameraPose(previous,14.25,0.0)

    private fun open() {
        compose.setContent {MaterialTheme {
            if(mounted) NativeRouteMap(previous,null,null,false,bare=true,controls=controls,
                measured=geometry,frameMeasured=true,measuredFrameSourceId=source,
                measuredFramingMemory=memory.measuredFraming,restoredCamera=restored,
                onCameraSettled={actual.set(it)})
            LaunchedEffect(controls.centerOwner,memory.pendingCenter) {memory.deliver(controls)}
        }}
        compose.waitUntil(5000) {controls.centerOwner!=null && actual.get()!=null}
    }
    private fun choose() {
        compose.runOnIdle {
            memory.measuredFraming.explicitViewport(true,source)
            memory.requestCenter(chosen,16.5)
            memory.deliver(controls)
        }
        awaitChosen()
    }
    private fun awaitChosen() {
        compose.waitUntil(5000) {actual.get()?.let {it.center==chosen && it.zoom==16.5}==true}
    }
    private fun assertChosen() {
        compose.waitForIdle()
        compose.runOnIdle {
            assertEquals(chosen,actual.get()!!.center)
            assertEquals(16.5,actual.get()!!.zoom,0.0)
        }
    }

    @Test fun lateHistoricGeometryCannotUndoTheRealSearchCameraAfterItsCardCloses() {
        open();choose()
        compose.runOnIdle {geometry=history}
        compose.waitForIdle();compose.mainClock.advanceTimeBy(1000)
        assertChosen()
        assertEquals("The trace remains available and is not truncated to preserve the camera",history,geometry)
    }

    @Test fun reopeningTheMapKeepsTheChosenPlaceWhileTheSameHistoricReadCompletes() {
        open();choose()
        compose.runOnIdle {restored=actual.get()!!;mounted=false}
        compose.waitForIdle()
        compose.runOnIdle {assertNull(controls.centerOwner);geometry=history;mounted=true}
        compose.waitForIdle() // execute remount and its control-installation SideEffect
        compose.waitUntil(5000) {controls.centerOwner!=null}
        compose.waitForIdle();compose.mainClock.advanceTimeBy(1000)
        assertChosen()
    }

    @Test fun aPlaceChosenBeforeTheMapIsReadyStillOwnsTheViewportAfterTheTraceArrives() {
        memory.measuredFraming.explicitViewport(true,source)
        memory.requestCenter(chosen,16.5)
        memory.deliver(controls)
        assertNull(controls.centerOwner)
        assertNotNull(memory.pendingCenter)
        open();awaitChosen()
        compose.runOnIdle {geometry=history}
        compose.waitForIdle();compose.mainClock.advanceTimeBy(1000)
        assertChosen()
    }

    @Test fun anExplicitConsultOfTheSameRecordingCanStillFrameItsUnchangedGeometry() {
        open();choose()
        compose.runOnIdle {geometry=history}
        compose.waitForIdle();compose.mainClock.advanceTimeBy(1000);assertChosen()
        compose.runOnIdle {memory.measuredFraming.consult(source)}
        compose.waitForIdle() // dispatch the new framing revision before observing the camera
        compose.waitUntil(5000) {actual.get()?.center?.let {it!=chosen}==true}
        compose.runOnIdle {
            assertTrue(memory.measuredFraming.canFrame(true,source))
            assertEquals(history,geometry)
            assertNotEquals(chosen,actual.get()!!.center)
        }
    }
}
