package com.programmesport.adaptive

import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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

/** Actual planner host with Canvas fallback. Native/GPU is a separate gate. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], qualifiers="fr-rFR-w411dp-h891dp", application=TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OutdoorMapFirstHostTest {
    @get:Rule val compose = createComposeRule()
    @Test fun arrivalMountsTheFullMapAndOpensPlanningOnlyOnDemand() {
        val vm=AppModel(ApplicationProvider.getApplicationContext())
        val snapshot=runBlocking {vm.repo.reset();Snapshot(vm.repo.current(),true)}
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate)
        val controller=RouteController(scope,RouteService {error("network forbidden")})
        try {
            compose.setContent {MaterialTheme {Surface {RoutePlannerScreen(vm,snapshot,null,"Entraînement",{},controller)}}}
            compose.onNodeWithTag("route-map").assertExists()
            compose.onNodeWithTag("map-expand").assertDoesNotExist()
            compose.onNodeWithTag("map-fit-route").assertDoesNotExist()
            compose.onNodeWithTag("outdoor-sheet").assertDoesNotExist()
            val map=compose.onNodeWithTag("route-map").fetchSemanticsNode().boundsInRoot
            val screen=compose.onNodeWithTag("outdoor-map-screen").fetchSemanticsNode().boundsInRoot
            assertEquals(screen.width,map.width,1f);assertEquals(screen.height,map.height,1f)
            val capture=java.io.File("build/screenshots/convergence-arrival.png")
            capture.parentFile!!.mkdirs()
            capture.outputStream().use {compose.onRoot().captureToImage().asAndroidBitmap().compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)}
            compose.onNodeWithTag("outdoor-primary").performClick()
            compose.onNodeWithTag("outdoor-sheet").assertExists()
            // The simple itinerary shows two fields; the map-placed departure lives in « Circuit ou aller-retour ».
            if (compose.onAllNodesWithTag("retained-departure").fetchSemanticsNodes().isEmpty()) {
                compose.onNodeWithContentDescription("Plus d’options d’itinéraire").performClick()
                compose.onNodeWithText("Circuit ou aller-retour").performClick()
            }
            compose.onNodeWithTag("retained-departure").performScrollTo().assertTextContains("Aucun départ retenu")
            compose.onNodeWithText("Placer le départ").performScrollTo().performClick()
            compose.onNodeWithTag("outdoor-sheet").assertDoesNotExist()
            compose.onNodeWithTag("map-gestures").performTouchInput {click(center)}
            compose.onNodeWithText("Choisir ce point ?").assertExists()
            compose.onNodeWithTag("outdoor-sheet").assertDoesNotExist()
            assertTrue(controller.state.value.routes.isEmpty())
            compose.onNodeWithText("Confirmer").performClick()
            compose.onNodeWithText("Choisir ce point ?").assertDoesNotExist()
            compose.onNodeWithTag("retained-departure").performScrollTo().assertTextContains("Départ retenu",substring=true)
            assertTrue(controller.state.value.routes.isEmpty())
        } finally {controller.cancel();scope.cancel()}
    }
}
