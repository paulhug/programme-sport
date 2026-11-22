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

/** Actual renderer effects and actual MapLibreMap/Transform/CameraUpdates; only JNI is scripted.
 * The conservative AVD upgrade additionally checks the real map through the search UI. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class MapLibreSearchCameraUpdatesTest {
    @get:Rule val compose=createComposeRule()
    private val old=GeoPoint(44.668,6.777)
    private val lyon=GeoPoint(45.764,4.8357)
    private val paris=GeoPoint(48.8566,2.3522)
    private val reims=GeoPoint(49.2583,4.0317)
    private val lille=GeoPoint(50.6292,3.0573)
    private lateinit var sdk:SdkCameraHarness
    private var center by mutableStateOf(old)
    private var label by mutableStateOf("Vue précédente")
    private var padding by mutableStateOf(MapContentInset())
    private var request by mutableLongStateOf(0L)
    private fun open() {
        compose.runOnIdle {sdk=SdkCameraHarness(CameraPosition.Builder().target(LatLng(old.lat,old.lon)).zoom(13.0).bearing(37.0).tilt(0.0).build())}
        val presentation=NativeMapCameraPresentation().apply {frame(true,true)}
        compose.setContent {MaterialTheme {Column {
            MapLibreCameraUpdates(sdk.map,center,13.0,true,request,padding,presentation)
            OutdoorSearchPlaceNotice2027(label,{},{},{})
        }}}
        compose.waitForIdle()
    }
    private fun choose(name:String,point:GeoPoint,bottom:Int) {
        compose.runOnIdle {label=name;center=point;padding=MapContentInset(bottom=bottom);request++}
        compose.waitForIdle()
        compose.onNodeWithTag("outdoor-search-place").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(name).assertExists()
    }
    private fun finishAt(point:GeoPoint,bottom:Int) {
        compose.runOnIdle {
            sdk.finishAnimation()
            val actual=sdk.map.cameraPosition
            assertEquals("The actual SDK target must be the selected result",point.lat,actual.target!!.latitude,1e-7)
            assertEquals(point.lon,actual.target!!.longitude,1e-7)
            assertEquals(13.0,actual.zoom,1e-4)
            assertEquals(37.0,actual.bearing,1e-7)
            assertEquals(bottom.toDouble(),actual.padding!![3],0.0)
        }
    }
    @Test fun searchingLyonFromARestoredOrManuallyPannedViewportMovesTheNativeCameraWithItsNoticeInset() {
        open();choose("Lyon",lyon,170);finishAt(lyon,170)
    }
    @Test fun eachParisReimsLilleResultMovesTheSdkTargetAndKeepsTheMatchingNoticeName() {
        open()
        listOf(Triple("Paris",paris,160),Triple("Reims",reims,180),Triple("Lille",lille,150)).forEach {(name,point,bottom)->
            choose(name,point,bottom);finishAt(point,bottom)
        }
    }
    @Test fun aLaterResultAndALateNoticeMeasurementWinOverAnAlreadyRunningNativeAnimation() {
        open()
        choose("Paris",paris,0)
        compose.runOnIdle {assertNotNull("The SDK animation is still in flight",sdk.pending)}
        choose("Reims",reims,0)
        choose("Lille",lille,0)
        // The sheet's measured height arrives in a later composition than its search target.
        compose.runOnIdle {padding=MapContentInset(bottom=190)}
        compose.waitForIdle();finishAt(lille,190)
        compose.onNodeWithText("Lille").assertExists()
        compose.onNodeWithText("Paris").assertDoesNotExist();compose.onNodeWithText("Reims").assertDoesNotExist()
    }
    @Test fun replacingAPaddedMapWithAFreshUnpaddedViewNeverInjectsAZeroPaddingCommand() {
        open();choose("Lyon",lyon,170);finishAt(lyon,170)
        compose.runOnIdle {
            sdk=SdkCameraHarness(CameraPosition.Builder().target(LatLng(lyon.lat,lyon.lon)).zoom(13.0).bearing(37.0).tilt(0.0).build())
            padding=MapContentInset();request=0L
        }
        compose.waitForIdle()
        compose.runOnIdle {
            assertEquals("A new unpadded SDK view already has its correct viewport",0,sdk.nativeCommands)
            assertNull(sdk.pending)
        }
    }

    @Test fun aUserCancelledSearchAnimationCannotResnapTheManualViewportWhenItsNoticeIsMeasuredLater() {
        open();choose("Paris",paris,0)
        val explored=GeoPoint(47.2184,-1.5536)
        compose.runOnIdle {
            assertNotNull("The real SDK ease has not finished",sdk.pending)
            // Native gesture cancellation, followed by the accepted manual idle/model update.
            sdk.map.cancelTransitions()
            sdk.manualViewport(CameraPosition.Builder().target(LatLng(explored.lat,explored.lon))
                .zoom(13.0).bearing(37.0).tilt(0.0).build())
            center=explored
        }
        compose.waitForIdle()
        compose.runOnIdle {assertNull(sdk.pending);padding=MapContentInset(bottom=175)}
        compose.waitForIdle()
        finishAt(explored,175)
        compose.onNodeWithText("Paris").assertExists()
    }

}
