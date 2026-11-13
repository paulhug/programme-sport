package com.programmesport.adaptive

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import com.programmesport.GeoPoint
import com.programmesport.experience.outdoor.OutdoorCameraPose
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Navigation overlap with two real Canvas hosts; no claim about native rendering. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
class OutdoorMapControlsOwnershipTest {
    @get:Rule val compose = createComposeRule()

    @Test fun retiringPreviousHostCannotEraseNewControlsOrReapplyItsCapturedCameraCommand() {
        val controls = OutdoorMapControls()
        val origin = GeoPoint(45.0,6.0)
        val destination = GeoPoint(48.85,2.35)
        var oldVisible by mutableStateOf(true)
        var newVisible by mutableStateOf(false)
        val oldPoses = mutableListOf<OutdoorCameraPose>()
        val newPoses = mutableListOf<OutdoorCameraPose>()
        compose.setContent { MaterialTheme { Column {
            if (oldVisible) key("previous-map") {
                NativeRouteMap(origin,null,null,false,controls=controls,modifier=Modifier.height(240.dp),
                    onCameraSettled={oldPoses += it})
            }
            if (newVisible) key("current-map") {
                NativeRouteMap(origin,null,null,false,controls=controls,modifier=Modifier.height(240.dp),
                    onCameraSettled={newPoses += it})
            }
        } } }
        compose.waitForIdle()
        val retiredCommand = compose.runOnIdle { controls.centerOn }
        compose.runOnIdle { newVisible = true }
        compose.waitForIdle()
        compose.runOnIdle { oldVisible = false }
        compose.waitForIdle()
        compose.runOnIdle {
            controls.nextCenterZoom = 16.5
            retiredCommand(GeoPoint(49.25,4.03))
            assertEquals("Retired callback cannot consume the next host's zoom", 16.5, controls.nextCenterZoom!!, 0.0)
            controls.centerOn(destination)
        }
        compose.mainClock.advanceTimeBy(500)
        compose.waitForIdle()
        compose.runOnIdle {
            assertTrue(newPoses.isNotEmpty())
            assertEquals(destination, newPoses.last().center)
            assertEquals(16.5, newPoses.last().zoom, 0.0)
            assertNull(controls.nextCenterZoom)
            assertTrue(oldPoses.none { it.center == destination })
        }
    }
}
