package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.*
import com.programmesport.experience.outdoor.OutdoorCameraPose
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class OutdoorCameraRestorationJourneyTest {
    @get:Rule val compose=createComposeRule()
    @Test fun retainedCameraIsRenderedInsteadOfRefittingTheDepartureAfterLayout() {
        val restored=OutdoorCameraPose(GeoPoint(45.0007,6.0014),14.25,0.0)
        val actual=java.util.concurrent.atomic.AtomicReference<OutdoorCameraPose?>()
        compose.setContent {MaterialTheme {
            NativeRouteMap(GeoPoint(46.0,7.0),null,null,false,bare=true,
                restoredCamera=restored,onCameraSettled={actual.set(it)})
        }}
        compose.waitUntil(5000) {
            compose.onAllNodesWithTag("map-gestures").fetchSemanticsNodes().isNotEmpty() && actual.get()!=null
        }
        assertEquals(restored,actual.get())
        compose.onNodeWithTag("map-gestures").performScrollTo().assertIsDisplayed()
    }
}
