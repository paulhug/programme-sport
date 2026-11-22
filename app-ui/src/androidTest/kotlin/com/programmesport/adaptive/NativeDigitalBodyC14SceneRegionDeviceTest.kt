package com.programmesport.adaptive

import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.test.core.app.ActivityScenario
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.time.Instant
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** C14 first useful image, per Claude 06/11: actual silhouette drawing followed by
 * Android's hardware frame commit, before composing the details. Same fixture/actions/clock,
 * no ART sampler, warmup or layer replay. This boundary deliberately differs from the old
 * full-semantics-ready receipts; it is swap-chain submission, not physical photon timing. */
@RunWith(AndroidJUnit4::class)
class NativeDigitalBodyC14SceneRegionDeviceTest {
    @get:Rule val compose=createEmptyComposeRule()
    companion object {
        const val METHOD="syntheticBodySceneAndRegionMonotonicReceiptWithoutLayerReplay"
        const val SUITE="com.programmesport.adaptive.NativeDigitalBodyC14SceneRegionDeviceTest"
        const val OPT_IN="nativeD20BodyC14Timing"
        const val VALUE="scene-region-unprofiled-v1"
    }

    @Test fun syntheticBodySceneAndRegionMonotonicReceiptWithoutLayerReplay() {
        val instrumentation=InstrumentationRegistry.getInstrumentation()
        val args=InstrumentationRegistry.getArguments()
        check(args.getString("class")=="$SUITE#$METHOD" && args.getString(OPT_IN)==VALUE &&
            args.getString(NativeDigitalBodyC14DeviceTest.OPT_IN)==NativeDigitalBodyC14DeviceTest.VALUE) {
            "D20_BODY_C14_SCENE_REGION_EXACT_SELECTION_AND_OPT_INS_REQUIRED"
        }
        val runId=args.getString("nativeBodyC14RunId").orEmpty()
        check(runId.matches(Regex("[A-Za-z0-9][A-Za-z0-9_-]{0,63}"))) {"BODY_C14_CONTROLLED_RUN_ID_REQUIRED"}
        requireNativeD20Fixture() // Before Activity, anatomy initialization, or fixture creation; no Debug fallback.
        val source=args.getString("nativeSourceSha").orEmpty() // Already checked against both installed APKs and marker.
        val startedUtc=Instant.now().toString()
        val display=instrumentation.targetContext.resources.displayMetrics
        val context=JSONObject().put("model",Build.MODEL.filter {it.code in 32..126}.take(80))
            .put("sdk",Build.VERSION.SDK_INT).put("widthPx",display.widthPixels).put("heightPx",display.heightPixels)
            .put("densityDpi",display.densityDpi)
            .put("fontScale",instrumentation.targetContext.resources.configuration.fontScale.toDouble())
        val world=nativeDigitalBodyC14World()
        val activities=world.activities
        val sessions=world.sessions
        val anatomy=requireNotNull(world.anatomy)
        val sets=activities.sumOf {it.sets.size}
        check(activities.size==74 && sessions.size==74 && sets==220) {"BODY_C14_UNCHANGED_WORLD_REQUIRED"}
        val receipts=JSONArray()
        val firstScene=java.util.concurrent.atomic.AtomicReference<BodyFirstImage?>()
        val firstRegion=java.util.concurrent.atomic.AtomicReference<BodyFirstImage?>()
        var stage="scene"
        var measurementsComplete=false
        var cleanupComplete=false
        var failureClass:String?=null
        var failure:Throwable?=null
        // Existing ui-test-manifest ComponentActivity is inherited by D20 from debugImplementation.
        // MainActivity is deliberately never launched: it would create the real AppModel/repository.
        val scene=ActivityScenario.launch(ComponentActivity::class.java)
        fun exists(tag:String)=compose.onAllNodesWithTag(tag,useUnmergedTree=true).fetchSemanticsNodes(atLeastOneRootRequired=false).isNotEmpty()
        fun ready()=!exists("digital-body-reading") && (exists("body-summary") || exists("body-empty")) && !exists("digital-body-error")
        fun measure(kind:String,limitMs:Long,action:()->Unit) {
            stage=kind
            val autoAdvance=compose.mainClock.autoAdvance
            compose.mainClock.autoAdvance=false
            val started=SystemClock.elapsedRealtimeNanos()
            val first=if(kind=="scene") firstScene else firstRegion
            var actionReturnedAfterNs=0L
            var observedFramePumps=0
            var observationIdleWaitNs=0L
            try {
                action()
                actionReturnedAfterNs=SystemClock.elapsedRealtimeNanos()-started
                // Observe each actual Android drawing pass. Advancing to global Compose
                // idleness would skip the deliberately minimal intermediate image.
                compose.waitUntil(timeoutMillis=30_000) {
                    if(first.get()==null) {
                        compose.mainClock.advanceTimeByFrame()
                        observedFramePumps++
                        val idleStarted=SystemClock.elapsedRealtimeNanos()
                        compose.waitForIdle()
                        observationIdleWaitNs+=SystemClock.elapsedRealtimeNanos()-idleStarted
                    }
                    first.get()!=null
                }
            } finally { compose.mainClock.autoAdvance=autoAdvance }
            val image=requireNotNull(first.get())
            check(image.frame.hardwareCommitted && image.frame.silhouette && !image.detailsComposed) {
                "BODY_C14_HARDWARE_COMMITTED_MINIMAL_SILHOUETTE_REQUIRED"
            }
            val elapsed=image.frame.committedElapsedNs-started
            check(elapsed>=0 && image.frame.drawFinishedNs>=image.frame.drawStartedNs) {
                "BODY_C14_STALE_OR_REVERSED_IMAGE_REQUIRED_REJECTED"
            }
            receipts.put(JSONObject().put("stage",kind).put("elapsedNs",elapsed).put("targetMs",limitMs)
                .put("belowTargetUpperBound",elapsed<limitMs*1_000_000L)
                .put("hardwareFrameCommitted",true).put("silhouetteDrawn",true).put("detailsComposedAtImage",false)
                .put("drawDurationNs",image.frame.drawFinishedNs-image.frame.drawStartedNs)
                // Diagnostic only. These can overlap the image interval (a hardware callback
                // can precede action() returning); never subtract them from acceptance timing.
                .put("harnessObservation",JSONObject().put("actionReturnedAfterNs",actionReturnedAfterNs)
                    .put("framePumps",observedFramePumps).put("idleWaitNs",observationIdleWaitNs)
                    .put("additiveWithImageTiming",false))
                .put("selectedRegion",image.region ?: JSONObject.NULL))
        }
        try {
            measure("scene",150,{
                scene.onActivity {activity->activity.setContent {MaterialTheme {
                    var region by remember {mutableStateOf<String?>(null)}
                    DigitalBody2027(world,region,{region=it},{},onFirstImage={image->
                        (if(image.region==null) firstScene else firstRegion).compareAndSet(null,image)
                    },openPlan={})
                }}}
            })
            // Details are a separate functional check, outside the first-image timing.
            compose.waitUntil(30_000) {exists("body-details") && ready()}
            // The fixture starts on LOAD. Never invoke LOADS or replay its acquired gesture.
            check(compose.onNodeWithTag("body-layer-LOAD",useUnmergedTree=true).fetchSemanticsNode()
                .config.getOrElseNullable(SemanticsProperties.StateDescription) {null}=="affichée")
            // Use the real visible region row and its existing click handler, never an injected region state.
            val canonicalRegionTags=anatomy.taxonomy.broadRegions.map {"body-region-${it.id.value}"}.toSet()
            val matcher=SemanticsMatcher("canonical clickable body region row") {node->
                node.config.getOrElseNullable(SemanticsProperties.TestTag) {null} in canonicalRegionTags &&
                    node.config.getOrElseNullable(SemanticsProperties.Role) {null}==Role.Button
            } and hasClickAction()
            compose.waitUntil(30_000) { ready() }
            // Real scrolling to the same canonical row remains outside the measured gesture.
            compose.onNodeWithTag("digital-body").performScrollToNode(matcher)
            val region=compose.onAllNodes(matcher,useUnmergedTree=true).onFirst()
            region.performScrollTo()
            measure("region",100,{region.performTouchInput {click()}})
            compose.waitUntil(30_000) {exists("region-sheet") && exists("region-title")}
            measurementsComplete=true
        } catch(error:Throwable) {
            failure=error
            failureClass=error.javaClass.name
            throw error
        } finally {
            // Observe before our own close: cleanup success alone does not establish a crash.
            val lifecycleBeforeCleanup=runCatching {scene.state.name}.getOrDefault("UNAVAILABLE")
            try {
                scene.close()
                cleanupComplete=true
            } catch(cleanup:Throwable) {
                val original=failure
                if(original!=null)original.addSuppressed(cleanup) else {
                    failureClass=cleanup.javaClass.name
                    throw cleanup
                }
            } finally {
                val receipt=JSONObject().put("contract","c14-first-useful-image-v2").put("synthetic",true)
                    .put("fixture",NativeDigitalBodyC14DeviceTest.VALUE)
                    .put("collectorProfilingEnabled",false).put("acceptanceTiming",true).put("layerMeasured",false)
                    .put("regionPreparation","initial_LOAD_no_layer_gesture_not_a_paired_comparison_with_previous_three_gesture_run")
                    .put("lifecycleBeforeCleanup",lifecycleBeforeCleanup)
                    .put("failureClass",failureClass ?: JSONObject.NULL)
                    .put("completed",measurementsComplete && cleanupComplete).put("cleanupComplete",cleanupComplete).put("lastStage",stage)
                    .put("source",source).put("runId",runId).put("startedUtc",startedUtc).put("finishedUtc",Instant.now().toString())
                    .put("context",context)
                    .put("clock","SystemClock.elapsedRealtimeNanos").put("boundary","action-call to hardware frame commit of minimal silhouette and known facts; details composed afterwards")
                    .put("comparableWithFullSemanticsV1",false)
                    .put("composeClock","one frame at a time until hardware commit; automatic for deferred details")
                    .put("activities",activities.size).put("sessions",sessions.size).put("sets",sets).put("sceneColdStart",false)
                    .put("devicePerformanceVisa",false).put("metrics",receipts)
                instrumentation.sendStatus(0,Bundle().apply {putString("nativeBodyC14SceneRegionReceipt",receipt.toString())})
            }
        }
    }
}
