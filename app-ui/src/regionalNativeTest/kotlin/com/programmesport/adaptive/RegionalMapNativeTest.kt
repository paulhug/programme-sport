package com.programmesport.adaptive

import android.graphics.Bitmap
import android.graphics.RectF
import android.app.Activity
import android.app.Instrumentation.ActivityResult
import android.content.Intent
import android.content.IntentFilter
import android.util.Log
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.programmesport.*
import android.net.Uri
import kotlinx.coroutines.*
import com.programmesport.regional.RegionalLabels
import com.programmesport.regional.RegionalMapStore
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.Rule
import org.junit.runner.RunWith
import org.maplibre.android.MapLibre
import org.maplibre.android.http.HttpResponder
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView

/**
 * Rendu du SDK MapLibre, pas une lecture JVM. Dossier de fixture distinct du stockage IGN.
 * Ne prouve pas un téléphone physique ni un mode avion du système : le réseau du processus
 * est refusé par le transport existant. Le premier rendu régional exige zéro demande SDK ;
 * après le passage au raster, ses demandes asynchrones refusées restent comptées sans
 * être confondues avec une sortie réseau, et le transport doit rester hors ligne.
 */
@RunWith(AndroidJUnit4::class)
class RegionalMapNativeTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val http = AtomicInteger()

    @Test fun threeRealRegionsRenderOfflineAndACorruptArchiveIsNotReady() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        assertTrue(context.packageName.endsWith(".debug"))
        GuardedMapResources.httpAttempt = {
            http.incrementAndGet()
            Log.i("REGIONAL_MAP", "transport-request")
        }
        Log.i("REGIONAL_MAP", "stage=http-probe-start")
        instrumentation.runOnMainSync { check(nativeMapSupported(context)) }
        val installed = MapLibre.getModuleProvider().createHttpRequest()
        assertTrue(installed is GuardedTileRequest)
        val probe = CountDownLatch(1)
        installed.executeRequest(object : HttpResponder {
            override fun onResponse(code: Int, etag: String, lastModified: String, cacheControl: String, expires: String,
                retryAfter: String, rateLimit: String, body: ByteArray) { probe.countDown() }
            override fun handleFailure(type: Int, message: String) { probe.countDown() }
        }, 0L, "pmtiles://file:///probe", "", "", "", false)
        assertTrue(probe.await(5, TimeUnit.SECONDS))
        assertTrue(http.get() > 0)
        Log.i("REGIONAL_MAP", "stage=http-probe-ok")
        http.set(0)
        val root = File(context.filesDir, "regional-maps-fixture")
        root.deleteRecursively()
        val store = RegionalMapStore(root)
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate)
        val controller=RegionalMapController(context,scope,store)
        val archives = listOf(
            Triple("fr-queyras", 6_456_437L, "5d661f83e7e15bea46cbc70f56bba3c8e97e7972803d30f9b86971022d295807"),
            Triple("it-courmayeur-vallees", 1_610_586L, "41ec73296894246e12e82d088d400976cb2db800ac2ac224676d6f5e3001a3e8"),
            Triple("nz-aoraki-hooker", 631_380L, "5bcca087e5471c3e0e2898ab56d850bd8fd62fdb4a72274d8bdaacf2f4afde7d"),
        )
        val importScenario = ActivityScenario.launch(MainActivity::class.java)
        val importControls = OutdoorMapControls()
        importScenario.onActivity { activity ->
            activity.setContent {
                MaterialTheme {
                    NativeRouteMap(origin=GeoPoint(44.6596,6.6494),route=null,venue=null,online=false,
                        modifier=Modifier.fillMaxSize(),bare=true,controls=importControls,regionalMaps=controller)
                }
            }
            importControls.options = true
        }
        fun importDocument(slug:String, expectedBytes:Long, expectedSha:String) {
            val uri=Uri.parse("content://com.programmesport.adaptive.native-test-documents/$slug.pmtiles")
            instrumentation.context.assets.open("$slug.pmtiles").use { input ->
                requireNotNull(context.contentResolver.openOutputStream(uri,"w")).use { input.copyTo(it) }
            }
            // Exercise the existing OpenDocument launcher and its result callback. The
            // platform chooser is intercepted; bytes still cross the Android provider.
            val documentFilter = IntentFilter(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                addDataType("*/*")
            }
            val monitor = instrumentation.addMonitor(documentFilter,
                ActivityResult(Activity.RESULT_OK, Intent().setData(uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)), true)
            try {
                compose.onNodeWithTag("regional-map-import").performScrollTo().performClick()
                await {monitor.hits == 1}
                await {!controller.state.value.busy && (controller.state.value.selected == slug || controller.state.value.error != null)}
            } finally {
                instrumentation.removeMonitor(monitor)
            }
            val state=controller.state.value
            Log.i("REGIONAL_MAP","stage=document-import slug=$slug ready=${state.regions.map {it.slug}} error=${state.error}")
            if(state.error!=null) {
                // Re-run the read-only reopen outside the UI's error boundary to preserve its stack.
                store.summaries()
                store.open(slug)?.let {RegionalMapFiles.renderCopy(context,it)}
            }
            assertEquals("Import $slug: ${state.error}; ${state.message}",null,state.error)
            assertTrue("Import $slug did not publish its region: ${state.message}",state.regions.any {it.slug==slug})
            val opened = requireNotNull(store.open(slug))
            val header = opened.archive.header()
            assertEquals(expectedBytes, opened.file.length())
            assertEquals(expectedSha, opened.card.sha256)
            assertEquals(12, header.minZoom)
            assertEquals(17, header.maxZoom)
            assertTrue(opened.card.attribution.contains("OpenStreetMap"))
            Log.i("REGIONAL_MAP", "stage=archive-verified slug=$slug bytes=${opened.file.length()} sha256=${opened.card.sha256} zooms=${header.minZoom}-${header.maxZoom}")
        }
        try {
            archives.forEach { (slug, bytes, sha) -> importDocument(slug, bytes, sha) }
        } finally {
            importScenario.close()
        }
        // A failed document read keeps the previously usable archive and selection.
        instrumentation.runOnMainSync {controller.importDocument(Uri.parse("content://com.programmesport.adaptive.native-test-documents/failed.tcx"))}
        await {!controller.state.value.busy}
        assertEquals("nz-aoraki-hooker",controller.state.value.selected)
        assertTrue(controller.state.value.opened!=null)
        assertTrue(controller.state.value.error!=null)
        assertEquals(archives.last().third, controller.state.value.opened!!.card.sha256)
        val reopened = RegionalMapStore(root)
        archives.forEach { (slug, _, _) -> assertEquals(RegionalMapStore.Presence.READY, reopened.presence(slug)) }
        assertTrue(reopened.readyCovering(GeoPoint(45.9237, 6.8694)).isEmpty())
        assertEquals(listOf("it-courmayeur-vallees"), reopened.readyCovering(GeoPoint(45.796, 6.968)))
        Log.i("REGIONAL_MAP", "stage=archives-ready")
        try {
            listOf(
                Triple("fr-queyras", GeoPoint(44.6596,6.6494), "queyras.png"),
                Triple("it-courmayeur-vallees", GeoPoint(45.7929,6.9673), "courmayeur-vallees.png"),
                Triple("nz-aoraki-hooker", GeoPoint(-43.7345,170.099), "aoraki-hooker.png"),
            ).forEach { (slug, near, shot) ->
                val opened = requireNotNull(reopened.open(slug))
                val labels = RegionalLabels.visible(opened.archive, opened.card, 17, center=near)
                assertTrue("No detailed name near $slug", labels.isNotEmpty())
                // A bounded five-tile window chooses an actual feature, never a search
                // across the whole region or a synthetic name over a blank background.
                val label = labels.first()
                render(controller,slug,label.point,17.0,label.text,shot)
            }
            assertTrue("The transport must remain offline after all regional scenes", !GuardedMapResources.online.get())
            val published = requireNotNull(RegionalMapStore(root).open("it-courmayeur-vallees")).file
            val flipped = published.readBytes()
            flipped[flipped.size / 2] = (flipped[flipped.size / 2] + 1).toByte()
            published.writeBytes(flipped)
            assertEquals(RegionalMapStore.Presence.CORRUPT, RegionalMapStore(root).presence("it-courmayeur-vallees"))
            assertEquals(null, RegionalMapStore(root).open("it-courmayeur-vallees"))
        } finally {
            GuardedMapResources.httpAttempt = null
            GuardedMapResources.setOnline(false)
            root.deleteRecursively();scope.cancel()
        }
    }

    private fun render(controller:RegionalMapController,slug:String, center: GeoPoint, zoom: Double, label: String, shot: String) {
        val scenario = ActivityScenario.launch(MainActivity::class.java)
        val map = AtomicReference<MapLibreMap>()
        val boundView = AtomicReference<MapView>()
        val generation = AtomicInteger()
        val frames = AtomicInteger()
        val controls=OutdoorMapControls()
        InstrumentationRegistry.getInstrumentation().runOnMainSync {controller.select(slug)}
        await {controller.state.value.opened?.card?.slug==slug}
        val end=GeoPoint(center.lat+0.002,center.lon+0.002)
        val planned=RunningRoute("SYNTHETIC-regional-route","Parcours prévu synthétique",center,listOf(center,end),
            RouteMath.distance(center,end),null,null,mode=RunMode.EASY,computedAt=0,closed=false)
        val gap = listOf(
            listOf(GeoPoint(center.lat, center.lon), GeoPoint(center.lat + 0.002, center.lon + 0.002)),
            emptyList(),
            listOf(GeoPoint(center.lat + 0.01, center.lon + 0.01), GeoPoint(center.lat + 0.012, center.lon + 0.012)),
        )
        val location = OutdoorLocationState(OutdoorLocationStatus.ACTIVE, OutdoorLocationPermission.PRECISE,
            OutdoorLocationFix(center, 5.0, android.os.SystemClock.elapsedRealtimeNanos()))
        fun find(view: android.view.View): MapView? {
            if (view is MapView) return view
            if (view is android.view.ViewGroup) {
                for (i in 0 until view.childCount) find(view.getChildAt(i))?.let { return it }
            }
            return null
        }
        try {
            Log.i("REGIONAL_MAP", "stage=render-begin $label")
            scenario.onActivity { activity ->
                activity.setContent {
                    MaterialTheme {
                        NativeRouteMap(origin=center,route=planned,venue=null,online=false,
                            modifier=Modifier.fillMaxSize(),bare=true,controls=controls,
                            regionalMaps=controller,measured=gap,
                            location=location,locationEnabled=true)
                    }
                }
            }
            // queryRenderedFeatures SIGSEGV si le renderer n'a pas encore d'actor (maplibre #4686).
            // Un seul getMapAsync par MapView, après une frame complète, jamais sur une vue détruite.
            val frameReady = AtomicInteger()
            await(timeoutMessage = {
                var detail = "REGIONAL_MAP_TIMEOUT stage=first-frame slug=$slug"
                scenario.onActivity {
                    val current = map.get()
                    detail += " view=${boundView.get() != null} map=${current != null}" +
                        " style=${current?.style?.isFullyLoaded} frames=${frames.get()}"
                }
                detail
            }) {
                scenario.onActivity { activity ->
                    val view = find(activity.window.decorView) ?: return@onActivity
                    if (boundView.get() !== view) {
                        val token = generation.incrementAndGet()
                        boundView.set(view)
                        map.set(null)
                        frames.set(0)
                        frameReady.set(0)
                        view.addOnDidFinishRenderingFrameListener { complete, _, _ ->
                            if (complete && generation.get() == token) frames.incrementAndGet()
                        }
                        view.getMapAsync { ready ->
                            if (generation.get() == token) map.set(ready)
                        }
                    }
                    val current = map.get()
                    if (current != null && current.style?.isFullyLoaded == true && frames.get() > 0) {
                        frameReady.set(1)
                    }
                }
                frameReady.get() == 1
            }
            Log.i("REGIONAL_MAP", "stage=style-loaded $label frames=${frames.get()}")
            assertTrue("The fixture must keep the transport offline", !GuardedMapResources.online.get())
            Log.i("REGIONAL_MAP", "stage=transport phase=before-regional-frame refused=${http.getAndSet(0)}")
            // The production map starts at the live-fix zoom. Drive its real controls;
            // passing a target zoom into this helper alone does not move the camera.
            await {
                var positioned = false
                scenario.onActivity { positioned = kotlin.math.abs(map.get()!!.cameraPosition.zoom - 15.0) < 0.1 }
                positioned
            }
            for (nextZoom in 16..zoom.toInt()) {
                scenario.onActivity { controls.zoomIn() }
                await {
                    var moved = false
                    scenario.onActivity { moved = kotlin.math.abs(map.get()!!.cameraPosition.zoom - nextZoom) < 0.1 }
                    moved
                }
            }
            scenario.onActivity { assertEquals(zoom, map.get()!!.cameraPosition.zoom, 0.1) }
            fun awaitFeatures(phase: String) {
                val hits = AtomicReference<List<String>>()
                val tokenAtQuery = generation.get()
                val queryDiagnostic = AtomicReference("query-not-started")
                await(timeoutMessage = {
                    val captured = CountDownLatch(1)
                    val failedBitmap = AtomicReference<Bitmap>()
                    scenario.onActivity {
                        map.get()?.snapshot { failedBitmap.set(it); captured.countDown() }
                    }
                    if (captured.await(5, TimeUnit.SECONDS)) {
                        val image = failedBitmap.get()
                        val out = File(InstrumentationRegistry.getInstrumentation().targetContext.getExternalFilesDir(null), "failed-$phase-$shot")
                        try {
                            out.outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
                        } finally {
                            image.recycle()
                        }
                    }
                    "REGIONAL_MAP_TIMEOUT stage=features phase=$phase slug=$slug expected=$label ${queryDiagnostic.get()} http=${http.get()}"
                }) {
                    var ready = false
                    scenario.onActivity {
                        if (generation.get() != tokenAtQuery) return@onActivity
                        val current = map.get() ?: return@onActivity
                        val view = boundView.get() ?: return@onActivity
                        val camera = current.cameraPosition
                        val regionalSource = current.style?.getSource("regional") != null
                        val rasterSource = MapLayer.entries.any { current.style?.getSource("tiles-${it.name}") != null }
                        queryDiagnostic.set("zoom=${camera.zoom} target=${camera.target?.latitude},${camera.target?.longitude}" +
                            " source=$regionalSource raster=$rasterSource style=${current.style?.isFullyLoaded} frames=${frames.get()}")
                        if (!regionalSource || rasterSource || frames.get() == 0 || current.style?.isFullyLoaded != true) return@onActivity
                        val width = view.width
                        val height = view.height
                        if (width <= 0 || height <= 0) return@onActivity
                        val bounds = RectF(0f, 0f, width.toFloat(), height.toFloat())
                        val byLayer = listOf("regional-roads", "regional-paths", "regional-places").associateWith {
                            current.queryRenderedFeatures(bounds, it)
                        }
                        val features = byLayer.values.flatten()
                        val names = features.mapNotNull { feature ->
                            feature.getStringProperty("name")?.trim()?.takeIf { it.isNotBlank() }?.take(48)
                        }.distinct()
                        val labels = current.queryRenderedFeatures(bounds, "place-labels")
                        val planned = current.queryRenderedFeatures(bounds, "route-line")
                        val measured = current.queryRenderedFeatures(bounds, "measured-line")
                        queryDiagnostic.set(queryDiagnostic.get() + " features=${byLayer.mapValues { it.value.size }} names=${names.take(24)}" +
                            " symbols=${labels.size} planned=${planned.size} measured=${measured.size}")
                        // This route has no waypoints or IGN POIs: symbol hits here are the
                        // region's local bitmap names, not a synthetic route annotation.
                        if (label in names && labels.isNotEmpty() && planned.isNotEmpty() && measured.isNotEmpty()) {
                            hits.set(names)
                            ready = true
                        }
                    }
                    ready
                }
                Log.i("REGIONAL_MAP", "stage=features phase=$phase slug=$slug zoom=$zoom local-labels=true planned=true measured=true names=${hits.get()}")
                assertTrue(hits.get().toString(), label in hits.get())
            }
            awaitFeatures("initial-regional")
            assertEquals("Regional zoom and its first named render must not request HTTP", 0, http.get())
            Log.i("REGIONAL_MAP", "stage=transport phase=initial-regional requests=${http.get()}")
            scenario.onActivity { controller.disable() }
            await {
                var overlaysRetained = false
                scenario.onActivity {
                    val current = map.get() ?: return@onActivity
                    val view = boundView.get() ?: return@onActivity
                    val style = current.style ?: return@onActivity
                    if (!style.isFullyLoaded || style.getSource("regional") != null) return@onActivity
                    val bounds = RectF(0f, 0f, view.width.toFloat(), view.height.toFloat())
                    overlaysRetained = current.queryRenderedFeatures(bounds, "route-line").isNotEmpty() &&
                        current.queryRenderedFeatures(bounds, "measured-line").isNotEmpty()
                }
                overlaysRetained
            }
            assertTrue("Raster requests must remain refused before network I/O", !GuardedMapResources.online.get())
            scenario.onActivity { controller.enable() }
            awaitFeatures("restored-regional")
            assertTrue("The transport must remain offline throughout the background transition", !GuardedMapResources.online.get())
            // Refused SDK callbacks from the old raster can arrive even after a regional
            // frame. Preserve their count through the snapshot instead of resetting it.
            Log.i("REGIONAL_MAP", "stage=transport phase=raster-transition refused=${http.get()}")
            val bitmap = AtomicReference<Bitmap>()
            await {
                if (bitmap.get() == null) scenario.onActivity { map.get()?.snapshot { bitmap.set(it) } }
                bitmap.get() != null
            }
            val image = bitmap.get()
            val different = countDifferent(image)
            val out = File(InstrumentationRegistry.getInstrumentation().targetContext.getExternalFilesDir(null), shot)
            out.outputStream().use { stream -> image.compress(Bitmap.CompressFormat.PNG, 100, stream) }
            image.recycle()
            Log.i("REGIONAL_MAP", "stage=snapshot $label pixels=$different bytes=${out.length()}")
            assertTrue(different > 30)
            assertTrue(out.isFile && out.length() > 1000)
            assertTrue("A restored regional snapshot must keep network I/O disabled", !GuardedMapResources.online.get())
            Log.i("REGIONAL_MAP", "stage=transport phase=restored-regional refused=${http.get()} online=${GuardedMapResources.online.get()}")
        } finally {
            scenario.close()
            Log.i("REGIONAL_MAP", "stage=transport phase=scene-closed refused=${http.get()} online=${GuardedMapResources.online.get()}")
        }
    }

    private fun countDifferent(bitmap: Bitmap): Int {
        var different = 0
        val ground = android.graphics.Color.rgb(0xF0, 0xEE, 0xE5)
        val step = 8
        for (y in 0 until bitmap.height step step) {
            for (x in 0 until bitmap.width step step) {
                if (bitmap.getPixel(x, y) != ground) different++
            }
        }
        return different
    }

    private fun await(timeoutMessage: () -> String = { "REGIONAL_MAP_TIMEOUT" }, condition: () -> Boolean) {
        val end = android.os.SystemClock.elapsedRealtime() + 90_000
        while (true) {
            // waitForIdle alone can stop while the label debounce is suspended: sleeping
            // in this test thread does not advance a LaunchedEffect's virtual clock.
            compose.mainClock.advanceTimeBy(200)
            compose.waitForIdle()
            if (condition()) return
            check(android.os.SystemClock.elapsedRealtime() < end) { timeoutMessage() }
            Thread.sleep(150)
        }
    }
}
