package com.programmesport.adaptive

import android.os.Looper
import androidx.lifecycle.*
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.SdkCameraHarness
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Real SDK listener dispatcher and Android lifecycle; only JNI is scripted, no GL or RAM qualification. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
class NativeMapSdkListenerLifecycleTest {
    private class ActivityOwner : LifecycleOwner {
        val registry = LifecycleRegistry.createUnsafe(this)
        override val lifecycle: Lifecycle get() = registry
    }
    @Test fun lockingAndRotationRetireOldSdkCallbacksWithoutTouchingNewHostOrAcceptingItsOldStyle() {
        val activity = ActivityOwner()
        val old = NativeMapLifecycle()
        var started = 0; var paused = 0; var destroyed = 0
        old.bind({started++},{},{paused++},{},{destroyed++},{})
        val observer = LifecycleEventObserver { _, event -> old.event(event) }
        activity.registry.currentState = Lifecycle.State.RESUMED
        activity.lifecycle.addObserver(observer)
        val sdk = SdkCameraHarness(CameraPosition.Builder().target(LatLng(45.0,6.0)).zoom(13.0).build())
        fun idle() {
            sdk.dispatchCameraStarted(MapLibreMap.OnCameraMoveStartedListener.REASON_API_GESTURE)
            shadowOf(Looper.getMainLooper()).idle()
            sdk.dispatchCameraIdle()
            shadowOf(Looper.getMainLooper()).idle()
        }
        val listeners = NativeMapListenerOwner()
        var cameraReads = 0
        val idle = MapLibreMap.OnCameraIdleListener {
            if (old.acceptsCallbacks(activity.lifecycle.currentState)) {
                sdk.map.cameraPosition
                cameraReads++
            }
        }
        listeners.register({sdk.map.addOnCameraIdleListener(idle)},{sdk.map.removeOnCameraIdleListener(idle)})
        idle()
        assertEquals(1,cameraReads)
        activity.registry.currentState = Lifecycle.State.CREATED
        idle()
        assertEquals(1,cameraReads)
        activity.registry.currentState = Lifecycle.State.RESUMED
        idle()
        assertEquals(2,cameraReads)
        var oldStyleReady: ((String) -> Unit)? = null
        val epoch = NativeMapStyleEpoch()
        val styleGeneration = epoch.next()
        installMapStyleAppearance<String>(true, install={_,ready -> oldStyleReady=ready},
            isCurrent={old.alive && epoch.current(styleGeneration)},
            setTransition={_,_->fail("Retired style mutated")},onReady={fail("Retired style published")})
        activity.registry.currentState = Lifecycle.State.DESTROYED
        old.disposeOwnedResources({listeners.retire();oldStyleReady!!("late style")},
            {activity.lifecycle.removeObserver(observer)})
        idle()
        assertEquals(2,cameraReads)
        assertEquals(2,started)
        assertEquals(2,paused)
        assertEquals(1,destroyed)

        val next = ActivityOwner()
        val current = NativeMapLifecycle()
        current.bind({},{},{},{},{},{})
        next.registry.currentState = Lifecycle.State.RESUMED
        val nextObserver = LifecycleEventObserver {_,event -> current.event(event)}
        next.lifecycle.addObserver(nextObserver)
        val nextListeners = NativeMapListenerOwner()
        var newReads = 0
        val newIdle = MapLibreMap.OnCameraIdleListener {
            if (current.acceptsCallbacks(next.lifecycle.currentState)) newReads++
        }
        nextListeners.register({sdk.map.addOnCameraIdleListener(newIdle)},{sdk.map.removeOnCameraIdleListener(newIdle)})
        old.disposeOwnedResources({error("old owner retired twice")},{error("old owner detached twice")})
        idle()
        assertEquals(1,newReads)
        assertEquals(2,cameraReads)
        current.disposeOwnedResources(nextListeners::retire,{next.lifecycle.removeObserver(nextObserver)})
    }
}
