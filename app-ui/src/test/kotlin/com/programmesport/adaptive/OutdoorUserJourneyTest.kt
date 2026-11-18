package com.programmesport.adaptive

import android.Manifest
import android.content.Intent
import android.location.Location
import android.location.LocationManager
import android.os.Looper
import android.os.SystemClock
import android.view.ViewGroup
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import java.time.Duration
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Real Activity/host/service/repositories, synthetic route and Android fixes. No GNSS/Galaxy claim. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = RecordingTestApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OutdoorUserJourneyTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private val app get() = ApplicationProvider.getApplicationContext<RecordingTestApplication>()
    private val runtime get() = app.outdoorRecording
    private val manager get() = app.getSystemService(LocationManager::class.java)
    private val gps get() = shadowOf(manager)
    private lateinit var vm: AppModel
    private fun await(tag: String) = compose.awaitOrDump(tag, 20_000) {
        compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    }
    private fun tap(tag: String) {
        await(tag)
        val node = compose.onNodeWithTag(tag)
        if (!node.isDisplayed()) node.performScrollTo()
        node.performClick()
    }
    private fun pump(condition: () -> Boolean) {
        val end = System.nanoTime() + 10_000_000_000L
        while (!condition() && System.nanoTime() < end) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(5)
        }
        assertTrue("Outdoor phase=${runtime.state.value.phase}; GPS listeners=" +
            gps.getLocationUpdateListeners(LocationManager.GPS_PROVIDER).size +
            "; samples=${runtime.state.value.samples}; rejected=${runtime.state.value.rejected}; position=${runtime.position.value}", condition())
    }
    /** Samsung's three-button navigation occupies real window space (physical RED on 1080×2400).
     * Robolectric has no SystemUI overlay: dispatch the platform navigation-bar resource as an
     * Android inset and verify the full control rectangles, not merely their semantic clicks.
     */
    private fun applyThreeButtonNavigationInsets(): Int {
        val resources = compose.activity.resources
        val navigationHeight = resources.getIdentifier("navigation_bar_height", "dimen", "android")
        val bottom = resources.getDimensionPixelSize(navigationHeight)
        assertTrue("The three-button navigation resource must occupy window space", bottom > 0)
        compose.runOnIdle {
            WindowCompat.setDecorFitsSystemWindows(compose.activity.window, false)
            val content = compose.activity.findViewById<ViewGroup>(android.R.id.content)
            val insets = WindowInsetsCompat.Builder()
                .setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(0, 0, 0, bottom))
                .setVisible(WindowInsetsCompat.Type.navigationBars(), true)
                .build()
            ViewCompat.dispatchApplyWindowInsets(content.getChildAt(0), insets)
        }
        compose.waitForIdle()
        return bottom
    }

    private fun commandAboveSystemNavigation(tag: String, navigationBottom: Int): SemanticsNodeInteraction {
        val node = compose.onNodeWithTag(tag).performScrollTo().assertIsDisplayed()
        val bounds = node.getUnclippedBoundsInRoot()
        val window = compose.onRoot().getUnclippedBoundsInRoot()
        val safeBottom = window.bottom.value - navigationBottom / compose.activity.resources.displayMetrics.density
        assertTrue("$tag overlaps system navigation: bounds=$bounds, window=$window, navigationBottomPx=$navigationBottom",
            bounds.bottom.value <= safeBottom && bounds.top >= window.top &&
                bounds.left >= window.left && bounds.right <= window.right)
        return node
    }

    private fun serviceIntent(action: String): Intent {
        val intent = requireNotNull(shadowOf(app).nextStartedService)
        assertEquals(OutdoorRecordingService::class.java.name, intent.component!!.className)
        assertEquals(action, intent.action)
        return intent
    }
    private fun fix(lat: Double) = Location(LocationManager.GPS_PROVIDER).apply {
        latitude = lat; longitude = 6.0; accuracy = 4f
        time = app.recordingNow().toEpochMilli()
        elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos()
    }
    private fun emit(lat: Double) {
        val before = runtime.state.value.samples + runtime.state.value.rejected
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(5))
        gps.simulateLocation(LocationManager.GPS_PROVIDER, fix(lat))
        // Resume can also deliver Android's cached current observation. Await this fix
        // and its encrypted append, rather than racing those two asynchronous deliveries.
        pump { runtime.state.value.samples + runtime.state.value.rejected >= before + 1 &&
            runtime.position.value.fix?.point?.lat == lat }
    }

    @Test fun preparedRouteRecordingSurvivesBackgroundRecreationAndRevocationThenPublishesOneMeasuredOuting() {
        vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.POST_NOTIFICATIONS)
        gps.setLocationEnabled(true)
        gps.setProviderEnabled(LocationManager.GPS_PROVIDER, true)
        gps.setProviderEnabled(LocationManager.NETWORK_PROVIDER, false)
        gps.setProviderEnabled(LocationManager.FUSED_PROVIDER, false)
        compose.repositoryFixture {
            vm.repo.reset()
            vm.repo.updateGuidanceSettings(voice = false, vibration = false)
        }
        await("today-2027")
        tap("nav-map")
        await("outdoor-primary")
        assertTrue(gps.getLocationUpdateListeners(LocationManager.GPS_PROVIDER).isEmpty())
        openOutdoorPlannerForTest(compose)
        tap("route-shape-POINT_TO_POINT")
        compose.onNodeWithTag("route-shape-POINT_TO_POINT").assertIsSelected()
        // The upstream geographic engine is already covered separately. Supply its received
        // A→B geometry at the existing controller boundary; no network or invented GPS fix.
        val start = GeoPoint(45.0, 6.0)
        val route = RunningRoute("SYNTHETIC-JOURNEY-AB", "Parcours A→B synthétique", start,
            listOf(start, start.copy(lat = 45.01)), 1110.0, null, null,
            mode = RunMode.EASY, computedAt = 1, closed = false, travel = TravelMode.WALK,
            shape = RouteShape.POINT_TO_POINT,
            waypoints = listOf(RouteWaypoint("SYNTHETIC-ARRIVAL", "Arrivée synthétique", start.copy(lat = 45.01))))
        compose.runOnIdle { vm.routeController.showSaved(route) }
        // Le cadrage différé du parcours (ATLAS) referme le panneau : attendre la carte stabilisée,
        // puis rouvrir le panneau où vit « Commencer », comme le ferait la personne.
        compose.awaitOrDump("carte stabilisée sur le parcours sélectionné", 20_000) {
            compose.onAllNodes(hasAnyAncestor(hasTestTag("terrain-ribbon")) and hasText("Parcours A→B synthétique"), useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        openOutdoorPlannerForTest(compose)
        tap("recording-start")
        tap("outing-start-follow")
        await("outing")
        pump { gps.getLocationUpdateListeners(LocationManager.GPS_PROVIDER).isNotEmpty() }
        // A first fix completes Android's one-shot request as well as the continuous
        // subscription. Count owners after it, not pending one-shot acquisition listeners.
        gps.simulateLocation(LocationManager.GPS_PROVIDER, fix(45.0))
        pump { gps.getLocationUpdateListeners(LocationManager.GPS_PROVIDER).size == 1 }
        val consultation = gps.getLocationUpdateListeners(LocationManager.GPS_PROVIDER).single()
        assertTrue(runtime.store.ids().isEmpty())
        assertNull(shadowOf(app).nextStartedService)
        tap("outing-record")
        tap("outing-start-record")
        val firstIntent = serviceIntent(OutdoorRecordingService.START)
        assertEquals(route.id, firstIntent.getStringExtra("routeId"))
        var controller = Robolectric.buildService(OutdoorRecordingService::class.java).create()
        var service = controller.get()
        try {
            service.onStartCommand(firstIntent, 0, 1)
            pump { runtime.state.value.phase == OutdoorRecordingPhase.RECORDING &&
                gps.getLocationUpdateListeners(LocationManager.GPS_PROVIDER).isNotEmpty() }
            val id = requireNotNull(runtime.state.value.metadata).id
            assertNotNull(shadowOf(service).lastForegroundNotification)
            assertEquals(route.id, runtime.state.value.metadata!!.routeId)
            tap("guidance-start")
            assertTrue(app.outdoorGuidance.state.value.active)
            emit(45.0)
            pump { gps.getLocationUpdateListeners(LocationManager.GPS_PROVIDER).size == 1 }
            val owner = gps.getLocationUpdateListeners(LocationManager.GPS_PROVIDER).single()
            assertNotSame(consultation, owner)
            emit(45.0001)
            assertEquals(45.0001, runtime.position.value.fix!!.point.lat, 0.0)
            assertEquals(runtime.state.value.lastMeasureAt, app.outdoorGuidance.state.value.lastFixTimeMs)
            val samples = runtime.state.value.samples
            consultation.onLocationChanged(fix(46.0))
            shadowOf(Looper.getMainLooper()).idle()
            assertEquals(samples, runtime.state.value.samples)

            compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
            emit(45.0002)
            assertEquals(id, runtime.state.value.metadata!!.id)
            compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
            compose.activityRule.scenario.recreate()
            assertSame(vm, ViewModelProvider(compose.activity)[AppModel::class.java])
            // La recréation restaure la navigation : la page de sortie est déjà ouverte.
            await("outing")
            emit(45.00025)
            assertSame(owner, gps.getLocationUpdateListeners(LocationManager.GPS_PROVIDER).single())
            assertEquals(id, runtime.state.value.metadata!!.id)
            val navigationBottom = applyThreeButtonNavigationInsets()
            commandAboveSystemNavigation("outing-command-FINISH", navigationBottom)
            commandAboveSystemNavigation("outing-command-PAUSE", navigationBottom)
                .performTouchInput { click(center) }
            service.onStartCommand(serviceIntent(OutdoorRecordingService.PAUSE), 0, 2)
            pump { runtime.state.value.phase == OutdoorRecordingPhase.PAUSED }
            // BUG produit B1 (HELPER-OUTDOOR.md) : dans un flux avec demandes ponctuelles actives,
            // un abonnement continu réapparaît après la pause ; non corrigé ici conformément à la consigne.
            // Le shadow garde par ailleurs les getCurrentLocation annulées.
            assertTrue(gps.getLocationUpdateListeners(LocationManager.GPS_PROVIDER).none { it === owner })
            val paused = runtime.state.value.samples
            owner.onLocationChanged(fix(46.0))
            shadowOf(Looper.getMainLooper()).idle()
            assertEquals(paused, runtime.state.value.samples)
            tap("outing-command-RESUME"); tap("outing-command-confirm")
            service.onStartCommand(serviceIntent(OutdoorRecordingService.RESUME), 0, 3)
            pump { runtime.state.value.phase == OutdoorRecordingPhase.RECORDING }
            emit(45.0003)
            assertEquals(1, gps.getLocationUpdateListeners(LocationManager.GPS_PROVIDER).size)

            val revoked = gps.getLocationUpdateListeners(LocationManager.GPS_PROVIDER).single()
            shadowOf(app).denyPermissions(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(2))
            pump { runtime.state.value.phase == OutdoorRecordingPhase.INTERRUPTED }
            assertTrue(gps.getLocationUpdateListeners(LocationManager.GPS_PROVIDER).none { it === revoked })
            val retained = runtime.state.value.samples
            revoked.onLocationChanged(fix(46.0))
            shadowOf(Looper.getMainLooper()).idle()
            assertEquals(retained, runtime.state.value.samples)
            controller.destroy()
            // Permission return alone must not restart GPS. Resume is another explicit UI action.
            shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            assertTrue(gps.getLocationUpdateListeners(LocationManager.GPS_PROVIDER).none { it === revoked })
            tap("outing-command-RESUME"); tap("outing-command-confirm")
            val resumeIntent = serviceIntent(OutdoorRecordingService.RESUME)
            controller = Robolectric.buildService(OutdoorRecordingService::class.java).create()
            service = controller.get()
            service.onStartCommand(resumeIntent, 0, 4)
            pump { runtime.state.value.phase == OutdoorRecordingPhase.RECORDING }
            assertEquals(id, runtime.state.value.metadata!!.id)
            emit(45.0004)
            val lastOwner = gps.getLocationUpdateListeners(LocationManager.GPS_PROVIDER).single()
            commandAboveSystemNavigation("outing-command-FINISH", navigationBottom)
                .performTouchInput { click(center) }
            tap("outing-command-confirm")
            service.onStartCommand(serviceIntent(OutdoorRecordingService.STOP), 0, 5)
            pump { runtime.state.value.phase == OutdoorRecordingPhase.FINISHED }
            assertFalse(app.outdoorGuidance.state.value.active)
            assertTrue(gps.getLocationUpdateListeners(LocationManager.GPS_PROVIDER).none { it === lastOwner })
            val finished = runtime.state.value
            lastOwner.onLocationChanged(fix(46.0))
            shadowOf(Looper.getMainLooper()).idle()
            assertEquals(finished, runtime.state.value)
            assertTrue(compose.repositoryFixture { vm.repo.current().none { it.kind == "activity" } })
            tap("recording-journal-add"); tap("recording-journal-confirm")
            await("recording-journal-open")
            val activities = compose.repositoryFixture { Snapshot(vm.repo.current(), true).activities }
            val activity = activities.single()
            assertEquals(1, runtime.store.ids().size)
            assertEquals(id, outdoorTraceIdentity(activity))
            assertTrue(activity.distanceM!! in 1.0..100.0)
            assertNotEquals(route.distanceM, activity.distanceM!!, 0.001)
            assertEquals(Origin.MEASURED, activity.sources.single().origin)
            assertTrue("revocation stays visible as incomplete", runtime.state.value.incomplete)
            tap("recording-journal-open")
            await("activity-sheet-title")
            compose.onNodeWithTag("activity-sheet-title").assertTextEquals("Sortie et sources")
            assertEquals(listOf(activity), compose.repositoryFixture { Snapshot(vm.repo.current(), true).activities })
        } finally { controller.destroy() }
    }
}
