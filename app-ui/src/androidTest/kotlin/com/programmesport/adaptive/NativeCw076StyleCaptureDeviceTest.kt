package com.programmesport.adaptive

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Rect
import android.graphics.RectF
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.PixelCopy
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.programmesport.*
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.abs
import kotlin.math.pow
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView

/** CW076 collection only: public fixed sites, synthetic overlays, guarded real network, no product journal. */
@RunWith(AndroidJUnit4::class)
class NativeCw076StyleCaptureDeviceTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private val args get() = InstrumentationRegistry.getArguments()
    private data class Site(val id: String, val name: String, val point: GeoPoint)
    private val sites = listOf(
        Site("chamonix", "Chamonix", GeoPoint(45.9237, 6.8694)),
        Site("calanques", "Calanques de Marseille", GeoPoint(43.2110, 5.4390)),
        Site("lyon", "Lyon", GeoPoint(45.7640, 4.8357)),
        Site("fontainebleau", "Forêt de Fontainebleau", GeoPoint(48.4047, 2.6987)),
    )
    @Before fun requireExplicitReadOnlyCollection() {
        requireNativeD20Fixture(realNetwork = true)
        check(args.getString("nativeCw076Capture") == "cw076-v1")
        check(args.getString("nativeCw076Run").orEmpty().matches(Regex("[a-z0-9][a-z0-9-]{7,39}")))
    }

    @Test fun collectThirtyTwoPublicSiteZoomAndThemeFramesForClaudeReview() {
        val source = args.getString("nativeSourceSha")!!
        val app = instrumentation.targetContext
        val directory = File(app.noBackupFilesDir, "cw076-v1/$source/${args.getString("nativeCw076Run")}")
        check(!directory.exists() && directory.mkdirs()) { "CW076_FRESH_OUTPUT_REQUIRED" }
        check(app.noBackupFilesDir.usableSpace >= 256L * 1024 * 1024) { "CW076_FREE_SPACE_REQUIRED" }
        val rows = JSONArray()
        val manifest = JSONObject().put("contract", "cw076-native-style-captures-v1")
            .put("source", source).put("run", args.getString("nativeCw076Run"))
            .put("started_at_utc", java.time.Instant.now().toString())
            .put("model", android.os.Build.MODEL).put("sdk", android.os.Build.VERSION.SDK_INT)
            .put("synthetic_overlays", true).put("repository_modified", false)
            .put("network_opt_in", true).put("claude_style_visa", false)
            .put("collection_complete", false).put("expected_final_images", 32).put("captures", rows)
        var successes = 0
        try {
            for (site in sites) for (zoom in listOf(10, 13, 15, 17)) for (dark in listOf(false, true)) {
                val name = "${site.id}-z$zoom-${if (dark) "dark" else "light"}"
                val row = JSONObject().put("site", site.id).put("site_name", site.name)
                    .put("latitude", site.point.lat).put("longitude", site.point.lon)
                    .put("zoom", zoom).put("theme", if (dark) "dark" else "light")
                    .put("source", source).put("collected", false)
                    .put("started_at_utc", java.time.Instant.now().toString())
                rows.put(row)
                try {
                    collect(directory, name, site, zoom.toDouble(), dark, row)
                    row.put("collected", true); successes++
                } catch (failure: Exception) {
                    row.put("failure_class", failure.javaClass.simpleName)
                    // Stage is public and fixed; never echo network URLs, tokens or private paths.
                } catch (failure: AssertionError) { row.put("failure_class", failure.javaClass.simpleName) }
                finally {
                    row.put("finished_at_utc", java.time.Instant.now().toString())
                    writeManifest(directory, manifest)
                }
            }
            manifest.put("collected_final_images", successes).put("collection_complete", successes == 32)
            assertEquals("CW076 incomplete; preserve the manifest and partial images, never claim a visa", 32, successes)
        } finally {
            manifest.put("collected_final_images", successes).put("finished_at_utc", java.time.Instant.now().toString())
            writeManifest(directory, manifest)
            instrumentation.sendStatus(0, Bundle().apply {
                putString("native_cw076_manifest", "cw076-v1/$source/${args.getString("nativeCw076Run")}/manifest.json")
                putString("native_cw076_collection", JSONObject().put("source", source)
                    .put("collected", successes).put("expected", 32).put("claude_style_visa", false).toString())
            })
        }
    }

    /** Same physical pipeline, bounded separate CW081 profile; never invokes the 32-cell test. */
    internal fun collectCw081Target(directory:File,name:String,siteId:String,zoom:Int,dark:Boolean,row:JSONObject) {
        check(args.getString("nativeCw081Capture")=="cw081-v1")
        require(siteId in setOf("lyon","chamonix") && zoom in setOf(15,17))
        collect(directory,name,sites.single {it.id==siteId},zoom.toDouble(),dark,row,cw081=true)
    }

    private fun collect(directory: File, name: String, site: Site, zoom: Double, dark: Boolean, row: JSONObject,
        cw081:Boolean=false) {
        val overlay = mutableStateOf(false)
        val probe = OutdoorPositionProbe()
        probe.renderer.begin(NativeTileDiagnostics.snapshot())
        val nativeView = AtomicReference<MapView>()
        val nativeMap = AtomicReference<MapLibreMap>()
        val nativeWindow = AtomicReference<Window>()
        val attributionBounds=AtomicReference<RectF>()
        val attributionNavigationBottom=AtomicInteger(0)
        // Public synthetic geometry sized to remain visible at each requested zoom; never written as an outing.
        val delta = 360.0 / 2.0.pow(zoom) * .25
        val points = listOf(GeoPoint(site.point.lat - delta * .4, site.point.lon - delta), site.point,
            GeoPoint(site.point.lat + delta * .4, site.point.lon + delta))
        val route = RunningRoute("SYNTHETIC-cw076", "SYNTHETIC CW076", site.point,
            points, points.zipWithNext().sumOf { (a, b) -> RouteMath.distance(a, b) }, null, null,
            mode = RunMode.EASY, source = "SYNTHETIC CW076 · géométrie de banc", computedAt = 1)
        row.put("synthetic_route_distance_m", route.distanceM).put("synthetic_geometry_scale_degrees", delta)
            .put("synthetic_position_accuracy_m", 20)
        val trace = listOf(GeoPoint(site.point.lat + delta * .3, site.point.lon - delta),
            GeoPoint(site.point.lat - delta * .3, site.point.lon + delta))
        try {
            NativeCw076Scene(compose).use { scene ->
                row.put("stage", "map_creation")
                scene.onActivity { activity ->
                    // This fixture mounts the renderer directly, bypassing NativeRouteMap's
                    // SDK admission. Reuse the production initializer on Main before MapView.
                    check(GuardedMapResources.initialize(activity)) { "CW076_GUARDED_MAP_SDK_INITIALIZATION_FAILED" }
                    nativeWindow.set(activity.window)
                    activity.setContent { MaterialTheme(colorScheme = if (dark) darkColorScheme() else lightColorScheme()) {
                        val show = overlay.value
                        val fix = remember(show) { if (show) OutdoorLocationFix(site.point, 20.0,
                            SystemClock.elapsedRealtimeNanos(), "SYNTHETIC") else null }
                        Box(Modifier.fillMaxSize()) {
                        MapLibreRouteRenderer(site.point, zoom, listOf(MapLayer.OSM), true,
                            if (show) route else null, emptyList(), false, null, null, false, null, null, null,
                            { _, _ -> }, {}, null, {}, Modifier.fillMaxSize(), liveFix = fix,
                            locationEnabled = show, positionProbe = probe, externalChrome = true,
                            measured = if (show) listOf(trace) else emptyList())
                        if (show && cw081) {
                            val navigationBars=WindowInsets.navigationBars
                            val density=LocalDensity.current
                            // Match production's safe placement: the system navigation scrim must not veil the credit.
                            Box(Modifier.align(Alignment.BottomEnd).windowInsetsPadding(navigationBars.only(WindowInsetsSides.Bottom))) {
                                Box(Modifier.onGloballyPositioned { coordinates ->
                                    val r=coordinates.boundsInWindow()
                                    attributionBounds.set(RectF(r.left,r.top,r.right,r.bottom))
                                    attributionNavigationBottom.set(navigationBars.getBottom(density))
                                }) { OutdoorAttribution2027(com.programmesport.map.VectorBasemapSource.ATTRIBUTION) }
                            }
                        }
                        else if (show) Text(com.programmesport.map.VectorBasemapSource.ATTRIBUTION,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.align(Alignment.BottomEnd).background(MaterialTheme.colorScheme.surface).padding(4.dp))
                        }
                    } }
                }
                await {
                    scene.onActivity { activity -> findMap(activity.window.decorView)?.let { view ->
                        nativeView.set(view); view.getMapAsync { nativeMap.set(it) }
                    } }
                    nativeMap.get() != null && nativeView.get()?.isShown == true
                }
                fun settle(): JSONObject {
                    await { probe.renderer.snapshot(SystemClock.elapsedRealtimeNanos(), NativeTileDiagnostics.snapshot())?.firstFullFrameMs != null }
                    scene.onActivity { nativeMap.get().moveCamera(CameraUpdateFactory.newLatLngZoom(
                        LatLng(site.point.lat, site.point.lon), zoom)) }
                    await {
                        var ready = false
                        scene.onActivity { ready = cameraMatches(nativeMap.get(), site, zoom) && geographic(nativeMap.get(), nativeView.get()).getInt("rendered_features") > 0 }
                        ready
                    }
                    val firstCount = probe.renderer.snapshot(SystemClock.elapsedRealtimeNanos(), NativeTileDiagnostics.snapshot())!!.fullFrames
                    // A frame already in flight at moveCamera is insufficient. Two serial
                    // repaint/completion handshakes keep camera and window pixels aligned.
                    repeat(2) {
                        val previous = probe.renderer.snapshot(SystemClock.elapsedRealtimeNanos(), NativeTileDiagnostics.snapshot())!!.fullFrames
                        scene.onActivity { nativeMap.get().triggerRepaint() }
                        await { probe.renderer.snapshot(SystemClock.elapsedRealtimeNanos(), NativeTileDiagnostics.snapshot())!!.fullFrames > previous }
                    }
                    val lastCount = probe.renderer.snapshot(SystemClock.elapsedRealtimeNanos(), NativeTileDiagnostics.snapshot())!!.fullFrames
                    return JSONObject().put("full_frames_before_handshakes", firstCount)
                        .put("full_frames_after_handshakes", lastCount).put("serial_repaint_handshakes", 2)
                }
                row.put("stage", "basemap_geography")
                row.put("basemap_native_frame_witness", settle())
                scene.onActivity {
                    val rect = RectF(0f, 0f, nativeView.get().width.toFloat(), nativeView.get().height.toFloat())
                    for (layer in listOf("route-line", "measured-line", "live-position-dot"))
                        assertTrue("CW076 basemap witness must exclude product overlays",
                            nativeMap.get().queryRenderedFeatures(rect, layer).isEmpty())
                }
                val base = capture(scene, nativeWindow.get(), nativeView.get(), nativeMap.get(), site, zoom)
                try {
                    val evidence = pixels(base.bitmap, base.before.getString("background"))
                    row.put("basemap_pixel_witness", evidence)
                    assertTrue("CW076 basemap-only pixels are flat/neutral", evidence.getBoolean("non_uniform_geographic_content"))
                    val width = minOf(320, base.bitmap.width)
                    val small = Bitmap.createScaledBitmap(base.bitmap, width, (base.bitmap.height.toDouble() * width / base.bitmap.width).toInt(), true)
                    try { row.put("basemap_witness_image", save(directory, "$name-basemap-witness.png", small)) }
                    finally { if (small !== base.bitmap) small.recycle() }
                    row.put("basemap_frame", base.before).put("basemap_frame_after", base.after)
                } finally { base.bitmap.recycle() }
                row.put("stage", "product_overlays")
                scene.onActivity { overlay.value = true }
                await {
                    var present = false
                    scene.onActivity { present = nativeMap.get().queryRenderedFeatures(RectF(0f, 0f,
                        nativeView.get().width.toFloat(), nativeView.get().height.toFloat()), "route-line").isNotEmpty() }
                    present
                }
                row.put("overlay_native_frame_witness", settle())
                val image = capture(scene, nativeWindow.get(), nativeView.get(), nativeMap.get(), site, zoom)
                try {
                    scene.onActivity {
                        val rect = RectF(0f, 0f, nativeView.get().width.toFloat(), nativeView.get().height.toFloat())
                        for (layer in listOf("route-line", "measured-line", "live-position-dot")) {
                            val count = nativeMap.get().queryRenderedFeatures(rect, layer).size
                            row.put("$layer-rendered-features", count)
                            assertTrue("CW076 synthetic overlay missing: $layer", count > 0)
                        }
                    }
                    row.put("image", save(directory, "$name.png", image.bitmap))
                        .put("frame_before", image.before).put("frame_after", image.after)
                        .put("stage", "captured_requires_claude_review")
                } finally { image.bitmap.recycle() }
                if(cw081 && site.id=="lyon" && zoom==17.0) {
                    val nativeFrames=settle()
                    val beforeBounds=RectF(requireNotNull(attributionBounds.get()))
                    val navigationBottom=attributionNavigationBottom.get()
                    val semantics=compose.onNodeWithTag("outdoor-attribution",useUnmergedTree=true).fetchSemanticsNode()
                    val actualText=semantics.config[SemanticsProperties.Text].joinToString("") {it.text}
                    assertEquals(com.programmesport.map.VectorBasemapSource.ATTRIBUTION,actualText)
                    val frame=capture(scene,nativeWindow.get(),nativeView.get(),nativeMap.get(),site,zoom)
                    try {
                        val afterBounds=RectF(requireNotNull(attributionBounds.get()))
                        assertEquals(beforeBounds,afterBounds)
                        assertEquals(navigationBottom,attributionNavigationBottom.get())
                        val left=frame.before.getInt("capture_window_left_px");val top=frame.before.getInt("capture_window_top_px")
                        val bounds=JSONObject().put("left",beforeBounds.left.toDouble()-left)
                            .put("top",beforeBounds.top.toDouble()-top).put("right",beforeBounds.right.toDouble()-left)
                            .put("bottom",beforeBounds.bottom.toDouble()-top)
                        check(bounds.getDouble("left")>=0 && bounds.getDouble("top")>=0 &&
                            bounds.getDouble("right")<=frame.bitmap.width && bounds.getDouble("bottom")<=frame.bitmap.height &&
                            beforeBounds.width()>0 && beforeBounds.height()>0) {"CW081_ATTRIBUTION_INSIDE_REAL_PIXELCOPY_REQUIRED"}
                        check(bounds.getDouble("bottom")<=frame.bitmap.height-navigationBottom+.5) {
                            "CW081_ATTRIBUTION_MUST_CLEAR_SYSTEM_NAVIGATION_SCRIM"
                        }
                        row.put("cw081_attribution_capture",JSONObject().put("site",site.id).put("zoom",17)
                            .put("theme",if(dark)"dark" else "light").put("source",args.getString("nativeSourceSha"))
                            .put("parent_capture",name)
                            .put("component","OutdoorAttribution2027").put("semantics_tag","outdoor-attribution")
                            .put("text",actualText).put("pixel_source","android_window_pixelcopy_full_map_no_crop_no_redraw")
                            .put("image",save(directory,"attribution-lyon-z17-${if(dark)"dark" else "light"}.png",frame.bitmap))
                            .put("bounds_in_image_px",bounds).put("bounds_stable",true)
                            .put("navigation_bar_bottom_inset_px",navigationBottom).put("clears_navigation_bar",true)
                            .put("native_frame_witness",nativeFrames).put("frame_before",frame.before).put("frame_after",frame.after))
                    } finally {frame.bitmap.recycle()}
                }
            }
            row.put("activity_closed", true)
        } finally { probe.renderer.end() }
    }

    private data class Image(val bitmap: Bitmap, val before: JSONObject, val after: JSONObject)
    private fun capture(scene: NativeCw076Scene, window: Window, view: MapView, map: MapLibreMap, site: Site, zoom: Double): Image {
        val bounds = Rect()
        lateinit var before: JSONObject
        scene.onActivity {
            check(view.isShown && view.hasWindowFocus() && view.windowToken == window.decorView.windowToken &&
                (window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE) == 0 && view.getLocalVisibleRect(bounds)) {
                "CW076_FOREGROUND_MAP_REQUIRED_NO_SECURE_WINDOW_BYPASS"
            }
            val origin = IntArray(2).also(view::getLocationInWindow); bounds.offset(origin[0], origin[1])
            assertTrue(cameraMatches(map, site, zoom)); before = geographic(map, view)
        }
        val bitmap = Bitmap.createBitmap(bounds.width(), bounds.height(), Bitmap.Config.ARGB_8888)
        try {
            val done = CountDownLatch(1); val status = AtomicInteger(-1)
            val requested = SystemClock.elapsedRealtimeNanos()
            PixelCopy.request(window, bounds, bitmap, { result -> status.set(result); done.countDown() }, Handler(Looper.getMainLooper()))
            check(done.await(5, TimeUnit.SECONDS) && status.get() == PixelCopy.SUCCESS) { "CW076_PIXELCOPY_FAILED_NO_SNAPSHOT_SUBSTITUTE" }
            lateinit var after: JSONObject
            val afterBounds=Rect()
            scene.onActivity {
                check(view.isShown && view.hasWindowFocus() && view.windowToken == window.decorView.windowToken &&
                    (window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE) == 0)
                check(view.getLocalVisibleRect(afterBounds))
                val origin=IntArray(2).also(view::getLocationInWindow);afterBounds.offset(origin[0],origin[1])
                assertEquals(bounds,afterBounds)
                assertTrue(cameraMatches(map, site, zoom)); after = geographic(map, view)
            }
            assertEquals(before.getString("style_sha256"), after.getString("style_sha256"))
            assertTrue(before.getInt("rendered_features") > 0 && after.getInt("rendered_features") > 0)
            assertEquals(before.getInt("width_px"), after.getInt("width_px"))
            assertEquals(before.getInt("height_px"), after.getInt("height_px"))
            for(metadata in listOf(before,after)) metadata.put("capture_window_left_px",bounds.left)
                .put("capture_window_top_px",bounds.top).put("capture_window_right_px",bounds.right)
                .put("capture_window_bottom_px",bounds.bottom)
            before.put("pixelcopy_requested_monotonic_ns", requested)
            after.put("pixelcopy_finished_monotonic_ns", SystemClock.elapsedRealtimeNanos())
            return Image(bitmap, before, after)
        } catch (failure: Throwable) { bitmap.recycle(); throw failure }
    }

    private fun geographic(map: MapLibreMap, view: MapView): JSONObject {
        val raw = requireNotNull(requireNotNull(map.style).json)
        val style = JSONObject(raw)
        val layers = style.getJSONArray("layers")
        val ids = (0 until layers.length()).map { layers.getJSONObject(it) }
            .filter { it.optString("source") == "experience-vector" && it.optString("type") != "background" }
            .map { it.getString("id") }
        check(ids.isNotEmpty()) { "CW076_VECTOR_BASEMAP_SOURCE_REQUIRED" }
        val features = map.queryRenderedFeatures(RectF(0f, 0f, view.width.toFloat(), view.height.toFloat()), *ids.toTypedArray())
        val background = (0 until layers.length()).map { layers.getJSONObject(it) }.last { it.optString("type") == "background" }
            .getJSONObject("paint").getString("background-color")
        // CW081: attest the SDK-loaded style and its actual OMT properties in the existing receipt.
        val footways = (0 until layers.length()).map { layers.getJSONObject(it) }
            .first { it.optString("id") == "basemap-footways" }
        val omtClasses = setOf("path", "footway", "pedestrian", "steps", "bridleway", "track", "cycleway")
        val counts = features.groupingBy { feature ->
            fun property(name: String): String = if (feature.hasProperty(name))
                feature.getStringProperty(name).takeIf { it in omtClasses } ?: "other" else "absent"
            "${property("class")}/${property("subclass")}"
        }.eachCount()
        val loadedFootways = JSONObject().put("source", footways.getString("source"))
            .put("source_layer", footways.getString("source-layer")).put("filter", footways.getJSONArray("filter"))
            .put("paint", footways.getJSONObject("paint"))
            .put("existing_basemap_query_class_subclass_counts", JSONObject(counts.toSortedMap()))
        val camera = map.cameraPosition
        return JSONObject().put("source", "experience-vector").put("rendered_features", features.size)
            .put("cw081_loaded_footways", loadedFootways)
            .put("geographic_layer_ids", JSONArray(ids)).put("style_sha256", sha(raw.toByteArray()))
            .put("background", background).put("latitude", camera.target?.latitude)
            .put("longitude", camera.target?.longitude).put("zoom", camera.zoom)
            .put("bearing", camera.bearing).put("tilt", camera.tilt).put("width_px", view.width).put("height_px", view.height)
    }
    private fun cameraMatches(map: MapLibreMap, site: Site, zoom: Double): Boolean {
        val c = map.cameraPosition; val p = c.target ?: return false
        return abs(p.latitude - site.point.lat) < .00001 && abs(p.longitude - site.point.lon) < .00001 &&
            abs(c.zoom - zoom) < .01 && abs(c.bearing) < .01 && abs(c.tilt) < .01
    }
    private fun pixels(bitmap: Bitmap, background: String): JSONObject {
        val neutral = requireNotNull(NativeOpeningVectorPixels.opaqueBackground(background)) and 0xFFFFFF
        val colors = mutableSetOf<Int>(); var sampled = 0; var nonNeutral = 0
        for (y in 0 until bitmap.height step 4) for (x in 0 until bitmap.width step 4) {
            val color = bitmap.getPixel(x, y); sampled++
            if (Color.alpha(color) == 255 && color and 0xFFFFFF != neutral) nonNeutral++
            if (colors.size < 2) colors.add(color)
        }
        return JSONObject().put("sample_stride_px", 4).put("sampled_pixels", sampled)
            .put("opaque_non_background_pixels", nonNeutral).put("at_least_two_colors", colors.size >= 2)
            .put("no_product_overlays_in_witness", true)
            .put("non_uniform_geographic_content", sampled > 0 && nonNeutral > 0 && colors.size >= 2)
    }
    private fun save(directory: File, name: String, bitmap: Bitmap): JSONObject {
        val existingBytes = directory.listFiles().orEmpty().sumOf { it.length() }
        check(existingBytes + bitmap.allocationByteCount + 1024L * 1024 <= 192L * 1024 * 1024) { "CW076_OUTPUT_BUDGET" }
        val file = File(directory, name); check(!file.exists())
        file.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
        return JSONObject().put("file", name).put("sha256", file.inputStream().use { input ->
            val digest = MessageDigest.getInstance("SHA-256"); val buffer = ByteArray(8192)
            while (true) { val n = input.read(buffer); if (n < 0) break; digest.update(buffer, 0, n) }
            digest.digest().joinToString("") { "%02x".format(it) }
        }).put("bytes", file.length()).put("width_px", bitmap.width).put("height_px", bitmap.height)
    }
    private fun sha(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
    private fun writeManifest(directory: File, manifest: JSONObject) {
        val tmp = File(directory, "manifest.json.tmp"); tmp.writeText(manifest.toString(2))
        check(tmp.renameTo(File(directory, "manifest.json")))
    }
    private fun await(condition: () -> Boolean) {
        val end = SystemClock.elapsedRealtime() + 30_000
        while (!condition()) { check(SystemClock.elapsedRealtime() < end) { "CW076_FRAME_OR_GEOGRAPHY_TIMEOUT" }; compose.mainClock.advanceTimeByFrame(); Thread.sleep(16) }
    }
    private fun findMap(view: View): MapView? = when (view) {
        is MapView -> view
        is ViewGroup -> (0 until view.childCount).firstNotNullOfOrNull { findMap(view.getChildAt(it)) }
        else -> null
    }
}
