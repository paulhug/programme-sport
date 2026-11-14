package com.programmesport.adaptive

import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Actual planner/controller and Canvas host across composition recreation. No native/GPU claim. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w411dp-h891dp",application=TestSportApplication::class)
class RoutePlannerMapContinuityJourneyTest {
    @get:Rule val compose=createComposeRule()
    @Test fun searchedAddressClosedCardExactMarkerZoomAndSelectedRouteSurviveRotationThenBecomeARealArrival() {
        val vm=AppModel(ApplicationProvider.getApplicationContext())
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate)
        val fixture="""{"status":"OK","results":[{"x":2.3522,"y":48.8566,"fulltext":"SYNTHETIC PRIVATE ADDRESS","city":"Paris","type":"housenumber","kind":"adresse"}]}"""
        var searches=0
        val controller=RouteController(scope,RouteService {url ->
            if("geocodage" in url) {searches++;fixture}
            else throw java.io.IOException("SYNTHETIC route provider unavailable; keep the confirmed form")
        })
        val origin=GeoPoint(48.85,2.35)
        val route=RunningRoute("retained-route","Synthetic retained route",origin,listOf(origin,GeoPoint(48.851,2.351)),
            150.0,null,null,mode=RunMode.EASY,computedAt=1_800_000_000_000,imported=true)
        val restoration=StateRestorationTester(compose)
        var registry:SaveableStateRegistry?=null
        try {
            compose.repositoryFixture {vm.repo.reset()}
            compose.runOnIdle {
                vm.routePlannerPrivateDraft.current.seed(Settings(departure=origin))
                controller.showImported(listOf(route))
            }
            restoration.setContent {
                val current=LocalSaveableStateRegistry.current
                SideEffect {registry=current}
                MaterialTheme {Surface {RoutePlannerScreen(vm,Snapshot(emptyList(),true),null,"Retour",{},controller)}}
            }
            compose.onNodeWithTag("outdoor-search").performClick()
            compose.onNodeWithTag("outdoor-search-field").performTextInput("SYNTHETIC PRIVATE")
            val hit=exactPlaceFixtureTag(fixture)
            compose.waitUntil(5000) {compose.onAllNodesWithTag(hit).fetchSemanticsNodes().isNotEmpty()}
            compose.onNodeWithTag(hit).performClick()
            compose.onNodeWithTag("outdoor-search-place").performScrollTo().assertIsDisplayed()
            val memory=vm.routePlannerPrivateDraft.current.map
            compose.waitUntil(5000) {memory.pendingCenter==null && memory.restoredCamera(null)!=null}
            val actualPlace=memory.place.value!!
            val exactPose=memory.restoredCamera(null)!!
            assertEquals(actualPlace.point,exactPose.center)
            assertEquals(16.5,exactPose.zoom,0.0)
            val oldRouteClick=compose.onNodeWithTag("outdoor-search-place-route").fetchSemanticsNode()
                .config[androidx.compose.ui.semantics.SemanticsActions.OnClick].action!!
            compose.onNodeWithTag("outdoor-search-place-dismiss").performClick()
            compose.runOnIdle {
                oldRouteClick.invoke() // a queued click from the now closed card is no longer an intent
                assertEquals("[]",vm.routePlannerPrivateDraft.current.stopsJson.value)
                assertEquals(route,controller.state.value.selected)
            }
            compose.onNodeWithTag("outdoor-search-place").assertDoesNotExist()
            compose.onNodeWithTag("outdoor-search-marker").performScrollTo().assertIsDisplayed()
            compose.runOnIdle {
                val saved=registry!!.performSave().toString()
                assertFalse(saved.contains("SYNTHETIC PRIVATE"))
                assertFalse(saved.contains("48.8566"));assertFalse(saved.contains("2.3522"))
            }
            restoration.emulateSavedInstanceStateRestore()
            compose.onNodeWithTag("outdoor-search-place").assertDoesNotExist()
            compose.onNodeWithTag("outdoor-sheet").assertDoesNotExist()
            compose.onNodeWithTag("outdoor-search-marker").performScrollTo().assertIsDisplayed().performClick()
            compose.onNodeWithTag("outdoor-search-place").performScrollTo().assertIsDisplayed()
            compose.runOnIdle {
                assertSame(actualPlace,memory.place.value)
                assertEquals(exactPose,memory.restoredCamera(null))
                assertEquals(route,controller.state.value.selected)
                assertEquals(1,searches)
            }
            compose.onNodeWithTag("outdoor-search-place-route").performClick()
            compose.waitForIdle()
            compose.runOnIdle {
                val fields=vm.routePlannerPrivateDraft.current
                val stops=Codec.json.decodeFromString<List<RouteWaypoint>>(fields.stopsJson.value)
                assertEquals(actualPlace.point,stops.single().point)
                assertEquals(actualPlace.label,stops.single().label)
                assertEquals(origin.lat.toString(),fields.lat.value)
                assertNull(memory.place.value)
                assertNull(memory.pendingCenter)
                assertFalse(fields.originFromGps.value)
            }
            compose.onNodeWithTag("outdoor-sheet").assertExists()
        } finally {controller.cancel();scope.cancel()}
    }
    @Test fun systemBackClosesTheRealSearchAndRetiresItsNonCancellableLateReplyAndRetry() {
        val vm=AppModel(ApplicationProvider.getApplicationContext())
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate)
        val entered=CompletableDeferred<Unit>();val release=CompletableDeferred<Unit>();val returned=CompletableDeferred<Unit>()
        var calls=0
        val controller=RouteController(scope,RouteService {
            calls++;entered.complete(Unit)
            withContext(NonCancellable) {
                release.await();returned.complete(Unit)
                """{"status":"OK","results":[{"x":2.3522,"y":48.8566,"fulltext":"SYNTHETIC LATE ADDRESS","city":"Paris","type":"housenumber","kind":"adresse"}]}"""
            }
        })
        lateinit var back:androidx.activity.OnBackPressedDispatcher
        try {
            compose.repositoryFixture {vm.repo.reset()}
            compose.setContent {
                back=androidx.activity.compose.LocalOnBackPressedDispatcherOwner.current!!.onBackPressedDispatcher
                MaterialTheme {Surface {RoutePlannerScreen(vm,Snapshot(emptyList(),true),null,"Retour",{},controller)}}
            }
            compose.onNodeWithTag("outdoor-search").performClick()
            compose.onNodeWithTag("outdoor-search-field").performTextInput("SYNTHETIC LATE")
            compose.waitUntil(5000) {entered.isCompleted}
            compose.runOnIdle {back.onBackPressed()}
            compose.onNodeWithTag("outdoor-search-field").assertDoesNotExist()
            release.complete(Unit)
            compose.waitUntil(5000) {returned.isCompleted}
            compose.waitForIdle()
            compose.runOnIdle {
                assertTrue(controller.state.value.places.isEmpty())
                controller.retry()
            }
            compose.waitForIdle()
            compose.runOnIdle {assertEquals(1,calls)}
            compose.onNodeWithTag("outdoor-search-marker").assertDoesNotExist()
            compose.onNodeWithTag("outdoor-search-place").assertDoesNotExist()
        } finally {release.complete(Unit);controller.cancel();scope.cancel()}
    }

}
