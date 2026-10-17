package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import kotlinx.coroutines.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Actual Android planner host; native MapLibre/GPS are not claimed by the Robolectric Canvas fallback. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w411dp-h1200dp",application=TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OutdoorUse49JourneyTest {
    @get:Rule val compose=createComposeRule()
    @Test fun g49ReadingsAndBikeTimeAssumptionsAreVisibleInTheExistingPlanner() {
        val vm=AppModel(ApplicationProvider.getApplicationContext())
        val snapshot=runBlocking {vm.repo.reset();Snapshot(vm.repo.current(),true)}
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate)
        val controller=RouteController(scope,RouteService {error("network forbidden")})
        val a=GeoPoint(45.0,6.0)
        val route=RunningRoute("g49-ui","Tracé synthétique",a,listOf(a,a.copy(lat=45.001)),111.0,null,null,mode=RunMode.EASY,computedAt=1,imported=true)
        controller.showSaved(route)
        try {
            compose.setContent {MaterialTheme {RoutePlannerScreen(vm,snapshot,null,"Retour",{},controller)}}
            openOutdoorPlannerForTest(compose)
            compose.onNodeWithTag("travel-BIKE").performScrollTo().performClick()
            compose.onNodeWithTag("outdoor-g49-mode-reading").performScrollTo().assertTextContains("distance / vitesse",substring=true)
        } finally {controller.cancel();scope.cancel()}
    }
}
