package com.programmesport.adaptive
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w411dp-h891dp",application=TestSportApplication::class)
class RouteWaypointsDragTest {
    @get:Rule val compose=createComposeRule()
    @Test fun repeatedEditingDoesNotRetainPositionsOfThousandsOfRemovedIds() {
        fun rows(round:Int)=List(16) { RouteWaypoint("SYNTHETIC-$round-$it","SYNTHETIC",GeoPoint(44.61,6.81)) }
        var stops by mutableStateOf(rows(0))
        lateinit var centers:MutableMap<String,Float>
        compose.setContent { centers=rememberWaypointCenters(stops) }
        repeat(128) { round->
            compose.runOnIdle { stops.forEachIndexed { i,stop->centers[stop.id]=i.toFloat() };stops=rows(round+1) }
            compose.runOnIdle { assertTrue(centers.keys.all { id->stops.any { it.id==id } });assertTrue(centers.size<=16) }
        }
    }
    @Test fun longPressReordersUnequalHeightRowsUsingTheirActualPositions() {
        var stops by mutableStateOf(listOf(RouteWaypoint("a","Lac Sainte-Anne — Ceillac, Hautes-Alpes, France · point obligatoire",GeoPoint(44.61,6.81)),
            RouteWaypoint("b","Lac Miroir",GeoPoint(44.63,6.79))))
        compose.setContent {MaterialTheme {Page("SYNTHETIC ordre") {RouteWaypointsEditor("CIRCUIT",stops,"Ceillac",{}, {stops=it}, {_,_->})}}}
        compose.onNodeWithContentDescription("Maintenir puis glisser l’étape 1").performScrollTo()
        val first=compose.onNodeWithTag("waypoint-a").fetchSemanticsNode().boundsInRoot.center
        val second=compose.onNodeWithTag("waypoint-b").fetchSemanticsNode().boundsInRoot.center
        compose.onNodeWithContentDescription("Maintenir puis glisser l’étape 1").performTouchInput {
            down(center);advanceEventTime(700)
            moveTo(center+Offset(0f,second.y-first.y),delayMillis=200);up()
        }
        compose.runOnIdle {assertEquals(listOf("b","a"),stops.map {it.id})}
        compose.onNodeWithText("1. Lac Miroir").assertExists()
    }
    @Test fun theSimplePanelReordersStagesByDragWithoutVisibleMoveButtons() {
        var stops by mutableStateOf(listOf(RouteWaypoint("a", "Lac Sainte-Anne — Ceillac, Hautes-Alpes, France · point obligatoire", GeoPoint(44.61, 6.81)),
            RouteWaypoint("b", "Lac Miroir", GeoPoint(44.63, 6.79))))
        compose.setContent { MaterialTheme { Page("SYNTHETIC ordre simple") { SimpleRouteStages(stops, { stops = it }, {}) } } }
        compose.onAllNodesWithText("Monter").assertCountEquals(0)
        compose.onAllNodesWithText("Descendre").assertCountEquals(0)
        compose.onNodeWithContentDescription("Maintenir puis glisser l’étape 1").performScrollTo()
        val first = compose.onNodeWithTag("waypoint-a").fetchSemanticsNode().boundsInRoot.center
        val second = compose.onNodeWithTag("waypoint-b").fetchSemanticsNode().boundsInRoot.center
        compose.onNodeWithContentDescription("Maintenir puis glisser l’étape 1").performTouchInput {
            down(center); advanceEventTime(700)
            moveTo(center + Offset(0f, second.y - first.y), delayMillis = 200); up()
        }
        compose.runOnIdle { assertEquals(listOf("b", "a"), stops.map { it.id }) }
        compose.onNodeWithText("1. Lac Miroir").assertExists()
        compose.onNodeWithContentDescription("Supprimer l’étape 1").performClick()
        compose.runOnIdle { assertEquals(listOf("a"), stops.map { it.id }) }
    }

    @Test fun pointToPointModeMakesTheArrivalActionVisibleWithoutOpeningTheMap() {
        compose.setContent {
            MaterialTheme {
                Page("SYNTHETIC arrivée") {
                    RouteWaypointsEditor("ORDERED",emptyList(),"Guillestre",{}, {}, {_,_->})
                }
            }
        }
        compose.onNodeWithTag("route-shape-ORDERED").performScrollTo().assertIsDisplayed().assertIsSelected()
        compose.onNodeWithText("Ajouter l’arrivée").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Trek multiétapes").assertExists()
    }

}
