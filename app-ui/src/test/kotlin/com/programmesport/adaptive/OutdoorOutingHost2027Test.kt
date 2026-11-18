package com.programmesport.adaptive

import androidx.compose.material3.*
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Real planner/outing host. MapLibre is explicitly unavailable in Robolectric: Canvas proof only. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], qualifiers="fr-rFR-w411dp-h891dp", application=TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OutdoorOutingHost2027Test {
    @get:Rule val compose = createComposeRule()

    @Test fun routeOutingAndStopKeepOneCameraAndStopLocationExplicitly() {
        val vm = AppModel(ApplicationProvider.getApplicationContext())
        val snapshot = runBlocking { vm.repo.reset(); Snapshot(vm.repo.current(), true) }
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        val controller = RouteController(scope, RouteService { error("network forbidden") })
        val a = GeoPoint(45.0, 6.0, 1000.0)
        val route = RunningRoute("outing-host-fixture", "SYNTHETIC sortie", a,
            listOf(a, a.copy(lat=45.01, elevation=1020.0)), 1110.0, null, null,
            mode=RunMode.TRAIL, computedAt=1, closed=false, imported=true)
        controller.showSaved(route)
        var back: androidx.activity.OnBackPressedDispatcher? = null
        val opened=System.nanoTime()
        try {
            compose.setContent {
                back=androidx.activity.compose.LocalOnBackPressedDispatcherOwner.current!!.onBackPressedDispatcher
                MaterialTheme { Surface { RoutePlannerScreen(vm, snapshot, null, "Retour", {}, controller) } }
            }
            val map = compose.onNodeWithTag("map-gestures")
            println("CONVERGENCE_ROBOLECTRIC planner_open_ms="+(System.nanoTime()-opened)/1_000_000)
            openOutdoorPlannerForTest(compose)
            // Zoom buttons removed (pinch only): the camera identity below is what this host test checks.
            val before = map.fetchSemanticsNode()
            fun zoom(): String = compose.onNodeWithTag("map-gestures").fetchSemanticsNode().config[SemanticsProperties.StateDescription].substringBefore(" ·")
            val initial = zoom()
            compose.onNodeWithTag("recording-start").performScrollTo().assertIsDisplayed().performClick()
            compose.onNodeWithTag("outing-start-follow").performScrollTo().performClick()
            compose.onNodeWithTag("outing").assertExists()
            assertEquals(before.id, compose.onNodeWithTag("map-gestures").fetchSemanticsNode().id)
            assertEquals(initial, zoom())
            val transition=System.nanoTime()
            compose.onNodeWithTag("outing-route").performScrollTo().performClick()
            compose.onNodeWithTag("outing").assertDoesNotExist()
            compose.onNodeWithTag("outdoor-primary").performScrollTo().assertIsDisplayed().assertTextContains("Revenir à la sortie")  // « Revenir à la sortie » is the map host primary action
            assertEquals(initial, zoom())
            compose.onNodeWithTag("outdoor-primary").performClick()
            compose.runOnIdle { back!!.onBackPressed() }
            compose.onNodeWithTag("outing").assertDoesNotExist()
            compose.onNodeWithTag("outdoor-primary").performScrollTo().assertIsDisplayed().assertTextContains("Revenir à la sortie")  // « Revenir à la sortie » is the map host primary action
            compose.onNodeWithTag("outdoor-primary").performClick()
            compose.onNodeWithTag("outing-stop").performScrollTo().performClick()
            println("CONVERGENCE_ROBOLECTRIC outing_route_back_stop_ms="+(System.nanoTime()-transition)/1_000_000)
            compose.onNodeWithTag("outing").assertDoesNotExist()
            // Après la fin, l'hôte revient à la carte ; le bouton Commencer vit dans le panneau
            // d'itinéraire avancé : l'utilisateur le rouvre par le même chemin qu'à l'ouverture.
            openOutdoorPlannerForTest(compose)
            compose.onNodeWithTag("recording-start").performScrollTo().assertIsDisplayed().assertTextContains("Commencer")
            compose.onNodeWithTag("map-gestures").assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, initial + " · Localisation inactive"))
            assertEquals(route.id, controller.state.value.selected!!.id)
        } finally { controller.cancel(); scope.cancel() }
    }
}
