package com.programmesport.adaptive

import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Bundle
import android.os.Process
import android.provider.Settings
import androidx.lifecycle.Lifecycle
import android.os.SystemClock
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.view.Window
import androidx.compose.ui.platform.ComposeView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.programmesport.*
import com.programmesport.experience.outdoor.OutdoorCameraPose
import com.programmesport.experience.outdoor.OutdoorCameraSnapshot
import com.programmesport.experience.outdoor.OutdoorCameraAccess
import com.programmesport.experience.outdoor.OutdoorUniverseStore
import java.io.File
import java.security.KeyStore
import javax.crypto.SecretKey
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.cos
import kotlin.math.abs
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.geometry.LatLng

/** CW065: new diagnostic scenarios, not a replay of the two already-qualified C10 methods.
 * Only synthetic public locations enter a real NativeRouteMap. No Android location provider,
 * permission, cache setting, concurrency parameter, network transport or journal is modified.
 */
private data class NativeMapDynamicBinding(val view: MapView, val map: MapLibreMap)

@RunWith(AndroidJUnit4::class)
class NativeMapDynamicPerformanceDeviceTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val args get() = InstrumentationRegistry.getArguments()
    private val publicStart = GeoPoint(45.0, 6.0)

    @Before fun requireExplicitIsolatedDynamicFixture() {
        requireNativeD20Fixture(realNetwork = true)
        check(args.getString("nativeMapDynamicScenario") == "cw065-v1") { "CW065_EXPLICIT_SCENARIO_REQUIRED" }
        check(args.getString("nativeMapPixelCapture") == "true") { "CW065_EXPLICIT_PIXEL_CAPTURE_REQUIRED" }
        check(args.getString("nativeMapDynamicRun").orEmpty().matches(Regex("[a-z0-9][a-z0-9-]{7,39}"))) {
            "CW065_RUN_ID_REQUIRED"
        }
    }

    /** CW065 1 + 2 + pixels: one bounded grouped observation, no provider tuning. */
    @Test fun sixtySecondFollowingThenFiveScreensAndThreeZoomLevelsWithPixels() {
        DynamicScene("following-and-traversal").use { scene ->
            val opening = scene.open()
            scene.followForSixtySeconds()
            scene.enableLocation(false)
            repeat(5) { index -> scene.panOneScreen(index + 1) }
            repeat(3) { index -> scene.zoomOutOneLevel(index + 1) }
            scene.assertOpeningTargets(opening)
        }
    }

    /** CW065 4: the bench must actually supply the externally limited mobile connection.
     * A declared rate is metadata, not a measurement or proof of network shaping.
     */
    @Test fun externallyLimitedCellularFollowingWithPixels() {
        check(args.getString("nativeMapLimitedNetwork") == "true") { "CW065_LIMITED_NETWORK_EXPLICIT_OPT_IN_REQUIRED" }
        val limit = args.getString("nativeMapDeclaredLimitKbps")?.toIntOrNull()
        check(limit != null && limit in 64..100_000) { "CW065_DECLARED_EXTERNAL_RATE_LIMIT_REQUIRED" }
        val connectivity = InstrumentationRegistry.getInstrumentation().targetContext
            .getSystemService(ConnectivityManager::class.java)
        val capabilities = connectivity.getNetworkCapabilities(connectivity.activeNetwork)
        check(capabilities != null && capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) &&
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) &&
            !capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) &&
            !capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) {
            "CW065_VALIDATED_CELLULAR_CONNECTION_REQUIRED_NO_NETWORK_SWITCHING_BY_TEST"
        }
        DynamicScene("limited-cellular-following").use { scene ->
            val opening = scene.open()
            scene.followForSixtySeconds(JSONObject().put("transport", "validated_cellular")
                .put("external_limit_declared_kbps", limit).put("limit_independently_verified_by_test", false))
            scene.assertOpeningTargets(opening)
        }
    }

    /** Run once, then let the existing bench force-stop ONLY the isolated D20 app. */
    @Test fun coldProcessReopenBaselineWithPixels() {
        DynamicScene("reopen-baseline").use { scene ->
            val opening = scene.open()
            scene.persistVisibleCameraBaseline(opening)
            // Preserve the real baseline even when the cold target is missed. Its
            // FAILED verdict remains; a separate post-death reader is still meaningful.
            scene.assertOpeningTargets(opening)
        }
    }

    /** A new app process is mandatory. ActivityScenario.recreate cannot satisfy the witness. */
    @Test fun reopenAfterActualProcessDeathWithPixels() {
        DynamicScene("reopen-after-process-death").use { scene ->
            val before = scene.baselineObservation()
            val after = scene.open(JSONObject().put("comparison", "same_public_viewport_new_process_no_cache_reset")
                .put("baseline_http_200", before.getLong("http_200"))
                .put("baseline_http_304", before.getLong("http_304"))
                .put("baseline_map_width_px", before.getInt("map_width_px"))
                .put("baseline_map_height_px", before.getInt("map_height_px"))
                .put("cache_conclusion", "review_actual_pixel_presence_not_zero_http"), alreadySeenZone = true)
            assertEquals("CW069: reopening changed the calibrated map width", before.getInt("map_width_px"), after.getInt("map_width_px"))
            assertEquals("CW069: reopening changed the calibrated map height", before.getInt("map_height_px"), after.getInt("map_height_px"))
            scene.assertOpeningTargets(after) // D-50: process death is a cold opening (<1s).
            // Preserve this public fixture camera for the independent offline post-death witness.
        }
    }

    /** D-50: the bench enables airplane mode externally; this test changes no OS setting. */
    @Test fun reopenAfterActualProcessDeathOfflineWithPixels() {
        DynamicScene("reopen-after-process-death-offline").use { scene ->
            val before=scene.baselineObservation()
            val after=scene.open(JSONObject().put("comparison","same_seen_camera_new_process_airplane_mode")
                .put("offline_process_reopen",true).put("baseline_http_200",before.getLong("http_200"))
                .put("baseline_http_304",before.getLong("http_304")),alreadySeenZone=true)
            assertEquals(before.getInt("map_width_px"),after.getInt("map_width_px"))
            assertEquals(before.getInt("map_height_px"),after.getInt("map_height_px"))
            scene.assertOfflineNetwork(after)
            scene.assertOpeningTargets(after)
            scene.forgetAcceptedFixtureCamera()
        }
    }

    /** D-50: same live process, Activity and MapView after a genuine background/foreground transition. */
    @Test fun returnToSeenZoneInLiveAppWithPixelsBeforeThreeHundredMs() {
        DynamicScene("hot-return").use { scene ->
            val initial=scene.open()
            val returned=scene.hotReturn()
            assertEquals(initial.getInt("map_width_px"),returned.getInt("map_width_px"))
            assertEquals(initial.getInt("map_height_px"),returned.getInt("map_height_px"))
            // Publish both independent observations before either strict target may fail.
            scene.assertOpeningTargets(initial)
            scene.assertOpeningTargets(returned,NativeMapOpeningTarget.HOT_RETURN)
        }
    }

    private inner class DynamicScene(private val scenario: String) : AutoCloseable {
        private val offlineMode=scenario=="reopen-after-process-death-offline"
        private val afterProcessDeath=scenario=="reopen-after-process-death" || offlineMode
        private val reopenMode=scenario=="reopen-baseline" || afterProcessDeath || scenario=="hot-return"
        private val environmentBeforeHost=NativeMapCreationFailureDiagnostics.environment(InstrumentationRegistry.getInstrumentation().targetContext)
        // @Before has already admitted the unchanged D20 source/signature/fixture before this allocation.
        private val creationProbe=NativeMapCreationProbe.forDebugFixture(args.getString("nativeMapCreationTrace")=="true")
        private val viewsBeforeHost=NativeMapDiagnostics.created.get()
        private val destroyedBeforeHost=NativeMapDiagnostics.destroyed.get()
        private val openingHost=AtomicReference<MainActivity>()
        private val firstViewIdentity=AtomicInteger()
        private val scene = NativeMapScene(compose)
        private val cameraContext="d20-cw080:${args.getString("nativeSourceSha")}:${args.getString("nativeMapDynamicRun")}" +
            if(scenario=="hot-return")":hot-return" else ""
        private var cameraStore:OutdoorUniverseStore?=null
        private var cameraAccess:OutdoorCameraAccess?=null
        private var restoredPose:OutdoorCameraPose?=null
        private var openingCamera:NativeMapOpeningCamera?=null
        private var previousProcessBaseline:JSONObject?=null
        private var cameraReadMs=0L
        // Bounded monotonic setup witnesses only; JSON is built after the timed window.
        // Separate diagnostic origin: never resets the existing D50 exposure/pixel clock.
        private var appCreationRequestNanos=0L
        private var setContentDispatchAt=0L
        private var setContentMainAt=0L
        private var setContentReturnAt=0L
        private val firstMapViewFoundAt=AtomicLong(0)
        private val mapAsyncReadyAt=AtomicLong(0)
        private var evidenceReadyAt=0L
        private var firstPulseAt=0L
        // D46: the product opens online immediately. The rule still requires the
        // independent real-network bench opt-in before creating this scene.
        private val online = mutableStateOf(!offlineMode)
        private val locationEnabled = mutableStateOf(false)
        private val location = mutableStateOf(OutdoorLocationState())
        private val controls = OutdoorMapControls()
        private val fixtureRoot = AtomicReference<ComposeView>()
        private val nativeView = AtomicReference<MapView>()
        private val nativeBinding = AtomicReference<NativeMapDynamicBinding>()
        private val nativeWindow = AtomicReference<Window>()
        private val exposure = AtomicReference<NativeMapExposureOrigin>()
        val evidence: NativeMapDynamicEvidence

        init {
            try {
                val preparedOpening=NativeMapDynamicEvidence.prepareOpening(scenario)
                if(offlineMode)requireAirplaneOffline()
                // Acquire the existing host before the opening request. ActivityScenario's
                // onActivity waits for Android idleness; never put that barrier between
                // exposure/key lookup/MapView creation and the first real pixel witness.
                val host = openingHost
                scene.onActivity { host.set(it) }
                if(reopenMode) {
                    // No default application map may warm the renderer before this request.
                    check(NativeMapDiagnostics.created.get()==viewsBeforeHost) {"CW080_PREEXISTING_HOST_MAP_VIEW_REFUSED"}
                    exposure.set(NativeMapDynamicEvidence.beforeFirstView(preparedOpening))
                    val began=SystemClock.elapsedRealtime()
                    check(Looper.myLooper()!=Looper.getMainLooper()) {"CW080_CAMERA_READ_MUST_BE_OFF_MAIN"}
                    val app=InstrumentationRegistry.getInstrumentation().targetContext
                    val source=args.getString("nativeSourceSha").orEmpty()
                    val run=args.getString("nativeMapDynamicRun").orEmpty()
                    val verifiedBaseline=if(afterProcessDeath)NativeMapDynamicEvidence.readActualProcessReopen(source,run) else null
                    // Same authenticated product persistence and existing key, isolated public
                    // fixture documents only. This provider can never create a missing alias.
                    val persistence=EncryptedOutingPersistence(File(app.noBackupFilesDir,"cw080-camera-v1/$source/$run")) {
                        val keys=KeyStore.getInstance("AndroidKeyStore").apply {load(null)}
                        keys.getKey("programme-sport-outdoor-journal-v1",null) as? SecretKey
                            ?: error("CW080_EXISTING_OUTDOOR_KEY_REQUIRED_NO_KEY_CREATION")
                    }
                    val store=OutdoorUniverseStore(persistence)
                    val access=store.openCamera(cameraContext)
                    cameraStore=store;cameraAccess=access
                    if(afterProcessDeath) {
                        val baseline=requireNotNull(verifiedBaseline)
                        check(baseline.getString("camera_contract")==NativeMapOpeningCamera.CONTRACT &&
                            baseline.getString("camera_context")==cameraContext) {"CW080_LAST_CAMERA_BASELINE_REQUIRED"}
                        val expected=NativeMapDynamicEvidence.cameraFromJson(baseline.getJSONObject("last_camera"))
                        val stored=requireNotNull(access.snapshot) {"CW080_ENCRYPTED_LAST_CAMERA_REQUIRED"}
                        val storedCamera=NativeMapOpeningCamera(stored.pose.center.lat,stored.pose.center.lon,
                            stored.pose.zoom,stored.pose.bearing,stored.pose.tilt)
                        check(!stored.privateViewport && expected.exactNumbers(storedCamera)) {"CW080_ENCRYPTED_CAMERA_AND_BASELINE_DIFFER"}
                        openingCamera=expected;restoredPose=stored.pose;previousProcessBaseline=baseline
                    } else {
                        check(access.snapshot==null) {"CW080_FRESH_CAMERA_CONTEXT_REQUIRED_NO_OVERWRITE"}
                        val expected=NativeMapOpeningCamera.PUBLIC_LAST_CAMERA
                        openingCamera=expected
                        restoredPose=OutdoorCameraPose(GeoPoint(expected.latitude,expected.longitude),expected.zoom,expected.bearing,expected.tilt)
                    }
                    cameraReadMs=SystemClock.elapsedRealtime()-began
                }
                setContentDispatchAt=SystemClock.elapsedRealtime()
                if(creationProbe!=null)appCreationRequestNanos=SystemClock.elapsedRealtimeNanos()
                InstrumentationRegistry.getInstrumentation().runOnMainSync {
                    setContentMainAt=SystemClock.elapsedRealtime()
                    val activity = requireNotNull(host.get())
                    check(!activity.isDestroyed && !activity.isFinishing) { "CW080_OPENING_HOST_RETIRED_BEFORE_COMPOSITION" }
                    if(!reopenMode)exposure.set(NativeMapDynamicEvidence.beforeFirstView(preparedOpening))
                    // A fresh owner avoids discovering the outgoing Main composition's MapView.
                    val root = ComposeView(activity)
                    fixtureRoot.set(root)
                    activity.setContentView(root)
                    root.setContent { MaterialTheme {
                    Column(Modifier.fillMaxSize()) {
                        Row {
                            TextButton(onClick = { controls.zoomOut() }, modifier = Modifier.testTag("cw065-zoom-out")) { Text("−") }
                            TextButton(onClick = { online.value = true }, modifier = Modifier.testTag("cw065-open")) { Text("Afficher la carte") }
                        }
                        Box(Modifier.weight(1f).fillMaxWidth()) {
                            NativeRouteMap(publicStart, null, null, online.value,
                                location = location.value, locationEnabled = locationEnabled.value,
                                modifier = Modifier.fillMaxSize(), bare = true, controls = controls,
                                initialLayer = MapLayer.OSM, restoredCamera = restoredPose, creationProbe = creationProbe)
                            // The real bare map delegates attribution to its host. Keep it
                            // visible in this host and in the composed-window pixel witness.
                            Text(controls.attribution, style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.align(Alignment.BottomEnd)
                                    .background(MaterialTheme.colorScheme.surface).padding(4.dp))
                        }
                    }
                } } }
                setContentReturnAt=SystemClock.elapsedRealtime()
                waitFor("native map creation") {
                    InstrumentationRegistry.getInstrumentation().runOnMainSync {
                        val activity = requireNotNull(host.get())
                        check(!activity.isDestroyed && !activity.isFinishing) { "CW080_OPENING_HOST_RETIRED_DURING_DISCOVERY" }
                        val root = requireNotNull(fixtureRoot.get())
                        findMap(root)?.takeIf { it.isAttachedToWindow && !it.isDestroyed }?.let { view ->
                            if (nativeView.get() !== view) {
                                nativeView.set(view)
                                nativeBinding.set(null)
                                if(firstMapViewFoundAt.compareAndSet(0,SystemClock.elapsedRealtime()))
                                    firstViewIdentity.set(System.identityHashCode(view))
                                nativeWindow.set(activity.window)
                                creationProbe?.record(NativeMapCreationEvent.HARNESS_GET_MAP_ASYNC_ENTER,System.identityHashCode(view))
                                view.getMapAsync { ready ->
                                    creationProbe?.record(NativeMapCreationEvent.HARNESS_MAP_READY_CALLBACK,System.identityHashCode(view))
                                    if (nativeView.get() === view && findMap(root) === view &&
                                        view.isAttachedToWindow && !view.isDestroyed && !activity.isDestroyed && !activity.isFinishing) {
                                        mapAsyncReadyAt.compareAndSet(0,SystemClock.elapsedRealtime())
                                        nativeBinding.set(NativeMapDynamicBinding(view, ready))
                                    }
                                }
                                creationProbe?.record(NativeMapCreationEvent.HARNESS_GET_MAP_ASYNC_RETURN,System.identityHashCode(view))
                            }
                        }
                    }
                    nativeBinding.get()?.let { it.view === nativeView.get() && it.view.isShown } == true
                }
                val binding = requireNotNull(nativeBinding.get())
                evidence = NativeMapDynamicEvidence(compose, binding.view, binding.map, nativeWindow.get(), scenario, exposure.get(),openingCamera) { controls.layer }
                evidenceReadyAt=SystemClock.elapsedRealtime()
                waitFor("OSM preselected without an IGN request or a second view") { controls.layer == MapLayer.OSM.title }
            } catch (failure: Throwable) {
                publishOpeningSetupFailure("init",failure)
                exposure.get()?.load?.close(); scene.close(); throw failure
            }
        }

        private fun openingSetupTiming():JSONObject=JSONObject()
            .put("request_origin",exposure.get()?.elapsedMs ?: JSONObject.NULL)
            .put("set_content_dispatch",setContentDispatchAt)
            .put("set_content_main_entered",setContentMainAt)
            .put("set_content_return",setContentReturnAt)
            .put("first_map_view_found",firstMapViewFoundAt.get())
            .put("map_async_ready",mapAsyncReadyAt.get())
            .put("evidence_and_listeners_ready",evidenceReadyAt)
            .put("first_pulse_entered",firstPulseAt)

        /** The existing ten-second pixel window or creation timeout supplies this horizon.
         * Raw APP/HARNESS events remain separate; elapsed wall time is not an APP-ready verdict. */
        private fun appCreationObservation():JSONObject {
            val trace=creationProbe ?: return JSONObject().put("status","DISABLED")
                .put("automatic_app_verdict","UNASSESSED").put("app_target_admitted",false)
            val observedThrough=SystemClock.elapsedRealtimeNanos()
            val snapshot=trace.snapshot()
            val capturedAt=SystemClock.elapsedRealtimeNanos()
            val requestedAt=appCreationRequestNanos
            val horizonElapsed=requestedAt>0 && observedThrough-requestedAt>=5_000_000_000L
            return JSONObject().put("status",if(horizonElapsed)"FIXED_HORIZON_ELAPSED" else "INCOMPLETE_FIXED_HORIZON")
                .put("diagnostic_only",true).put("automatic_app_verdict","UNASSESSED").put("app_target_admitted",false)
                .put("request_origin_elapsed_realtime_ns",requestedAt.takeIf {it>0} ?: JSONObject.NULL)
                .put("deadline_elapsed_realtime_ns",if(requestedAt>0)requestedAt+5_000_000_000L else JSONObject.NULL)
                .put("observed_through_elapsed_realtime_ns",observedThrough)
                .put("trace_snapshot_captured_at_elapsed_realtime_ns",capturedAt)
                .put("five_second_horizon_elapsed",horizonElapsed)
                .put("observed_view_identity",firstViewIdentity.get().takeIf {firstMapViewFoundAt.get()>0} ?: JSONObject.NULL)
                .put("app_and_harness_separate",true).put("surface_callbacks_not_interposed",true)
                .put("trace",NativeMapCreationFailureDiagnostics.creationTrace(snapshot))
        }

        private fun publishOpeningSetupFailure(stage:String,failure:Throwable) {
            // Terminal diagnostics only; preserve the original failure if reporting fails.
            runCatching {
                val terminal=JSONObject().put("kind","cw080_opening_setup_terminal")
                    .put("terminal_setup_diagnostics_only",true).put("setup_stage",stage)
                    .put("failure_class",failure.javaClass.name)
                    .put("terminal_diagnostics_complete",false).put("opening_targets_admitted",false)
                    .put("source_sha",args.getString("nativeSourceSha"))
                    .put("run",args.getString("nativeMapDynamicRun")).put("scenario",scenario)
                    .put("opening_setup_elapsed_realtime_ms",openingSetupTiming())
                    .put("app_creation_observation",appCreationObservation())
                    .put("first_capture_elapsed_realtime_ms",if(evidenceReadyAt>0)evidence.firstCaptureTiming() else JSONObject.NULL)
                if(stage=="init" && mapAsyncReadyAt.get()==0L && failure is IllegalStateException &&
                    failure.message=="CW065_TIMEOUT: native map creation") {
                    val app=InstrumentationRegistry.getInstrumentation().targetContext
                    terminal.put("java_creation_failure_diagnostic",try {
                        val diagnostic=NativeMapCreationFailureDiagnostics.capture(app,openingHost.get(),nativeWindow.get(),nativeView.get(),
                            firstViewIdentity.get().takeIf {firstMapViewFoundAt.get()>0},viewsBeforeHost,destroyedBeforeHost,
                            NativeMapDiagnostics.created.get(),NativeMapDiagnostics.destroyed.get(),environmentBeforeHost,creationProbe) {
                                openingHost.get()?.lifecycle?.currentState?.name
                            }
                        NativeMapCreationFailureDiagnostics.save(app,args.getString("nativeSourceSha").orEmpty(),
                            args.getString("nativeMapDynamicRun").orEmpty(),scenario,diagnostic)
                    } catch(_:Exception) {JSONObject().put("status","DIAGNOSTIC_UNAVAILABLE")})
                }
                InstrumentationRegistry.getInstrumentation().sendStatus(0,Bundle().apply {putString("cw065",terminal.toString())})
            }
        }

        fun open(extra: JSONObject = JSONObject(), alreadySeenZone: Boolean = false): JSONObject {
            try {
            evidence.begin("opening", existingStyle = false)
            // Observe the actual default-on opening, including an already available cache.
            // The clock started before the first MapView, with no warmup or late consent click.
            firstPulseAt=SystemClock.elapsedRealtime()
            evidence.pulse(advanceComposeFrame=false)
            // Observe all ten real seconds, including after a complete SDK callback or a
            // missed deadline. The evidence is flushed before any assertion can terminate it.
            while (evidence.phaseElapsedMs() < NativeOpeningRasterPixels.WINDOW_MS) {
                evidence.pulse(); Thread.sleep(16)
            }
            val observation = evidence.report(extra.put("following", false)
                .put("network",if(offlineMode)"airplane_mode_cached_geography_only" else "production_guarded_osm").put("already_seen_zone", alreadySeenZone)
                .put("camera_restore_read_in_opening_clock",reopenMode).put("camera_restore_read_ms",cameraReadMs)
                .put("opening_setup_elapsed_realtime_ms",openingSetupTiming())
                .put("app_creation_observation",appCreationObservation())
                .put("fixture_online_permission_argument",online.value)
                .put("fixture_network_available_argument",true))
            assertTrue("CW068: the real ten-second pixel window was not completed", observation.getBoolean("pixel_observation_window_complete"))
            assertEquals("Native loading failed during opening", 0L, evidence.snapshot().failures)
            return observation
            } catch(failure:Throwable) {
                publishOpeningSetupFailure("opening",failure)
                throw failure
            }
        }

        fun baselineObservation():JSONObject=requireNotNull(previousProcessBaseline) {"CW080_PREVIOUS_PROCESS_BASELINE_REQUIRED"}
            .getJSONObject("observation")

        fun persistVisibleCameraBaseline(observation:JSONObject) {
            check(reopenMode && !afterProcessDeath)
            check(Looper.myLooper()!=Looper.getMainLooper()) {"CW080_CAMERA_WRITE_MUST_BE_OFF_MAIN"}
            val confirmed=evidence.confirmedCamera()
            val expected=requireNotNull(openingCamera)
            check(expected.matches(confirmed.latitude,confirmed.longitude,confirmed.zoom,confirmed.bearing,confirmed.tilt,true))
            var terminalMatches=false
            scene.onActivity {
                val current=nativeBinding.get().map.cameraPosition
                terminalMatches=confirmed.matches(current.target?.latitude,current.target?.longitude,
                    current.zoom,current.bearing,current.tilt,true)
            }
            check(terminalMatches) {"CW080_CAMERA_CHANGED_AFTER_LAST_CONFIRMED_PIXEL"}
            val store=requireNotNull(cameraStore)
            val actual=OutdoorCameraPose(GeoPoint(confirmed.latitude,confirmed.longitude),confirmed.zoom,confirmed.bearing,confirmed.tilt)
            check(store.saveCamera(requireNotNull(cameraAccess),OutdoorCameraSnapshot(actual,privateViewport=false))) {
                "CW080_CAMERA_PUBLICATION_NOT_ACKNOWLEDGED"
            }
            val roundTrip=requireNotNull(store.openCamera(cameraContext).snapshot)
            check(!roundTrip.privateViewport && roundTrip.pose==actual) {"CW080_CAMERA_ROUNDTRIP_NOT_EXACT"}
            val writerDiagnostic=try {NativeMapCacheDiagnostics.afterWriter(InstrumentationRegistry.getInstrumentation().targetContext)}
                catch(_:Exception) {JSONObject().put("schema","d50-after-writer-cache-v1").put("status","DIAGNOSTIC_UNAVAILABLE")}
            observation.put("after_writer_cache_inventory",NativeMapCacheDiagnostics.save(evidence.folder,
                "after-writer-cache-inventory.json",writerDiagnostic))
            evidence.saveBaseline(observation.put("encrypted_camera_snapshot_saved",true),cameraContext,confirmed)
        }

        fun forgetAcceptedFixtureCamera() {
            check(afterProcessDeath)
            check(Looper.myLooper()!=Looper.getMainLooper()) {"CW080_CAMERA_CLEANUP_MUST_BE_OFF_MAIN"}
            check(requireNotNull(cameraStore).forgetCamera(requireNotNull(cameraAccess))) {"CW080_SCOPED_CAMERA_CLEANUP_REFUSED"}
            // Only this lease's public synthetic document. Preserve baseline/metrics/PNGs,
            // the product's Outdoor documents and every SDK/content cache unchanged.
            File(evidence.folder,"camera-cleanup.json").writeText(JSONObject().put("camera_context",cameraContext)
                .put("removed_only_owned_fixture_camera",true).put("cleanup_modified_cache",false).toString())
        }

        private fun requireAirplaneOffline() {
            check(args.getString("nativeMapOfflineProcessReopen")=="true") {"D50_OFFLINE_PROCESS_REOPEN_OPT_IN_REQUIRED"}
            val app=InstrumentationRegistry.getInstrumentation().targetContext
            check(Settings.Global.getInt(app.contentResolver,Settings.Global.AIRPLANE_MODE_ON,0)==1) {"D50_EXTERNAL_AIRPLANE_MODE_REQUIRED"}
            check(app.getSystemService(ConnectivityManager::class.java).activeNetwork==null) {"D50_NO_ACTIVE_NETWORK_REQUIRED"}
        }

        fun assertOfflineNetwork(observation:JSONObject) {
            requireAirplaneOffline()
            assertTrue("D50: SDK execute-attempt counter unavailable",observation.getBoolean("sdk_http_request_counter_valid"))
            assertEquals("D50: offline cached geography enqueued an SDK HTTP request",0L,observation.getLong("sdk_http_requests_started"))
        }

        fun hotReturn():JSONObject {
            val view=nativeView.get()
            val map=nativeBinding.get().map
            val pid=Process.myPid()
            val created=NativeMapDiagnostics.created.get()
            scene.moveToState(Lifecycle.State.CREATED)
            evidence.begin("hot-return",existingStyle=true)
            var first=true
            fun observeVisible() {
                if(evidence.phaseElapsedMs()>=NativeOpeningRasterPixels.WINDOW_MS)return
                var visible=false
                InstrumentationRegistry.getInstrumentation().runOnMainSync {
                    visible=view.isShown && view.hasWindowFocus() && view.windowToken==nativeWindow.get().decorView.windowToken
                }
                if(visible) {
                    evidence.pulse(advanceComposeFrame=!first)
                    first=false
                } else compose.mainClock.advanceTimeByFrame()
            }
            try {
                // Keep observing while ActivityScenario awaits idleness, rather than
                // attaching the collector only after the foreground transition ends.
                scene.moveToState(Lifecycle.State.RESUMED) {
                    check(evidence.phaseElapsedMs()<NativeOpeningRasterPixels.WINDOW_MS) {
                        "D50_HOT_RETURN_RESUME_EXCEEDED_OBSERVATION_WINDOW"
                    }
                    observeVisible()
                }
                check(evidence.phaseElapsedMs()<NativeOpeningRasterPixels.WINDOW_MS) {
                    "D50_HOT_RETURN_RESUME_EXCEEDED_OBSERVATION_WINDOW"
                }
                while(evidence.phaseElapsedMs()<NativeOpeningRasterPixels.WINDOW_MS) {
                    observeVisible();Thread.sleep(16)
                }
                val result=evidence.report(JSONObject().put("comparison","same_live_activity_map_view_after_background")
                    .put("opening_target","D50_hot_return_strict_300ms").put("same_process",Process.myPid()==pid)
                    .put("map_views_created_during_hot_return",NativeMapDiagnostics.created.get()-created))
                assertTrue("D50: hot-return observation window incomplete",result.getBoolean("pixel_observation_window_complete"))
                assertEquals(pid,Process.myPid())
                assertEquals("D50: hot return recreated a native view",created,NativeMapDiagnostics.created.get())
                InstrumentationRegistry.getInstrumentation().runOnMainSync {
                    check(nativeView.get()===view && nativeBinding.get().map===map && findMap(fixtureRoot.get())===view) {
                        "D50_HOT_RETURN_MUST_KEEP_THE_SAME_MAP_VIEW"
                    }
                }
                return result
            } catch(failure:Throwable) {
                publishOpeningSetupFailure("hot-return",failure)
                throw failure
            }
        }

        fun assertOpeningTargets(observation: JSONObject,target:NativeMapOpeningTarget=NativeMapOpeningTarget.COLD) {
            // Observation and independent gestures/cache baselines have already been
            // persisted. A missed strict target remains a JUnit failure, never a PASS.
            assertTrue("CW078: no non-uniform basemap in the calibrated opening viewport was observed before one second",
                observation.getBoolean("basemap_visible_before_1000ms"))
            if(target==NativeMapOpeningTarget.HOT_RETURN) assertTrue("D50: the live-app seen zone was not visible before 300ms",
                observation.getBoolean("seen_zone_visible_before_300ms"))
            val first=if(observation.isNull("first_visible_basemap_pixel_callback_ms"))null
                else observation.getLong("first_visible_basemap_pixel_callback_ms")
            assertTrue("D50: opening missed the strict ${target.deadlineMs}ms target",target.accepts(first))
        }

        fun enableLocation(enabled: Boolean) {
            compose.runOnIdle { locationEnabled.value = enabled }
            if (!enabled) waitFor("camera leaves follow mode") { !controls.following }
        }

        private fun fix(distanceM: Double) = OutdoorLocationState(
            OutdoorLocationStatus.ACTIVE, OutdoorLocationPermission.PRECISE,
            OutdoorLocationFix(GeoPoint(publicStart.lat,
                publicStart.lon + distanceM / (111_320.0 * cos(Math.toRadians(publicStart.lat)))),
                5.0, SystemClock.elapsedRealtimeNanos(), provider = "cw065-public-synthetic"))

        fun followForSixtySeconds(profile: JSONObject = JSONObject()) {
            compose.runOnIdle { location.value = fix(0.0); locationEnabled.value = true }
            waitFor("real follow mode enabled") { controls.following }
            evidence.begin("following-60s")
            val began = SystemClock.elapsedRealtime()
            var lastStep = -1L
            var updates = 0
            while (SystemClock.elapsedRealtime() - began < 60_000) {
                val step = (SystemClock.elapsedRealtime() - began) / 2_000
                if (step != lastStep) {
                    compose.runOnIdle { location.value = fix(step * 2.8) }
                    lastStep = step; updates++
                    check(controls.following) { "CW065_FOLLOW_MODE_WAS_LOST" }
                }
                evidence.pulse(); Thread.sleep(16)
            }
            compose.runOnIdle { location.value = fix(84.0) }; updates++
            pump(600)
            var target: GeoPoint? = null
            scene.onActivity { nativeBinding.get().map.cameraPosition.target?.let { target = GeoPoint(it.latitude, it.longitude) } }
            val moved = requireNotNull(target).let { RouteMath.distance(publicStart, it) }
            assertTrue("Synthetic movement did not reach the real native camera", moved in 40.0..200.0)
            val expected = GeoPoint(publicStart.lat,
                publicStart.lon + 84.0 / (111_320.0 * cos(Math.toRadians(publicStart.lat))))
            assertTrue("The native camera did not follow the final synthetic fix", RouteMath.distance(expected, requireNotNull(target)) <= 20.0)
            evidence.report(profile.put("following", true).put("synthetic_speed_mps", 1.4)
                .put("synthetic_duration_ms", 60_000).put("synthetic_distance_m", 84)
                .put("fix_count", updates).put("fix_interval_target_ms", 2_000))
        }

        fun panOneScreen(screen: Int) {
            evidence.begin("pan-screen-$screen")
            var before: GeoPoint? = null
            scene.onActivity { nativeBinding.get().map.cameraPosition.target?.let { before = GeoPoint(it.latitude, it.longitude) } }
            val input = AtomicReference<NativeMapTestTouchInput>()
            scene.onActivity { input.set(NativeMapTestTouchInput(nativeView.get(), compose)) }
            // Two half-screen tactile swipes = one viewport width, repeated for five screens.
            repeat(2) {
                val touch = input.get()
                touch.down(touch.width * .75f, touch.height * .5f)
                try {
                    repeat(16) {
                        Thread.sleep(32)
                        touch.moveBy(-touch.width / 32f, 0f)
                        evidence.pulse()
                    }
                } finally { touch.releaseAll() }
                pump(100)
            }
            settle("pan-screen-$screen", requireIdle = true)
            var changed = false
            var observedWidth = 0.0
            scene.onActivity { nativeBinding.get().map.cameraPosition.target?.let {
                changed = before != GeoPoint(it.latitude, it.longitude)
                val old = requireNotNull(before)
                val oldPixel = nativeBinding.get().map.projection.toScreenLocation(LatLng(old.lat, old.lon))
                val newPixel = nativeBinding.get().map.projection.toScreenLocation(it)
                observedWidth = abs(oldPixel.x - newPixel.x).toDouble() / nativeView.get().width
            } }
            assertTrue("Long pan did not move the actual native camera", changed)
            evidence.report(JSONObject().put("following", false).put("screen_index", screen)
                .put("requested_touch_distance_in_viewport_widths", 1.0)
                .put("observed_camera_shift_in_viewport_widths", observedWidth))
        }

        fun zoomOutOneLevel(level: Int) {
            evidence.begin("zoom-out-$level")
            var before = 0.0
            scene.onActivity { before = nativeBinding.get().map.cameraPosition.zoom }
            compose.onNodeWithTag("cw065-zoom-out").performClick()
            settle("zoom-out-$level", requireIdle = true)
            var after = 0.0
            scene.onActivity { after = nativeBinding.get().map.cameraPosition.zoom }
            assertTrue("Real native camera did not zoom out", before - after > .8)
            evidence.report(JSONObject().put("following", false).put("zoom_out_index", level)
                .put("actual_zoom_delta", before - after))
        }

        private fun settle(label: String, requireIdle: Boolean = false) {
            val began = SystemClock.elapsedRealtime()
            waitFor("settled $label", 60_000) {
                evidence.pulse()
                val s = evidence.snapshot()
                s.styleReady && s.fullFrames > 0 && GuardedMapResources.activeRequests == 0 &&
                    (!requireIdle || evidence.cameraSettledSincePhase()) &&
                    SystemClock.elapsedRealtime() - began >= 500
            }
            assertEquals("Native loading failed during $label", 0L, evidence.snapshot().failures)
        }

        private fun pump(milliseconds: Long) {
            val until = SystemClock.elapsedRealtime() + milliseconds
            while (SystemClock.elapsedRealtime() < until) { evidence.pulse(); Thread.sleep(16) }
        }

        private fun waitFor(label: String, timeout: Long = 60_000, condition: () -> Boolean) {
            val until = SystemClock.elapsedRealtime() + timeout
            while (!condition()) {
                check(SystemClock.elapsedRealtime() < until) { "CW065_TIMEOUT: $label" }
                compose.mainClock.advanceTimeByFrame(); Thread.sleep(16)
            }
        }

        override fun close() { try { evidence.close() } finally { scene.close() } }
    }

    private fun findMap(view: View): MapView? {
        if (view is MapView) return view
        if (view is ViewGroup) for (index in 0 until view.childCount) findMap(view.getChildAt(index))?.let { return it }
        return null
    }
}
