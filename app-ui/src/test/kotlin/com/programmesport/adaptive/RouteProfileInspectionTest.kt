package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.foundation.rememberScrollState
import org.junit.Assert.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.GeoPoint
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
        compose.setContent { MaterialTheme { Page("SYNTHETIC parcours","Points du profil") { ElevationChart(points) } } }
        compose.onNodeWithTag("route-elevation-inspect").performScrollTo().performTouchInput { click(Offset(width/2f,height/2f)) }
        compose.onNodeWithTag("route-elevation-point").performScrollTo().assertTextContains("Point 2 / 3",substring=true).assertTextContains("125,5 m",substring=true)
        compose.onNodeWithText("Point suivant").performScrollTo().performClick()
        compose.onNodeWithTag("route-elevation-point").assertTextContains("Point 3 / 3",substring=true)
        compose.onNodeWithText("Point suivant").assertIsNotEnabled()
        compose.onNodeWithText("Point précédent").performClick()
        compose.onNodeWithText("Point précédent").performClick()
        compose.onNodeWithTag("route-elevation-point").assertTextContains("Point 1 / 3",substring=true)
        compose.onNodeWithText("Point précédent").assertIsNotEnabled()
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
            ElevationChart(points,onPoint={inspections++});repeat(60) { Text("Ligne synthétique $it") }
        } } }
        val chart=compose.onNodeWithTag("route-elevation-inspect")
        chart.performTouchInput { down(center);moveBy(Offset(0f,-60f),delayMillis=100);advanceEventTime(300);up() }
        compose.runOnIdle { assertEquals(0,inspections);assertTrue(scroll.value in 1..80) }
        chart.performTouchInput { swipeLeft(durationMillis=800) }
        compose.runOnIdle { assertTrue(inspections>0) }
    }
}
