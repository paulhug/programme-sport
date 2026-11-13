package com.programmesport.adaptive

import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.ui.test.junit4.*
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import kotlinx.coroutines.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
class RoutePlannerPrivateDraftTest {
    @get:Rule val compose = createComposeRule()

    @Test fun actualPlannerSavesNoPrivateLocationAndRotationRetainsTheMemoryDraft() {
        val vm = AppModel(ApplicationProvider.getApplicationContext())
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        val controller = RouteController(scope, RouteService { error("No provider read expected") })
        val point = GeoPoint(44.123456789, 6.987654321)
        val waypoint = RouteWaypoint("SYNTHETIC_PRIVATE_STOP", "SYNTHETIC_PRIVATE_STOP_LABEL", point)
        val draft = vm.routePlannerPrivateDraft.current
        draft.seed(Settings())
        draft.lat.value = point.lat.toString(); draft.lon.value = point.lon.toString()
        draft.query.value = "SYNTHETIC_PRIVATE_QUERY"
        draft.startLabel.value = "SYNTHETIC_PRIVATE_ADDRESS"
        draft.venueLat.value = "45.234567891"; draft.venueLon.value = "7.876543219"
        draft.venueLabel.value = "SYNTHETIC_PRIVATE_VENUE"
        draft.recentPlacesJson.value = PlaceSearchPresentation.writeRecent(listOf(PlaceResult("SYNTHETIC_PRIVATE_RECENT", point)))
        draft.stopsJson.value = Codec.json.encodeToString(listOf(waypoint))
        draft.undoStopsJson.value = draft.stopsJson.value
        draft.gpsWaypointsJson.value = draft.stopsJson.value
        draft.originFromGps.value = true
        var registry: SaveableStateRegistry? = null
        val restoration = StateRestorationTester(compose)
        try {
            compose.repositoryFixture { vm.repo.reset() }
            restoration.setContent {
                val currentRegistry = LocalSaveableStateRegistry.current
                SideEffect { registry = currentRegistry }
                MaterialTheme { Surface { RoutePlannerScreen(vm, Snapshot(emptyList(), true), null, "Retour", {}, controller) } }
            }
            compose.runOnIdle {
                val saved = requireNotNull(registry).performSave().toString()
                for (marker in listOf("SYNTHETIC_PRIVATE", "44.123456789", "6.987654321", "45.234567891", "7.876543219"))
                    assertFalse("A private planner field reached saved instance state", saved.contains(marker))
            }
            restoration.emulateSavedInstanceStateRestore()
            compose.runOnIdle {
                assertSame(draft, vm.routePlannerPrivateDraft.current)
                assertEquals(point.lat.toString(), draft.lat.value)
                assertEquals(Codec.json.encodeToString(listOf(waypoint)), draft.stopsJson.value)
                assertEquals(draft.stopsJson.value, draft.undoStopsJson.value)
                assertTrue(draft.originFromGps.value)
            }
        } finally { controller.cancel(); scope.cancel() }
    }

    @Test fun newProcessAndDataResetDiscardCoordinatesUndoAndGpsProvenance() {
        val retained = RoutePlannerPrivateDraft()
        val original = retained.current
        original.seed(Settings(departure = GeoPoint(44.123456789, 6.987654321)))
        original.query.value = "SYNTHETIC_PRIVATE_QUERY"
        original.undoStopsJson.value = "SYNTHETIC_PRIVATE_UNDO"
        original.gpsWaypointsJson.value = "SYNTHETIC_PRIVATE_GPS"
        original.originFromGps.value = true
        retained.clear()
        assertNotSame(original, retained.current)
        // A still-mounted screen may briefly receive the pre-reset snapshot.
        retained.current.seed(Settings(departure = GeoPoint(44.123456789, 6.987654321)))
        for (fresh in listOf(retained.current, RoutePlannerPrivateDraft().current)) {
            assertEquals("", fresh.lat.value); assertEquals("", fresh.lon.value)
            assertEquals("", fresh.query.value); assertNull(fresh.undoStopsJson.value)
            assertEquals("[]", fresh.gpsWaypointsJson.value); assertFalse(fresh.originFromGps.value)
            assertNull(fresh.openedSavedRoute.value)
        }
    }
}
