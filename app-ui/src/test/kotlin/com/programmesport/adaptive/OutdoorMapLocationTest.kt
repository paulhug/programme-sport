package com.programmesport.adaptive

import android.graphics.Bitmap
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.*
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*
import java.io.File
import android.Manifest
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import org.robolectric.Shadows.shadowOf

/** Synthetic local Canvas fallback checks. These do not exercise the MapLibre GPU on Galaxy. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34,36],qualifiers="fr-rFR-w411dp-h891dp",application=TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OutdoorMapLocationTest {
    @get:Rule val compose=createComposeRule()
    private val point=GeoPoint(44.61,6.79)
    private fun fix(point:GeoPoint=this.point,accuracy:Double?=12.0)=OutdoorLocationFix(point,accuracy,1_000_000_000L)
    private fun cameraMode()=compose.onNodeWithTag("map-gestures").fetchSemanticsNode()
        .config[SemanticsProperties.StateDescription]

    @Test fun plannerKeepsTheBackgroundEnabledAcrossGpsActivationWithoutSavingThePosition() {
        val application=ApplicationProvider.getApplicationContext<TestSportApplication>()
        shadowOf(application).denyPermissions(Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION)
        val vm=AppModel(application)
        val snapshot=runBlocking {
            vm.repo.reset()
            vm.repo.put("settings","preferences",Codec.json.encodeToString(Settings(departure=point,departureLabel="SYNTHETIC départ")))
            Snapshot(vm.repo.current(),true)
        }
        compose.setContent {MaterialTheme {RoutePlannerScreen(vm,snapshot,null,"Retour",{})}}
        compose.onNodeWithTag("outdoor-live-network-paused").assertDoesNotExist()
        compose.onNodeWithTag("outdoor-layers-button").performClick()
        compose.onNodeWithTag("outdoor-location-activate").performScrollTo().performClick()
        assertTrue(MapBackgroundPreference(application.getSharedPreferences(MapBackgroundPreference.FILE,android.content.Context.MODE_PRIVATE)).value)
        compose.onNodeWithTag("outdoor-location-stop").performScrollTo().performClick()
        compose.onNodeWithTag("outdoor-location-detail").performScrollTo().performClick()
        compose.onNodeWithText("Localisation inactive").assertExists()
        assertTrue(MapBackgroundPreference(application.getSharedPreferences(MapBackgroundPreference.FILE,android.content.Context.MODE_PRIVATE)).value)
        compose.onNodeWithText("Autoriser les fonds IGN / OSM autour de ma position").assertDoesNotExist()
        assertTrue(runBlocking {vm.repo.current()}.none {it.kind in setOf("route","activity","session")})
    }

    @Test fun dragFreesTheCameraAndNewFixesDoNotSilentlyReenableFollowing() {
        var location by mutableStateOf(OutdoorLocationState(OutdoorLocationStatus.ACTIVE,OutdoorLocationPermission.PRECISE,fix()))
        compose.setContent {MaterialTheme {Page("SYNTHETIC Outdoor") {
            NativeRouteMap(point,null,null,false,location=location,locationEnabled=true)
        }}}
        compose.onNodeWithTag("map-gestures").performScrollTo()
        assertTrue(cameraMode().contains("Caméra en suivi"))
        compose.onNodeWithTag("map-gestures").performTouchInput { swipeLeft() }
        assertTrue(cameraMode().contains("Carte libre"))
        compose.runOnIdle {location=location.copy(fix=fix(GeoPoint(point.lat+.0002,point.lon+.0002)))}
        assertTrue(cameraMode().contains("Carte libre"))
        compose.onNodeWithTag("outdoor-recenter").performScrollTo().performClick()
        assertTrue(cameraMode().contains("Carte libre")) // a one-shot centre is not permanent camera following
        compose.onNodeWithTag("outdoor-camera-follow").performScrollTo().performClick()
        assertTrue(cameraMode().contains("Caméra en suivi"))
        compose.runOnIdle {location=location.copy(status=OutdoorLocationStatus.STALE,fix=null)}
        compose.onNodeWithTag("outdoor-recenter").assertIsNotEnabled()
        assertTrue(cameraMode().contains("Position indisponible"))
    }

    @Test fun onlinePreferenceIsIndependentFromGpsAndExternalCentreRequiresAnExplicitAction() {
        assertFalse(outdoorOnlineAllowed(true,true,false))
        assertTrue(outdoorOnlineAllowed(true,true,true))
        assertTrue(outdoorOnlineAllowed(true,false,false))
        assertFalse(outdoorOnlineAllowed(false,true,true))
        var enabled by mutableStateOf(true)
        compose.setContent {MaterialTheme {Page("SYNTHETIC privé") {
            NativeRouteMap(point,null,null,false,location=OutdoorLocationState(OutdoorLocationStatus.ACTIVE,
                OutdoorLocationPermission.APPROXIMATE,fix(accuracy=2000.0)),locationEnabled=enabled,privateViewport=true)
        }}}
        compose.onNodeWithTag("map-about").performScrollTo().performClick()
        compose.onNodeWithTag("open-topo25").performScrollTo().performClick()
        compose.onNodeWithText("Ouvrir la zone chez IGN ?").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Rester sur l’appareil").performClick()
        compose.onNodeWithText("Ouvrir la zone chez IGN ?").assertDoesNotExist()
        compose.runOnIdle {enabled=false}
        // The retained viewport is still private after acquisition has stopped.
        compose.onNodeWithTag("open-topo25").performScrollTo().performClick()
        compose.onNodeWithText("Ouvrir la zone chez IGN ?").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Rester sur l’appareil").performClick()
    }

    @Test fun accuracyUsesRealMetresAndLocalStyleRetainsOnlyInlineLiveSources() {
        val geometry=Codec.json.parseToJsonElement(mapLocationAccuracyJson(fix())).jsonObject
            .getValue("features").jsonArray.single().jsonObject.getValue("geometry").jsonObject
        assertEquals("Polygon",geometry.getValue("type").jsonPrimitive.content)
        val ring=geometry.getValue("coordinates").jsonArray.single().jsonArray
        assertEquals(65,ring.size)
        ring.forEach { at ->
            val coordinate=at.jsonArray
            assertEquals(12.0,RouteMath.distance(point,GeoPoint(coordinate[1].jsonPrimitive.double,
                coordinate[0].jsonPrimitive.double)),.02)
        }
        assertTrue(Codec.json.parseToJsonElement(mapLocationAccuracyJson(fix(accuracy=null))).jsonObject
            .getValue("features").jsonArray.isEmpty())
        val style=Codec.json.parseToJsonElement(routeMapStyle(MapLayer.entries, null, emptyList(),point,null,
            emptyList(),null,true)).jsonObject
        assertFalse(style.toString().contains("https://"))
        listOf("live-position","live-accuracy").forEach { name ->
            val source=style.getValue("sources").jsonObject.getValue(name).jsonObject
            assertEquals("geojson",source.getValue("type").jsonPrimitive.content)
            assertTrue(source.getValue("data") is JsonObject)
        }
        compose.setContent {MaterialTheme {Page("SYNTHETIC précision") {
            NativeRouteMap(point,null,null,false,location=OutdoorLocationState(OutdoorLocationStatus.ACTIVE,
                OutdoorLocationPermission.PRECISE,fix()),locationEnabled=true)
        }}}
        val node=compose.onNodeWithTag("route-map").performScrollTo()
        val output=File("build/reports/v2-outdoor/SYNTHETIC-local-map-api${org.robolectric.RuntimeEnvironment.getApiLevel()}.png")
        output.parentFile.mkdirs()
        output.outputStream().use {node.captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG,100,it)}
    }
}
