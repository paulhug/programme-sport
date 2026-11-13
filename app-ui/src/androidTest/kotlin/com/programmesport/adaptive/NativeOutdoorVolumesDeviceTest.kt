package com.programmesport.adaptive

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.programmesport.GeoPoint
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.maps.MapLibreMap
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

/** Collector through the real Main/Explorer/search UI. A green collector is NEVER a visual/GPU approval. */
@RunWith(AndroidJUnit4::class)
class NativeOutdoorVolumesDeviceTest {
    private lateinit var identity:JSONObject
    @get:Rule(order=0) val admission=object:ExternalResource() {
        override fun before() {
            val args=InstrumentationRegistry.getArguments()
            check(args.getString("class")=="com.programmesport.adaptive.NativeOutdoorVolumesDeviceTest#collectNativePerspectiveAndSameCameraVolumeIsolationForReview")
            check(args.getString("nativeMapVolumeRun").orEmpty().matches(Regex("[a-z0-9][a-z0-9-]{7,39}")))
            identity=NativeOutdoorVolumesEvidence.provenance()
        }
    }
    @get:Rule(order=1) val compose=createAndroidComposeRule<MainActivity>()

    @Test fun collectNativePerspectiveAndSameCameraVolumeIsolationForReview() {
        val instrumentation=InstrumentationRegistry.getInstrumentation();val args=InstrumentationRegistry.getArguments()
        check(args.getString("class")=="com.programmesport.adaptive.NativeOutdoorVolumesDeviceTest#collectNativePerspectiveAndSameCameraVolumeIsolationForReview")
        val source=args.getString("nativeSourceSha")!!;val run=args.getString("nativeMapVolumeRun").orEmpty()
        check(run.matches(Regex("[a-z0-9][a-z0-9-]{7,39}")))
        val directory=File(instrumentation.targetContext.noBackupFilesDir,"native-volumes-v1/$source/$run")
        check(!directory.exists() && directory.mkdirs()) {"FRESH_EVIDENCE_DIRECTORY_REQUIRED"}
        val captures=JSONArray();val receipt=JSONObject().put("schema","native-main-volume-isolation-v1")
            .put("identity",identity).put("run",run).put("public_query","Place des Terreaux, Lyon")
            .put("collector_status","COLLECTING").put("gpu_verdict","NON_QUALIFIED_PENDING_VISUAL_REVIEW")
            .put("labels_avoid_marker_verdict","NON_QUALIFIED_PENDING_VISUAL_REVIEW").put("captures",captures)
        val images=mutableListOf<NativeOutdoorVolumesEvidence.Image>()
        var witness:NativeOutdoorVolumesEvidence?=null
        try {
            // Never replace Main's content, instantiate a test MapView, inject a route or set synthetic tiles.
            compose.onNodeWithTag("nav-map").performClick()
            compose.onNodeWithTag("outdoor-search").performClick()
            compose.onNodeWithTag("outdoor-search-field").performTextReplacement("Place des Terreaux, Lyon")
            val vm=NativeOutdoorVolumesEvidence.main {ViewModelProvider(compose.activity)[AppModel::class.java]}
            NativeOutdoorVolumesEvidence.await("PUBLIC_REAL_GEOCODING_RESULT") {
                vm.routeController.state.value.places.count {it.label.contains("Terreaux",true) && publicLyon(it.point)}==1
            }
            val selected=vm.routeController.state.value.places.single {it.label.contains("Terreaux",true) && publicLyon(it.point)}
            receipt.put("selected_public_source",JSONObject().put("label",selected.label)
                .put("lat",selected.point.lat).put("lon",selected.point.lon).put("result_key",PlaceSearchSelection.key(selected)))
            compose.onNodeWithText(PlaceSearchPresentation.name(selected)).performClick()
            compose.onNodeWithTag("outdoor-search-place").assertExists()
            compose.onNodeWithTag("outdoor-search-place-dismiss").performClick()
            val native=NativeOutdoorVolumesEvidence.main {
                val maps=NativeOutdoorVolumesEvidence.maps(compose.activity.window.decorView).filter {it.isAttachedToWindow}
                check(maps.size==1 && maps.single().isShown) {"EXACTLY_ONE_ACTUAL_NATIVE_MAP_NO_CANVAS"}
                maps.single()
            }
            val mapped=AtomicReference<MapLibreMap>();val ready=CountDownLatch(1)
            NativeOutdoorVolumesEvidence.main {native.getMapAsync {mapped.set(it);ready.countDown()}}
            check(ready.await(10,TimeUnit.SECONDS)) {"REAL_MAPLIBRE_READY_REQUIRED"}
            val map=mapped.get()
            NativeOutdoorVolumesEvidence.await("ACTUAL_SEARCH_CAMERA_AND_SELECTION") {NativeOutdoorVolumesEvidence.main {
                vm.routePlannerPrivateDraft.current.map.place.value==selected && vm.routePlannerPrivateDraft.current.map.pendingCenter==null &&
                    map.cameraPosition.target?.let {kotlin.math.abs(it.latitude-selected.point.lat)<1e-6 && kotlin.math.abs(it.longitude-selected.point.lon)<1e-6}==true
            }}
            witness=NativeOutdoorVolumesEvidence(compose.activity.window,native,map)
            val observed=checkNotNull(witness)
            fun perspective(threeD:Boolean) {
                val idleBefore=observed.idleCount()
                compose.onNodeWithTag("outdoor-layers-button").performClick()
                compose.onNodeWithText("OSM",substring=false).performScrollTo().performClick()
                compose.onNodeWithTag("map-perspective-${if(threeD)"3D" else "2D"}").performScrollTo().performClick()
                check(instrumentation.uiAutomation.injectInputEvent(android.view.KeyEvent(android.view.KeyEvent.ACTION_DOWN,android.view.KeyEvent.KEYCODE_BACK),true))
                check(instrumentation.uiAutomation.injectInputEvent(android.view.KeyEvent(android.view.KeyEvent.ACTION_UP,android.view.KeyEvent.KEYCODE_BACK),true))
                NativeOutdoorVolumesEvidence.await("REAL_LAYERS_SHEET_CLOSED") {
                    compose.onAllNodesWithTag("map-perspective-options").fetchSemanticsNodes().isEmpty()
                }
                NativeOutdoorVolumesEvidence.await("REAL_REQUESTED_PITCH_BEFORE_BENCH_ZOOM") {NativeOutdoorVolumesEvidence.main {
                    kotlin.math.abs(map.cameraPosition.tilt-(if(threeD)50.0 else 0.0))<1e-4 && map.style?.isFullyLoaded==true
                }}
                // Keep the actual selected public point; only bench zoom is changed via the real SDK.
                NativeOutdoorVolumesEvidence.main {map.moveCamera(CameraUpdateFactory.newCameraPosition(
                    CameraPosition.Builder(map.cameraPosition).zoom(17.0).build()))}
                NativeOutdoorVolumesEvidence.await("CAMERA_IDLE_AND_REQUESTED_PERSPECTIVE") {NativeOutdoorVolumesEvidence.main {
                    observed.idleCount()>idleBefore && kotlin.math.abs(map.cameraPosition.tilt-(if(threeD)50.0 else 0.0))<1e-4 &&
                        map.style?.isFullyLoaded==true
                }}
                observed.settle()
            }
            fun capture(name:String):NativeOutdoorVolumesEvidence.Image=observed.capture(directory,name).also {
                captures.put(it.receipt.put("name",name));images+=it
            }
            perspective(false);capture("2d-product")
            perspective(true)
            val visible=capture("3d-product-volumes-on")
            check(visible.receipt.getInt("real_height_feature_count")>0 && visible.receipt.getInt("native_marker_features")>0 &&
                visible.receipt.getInt("rendered_name_features")>0) {"REAL_BUILDING_HEIGHTS_NATIVE_MARKER_AND_NAMES_REQUIRED"}
            val style=NativeOutdoorVolumesEvidence.main {map.style!!}
            val original=NativeOutdoorVolumesEvidence.main {observed.volumes().associate {it.id to it.visibility.value}}
            check(original.isNotEmpty() && original.values.all {it=="visible"}) {"VISIBLE_NATIVE_FILL_EXTRUSION_REQUIRED"}
            val fixedCamera=observed.camera()
            try {
                observed.visibility(false);val hidden=capture("3d-identical-camera-volumes-off")
                observed.visibility(true);val restored=capture("3d-identical-camera-volumes-restored")
                check(NativeOutdoorVolumesEvidence.main {map.style===style}) {"ISOLATION_STYLE_OWNER_CHANGED"}
                val sameCamera=listOf(visible,hidden,restored).all {it.receipt.getJSONObject("camera").toString()==fixedCamera}
                val sameRest=listOf("style_without_volume_visibility_sha256","non_volume_rendered_features_sha256").all {key->
                    listOf(visible,hidden,restored).map {it.receipt.getString(key)}.distinct().size==1
                }
                val changes=differentPixels(visible.bitmap,hidden.bitmap)
                val restorationChanges=differentPixels(visible.bitmap,restored.bitmap)
                val renderedVolumes=(0 until visible.receipt.getJSONArray("volume_layers").length()).sumOf {
                    visible.receipt.getJSONArray("volume_layers").getJSONObject(it).getInt("rendered_features")
                }
                val candidate=sameCamera && sameRest && changes>0 && restorationChanges==0L && renderedVolumes>0
                receipt.put("volume_isolation",JSONObject().put("same_camera",sameCamera).put("same_other_style_and_features",sameRest)
                    .put("on_off_pixel_changes",changes).put("on_restored_pixel_changes",restorationChanges)
                    .put("rendered_extrusion_features",renderedVolumes).put("candidate_gl_evidence",candidate)
                    .put("pitch_change_is_not_volume_evidence",true).put("visual_review_required",true))
                check(candidate) {"NON_QUALIFIED_VOLUME_ISOLATION_NO_PIXEL_ONLY_INFERENCE"}
            } finally {
                NativeOutdoorVolumesEvidence.main {
                    if(map.style===style)original.forEach {(id,value)->style.getLayer(id)?.setProperties(
                        org.maplibre.android.style.layers.PropertyFactory.visibility(value!!))}
                }
            }
            check(vm.routePlannerPrivateDraft.current.map.place.value==selected)
            receipt.put("collector_status","CAPTURED_PENDING_VISUAL_REVIEW")
        } catch(error:Throwable) {
            receipt.put("collector_status","NON_QUALIFIED").put("failure_class",error.javaClass.simpleName)
            throw error
        } finally {
            try {witness?.close()}catch(cleanup:Throwable) {
                receipt.put("cleanup_failure_class",cleanup.javaClass.simpleName).put("collector_status","NON_QUALIFIED")
            }
            images.forEach {if(!it.bitmap.isRecycled)it.bitmap.recycle()}
            val pending=File(directory,"manifest.json.tmp");pending.writeText(receipt.toString(2))
            check(pending.renameTo(File(directory,"manifest.json"))) {"EVIDENCE_MANIFEST_COMMIT_FAILED"}
            instrumentation.sendStatus(0,android.os.Bundle().apply {putString("native_volume_manifest","native-volumes-v1/$source/$run/manifest.json")})
        }
    }
    private fun publicLyon(p:GeoPoint)=p.valid() && p.lat in 45.75..45.78 && p.lon in 4.82..4.85
    private fun differentPixels(a:android.graphics.Bitmap,b:android.graphics.Bitmap):Long {
        check(a.width==b.width && a.height==b.height) {"CAPTURE_EXTENT_CHANGED"}
        val left=IntArray(a.width);val right=IntArray(a.width);var changed=0L
        for(y in 0 until a.height) {a.getPixels(left,0,a.width,0,y,a.width,1);b.getPixels(right,0,b.width,0,y,b.width,1)
            changed+=left.indices.count {left[it]!=right[it]}}
        return changed
    }
}
