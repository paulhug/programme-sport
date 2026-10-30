package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class OutdoorFollowRestorationTest {
    @get:Rule val compose=createComposeRule()
    private val point=GeoPoint(45.0,6.0)
    private fun position()=OutdoorLocationState(OutdoorLocationStatus.ACTIVE,OutdoorLocationPermission.PRECISE,
        OutdoorLocationFix(point,4.0,android.os.SystemClock.elapsedRealtimeNanos()))
    @Test fun explicitFreeCameraSurvivesSavedStateRestorationWithoutSavingTheFix() {
        val controls=OutdoorMapControls()
        val restoration=StateRestorationTester(compose)
        restoration.setContent {MaterialTheme {NativeRouteMap(point,null,null,false,
            location=position(),locationEnabled=true,bare=true,controls=controls)}}
        compose.runOnIdle { assertTrue(controls.following);controls.locate() }
        compose.runOnIdle { assertFalse(controls.following) }
        restoration.emulateSavedInstanceStateRestore()
        compose.runOnIdle { assertFalse("Restoration must not undo explicit free mode",controls.following) }
    }
    @Test fun reactivationDoesNotUndoAnExplicitDisabledFollowChoice() {
        val controls=OutdoorMapControls()
        var enabled by mutableStateOf(true)
        compose.setContent {MaterialTheme {NativeRouteMap(point,null,null,false,
            location=position(),locationEnabled=enabled,bare=true,controls=controls)}}
        compose.runOnIdle { assertTrue(controls.following);controls.locate() }
        compose.runOnIdle { enabled=false }
        compose.runOnIdle { enabled=true }
        compose.runOnIdle { assertFalse("Permission/provider reconnection is not consent to follow",controls.following) }
        compose.runOnIdle { controls.locate() }
        compose.runOnIdle { assertTrue("Explicit user action still enables follow",controls.following) }
    }
}
