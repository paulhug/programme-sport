package com.programmesport.adaptive

import androidx.compose.runtime.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.GeoPoint
import android.os.Looper
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.SdkCameraHarness
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Production perspective/target/effects and real SDK dispatcher, only JNI scripted. No GL verdict. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class NativeMapGestureStyleCameraJourneyTest {
    @get:Rule val compose=createComposeRule()
    private val gps=GeoPoint(44.668,6.777)
    private val paris=GeoPoint(48.8566,2.3522)
    private val explored=GeoPoint(47.2184,-1.5536)
    private val reims=GeoPoint(49.2583,4.0317)
    private lateinit var sdk:SdkCameraHarness
    private val perspective=NativeMapPerspectiveCamera(50.0)
    private val target=OutdoorCameraTarget(gps)
    private val commands=NativeMapCameraCommands()
    private var zoom by mutableDoubleStateOf(13.0)
    private var gesturing by mutableStateOf(false)
    private var style by mutableStateOf<Any>(Any())
    private var styleRevision by mutableIntStateOf(0)
    private var acceptedManual=0

    private fun open() {
        compose.runOnIdle {sdk=SdkCameraHarness(CameraPosition.Builder().target(LatLng(gps.lat,gps.lon))
            .zoom(13.0).bearing(37.0).tilt(50.0).build())}
        val presentation=NativeMapCameraPresentation().apply {frame(true,true)}
        compose.setContent {
            DisposableEffect(sdk) {
                fun userGesture() {
                    commands.retire();gesturing=true
                    perspective.gesture(sdk.map.cameraPosition.tilt)
                    target.freeCamera()
                }
                val started=MapLibreMap.OnCameraMoveStartedListener {reason ->
                    if(reason==MapLibreMap.OnCameraMoveStartedListener.REASON_API_GESTURE)userGesture()
                }
                // Same SDK gesture-listener wiring as MapLibreRouteRenderer (B3).
                val gestures=MapUserCameraGestures(::userGesture)
                val idle=MapLibreMap.OnCameraIdleListener {
                    gesturing=false
                    val at=sdk.map.cameraPosition
                    if(perspective.idle(at.tilt))at.target?.let {point ->
                        if(target.rendererIdle(GeoPoint(point.latitude,point.longitude),at.zoom,false){zoom=it})acceptedManual++
                    }
                }
                sdk.map.addOnCameraMoveStartedListener(started);sdk.map.addOnCameraIdleListener(idle);gestures.attach(sdk.map)
                onDispose {sdk.map.removeOnCameraMoveStartedListener(started);sdk.map.removeOnCameraIdleListener(idle);gestures.detach(sdk.map)}
            }
            // This is the renderer's admission boundary: an admitted cached style can finish mid-gesture.
            LaunchedEffect(style,styleRevision,gesturing) {perspective.styleReady(style,gesturing)}
            MapLibreCameraUpdates(sdk.map,GeoPoint(target.latitude,target.longitude),zoom,true,target.request,
                MapContentInset(),presentation,requestedTilt=perspective.tilt,commands=commands,gesturing=gesturing,
                perspectiveRevision=perspective.revision,styleGeneration=styleRevision,
                onTargetReached={perspective.idle(it)},onInterrupted={perspective.interrupted(it)})
        }
        compose.waitForIdle()
        compose.runOnIdle {target.recenter(paris,13.0)}
        compose.waitForIdle()
        compose.runOnIdle {assertNotNull(sdk.pending)}
    }
    private fun beginGesture() {
        // Vrai chemin SDK : MapGestureDetector (cancelTransitions, OnMoveListener, puis dispatcher GESTURE).
        sdk.userPan()
        // Le CameraChangeDispatcher réel livre ses écouteurs via le looper principal.
        shadowOf(Looper.getMainLooper()).idle()
        sdk.manualViewport(CameraPosition.Builder(sdk.actual).target(LatLng(explored.lat,explored.lon)).tilt(22.0).build())
    }
    private fun receiveStyle() {
        perspective.holdForStyle(gesturing)
        style=Any();styleRevision++
    }
    private fun assertManualViewport() {
        assertEquals(1,acceptedManual)
        assertEquals(explored.lat,target.latitude,0.0);assertEquals(explored.lon,target.longitude,0.0)
        assertEquals(explored.lat,sdk.actual.target!!.latitude,0.0)
        assertEquals(explored.lon,sdk.actual.target!!.longitude,0.0)
        assertEquals(22.0,sdk.actual.tilt,0.0);assertEquals(37.0,sdk.actual.bearing,0.0)
        assertEquals(13.0,sdk.actual.zoom,0.0)
        assertEquals(22.0,perspective.tilt,0.0);assertNull(sdk.pending)
    }

    /** BUG produit B3 (HELPER-OUTDOOR.md) : après un geste manuel qui publie un nouveau centre,
     *  une commande vers la recherche précédente (Paris, angle d'avant le geste) est réémise et
     *  finit par l'emporter sur le viewport manuel ; assertions maintenues, produit non corrigé. */
    @Test fun cachedStyleDuringSearchGestureDoesNotResurrectTheSearchOrOldGpsTarget() {
        open()
        compose.runOnIdle {beginGesture();receiveStyle()}
        compose.waitForIdle()
        compose.runOnIdle {sdk.dispatchCameraIdle();shadowOf(Looper.getMainLooper()).idle()}
        compose.waitForIdle()
        compose.runOnIdle {assertManualViewport()}
        // A later style-only return still has no authority to restore the earlier geography.
        compose.runOnIdle {receiveStyle()}
        compose.waitForIdle()
        compose.runOnIdle {assertManualViewport()}
    }

    /** Même racine B3 : la commande émise pendant le geste porte l'angle d'avant le geste. */
    @Test fun lateCompletionOfStyleRequestedBeforeGestureAdmitsTheActualManualIdleFirst() {
        open()
        compose.runOnIdle {perspective.holdForStyle(false);beginGesture();style=Any();styleRevision++}
        compose.waitForIdle()
        compose.runOnIdle {sdk.dispatchCameraIdle();shadowOf(Looper.getMainLooper()).idle()}
        compose.waitForIdle()
        compose.runOnIdle {assertManualViewport()}
    }

    /** Même racine B3 : l'ease vers le lieu récent part avec l'angle d'avant le geste. */
    @Test fun newerExplicitPlaceDuringGestureKeepsItsDestinationAndTheManualAngle() {
        open()
        compose.runOnIdle {beginGesture();receiveStyle();target.recenter(reims,13.0)}
        compose.waitForIdle()
        compose.runOnIdle {sdk.dispatchCameraIdle();shadowOf(Looper.getMainLooper()).idle()}
        compose.waitForIdle()
        compose.runOnIdle {
            assertEquals("Earlier manual idle cannot acknowledge a newer place",0,acceptedManual)
            assertEquals(reims.lat,target.latitude,0.0);assertEquals(reims.lon,target.longitude,0.0)
            sdk.finishAnimation()
            assertEquals(reims.lat,sdk.actual.target!!.latitude,0.0)
            assertEquals(reims.lon,sdk.actual.target!!.longitude,0.0)
            assertEquals(22.0,sdk.actual.tilt,0.0);assertEquals(37.0,sdk.actual.bearing,0.0)
        }
    }
}
