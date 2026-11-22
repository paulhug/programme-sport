package com.programmesport.adaptive

import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import androidx.compose.runtime.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.*
import androidx.test.core.app.ApplicationProvider
import com.programmesport.GeoPoint
import android.os.Looper
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.SdkCameraHarness
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Real touch/lifecycle/SDK dispatcher, production pose finalizer and camera effect. JNI only is scripted. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class NativeMapInterruptedGestureJourneyTest {
    @get:Rule val compose=createComposeRule()
    private class Owner:LifecycleOwner {
        val registry=LifecycleRegistry.createUnsafe(this)
        override val lifecycle:Lifecycle get()=registry
    }
    private val owner=Owner().apply {registry.currentState=Lifecycle.State.RESUMED}
    private val life=NativeMapLifecycle().apply {bind({},{},{},{},{},{})}
    private val foreground=NativeMapForeground(owner.lifecycle.currentState)
    private val perspective=NativeMapPerspectiveCamera(50.0)
    private val commands=NativeMapCameraCommands()
    private val initial=GeoPoint(44.668,6.777)
    private val explored=GeoPoint(47.2184,-1.5536)
    private val destination=GeoPoint(49.2583,4.0317)
    private val target=OutdoorCameraTarget(initial)
    private var zoom by mutableDoubleStateOf(13.0)
    private var gesturing by mutableStateOf(false)
    private var style by mutableStateOf<Any>(Any())
    private var styleRevision by mutableIntStateOf(0)
    private var accepted=0
    private lateinit var sdk:SdkCameraHarness
    private lateinit var touch:NativeMapGestureHost
    private fun finalizeGesture() {
        if(!life.alive || !gesturing)return
        gesturing=false
        val pose=interruptedMapGesture(sdk.map.cameraPosition,commands,perspective) ?: return
        if(target.rendererIdle(pose.center,pose.zoom,false){zoom=it})accepted++
    }
    private fun open() {
        compose.runOnIdle {
            sdk=SdkCameraHarness(CameraPosition.Builder().target(LatLng(initial.lat,initial.lon)).zoom(13.0).bearing(37.0).tilt(50.0).build())
            touch=NativeMapGestureHost(ApplicationProvider.getApplicationContext()).apply {
                addView(object:View(context) {override fun onTouchEvent(event:MotionEvent)=true},FrameLayout.LayoutParams(-1,-1))
                layout(0,0,300,300)
                onGestureCancelled={if(life.acceptsCallbacks(owner.lifecycle.currentState))finalizeGesture()}
            }
        }
        val presentation=NativeMapCameraPresentation().apply {frame(true,true)}
        compose.setContent {
            DisposableEffect(sdk) {
                val started=MapLibreMap.OnCameraMoveStartedListener {reason ->
                    if(life.acceptsCallbacks(owner.lifecycle.currentState) && reason==MapLibreMap.OnCameraMoveStartedListener.REASON_API_GESTURE) {
                        gesturing=true;commands.retire();perspective.gesture(sdk.map.cameraPosition.tilt);target.freeCamera()
                    }
                }
                val observer=LifecycleEventObserver {_,event ->
                    foreground.event(event,owner.lifecycle.currentState)
                    if(event==Lifecycle.Event.ON_PAUSE || event==Lifecycle.Event.ON_STOP) {
                        finalizeGesture();perspective.hold();commands.retire();touch.cancelInput()
                    }
                    life.event(event)
                }
                sdk.map.addOnCameraMoveStartedListener(started);owner.lifecycle.addObserver(observer)
                onDispose {
                    touch.onGestureCancelled=null
                    life.disposeOwnedResources({sdk.map.removeOnCameraMoveStartedListener(started)},
                        {owner.lifecycle.removeObserver(observer);foreground.retire()})
                }
            }
            LaunchedEffect(style,styleRevision,gesturing,foreground.active,foreground.generation) {
                if(foreground.active)perspective.styleReady(style,gesturing)
            }
            MapLibreCameraUpdates(sdk.map,GeoPoint(target.latitude,target.longitude),zoom,true,target.request,
                MapContentInset(),presentation,requestedTilt=perspective.tilt,commands=commands,gesturing=gesturing,
                active=foreground.active,foregroundGeneration=foreground.generation,
                admitted={life.acceptsCallbacks(owner.lifecycle.currentState)},
                perspectiveRevision=perspective.revision,styleGeneration=styleRevision,
                onTargetReached={perspective.idle(it)},onInterrupted={perspective.interrupted(it)})
        }
        compose.waitForIdle()
    }
    private fun send(action:Int) {
        val event=MotionEvent.obtain(100,110,action,150f,150f,0)
        try {touch.dispatchTouchEvent(event)} finally {event.recycle()}
    }
    private fun beginUnfinishedGesture() {
        send(MotionEvent.ACTION_DOWN)
        sdk.dispatchCameraStarted(MapLibreMap.OnCameraMoveStartedListener.REASON_API_GESTURE)
        // Le CameraChangeDispatcher réel livre son écouteur via le looper principal :
        // sans ce pompage, le geste n'est jamais reconnu par le banc.
        shadowOf(Looper.getMainLooper()).idle()
        sdk.map.cancelTransitions()
        sdk.manualViewport(CameraPosition.Builder(sdk.actual).target(LatLng(explored.lat,explored.lon)).tilt(22.0).build())
        // Deliberately no SDK camera-idle callback: this is the actual blocked-state trigger.
    }
    private fun assertAt(point:GeoPoint,tilt:Double) {
        assertEquals(point.lat,sdk.actual.target!!.latitude,1e-7)
        assertEquals(point.lon,sdk.actual.target!!.longitude,1e-7)
        assertEquals(tilt,sdk.actual.tilt,1e-7)
        assertEquals(37.0,sdk.actual.bearing,1e-7)
    }
    @Test fun cancelledTouchReleasesStyleAndFlatToggleWithoutResurrectingTheOldCentre() {
        open()
        compose.runOnIdle {beginUnfinishedGesture();style=Any();styleRevision++;send(MotionEvent.ACTION_CANCEL)}
        compose.waitForIdle()
        compose.runOnIdle {
            assertFalse(gesturing);assertEquals(1,accepted)
            assertAt(explored,22.0);assertFalse(perspective.pending)
            perspective.request(false)
        }
        compose.waitForIdle()
        compose.runOnIdle {sdk.finishAnimation();assertAt(explored,0.0)}
    }
    @Test fun cancellationCannotAcknowledgeANewerDestinationOrStealItsRequestedPerspective() {
        open()
        compose.runOnIdle {
            beginUnfinishedGesture();target.recenter(destination,13.0)
            style=Any();styleRevision++;send(MotionEvent.ACTION_CANCEL)
            perspective.request(true)
        }
        compose.waitForIdle()
        compose.runOnIdle {
            assertFalse(gesturing);assertEquals(0,accepted)
            assertEquals(destination.lat,target.latitude,0.0)
            send(MotionEvent.ACTION_CANCEL) // repeated old cancellation has no active input sequence
            sdk.finishAnimation();assertAt(destination,50.0)
            assertEquals(0,accepted)
        }
    }
    @Test fun lockBeforeNativeIdlePreservesActualManualPoseThroughHiddenStyleReplacementAndResume() {
        open()
        compose.runOnIdle {
            beginUnfinishedGesture()
            owner.registry.currentState=Lifecycle.State.CREATED
            assertEquals(1,accepted);assertFalse(gesturing)
            style=Any();styleRevision++ // locally available replacement completes while hidden
        }
        compose.waitForIdle()
        compose.runOnIdle {assertAt(explored,22.0);owner.registry.currentState=Lifecycle.State.RESUMED}
        compose.waitForIdle()
        compose.runOnIdle {
            assertAt(explored,22.0);assertFalse(perspective.pending)
            assertEquals(explored.lat,target.latitude,0.0);assertEquals(1,accepted)
            assertNull(sdk.pending)
            send(MotionEvent.ACTION_CANCEL)
            assertEquals("An old pre-lock input sequence is retired",1,accepted)
        }
    }
}
