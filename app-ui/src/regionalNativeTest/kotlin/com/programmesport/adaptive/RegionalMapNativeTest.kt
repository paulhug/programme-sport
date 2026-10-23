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
import com.programmesport.GeoPoint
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
        val courmayeur = publishAsset(store, "it-courmayeur.json")
        val aoraki = publishAsset(store, "nz-aoraki.json")
        val reopened = RegionalMapStore(root)
        assertEquals(RegionalMapStore.Presence.READY, reopened.presence("it-courmayeur"))
        assertTrue(reopened.readyCovering(GeoPoint(45.9237, 6.8694)).isEmpty())
        assertEquals(listOf("it-courmayeur"), reopened.readyCovering(GeoPoint(45.796, 6.968)))
        Log.i("REGIONAL_MAP", "stage=archives-ready")
        try {
            render(courmayeur.file, GeoPoint(45.81, 6.97), 13.0, "Courmayeur", "courmayeur.png")
            render(aoraki.file, GeoPoint(-43.73, 170.10), 13.0, "Aoraki", "aoraki.png")
            assertEquals(0, http.get())
            val published = File(root, "it-courmayeur/published.pmtiles")
            val flipped = published.readBytes()
            flipped[flipped.size / 2] = (flipped[flipped.size / 2] + 1).toByte()
            published.writeBytes(flipped)
            assertEquals(RegionalMapStore.Presence.CORRUPT, RegionalMapStore(root).presence("it-courmayeur"))
            assertEquals(null, RegionalMapStore(root).open("it-courmayeur"))
        } finally {
            GuardedMapResources.httpAttempt = null
            GuardedMapResources.setOnline(false)
            root.deleteRecursively()
        }
    }

    private fun publishAsset(store: RegionalMapStore, name: String): RegionalMapStore.Open {
        val text = InstrumentationRegistry.getInstrumentation().context.assets.open(name).use { it.readBytes().decodeToString() }
        val (card, lines, places) = RegionalAtlas.parseCompact(text)
        return store.publish(RegionalAtlas.build(card, lines, places), card)
    }

    private fun render(archive: File, center: GeoPoint, zoom: Double, label: String, shot: String) {
        val scenario = ActivityScenario.launch(MainActivity::class.java)
        val map = AtomicReference<MapLibreMap>()
        var camera by mutableStateOf(center)
        var level by mutableStateOf(zoom)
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
                        MapLibreRouteRenderer(
                            camera, level, emptyList(), false, null, emptyList(), false,
                            null, null, false, null, null, null, { _, _ -> }, {}, null, {},
                            Modifier.fillMaxSize(), regionalMode = true, regionalFile = archive,
                            regionalAttribution = "© contributeurs OpenStreetMap",
                            measured = gap,
                        )
                    }
                }
            }
            await {
                scenario.onActivity { activity -> find(activity.window.decorView)?.getMapAsync { map.set(it) } }
                map.get()?.style?.isFullyLoaded == true
            }
            Log.i("REGIONAL_MAP", "stage=style-loaded $label")
            val hits = AtomicReference<List<String>>()
            await {
                var ready = false
                scenario.onActivity {
                    val current = map.get() ?: return@onActivity
                    val box = RectF(0f, 0f, 1080f, 1800f)
                    val features = current.queryRenderedFeatures(box, "regional-roads", "regional-paths")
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
            Log.i("REGIONAL_MAP", "stage=features $label count=${hits.get().size}")
            assertTrue(hits.get().toString(), hits.get().isNotEmpty())
            scenario.onActivity { level = zoom + 1.0 }
            await {
                var moved = false
                scenario.onActivity { map.get()?.cameraPosition?.zoom?.let { moved = it > zoom + 0.4 } }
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
