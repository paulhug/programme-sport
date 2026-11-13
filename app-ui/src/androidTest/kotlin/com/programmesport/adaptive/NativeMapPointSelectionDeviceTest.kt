package com.programmesport.adaptive

import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.programmesport.*
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith

/** Real MapLibre projection/long press; disposable native fixture only. No GPS or network. */
@RunWith(AndroidJUnit4::class)
class NativeMapPointSelectionDeviceTest {
    @get:Rule(order = 0) val fixture = object : ExternalResource() {
        override fun before() {
            check(InstrumentationRegistry.getArguments().getString("nativePlatformFixture") == "true")
            val app = InstrumentationRegistry.getInstrumentation().targetContext
            if (app.packageName == D20FixturePolicy.APP) requireNativeD20Fixture()
            else {
            check(app.packageName == "com.programmesport.adaptive.debug")
            val marker = File(app.noBackupFilesDir, "native-durability-disposable")
            check((marker.isFile && marker.readText() == "fixture-only") || !app.getDatabasePath(EncryptedDatabase.NAME).exists()) {
                "EXISTING_USER_DATABASE_REFUSED"
            }
            marker.writeText("fixture-only")
            }
        }
    }
    @get:Rule(order = 1) val compose = createAndroidComposeRule<MainActivity>()

    @Test fun longPressDragCancelAndConfirmEditOnlyTheStableWaypoint() = exerciseSelection(false)
    @Test fun aMarkerCanBeMovedDirectlyWithItsStableIdAndAPrivatePreview() = exerciseSelection(true)

    private fun exerciseSelection(directMarker: Boolean) {
        val origin = GeoPoint(45.0, 6.0)
        val initial = listOf(RouteWaypoint("SYNTHETIC-arrival", "Arrivée", origin.copy(lat = 45.005)))
        val current = AtomicReference(initial)
        val change = AtomicReference<RouteWaypointChange?>(null)
        val cameraReady = AtomicBoolean(false)
        val route = RunningRoute("SYNTHETIC-map-edit", "Parcours synthétique", origin,
            listOf(origin, initial.single().point), RouteMath.distance(origin, initial.single().point), null, null,
            mode = RunMode.EASY, computedAt = 1, shape = RouteShape.POINT_TO_POINT, waypoints = initial)
        var recomposition by mutableIntStateOf(0)
        var commands = 0
        val pick: (GeoPoint) -> Unit = { point ->
            val edit = RouteWaypointEdits.replace(current.get(), initial.single().id, initial.single().label, point)
            commands++; change.set(edit); current.set(edit.after)
        }
        val desiredCenter = if (directMarker) initial.single().point else origin
        compose.runOnIdle { assertTrue("MapLibre must initialise on the native device", nativeMapSupported(compose.activity)) }
        compose.activityRule.scenario.onActivity { activity -> activity.setContent { MaterialTheme {
            val currentEpoch = recomposition
            MapLibreRouteRenderer(desiredCenter, 16.0, emptyList(), false, route, emptyList(), false,
                origin, null, false, null, null, null,
                onCamera = { at, _ -> if (RouteMath.distance(at, desiredCenter) < 1) cameraReady.set(true) }, onViewport = {},
                pickTarget = initial.single().id, onPick = if (directMarker) null else { point -> currentEpoch.let { pick(point) } },
                editableWaypoints = if (directMarker) initial else emptyList(),
                onMoveWaypoint = if (!directMarker) null else { id, point ->
                    assertEquals(initial.single().id, id); currentEpoch.let { pick(point) }
                },
                onInspect = {}, modifier = Modifier.fillMaxSize())
        } } }
        compose.waitUntil(30_000) { cameraReady.get() }
        fun select() {
            val map = compose.onNodeWithTag("map-gestures")
            map.performTouchInput { down(center) }
            // MapLibre's real Android long-press timer, not a simulated GPS clock.
            Thread.sleep(android.view.ViewConfiguration.getLongPressTimeout().toLong() + 150)
            compose.runOnIdle { recomposition++ }
            map.performTouchInput { moveBy(Offset(60f, 35f), delayMillis = 200); up() }
            compose.waitUntil(10_000) { compose.onAllNodesWithText("Confirmer").fetchSemanticsNodes().isNotEmpty() }
            assertEquals(initial, current.get())
            assertEquals(initial, route.waypoints)
        }
        select()
        compose.onNodeWithText("Annuler").performClick()
        assertEquals(initial, current.get()); assertNull(change.get())
        select()
        compose.onNodeWithText("Confirmer").performClick()
        compose.waitUntil(10_000) { change.get() != null }
        assertEquals(1, commands)
        assertEquals(initial.single().id, current.get().single().id)
        assertTrue(current.get().single().point.valid())
        assertNotEquals(initial.single().point, current.get().single().point)
        assertEquals(initial, change.get()!!.undo(current.get()))
        assertEquals(listOf(origin, initial.single().point), route.points)
    }
}
