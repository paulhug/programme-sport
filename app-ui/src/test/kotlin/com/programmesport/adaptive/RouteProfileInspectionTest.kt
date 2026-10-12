package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.foundation.rememberScrollState
import org.junit.Assert.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.*
import com.programmesport.experience.outdoor.*
import androidx.compose.runtime.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w360dp-h640dp",application=TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class RouteProfileInspectionTest {
    @get:Rule val compose=createComposeRule()
    @Test fun profileSelectsARealPointAndAccessibleControlsReachTheEndpoints() {
        val points=listOf(GeoPoint(46.0,2.0,100.0),GeoPoint(46.001,2.0,125.5),GeoPoint(46.002,2.0,110.0))
        val route=RunningRoute("profile-fixture","SYNTHETIC",points.first(),points,
            points.zipWithNext().sumOf { (a,b)->RouteMath.distance(a,b) },null,null,mode=RunMode.TRAIL,computedAt=1)
        var picked:ProfileSample?=null
        compose.setContent { MaterialTheme { Page("SYNTHETIC parcours","Points du profil") {
            var cursor by remember { mutableStateOf<ProfileSample?>(null) }
            OutdoorRoute2027(OutdoorScenes.route(OutdoorInputs(route)),cursor,{cursor=it;picked=it},{},{},null,null)
        } } }
        compose.onNodeWithTag("outdoor-profile").performScrollTo().performTouchInput { click(Offset(width/2f,height/2f)) }
        assertEquals(125.5,picked!!.elevationM,0.0)
        assertEquals(points[1],picked!!.point)
        compose.onNodeWithTag("outdoor-profile-next").performScrollTo().performClick()
        assertEquals(points.last(),picked!!.point)
        compose.onNodeWithTag("outdoor-profile-next").assertIsNotEnabled()
        compose.onNodeWithTag("outdoor-profile-previous").performClick()
        compose.onNodeWithTag("outdoor-profile-previous").performClick()
        assertEquals(points.first(),picked!!.point)
        compose.onNodeWithTag("outdoor-profile-previous").assertIsNotEnabled()
    }
    @Test fun offlineExplanationsSeparateTraceMapPositionAndRouting() {
        compose.setContent { MaterialTheme { Page("SYNTHETIC hors ligne","Disponibilité") { RouteOfflineCapabilities() } } }
        compose.onNodeWithText("Que reste-t-il disponible sans réseau ?").performClick()
        listOf("Trace enregistrée / GPX", "Fond cartographique", "Position GPS et guidage", "Calcul ou recalcul", "Altitude :").forEach {
            compose.onNodeWithText(it,substring=true).performScrollTo().assertIsDisplayed()
        }
    }
    @Test fun verticalDragOnElevationLeavesSelectionAloneAndScrollsOnlyByTheFingerDistance() {
        lateinit var scroll:androidx.compose.foundation.ScrollState
        var inspections=0
        val points=listOf(GeoPoint(46.0,2.0,100.0),GeoPoint(46.001,2.0,125.5),GeoPoint(46.002,2.0,110.0))
        compose.setContent { MaterialTheme { scroll=rememberScrollState();Page("SYNTHETIC",scrollState=scroll) {
            val route=RunningRoute("drag-fixture","SYNTHETIC",points.first(),points,222.0,null,null,mode=RunMode.TRAIL,computedAt=1)
            RouteProfile2027(OutdoorScenes.profile(route)!!,null) { inspections++ };repeat(60) { Text("Ligne synthétique $it") }
        } } }
        val chart=compose.onNodeWithTag("outdoor-profile")
        chart.performTouchInput { down(center);moveBy(Offset(0f,-60f),delayMillis=100);advanceEventTime(300);up() }
        compose.runOnIdle { assertEquals(0,inspections);assertTrue(scroll.value in 1..80) }
        chart.performTouchInput { swipeLeft(durationMillis=800) }
        compose.runOnIdle { assertTrue(inspections>0) }
    }
}
