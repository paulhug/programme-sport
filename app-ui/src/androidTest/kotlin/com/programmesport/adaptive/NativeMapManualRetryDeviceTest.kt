package com.programmesport.adaptive

import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.test.assertExists
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.programmesport.EncryptedOutingPersistence
import com.programmesport.GeoPoint
import com.programmesport.experience.outdoor.OutdoorCameraPose
import com.programmesport.experience.outdoor.OutdoorCameraSnapshot
import com.programmesport.experience.outdoor.OutdoorUniverseStore
import java.io.File
import java.security.KeyStore
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import javax.crypto.SecretKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView

/** Native D52 retirement, not a D50 cold-opening/performance admission.
 * Generation A deliberately warms the SDK before the explicit manual request for B.
 * No repository reset, location provider, permission change, new key or camera write on retry. */
@RunWith(AndroidJUnit4::class)
class NativeMapManualRetryDeviceTest {
    @get:Rule val compose = createEmptyComposeRule()

    @Test fun retiredNativeGenerationCannotPublishItsDelayedSdkInitializationOverTheReplacement() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val args = InstrumentationRegistry.getArguments()
        requireNativeD20Fixture(realNetwork = true)
        check(args.getString("nativeD52ManualRetry") == "sdk-retirement-v1") { "D52_NATIVE_RETRY_EXPLICIT_OPT_IN_REQUIRED" }
        check(args.getString("nativeMapCreationTrace") == "true") { "D52_CREATION_TRACE_REQUIRED" }
        val retry = requireNotNull(NativeMapManualRetryProbe.forDebugFixture(true))
        val trace = requireNotNull(NativeMapCreationProbe.forDebugFixture(true))
        val source = args.getString("nativeSourceSha").orEmpty()
        val run = args.getString("nativeMapDynamicRun").orEmpty()
        val preflight = NativeMapDynamicEvidence.prepareOpening("d52-manual-retry")
        val app = instrumentation.targetContext.applicationContext as SportApplication
        val key = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            .getKey("programme-sport-outdoor-journal-v1", null) as? SecretKey
            ?: error("D52_EXISTING_OUTDOOR_KEY_REQUIRED_NO_KEY_CREATION")
        val cameraDirectory = File(app.noBackupFilesDir, "d52-retry-camera-v1/$source/$run")
        check(!cameraDirectory.exists()) { "D52_CAMERA_FIXTURE_MUST_BE_FRESH_NO_OVERWRITE" }
        val cameraContext = "d20-d52:$source:$run"
        val cameraStore = OutdoorUniverseStore(EncryptedOutingPersistence(cameraDirectory) { key })
        val expected = NativeMapOpeningCamera.PUBLIC_LAST_CAMERA
        val saved = OutdoorCameraSnapshot(OutdoorCameraPose(GeoPoint(expected.latitude, expected.longitude),
            expected.zoom, expected.bearing, expected.tilt), privateViewport = false)
        val restored = runBlocking(Dispatchers.IO) {
            val access = cameraStore.openCamera(cameraContext)
            check(access.snapshot == null)
            check(cameraStore.saveCamera(access, saved))
            requireNotNull(cameraStore.openCamera(cameraContext).snapshot).also { check(it == saved) }
        }
        val journalBefore = runBlocking(Dispatchers.IO) { app.repo.backup().entries }
        val controls = OutdoorMapControls()
        val ownerViews = linkedMapOf<Long, MapView>() // Main-owned, populated before each real onCreate.
        val replacementFrames = AtomicLong()
        val retiredBeforeReplacement = AtomicBoolean()
        val settledCallbacks = AtomicInteger()
        val replacementMap = AtomicReference<MapLibreMap>()
        val host = AtomicReference<MainActivity>()
        val root = AtomicReference<ComposeView>()
        val window = AtomicReference<android.view.Window>()
        val firstCompositionAt = AtomicLong()
        val previousAutoAdvance = compose.mainClock.autoAdvance
        compose.mainClock.autoAdvance = false
        var scene: NativeMapScene? = null
        val evidence = AtomicReference<NativeMapDynamicEvidence>()
        var exposure: NativeMapExposureOrigin? = null
        fun onMain(action: () -> Unit) = instrumentation.runOnMainSync { action() }
        fun await(label: String, timeoutMs: Long = 30_000, condition: () -> Boolean) {
            val until = SystemClock.elapsedRealtime() + timeoutMs
            while (!condition()) {
                check(SystemClock.elapsedRealtime() < until) { "D52_NATIVE_TIMEOUT: $label" }
                compose.mainClock.advanceTimeByFrame()
                Thread.sleep(16)
            }
        }
        try {
            val activeScene = NativeMapScene(compose)
            scene = activeScene
            activeScene.onActivity { host.set(it) }
            onMain {
                retry.observeConstruction { ordinal, view ->
                    check(!ownerViews.containsKey(ordinal)) { "D52_DUPLICATE_NATIVE_FACTORY" }
                    if (ordinal == 1L) {
                        val old = requireNotNull(ownerViews[0])
                        // Java/SDK teardown and Android detach are both observed, not a GPU release claim.
                        retiredBeforeReplacement.set(old.isDestroyed && old.parent == null && !old.isAttachedToWindow)
                        view.addOnDidFinishRenderingFrameListener { _, _, _ -> replacementFrames.incrementAndGet() }
                    }
                    ownerViews[ordinal] = view
                }
                retry.observeInitialization { ordinal, view, map ->
                    check(ordinal == 1L && ownerViews[ordinal] === view)
                    check(evidence.get() == null)
                    // Arm the unchanged geographic/pixel collector before B's production setStyle.
                    // B is never retained: its production continuation runs immediately after this observer.
                    val collector = NativeMapDynamicEvidence(compose, view, map, requireNotNull(window.get()),
                        "d52-manual-retry", requireNotNull(exposure), expected) { MapLayer.OSM.title }
                    collector.begin("opening", existingStyle = false)
                    evidence.set(collector)
                    replacementMap.set(map)
                }
                val activity = requireNotNull(host.get())
                window.set(activity.window)
                firstCompositionAt.set(SystemClock.elapsedRealtime())
                val content = ComposeView(activity)
                root.set(content)
                activity.setContentView(content)
                content.setContent { MaterialTheme { Box(Modifier.fillMaxSize()) {
                    NativeRouteMap(saved.pose.center, null, null, true, locationEnabled = false,
                        modifier = Modifier.fillMaxSize(), bare = true, controls = controls, initialLayer = MapLayer.OSM,
                        restoredCamera = restored.pose, creationProbe = trace, manualRetryProbe = retry,
                        onCameraSettled = { settledCallbacks.incrementAndGet() })
                    Text(controls.attribution, style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.align(Alignment.BottomEnd).background(MaterialTheme.colorScheme.surface).padding(4.dp))
                } } }
            }
            await("real SDK callback A retained before the production continuation") {
                var held = false
                onMain { held = retry.held() == 0L }
                held
            }
            // The production elapsed-realtime timer must actually show its five-second fallback.
            await("real five-second unavailable message") {
                compose.onAllNodesWithTag("map-opening-unavailable").fetchSemanticsNodes().isNotEmpty()
            }
            assertTrue("The five-second fallback must not be fast-forwarded", SystemClock.elapsedRealtime() - firstCompositionAt.get() >= 5_000)
            compose.onNodeWithText("La carte ne s'affiche pas.").assertExists()
            compose.onNodeWithText("Ta sortie et ton parcours ne sont pas touchés.").assertExists()
            // The strict D20-only probe exposes the real action without changing the production switch.
            compose.onNodeWithText("Réessayer").assertIsEnabled()
            lateinit var oldView: MapView
            lateinit var oldClick: () -> Boolean
            onMain {
                assertFalse(D52_MANUAL_RETRY_QUALIFIED)
                oldView = requireNotNull(ownerViews[0])
                assertFalse(oldView.isDestroyed)
                oldClick = retry.captureRetry()
            }
            // This is the warm manual B request origin, explicitly not a cold-process D50 origin.
            exposure = NativeMapDynamicEvidence.beforeFirstView(preflight)
            compose.onNodeWithText("Réessayer").performTouchInput { click() }
            await("the real button accepted exactly one manual A request", 5_000) {
                var accepted = 0
                onMain { accepted = retry.acceptedRetries(0) }
                accepted == 1
            }
            onMain { assertFalse("Duplicate delivery from A must coalesce", oldClick()) }
            await("exact replacement production SDK callback B") {
                replacementMap.get() != null && trace.snapshot().buckets.any {
                    it.event == NativeMapCreationEvent.APP_MAP_READY_CALLBACK_RETURN &&
                        it.viewIdentity != System.identityHashCode(oldView)
                }
            }
            lateinit var replacement: MapView
            onMain {
                replacement = requireNotNull(ownerViews[1])
                assertTrue("A must be retired before the next real SDK factory", retiredBeforeReplacement.get())
                assertNotSame(oldView, replacement)
                assertNotEquals(System.identityHashCode(oldView), System.identityHashCode(replacement))
                assertEquals(2, ownerViews.size)
                assertTrue(oldView.isDestroyed)
                assertSame(replacement, findMap(requireNotNull(root.get())))
                assertNull(oldView.parent)
                assertFalse(oldView.isAttachedToWindow)
                assertEquals(1L, retry.generation())
                val beforeRelease = settledCallbacks.get()
                retry.releaseHeldInitialization() // Executes the actual old production callback; it must reject before any JNI.
                assertEquals(beforeRelease, settledCallbacks.get())
                assertFalse(oldClick())
                assertEquals(1L, retry.generation())
                assertEquals(2, ownerViews.size)
            }
            val events = trace.snapshot().buckets
            val a = System.identityHashCode(oldView)
            val b = System.identityHashCode(replacement)
            assertEquals(1L, events.single { it.event == NativeMapCreationEvent.APP_MAP_READY_REJECTED_RETIRED && it.viewIdentity == a }.count)
            assertFalse(events.any { it.event == NativeMapCreationEvent.APP_MAP_READY_CALLBACK_RETURN && it.viewIdentity == a })
            assertEquals(1L, events.single { it.event == NativeMapCreationEvent.APP_MAP_READY_CALLBACK_RETURN && it.viewIdentity == b }.count)
            assertTrue(events.single { it.event == NativeMapCreationEvent.APP_DISPOSE_RETURN && it.viewIdentity == a }.lastSequence <
                events.single { it.event == NativeMapCreationEvent.VIEW_CONSTRUCTOR_ENTER && it.viewIdentity == b }.firstSequence)
            val collector = requireNotNull(evidence.get())
            check(collector.phaseElapsedMs() < NativeOpeningRasterPixels.WINDOW_MS) { "D52_REPLACEMENT_EXCEEDED_OBSERVATION_WINDOW" }
            collector.pulse(advanceComposeFrame = false)
            while (collector.phaseElapsedMs() < NativeOpeningRasterPixels.WINDOW_MS) {
                collector.pulse()
                Thread.sleep(16)
            }
            val observation = collector.report(JSONObject().put("qualification", "d52-native-manual-retirement")
                .put("sdk_warmed_by_generation_a", true).put("cold_opening_targets_admitted", false)
                .put("pixel_timing_origin", "manual_B_request_after_generation_A_and_authenticated_camera_read_not_process_cold")
                .put("parent_camera_persistence", "read_only_authenticated_fixture_no_callback_writes")
                .put("opening_targets_admitted", false).put("old_callback_rejected_before_jni", true))
            assertTrue(replacementFrames.get() > 0)
            assertTrue("B must have actual geographic pixels, not only SDK readiness", observation.getLong("basemap_visible_pixel_samples") > 0)
            assertTrue(observation.getLong("duration_ms") >= NativeOpeningRasterPixels.WINDOW_MS)
            val observedCamera = collector.confirmedCamera()
            assertTrue(expected.matches(observedCamera.latitude, observedCamera.longitude, observedCamera.zoom,
                observedCamera.bearing, observedCamera.tilt, true))
            assertEquals(saved, runBlocking(Dispatchers.IO) { cameraStore.openCamera(cameraContext).snapshot })
            assertEquals(journalBefore, runBlocking(Dispatchers.IO) { app.repo.backup().entries })
            onMain {
                assertEquals(2, ownerViews.size)
                assertSame(replacement, ownerViews[1])
                assertSame(replacement, findMap(requireNotNull(root.get())))
                assertFalse(oldClick())
            }
        } finally {
            try { evidence.get()?.close() } finally {
                try { exposure?.load?.close() } finally {
                    try { onMain { retry.close() } } finally {
                        try { scene?.close() } finally { compose.mainClock.autoAdvance = previousAutoAdvance }
                    }
                }
            }
        }
    }
    private fun findMap(view: View): MapView? {
        if (view is MapView) return view
        if (view is ViewGroup) for (index in 0 until view.childCount) findMap(view.getChildAt(index))?.let { return it }
        return null
    }
}
