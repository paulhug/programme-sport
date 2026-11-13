package com.programmesport.adaptive

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import com.programmesport.GeoPoint
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.SdkCameraHarness
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Real MapLibre camera/transform effects with only JNI scripted. This does not qualify GPU rendering. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
class MapLibrePerspectiveCameraUpdatesTest {
    @get:Rule val compose = createComposeRule()
    private val origin = GeoPoint(44.668, 6.777)
    private val paris = GeoPoint(48.8566, 2.3522)
    private val reims = GeoPoint(49.2583, 4.0317)
    private lateinit var sdk: SdkCameraHarness
    private val perspective = NativeMapPerspectiveCamera(0.0)
    private var center by mutableStateOf(origin)
    private var label by mutableStateOf("Départ")
    private var motion by mutableStateOf(true)
    private var request by mutableLongStateOf(0L)
    private var padding by mutableStateOf(MapContentInset(bottom = 140))
    private val commands = NativeMapCameraCommands()
    private var gesturing by mutableStateOf(false)
    private var active by mutableStateOf(true)

    private fun open() {
        compose.runOnIdle {
            sdk = SdkCameraHarness(CameraPosition.Builder().target(LatLng(origin.lat, origin.lon))
                .zoom(13.0).bearing(37.0).tilt(0.0).padding(0.0, 0.0, 0.0, 140.0).build())
        }
        val presentation = NativeMapCameraPresentation().apply { frame(true, true) }
        compose.setContent { MaterialTheme { Column {
            MapLibreCameraUpdates(sdk.map, center, 13.0, motion, request, padding, presentation,
                requestedTilt = perspective.tilt, commands = commands, gesturing = gesturing, active = active)
            OutdoorSearchPlaceNotice2027(label, {}, {}, {})
        } } }
        compose.waitForIdle()
    }

    @Test fun searchAndLaterNoticeMeasurementKeepTheRequestedAngleAfterAnIntermediateNativePose() {
        open()
        compose.runOnIdle { perspective.request(true) }
        compose.waitForIdle()
        compose.runOnIdle {
            assertEquals(50.0, sdk.pending!!.tilt, 0.0)
            sdk.manualViewport(CameraPosition.Builder(sdk.actual).tilt(17.0).build())
            perspective.idle(17.0)
            assertEquals(50.0, perspective.tilt, 0.0)
            center = paris; label = "Paris"; request++
        }
        compose.waitForIdle()
        compose.runOnIdle { padding = MapContentInset(bottom = 190) }
        compose.waitForIdle()
        compose.runOnIdle {
            sdk.finishAnimation()
            assertEquals(paris.lat, sdk.actual.target!!.latitude, 1e-7)
            assertEquals(paris.lon, sdk.actual.target!!.longitude, 1e-7)
            assertEquals(50.0, sdk.actual.tilt, 0.0)
            assertEquals(37.0, sdk.actual.bearing, 0.0)
            assertEquals(190.0, sdk.actual.padding!![3], 0.0)
        }
        compose.onNodeWithText("Paris").assertExists()
        compose.onNodeWithTag("outdoor-search-place").assertIsDisplayed()
    }

    @Test fun reducedMotionLandsOnTheSelectedPlaceAndFinalAngleWithoutAnAnimation() {
        open()
        compose.runOnIdle { perspective.request(true) }
        compose.waitForIdle()
        compose.runOnIdle { assertNotNull(sdk.pending); motion = false; center = reims; label = "Reims"; request++ }
        compose.waitForIdle()
        compose.runOnIdle {
            assertNull(sdk.pending)
            assertEquals(reims.lat, sdk.actual.target!!.latitude, 1e-7)
            assertEquals(reims.lon, sdk.actual.target!!.longitude, 1e-7)
            assertEquals(50.0, sdk.actual.tilt, 0.0)
            assertEquals(140.0, sdk.actual.padding!![3], 0.0)
        }
        compose.onNodeWithText("Reims").assertExists()
    }

