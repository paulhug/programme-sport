package com.programmesport.adaptive

import android.graphics.Bitmap
import android.graphics.RectF
import android.util.Log
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.programmesport.*
import android.net.Uri
import kotlinx.coroutines.*
import com.programmesport.regional.RegionalAtlas
import com.programmesport.regional.RegionalMapStore
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.maplibre.android.MapLibre
import org.maplibre.android.http.HttpResponder
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView

/**
 * Rendu du SDK MapLibre, pas une lecture JVM. Dossier de fixture distinct du stockage IGN.
 * Ne prouve pas un téléphone physique ni un mode avion du système : le réseau du processus
 * est refusé par le transport existant, et toute requête HTTP fait échouer le test.
 */
@RunWith(AndroidJUnit4::class)
class RegionalMapNativeTest {
    private val http = AtomicInteger()

    @Test fun courmayeurThenAorakiRenderOfflineAndACorruptArchiveIsNotReady() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        assertTrue(context.packageName.endsWith(".debug"))
        GuardedMapResources.httpAttempt = {
            http.incrementAndGet()
            Log.w("REGIONAL_MAP", "unexpected-http")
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
        fun importDocument(slug:String) {
            val uri=Uri.parse("content://com.programmesport.adaptive.native-test-documents/$slug.pmtiles")
            val compact=instrumentation.context.assets.open("$slug.json").bufferedReader().use {it.readText()}
            val (card,lines,places)=RegionalAtlas.parseCompact(compact)
            val bytes=RegionalAtlas.build(card,lines,places)
            requireNotNull(context.contentResolver.openOutputStream(uri,"w")).use {it.write(bytes)}
            instrumentation.runOnMainSync {controller.importDocument(uri)}
            await {!controller.state.value.busy}
            val state=controller.state.value
            Log.i("REGIONAL_MAP","stage=document-import slug=$slug ready=${state.regions.map {it.slug}} error=${state.error}")
            if(state.error!=null) {
                // Re-run the read-only reopen outside the UI's error boundary to preserve its stack.
                store.summaries()
                store.open(slug)?.let {RegionalMapFiles.renderCopy(context,it)}
            }
            assertEquals("Import $slug: ${state.error}; ${state.message}",null,state.error)
            assertTrue("Import $slug did not publish its region: ${state.message}",state.regions.any {it.slug==slug})
        }
        importDocument("it-courmayeur");importDocument("nz-aoraki")
        val courmayeur=requireNotNull(store.open("it-courmayeur"))
        val aoraki=requireNotNull(store.open("nz-aoraki"))
        assertTrue(courmayeur.card.attribution.contains("OpenStreetMap"));assertTrue(aoraki.card.attribution.contains("OpenStreetMap"))
        // A failed document read keeps the previously usable archive and selection.
        instrumentation.runOnMainSync {controller.importDocument(Uri.parse("content://com.programmesport.adaptive.native-test-documents/failed.tcx"))}
        await {!controller.state.value.busy}
        assertEquals("nz-aoraki",controller.state.value.selected)
        assertTrue(controller.state.value.opened!=null)
        val reopened = RegionalMapStore(root)
        assertEquals(RegionalMapStore.Presence.READY, reopened.presence("it-courmayeur"))
        assertTrue(reopened.readyCovering(GeoPoint(45.9237, 6.8694)).isEmpty())
        assertEquals(listOf("it-courmayeur"), reopened.readyCovering(GeoPoint(45.796, 6.968)))
        Log.i("REGIONAL_MAP", "stage=archives-ready")
        try {
            render(controller,"it-courmayeur", GeoPoint(45.81, 6.97), 13.0, "Courmayeur", "courmayeur.png")
            render(controller,"nz-aoraki", GeoPoint(-43.73, 170.10), 13.0, "Aoraki", "aoraki.png")
            assertEquals(0, http.get())
            val published = requireNotNull(RegionalMapStore(root).open("it-courmayeur")).file
            val flipped = published.readBytes()
            flipped[flipped.size / 2] = (flipped[flipped.size / 2] + 1).toByte()
            published.writeBytes(flipped)
            assertEquals(RegionalMapStore.Presence.CORRUPT, RegionalMapStore(root).presence("it-courmayeur"))
            assertEquals(null, RegionalMapStore(root).open("it-courmayeur"))
        } finally {
            GuardedMapResources.httpAttempt = null
            GuardedMapResources.setOnline(false)
            root.deleteRecursively();scope.cancel()
        }
    }

    private fun publishAsset(store: RegionalMapStore, name: String): RegionalMapStore.Open {
        val text = InstrumentationRegistry.getInstrumentation().context.assets.open(name).use { it.readBytes().decodeToString() }
        val (card, lines, places) = RegionalAtlas.parseCompact(text)
        return store.publish(RegionalAtlas.build(card, lines, places), card)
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
                            location=OutdoorLocationState(OutdoorLocationStatus.ACTIVE,OutdoorLocationPermission.PRECISE,
                                OutdoorLocationFix(center,5.0,android.os.SystemClock.elapsedRealtimeNanos())),locationEnabled=true)
                    }
                }
            }
            // queryRenderedFeatures SIGSEGV si le renderer n'a pas encore d'actor (maplibre #4686).
            // Un seul getMapAsync par MapView, après une frame complète, jamais sur une vue détruite.
            val frameReady = AtomicInteger()
            await {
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
            val hits = AtomicReference<List<String>>()
            val tokenAtQuery = generation.get()
            await {
                var ready = false
                scenario.onActivity {
                    if (generation.get() != tokenAtQuery) return@onActivity
                    val current = map.get() ?: return@onActivity
                    val view = boundView.get() ?: return@onActivity
                    if (frames.get() == 0 || current.style?.isFullyLoaded != true) return@onActivity
                    val width = view.width
                    val height = view.height
                    if (width <= 0 || height <= 0) return@onActivity
                    val features = current.queryRenderedFeatures(
                        RectF(0f, 0f, width.toFloat(), height.toFloat()),
                        "regional-roads",
                        "regional-paths",
                    )
                    val names = features.mapNotNull { feature ->
                        feature.getStringProperty("name")?.takeIf { it.isNotBlank() }
                    }.distinct()
                    if (names.isNotEmpty()) {
                        hits.set(names)
                        ready = true
                    }
                }
                ready
            }
            Log.i("REGIONAL_MAP", "stage=features $label count=${hits.get().size} names=${hits.get()}")
            assertTrue(hits.get().toString(), hits.get().isNotEmpty())
            var beforeZoom=0.0
            scenario.onActivity {beforeZoom=map.get()!!.cameraPosition.zoom;controls.zoomIn()}
            await {
                var moved = false
                scenario.onActivity { map.get()?.cameraPosition?.zoom?.let { moved = it > beforeZoom + 0.4 } }
                moved
            }
            Log.i("REGIONAL_MAP", "stage=zoom-moved $label")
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
        } finally {
            scenario.close()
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

    private fun await(condition: () -> Boolean) {
        val end = android.os.SystemClock.elapsedRealtime() + 90_000
        while (!condition()) {
            check(android.os.SystemClock.elapsedRealtime() < end) { "REGIONAL_MAP_TIMEOUT" }
            Thread.sleep(150)
        }
    }
}
