package com.programmesport.adaptive

import android.Manifest
import android.location.Location
import android.location.LocationManager
import android.os.Looper
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.outing.*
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

/** D52 host boundary: production Robolectric guard -> REAL Canvas fallback; no JNI is attempted.
 * NOT a hung native getMapAsync or a physical-device map failure. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h1400dp", application = RecordingTestApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OutdoorRecordingWithoutNativeMapJourneyTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    @get:Rule val restoreOwner = RestoreBackupOwnerRule()

    @Test fun realGpsRecordingClockAndJournalContinueWhenNativeMapCannotInitializeOnTheHost() {
        val app = ApplicationProvider.getApplicationContext<RecordingTestApplication>()
        val activity = compose.activity // Capture UI references before every IO boundary.
        val vm = ViewModelProvider(activity)[AppModel::class.java]
        val runtime = app.outdoorRecording
        val visible = mutableStateOf(true)
        var controller: org.robolectric.android.controller.ServiceController<OutdoorRecordingService>? = null
        val providerObservations = org.json.JSONArray()
        var inspectProvider: (String) -> Unit = {}
        try {
            restoreOwner.attach(app.fixtureJournalDatabase)
            shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.POST_NOTIFICATIONS)
            val appManager = app.getSystemService(LocationManager::class.java)
            val gps = shadowOf(appManager)
            gps.setLocationEnabled(true)
            gps.setProviderEnabled(LocationManager.GPS_PROVIDER, true)
            gps.setProviderEnabled(LocationManager.NETWORK_PROVIDER, false)
            val point = GeoPoint(45.0, 6.0)
            val route = RunningRoute("SYNTHETIC-no-map", "SYNTHETIC parcours prévu", point,
                listOf(point, point.copy(lat = 45.01)), 15000.0, null, null, mode = RunMode.EASY, computedAt = 1)
            val createdBefore = NativeMapDiagnostics.created.get()
            compose.setContent { MaterialTheme { Column(Modifier.verticalScroll(rememberScrollState())) {
                if (visible.value) {
                    val position by runtime.position.collectAsState()
                    NativeRouteMap(point, route, null, online = false, networkAvailable = false,
                        location = position, locationEnabled = false)
                    OutdoorRecordingPanel(runtime, route, {})
                }
            } } }
            compose.awaitOrDump("real host and recording controls") {
                vm.state.value.loaded && compose.onAllNodesWithTag("recording-start").fetchSemanticsNodes().isNotEmpty()
            }
            // Observe the actual host limitation; do not inject a MapView or fake a ready callback.
            assertFalse("This oracle requires the production unsupported-host Canvas path", nativeMapSupported(app))
            assertEquals(createdBefore, NativeMapDiagnostics.created.get())
            val journalBefore = compose.repositoryFixture { vm.repo.backup().entries }
            compose.onNodeWithTag("recording-start").performScrollTo().performClick()
            assertTrue(runtime.store.ids().isEmpty()) // Merely opening consent cannot start GPS.
            compose.onNodeWithTag("outing-start-record").performScrollTo().performClick()
            val start = requireNotNull(shadowOf(app).nextStartedService)
            assertEquals(OutdoorRecordingService.START, start.action)
            val startedService = Robolectric.buildService(OutdoorRecordingService::class.java).create().also { controller = it }
            fun serviceListener() = OutdoorRecordingService::class.java.getDeclaredField("listener")
                .apply { isAccessible = true }.get(startedService.get()) as? android.location.LocationListener
            inspectProvider = { stage ->
                val serviceManager = startedService.get().getSystemService(LocationManager::class.java)
                val serviceGps = shadowOf(serviceManager)
                val persistent = serviceListener()
                providerObservations.put(org.json.JSONObject().put("stage", stage)
                    .put("phase", runtime.state.value.phase.name).put("serviceAttached", runtime.serviceAttached)
                    .put("samples", runtime.state.value.samples)
                    .put("appManagerIdentity", System.identityHashCode(appManager))
                    .put("serviceManagerIdentity", System.identityHashCode(serviceManager))
                    .put("sameManager", appManager === serviceManager)
                    .put("appGpsEnabled", appManager.isProviderEnabled(LocationManager.GPS_PROVIDER))
                    .put("serviceGpsEnabled", serviceManager.isProviderEnabled(LocationManager.GPS_PROVIDER))
                    .put("appGpsListeners", gps.getLocationUpdateListeners(LocationManager.GPS_PROVIDER).size)
                    .put("serviceGpsListeners", serviceGps.getLocationUpdateListeners(LocationManager.GPS_PROVIDER).size)
                    .put("persistentOnApp", persistent != null && persistent in gps.getLocationUpdateListeners(LocationManager.GPS_PROVIDER))
                    .put("persistentOnService", persistent != null && persistent in serviceGps.getLocationUpdateListeners(LocationManager.GPS_PROVIDER)))
            }
            startedService.get().onStartCommand(start, 0, 1)
            compose.awaitOrDump("real foreground service owns the real Android provider") {
                // Service provider registration and getCurrentLocation delivery use Android Main.
                shadowOf(Looper.getMainLooper()).idle()
                val persistent = serviceListener()
                runtime.state.value.phase == OutdoorRecordingPhase.RECORDING && runtime.serviceAttached &&
                    persistent != null && persistent in gps.getLocationUpdateListeners(LocationManager.GPS_PROVIDER)
            }
            inspectProvider("BEFORE_FIRST_FIX")
            assertTrue(runtime.serviceAttached)
            val id = requireNotNull(runtime.state.value.metadata).id
            val initialElapsed = requireNotNull(runtime.elapsedNow())
            fun elapsedLabel(): String? = compose.onAllNodesWithText("Écoulé :", substring = true)
                .fetchSemanticsNodes().singleOrNull()?.let { node ->
                    node.config[SemanticsProperties.Text].joinToString { it.text }
                }
            compose.awaitOrDump("actual recorder clock appears") { !elapsedLabel().isNullOrBlank() }
            compose.onNodeWithText("Écoulé :", substring = true).performScrollTo().assertIsDisplayed()
            val initialClockLabel = requireNotNull(elapsedLabel())
            fun emit(latitude: Double) {
                gps.simulateLocation(LocationManager.GPS_PROVIDER, Location("gps").apply {
                    this.latitude = latitude; longitude = 6.0; accuracy = 4f
                    time = app.recordingNow().toEpochMilli()
                    elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos()
                })
            }
            emit(45.0)
            compose.awaitOrDump("first fix consumes bootstrap request and leaves the unique service subscription") {
                shadowOf(Looper.getMainLooper()).idle()
                val listeners = gps.getLocationUpdateListeners(LocationManager.GPS_PROVIDER)
                runtime.state.value.samples == 1 && listeners.size == 1 && listeners.single() === serviceListener()
            }
            inspectProvider("AFTER_FIRST_FIX")
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(10))
            emit(45.0001)
            compose.awaitOrDump("second provider fix advances measured statistics") { runtime.state.value.samples == 2 }
            val second = requireNotNull(runtime.state.value.report)
            assertTrue(second.distanceM in 10.0..13.0)
            assertTrue(second.movingMs > 0)
            assertTrue(requireNotNull(runtime.elapsedNow()) >= initialElapsed + 10_000)
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(10))
            emit(45.0002)
            compose.awaitOrDump("third fix and clock keep progressing with map still uninitialized") { runtime.state.value.samples == 3 }
            val measured = requireNotNull(runtime.state.value.report)
            assertTrue(measured.distanceM > second.distanceM)
            assertTrue(measured.movingMs > second.movingMs)
            assertTrue(requireNotNull(runtime.elapsedNow()) >= initialElapsed + 20_000)
            compose.awaitOrDump("actual visible recorder clock advances without a native map") {
                elapsedLabel()?.let { it.isNotBlank() && it != initialClockLabel } == true
            }
            compose.onNodeWithText("Écoulé :", substring = true).performScrollTo().assertIsDisplayed()
            assertFalse(nativeMapSupported(app))
            assertEquals(createdBefore, NativeMapDiagnostics.created.get())
            assertEquals(1, gps.getLocationUpdateListeners(LocationManager.GPS_PROVIDER).size)
            assertSame(serviceListener(), gps.getLocationUpdateListeners(LocationManager.GPS_PROVIDER).single())
            inspectProvider("AFTER_THIRD_FIX")
            assertEquals(3, compose.repositoryFixture { runtime.store.loadRecording(id)!!.samples.size })
            compose.onNodeWithTag("recording-distance").performScrollTo().assertTextContains("Distance mesurée : ${OutdoorPresentation.distance(measured.distanceM)}")
            assertEquals(journalBefore, compose.repositoryFixture { vm.repo.backup().entries })
            compose.onNodeWithTag("recording-stop").performScrollTo().performClick()
            compose.onNodeWithTag("recording-confirm").performClick()
            val stop = requireNotNull(shadowOf(app).nextStartedService)
            assertEquals(OutdoorRecordingService.STOP, stop.action)
            startedService.get().onStartCommand(stop, 0, 2)
            compose.awaitOrDump("explicit stop closes recorder without relying on a map callback") {
                runtime.state.value.phase == OutdoorRecordingPhase.FINISHED &&
                    gps.getLocationUpdateListeners(LocationManager.GPS_PROVIDER).isEmpty()
            }
            val terminal = requireNotNull(runtime.state.value.report)
            assertEquals(measured.distanceM, terminal.distanceM, 0.001)
            assertTrue(requireNotNull(terminal.elapsedMs) >= 20_000)
            compose.onNodeWithTag("recording-journal-add").performScrollTo().performClick()
            // Opening P4 suspends on the encrypted source and Room before publishing the dialog.
            // A repository snapshot alone cannot acknowledge that independent UI continuation.
            try {
                compose.awaitOrDump("actual asynchronous P4 review is visible before confirmation") {
                    assertTrue("Actual P4 source/journal refusal: Lecture du journal impossible ; rien n’a été ajouté.",
                        compose.onAllNodesWithText("Lecture du journal impossible ; rien n’a été ajouté.")
                            .fetchSemanticsNodes().isEmpty())
                    compose.onAllNodesWithTag("recording-journal-confirm").fetchSemanticsNodes().size == 1
                }
            } finally {
                // Actual synthetic host trees, including a real refusal if present; not pixels.
                val tree = runCatching {
                    val roots = compose.onAllNodes(isRoot(), useUnmergedTree = true)
                    val count = roots.fetchSemanticsNodes().size
                    (0 until count).joinToString("\n") { roots[it].printToString() }
                }.getOrElse { failure ->
                    if (ScreenFailures.fatal(failure)) throw failure
                    "UNAVAILABLE:${failure.javaClass.name}"
                }
                java.io.File.createTempFile("d52-p4-review-", ".txt",
                    java.io.File(System.getProperty("java.io.tmpdir"))).writeText(tree.take(65_536))
            }
            assertEquals(journalBefore, compose.repositoryFixture { vm.repo.backup().entries })
            compose.onNodeWithTag("recording-journal-confirm").assertIsDisplayed().performClick()
            compose.awaitOrDump("P4 writes one real canonical activity") {
                vm.state.value.activities.size == 1
            }
            val saved = compose.repositoryFixture { Snapshot(vm.repo.current(), true) }.activities.single()
            assertEquals(terminal.distanceM, saved.distanceM!!, 0.001)
            assertEquals(terminal.elapsedMs!! / 1000, saved.duration)
            assertNotEquals(15000.0, saved.distanceM!!, 0.001)
            assertEquals(Origin.MEASURED, saved.sources.single().origin)
            assertEquals("outdoor:$id", saved.sources.single().recordId)
            assertTrue(compose.repositoryFixture { Journal.validate(vm.repo.backup().entries).isEmpty() })
            assertEquals(createdBefore, NativeMapDiagnostics.created.get())
        } finally {
            try {
                inspectProvider("BEFORE_CLEANUP")
                java.io.File.createTempFile("d52-provider-ownership-", ".json",
                    java.io.File(System.getProperty("java.io.tmpdir"))).writeText(
                        org.json.JSONObject().put("observations", providerObservations).toString())
            } finally {
                try { controller?.destroy() } finally {
                    try {
                        compose.runOnIdle { visible.value = false }
                        compose.waitForIdle()
                    } finally { compose.runOnIdle { activity.viewModelStore.clear() } }
                }
            }
        }
    }
}