    @Test fun aRealGestureOwnsItsAngleAndReturningTo2dKeepsThatExploredPlace() {
        open()
        compose.runOnIdle { perspective.request(true) }
        compose.waitForIdle()
        compose.runOnIdle {
            sdk.finishAnimation(); perspective.idle(50.0)
            perspective.gesture()
            sdk.manualViewport(CameraPosition.Builder(sdk.actual).target(LatLng(paris.lat, paris.lon)).tilt(22.0).build())
            perspective.idle(22.0)
            center = paris; label = "Paris"; motion = false
        }
        compose.waitForIdle()
        compose.runOnIdle { assertEquals(22.0, sdk.actual.tilt, 0.0); assertNull(sdk.pending); perspective.request(false) }
        compose.waitForIdle()
        compose.runOnIdle {
            assertEquals(0.0, sdk.actual.tilt, 0.0)
            assertEquals(paris.lat, sdk.actual.target!!.latitude, 1e-7)
            assertEquals(paris.lon, sdk.actual.target!!.longitude, 1e-7)
            assertEquals(37.0, sdk.actual.bearing, 0.0)
        }
        compose.onNodeWithText("Paris").assertExists()
    }

    @Test fun gestureDuringSearchRetiresOldDestinationBeforeNoticePaddingOrStyleAngleCanReplayIt() {
        open()
        compose.runOnIdle { center = paris; label = "Paris"; request++; perspective.request(true) }
        compose.waitForIdle()
        compose.runOnIdle {
            assertEquals(paris.lat, sdk.pending!!.target!!.latitude, 1e-7)
            commands.retire(); gesturing = true; perspective.gesture()
            sdk.manualViewport(CameraPosition.Builder(sdk.actual).target(LatLng(reims.lat,reims.lon)).tilt(22.0).build())
            padding = MapContentInset(bottom = 210)
        }
        compose.waitForIdle()
        compose.runOnIdle {
            assertNull("A notice cannot replay the retired search while the person pans", sdk.pending)
            assertEquals(reims.lat, sdk.actual.target!!.latitude, 1e-7)
            perspective.idle(22.0); center = reims; gesturing = false
        }
        compose.waitForIdle()
        compose.runOnIdle {
            sdk.finishAnimation()
            assertEquals(reims.lat, sdk.actual.target!!.latitude, 1e-7)
            assertEquals(reims.lon, sdk.actual.target!!.longitude, 1e-7)
            assertEquals(22.0, sdk.actual.tilt, 0.0)
            assertEquals(210.0, sdk.actual.padding!![3], 0.0)
            // Dismissing a search notice changes padding, not the exact retained place.
            padding = MapContentInset(bottom = 140); perspective.request(false)
        }
        compose.waitForIdle()
        compose.runOnIdle {
            sdk.finishAnimation()
            assertEquals(reims.lat, sdk.actual.target!!.latitude, 1e-7)
            assertEquals(reims.lon, sdk.actual.target!!.longitude, 1e-7)
            assertEquals(0.0, sdk.actual.tilt, 0.0)
        }
    }

    @Test fun lockedOrStoppedHostDefersCameraAndPaddingUntilItsOwnVisibleResume() {
        open()
        compose.runOnIdle { active = false; commands.retire(); center = paris; request++; perspective.request(true); padding = MapContentInset(bottom = 220) }
        compose.waitForIdle()
        compose.runOnIdle {
            assertNull(sdk.pending)
            assertEquals(origin.lat,sdk.actual.target!!.latitude,1e-7)
            assertEquals(0.0,sdk.actual.tilt,0.0)
            assertEquals(140.0,sdk.actual.padding!![3],0.0)
            active = true
        }
        compose.waitForIdle()
        compose.runOnIdle {
            sdk.finishAnimation()
            assertEquals(paris.lat,sdk.actual.target!!.latitude,1e-7)
            assertEquals(paris.lon,sdk.actual.target!!.longitude,1e-7)
            assertEquals(50.0,sdk.actual.tilt,0.0)
            assertEquals(220.0,sdk.actual.padding!![3],0.0)
        }
    }
}
