package com.programmesport.adaptive

import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.os.Trace
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.time.Instant
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Diagnostic-only scene + region. The acquired layer gesture is never invoked.
 * ART captures managed threads; Window.FrameMetrics supplies rendering durations, not native C++ stacks. */
@RunWith(AndroidJUnit4::class)
class NativeDigitalBodyC14ProfileDeviceTest {
    @get:Rule val compose = createEmptyComposeRule()
    companion object {
        const val METHOD = "profileSyntheticBodySceneAndRegionWithoutRepeatingTheLayerGesture"
        const val SUITE = "com.programmesport.adaptive.NativeDigitalBodyC14ProfileDeviceTest"
        const val OPT_IN = "nativeD20BodyC14Profile"
        const val VALUE = "scene-region-art-frames-v1"
    }
    @Test fun profileSyntheticBodySceneAndRegionWithoutRepeatingTheLayerGesture() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val args = InstrumentationRegistry.getArguments()
        check(args.getString("class") == "$SUITE#$METHOD" && args.getString(OPT_IN) == VALUE &&
            args.getString(NativeDigitalBodyC14DeviceTest.OPT_IN) == NativeDigitalBodyC14DeviceTest.VALUE) {
            "C14_PROFILE_EXACT_D20_SELECTION_AND_OPT_INS_REQUIRED"
        }
        val run = args.getString("nativeBodyC14RunId").orEmpty()
        check(run.matches(Regex("[A-Za-z0-9][A-Za-z0-9_-]{0,63}"))) { "BODY_C14_CONTROLLED_RUN_ID_REQUIRED" }
        requireNativeD20Fixture() // Before files, Activity, catalogue or profile allocation; no Debug fallback.
        val source = args.getString("nativeSourceSha").orEmpty()
        val folder = File(instrumentation.targetContext.noBackupFilesDir, "native-body-c14-profile-v1/$source/$run")
        check(!folder.exists() && folder.mkdirs()) { "C14_PROFILE_FOLDER_MUST_BE_FRESH" }
        val display = instrumentation.targetContext.resources.displayMetrics
        val context = JSONObject().put("model", Build.MODEL.filter { it.code in 32..126 }.take(80))
            .put("sdk", Build.VERSION.SDK_INT).put("widthPx", display.widthPixels).put("heightPx", display.heightPixels)
            .put("densityDpi", display.densityDpi)
            .put("fontScale", instrumentation.targetContext.resources.configuration.fontScale.toDouble())
        val world = nativeDigitalBodyC14World()
        val anatomy = requireNotNull(world.anatomy)
        check(world.activities.size == 74 && world.sessions.size == 74 && world.activities.sumOf { it.sets.size } == 220)
        val measurements = JSONArray()
        val startedUtc = Instant.now().toString()
        var stage = "profile-setup"
        var completed = false
        var cleanupComplete = false
        var failure: Throwable? = null
        val profile = NativeBodyC14DiagnosticProfile(folder)
        var scene: ActivityScenario<ComponentActivity>? = null
        fun exists(tag: String) = compose.onAllNodesWithTag(tag, useUnmergedTree = true)
            .fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty()
        fun ready() = !exists("digital-body-reading") && (exists("body-summary") || exists("body-empty")) && !exists("digital-body-error")
        fun measure(kind: String, limitMs: Long, action: () -> Unit, condition: () -> Boolean) {
            stage = kind
            profile.start(kind) // Sampling starts before the gesture; no body warmup or measured-clock change.
            Trace.beginSection("D20-C14-$kind")
            val nanoStart = System.nanoTime()
            val started = SystemClock.elapsedRealtimeNanos()
            var ended = started
            var nanoEnd = nanoStart
            var stageFailure: Throwable? = null
            try {
                action()
                compose.waitUntil(timeoutMillis = 30_000, condition = condition)
                ended = SystemClock.elapsedRealtimeNanos()
                nanoEnd = System.nanoTime()
                val elapsed = ended - started
                measurements.put(JSONObject().put("stage", kind).put("elapsedNs", elapsed).put("targetMs", limitMs)
                    .put("belowTargetUpperBound", elapsed < limitMs * 1_000_000L))
            } catch (error: Throwable) { stageFailure = error; throw error }
            finally {
                if (ended == started) { ended = SystemClock.elapsedRealtimeNanos(); nanoEnd = System.nanoTime() }
                try { profile.finish(kind, started, ended, nanoStart, nanoEnd) }
                catch (cleanup: Throwable) { if (stageFailure != null) stageFailure!!.addSuppressed(cleanup) else throw cleanup }
                finally { Trace.endSection() }
            }
        }
        try {
            val activeScene = ActivityScenario.launch(ComponentActivity::class.java)
            scene = activeScene
            activeScene.onActivity { activity -> profile.attach(activity.window, activity) }
            measure("scene", 150, {
                activeScene.onActivity { activity -> activity.setContent { MaterialTheme {
                    var region by remember { mutableStateOf<String?>(null) }
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        DigitalBody2027(world, region, { region = it }, {}, openPlan = {})
                    }
                } } }
            }, { ready() })
            // Use the initial LOAD state. No LOADS gesture or LOADS→LOAD preparation replay.
            check(compose.onNodeWithTag("body-layer-LOAD", useUnmergedTree = true).fetchSemanticsNode()
                .config.getOrElseNullable(SemanticsProperties.StateDescription) { null } == "affichée")
            val canonicalRegionTags = anatomy.taxonomy.broadRegions.map { "body-region-${it.id.value}" }.toSet()
            val matcher = SemanticsMatcher("canonical clickable body region row") { node ->
                node.config.getOrElseNullable(SemanticsProperties.TestTag) { null } in canonicalRegionTags &&
                    node.config.getOrElseNullable(SemanticsProperties.Role) { null } == Role.Button
            } and hasClickAction()
            compose.waitUntil(30_000) { ready() && compose.onAllNodes(matcher, useUnmergedTree = true)
                .fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty() }
            val region = compose.onAllNodes(matcher, useUnmergedTree = true).onFirst()
            region.performScrollTo() // Preparation outside the measured gesture, as in the original fixture.
            measure("region", 100, { region.performTouchInput { click() } }, { exists("region-sheet") && exists("region-title") })
            completed = true
        } catch (error: Throwable) { failure = error; throw error }
        finally {
            try { scene?.close() }
            catch (cleanup: Throwable) { if (failure != null) failure!!.addSuppressed(cleanup) else { failure = cleanup; throw cleanup } }
            finally {
                try { profile.close(); cleanupComplete = true }
                catch (cleanup: Throwable) { if (failure != null) failure!!.addSuppressed(cleanup) else { failure = cleanup; throw cleanup } }
                finally {
                    val receipt = JSONObject().put("contract", "c14-scene-region-profile-v1").put("source", source).put("runId", run)
                        .put("synthetic", true).put("activities", world.activities.size).put("sessions", world.sessions.size).put("sets", 220)
                        .put("context", context).put("profileDirectory", "no_backup/native-body-c14-profile-v1/$source/$run")
                        .put("startedUtc", startedUtc).put("finishedUtc", Instant.now().toString()).put("lastStage", stage)
                        .put("completed", completed && cleanupComplete).put("cleanupComplete", cleanupComplete)
                        .put("failureClass", failure?.javaClass?.name ?: JSONObject.NULL).put("diagnosticOnly", true)
                        .put("devicePerformanceVisa", false).put("acceptanceTiming", false).put("observerOverheadPresent", true)
                        .put("oracleClock", "SystemClock.elapsedRealtimeNanos").put("oracleBoundary", "action-call to Compose semantics-ready; harness overhead included")
                        .put("regionPreparation", "initial_LOAD_no_layer_gesture_not_a_paired_comparison_with_previous_three_gesture_run")
                        .put("sceneColdStart", false).put("layerMeasured", false).put("metrics", measurements).put("profile", profile.receipt())
                    instrumentation.sendStatus(0, Bundle().apply { putString("nativeBodyC14ProfileReceipt", receipt.toString()) })
                }
            }
        }
    }
}
