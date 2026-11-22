package com.programmesport.adaptive

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.map.VectorBasemapSource
import kotlinx.serialization.json.*
import java.io.File
import java.net.URI
import java.net.URLDecoder
import kotlin.math.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MapLayersTest {
    @get:Rule val compose = createComposeRule()

    private fun capture(name: String) {
        val file = File("build/screenshots/$name.png")
        file.parentFile!!.mkdirs()
        file.outputStream().use {
            compose
                .onRoot()
                .captureToImage()
                .asAndroidBitmap()
                .compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    @Test
    fun overlaysUseThePublishedMatricesAndRemainAvailableAboveTheirNativeZoom() {
        assertEquals(256, rasterStyleTileSize(1f))
        assertEquals(128, rasterStyleTileSize(3f))
        assertEquals(256, rasterStyleTileSize(1.5f))
        assertEquals(14, rasterSourceZoom(14.0, 1f, 0, 19))
        assertEquals(16, rasterSourceZoom(15.0, 3f, 0, 19))
        assertEquals(19, rasterSourceZoom(18.0, 3f, 0, 19))
        val sharp = routeMapStyle(listOf(MapLayer.IGN, MapLayer.OSM, MapLayer.PHOTO), null, emptyList(), null, null, emptyList(), null, false, rasterStyleTileSize(3f))
        assertTrue(sharp.contains("\"tileSize\":128"))
        assertTrue(sharp.contains("GEOGRAPHICALGRIDSYSTEMS.PLANIGNV2"))
        assertTrue(sharp.contains("ORTHOIMAGERY.ORTHOPHOTOS"))
        // D-47 §1: the base selector now draws the canonical vector source; IGN/photo remain optional raster overlays.
        val document = Codec.json.parseToJsonElement(sharp).jsonObject
        val sources = document.getValue("sources").jsonObject
        val vector = sources.getValue(VectorBasemapSource.SOURCE_ID).jsonObject
        assertEquals("vector", vector.getValue("type").jsonPrimitive.content)
        assertEquals(VectorBasemapSource.TILES, vector.getValue("tiles").jsonArray.single().jsonPrimitive.content)
        assertEquals(VectorBasemapSource.MAX_ZOOM, vector.getValue("maxzoom").jsonPrimitive.int)
        assertEquals(VectorBasemapSource.GLYPHS, document.getValue("glyphs").jsonPrimitive.content)
        assertFalse(sources.containsKey("tiles-OSM"))
        assertFalse(sharp.contains("tile.openstreetmap.org"))
        for (id in listOf("tiles-IGN", "tiles-PHOTO")) {
            val overlay = sources.getValue(id).jsonObject
            assertEquals("raster", overlay.getValue("type").jsonPrimitive.content)
            assertEquals(128, overlay.getValue("tileSize").jsonPrimitive.int)
        }
        assertEquals(17, MapLayer.SLOPES.nativeZoom(18.0))
        assertEquals(16, MapLayer.WINTER.nativeZoom(18.0))
        assertEquals(15, MapLayer.RELIEF.nativeZoom(18.0))
        assertNull(MapLayer.WINTER.nativeZoom(5.9))
        assertNull(MapLayer.CONTOURS.nativeZoom(5.9))
        val url = URLDecoder.decode(MapLayer.WINTER.url(8505, 5831, 14), "UTF-8")
        assertTrue(url.contains("LAYER=TRACES.RANDO.HIVERNALE"))
        assertTrue(url.contains("TILEMATRIXSET=PM_6_16"))
        assertTrue(MapLayer.WINTER.covers(8505, 5831, 14)) // Alpine public viewport
        assertFalse(MapLayer.WINTER.covers(8299, 5636, 14)) // Paris is outside published coverage
    }

    @Test
    fun aDrawableTraceLegendStaysAboveTheAttributionAtDoubleTextSize() {
        val origin=GeoPoint(45.96,6.88)
        var segment by mutableStateOf(listOf(origin))
        compose.setContent {
            val density=LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density,2f)) {
                MaterialTheme {Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    NativeRouteMap(origin,null,null,false,measured=listOf(segment))
                }}
            }
        }
        compose.onNodeWithTag("map-route-legend").assertDoesNotExist()
        compose.runOnIdle {segment=listOf(origin,GeoPoint(45.961,6.881))}
        compose.onNodeWithTag("map-route-legend").performScrollTo().assertIsDisplayed()
        val legend=compose.onNodeWithTag("map-route-legend").fetchSemanticsNode().boundsInRoot
        val credit=compose.onNodeWithTag("map-inline-attribution").fetchSemanticsNode().boundsInRoot
        assertTrue("Legend must not cover the attribution: $legend / $credit",legend.bottom<=credit.top)
    }

    @Test
    fun topo25OpensTheOfficialViewerAtTheCurrentViewportOnlyAfterAnExplicitClick() {
        val center = GeoPoint(45.96, 6.88)
        var opened: String? = null
        val handler =
            object : UriHandler {
                override fun openUri(uri: String) {
                    opened = uri
                }
            }
        compose.setContent {
            CompositionLocalProvider(LocalUriHandler provides handler) {
                MaterialTheme {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        NativeRouteMap(center, null, null, false)
                    }
                }
            }
        }
        assertNull(opened)
        compose.onNodeWithTag("map-about").performScrollTo().performClick()
        compose.onNodeWithTag("open-topo25").performScrollTo().performClick()
        val url = URI(opened!!)
        assertEquals("https", url.scheme)
        assertEquals("cartes.gouv.fr", url.host)
        val query = URLDecoder.decode(url.rawQuery, "UTF-8")
        assertTrue(query.contains("c=6.88,45.96"))
        assertTrue(query.contains("z=15"))
        assertTrue(query.contains("GEOGRAPHICALGRIDSYSTEMS.MAPS.SCAN25TOUR\$GEOPORTAIL"))
        assertFalse(query.contains("apikey", ignoreCase = true))
        compose.onNodeWithTag("map-gestures").assertExists()
        compose.onNodeWithTag("map-tiles-suspended").assertDoesNotExist()
    }

    @Test fun anExplicitlyDisabledBackgroundOffersReactivationForTheSameViewport() {
        var allowed = 0
        compose.setContent {
            MaterialTheme {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    NativeRouteMap(GeoPoint(45.96, 6.88), null, null, false, privateViewport = true, onAllowLiveTiles = { allowed++ })
                }
            }
        }
        compose.onNodeWithText("Fond de carte en ligne désactivé").assertExists()
        compose.onNodeWithTag("map-background-enable").performScrollTo().performClick()
        assertEquals(1, allowed)
    }

    @Test
    fun realIgnTilesCanBeOverlaidAndToggledWithoutTouchingTheSelectedRoute() {
        val cache = File(ApplicationProvider.getApplicationContext<Context>().cacheDir, "map-tiles")
        cache.mkdirs()
        for (layer in listOf("IGN", "SLOPES", "WINTER")) for (x in 8504..8506) for (y in
            5830..5832) {
            val name = "$layer-14-$x-$y.png"
            javaClass.getResourceAsStream("/map-layers/$name")!!.use { source ->
                File(cache, name).outputStream().use { source.copyTo(it) }
            }
        }
        compose.setContent {
            MaterialTheme {
                Surface {
                    Column(
                        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)
                    ) {
                        Text(
                            "Exemple public · massif du Mont-Blanc",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        NativeRouteMap(GeoPoint(45.96, 6.88), null, null, false)
                    }
                }
            }
        }
        compose.onNodeWithText("−").performScrollTo().performClick() // 15 -> 14
        compose.onNodeWithTag("layer-slopes").performScrollTo().performClick().assertIsOn()
        compose.onNodeWithTag("layer-winter").performScrollTo().performClick().assertIsOn()
        compose.onNodeWithTag("map-about").performScrollTo().performClick()
        compose.onNodeWithTag("open-topo25").performScrollTo()
        compose.onNodeWithTag("map-gestures").performScrollTo()
        compose.waitUntil(10000) {
            val bitmap = compose.onNodeWithTag("map-gestures").captureToImage().asAndroidBitmap()
            val pixels = IntArray(bitmap.width * bitmap.height)
            bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
            pixels.count {
                android.graphics.Color.red(it) > 170 &&
                    android.graphics.Color.green(it) < 140 &&
                    android.graphics.Color.blue(it) < 140
            } > 100
        }
        capture("19-couches-ign")
        compose.onNodeWithTag("layer-slopes").performScrollTo().performClick().assertIsOff()
        compose.onNodeWithTag("layer-winter").assertIsOn()
    }

    @Test
    fun allAlternativesAreVisibleAndCanBeFramedWhileTheSelectedRouteStaysHighlighted() {
        val origin = GeoPoint(48.8674, 2.3637)
        val fixture =
            javaClass.getResourceAsStream("/ign-public-loop.json")!!.bufferedReader().readText()
        val first = RouteMath.parseRoute(fixture, RouteRequest(origin, distanceM = 2500.0), 0)
        // Synthetic shapes for visual comparison only, never stored as real routing results.
        val routes =
            (0..4).map { index ->
                val center = RouteMath.destination(origin, 450.0, index * 72.0)
                val points =
                    (0..60).map {
                        RouteMath.destination(center, 450.0, index * 72.0 + 180 + it * 6)
                    }
                first.copy(id = "visual-$index", name = "Boucle ${index + 1}", points = points)
            }
        compose.setContent {
            MaterialTheme {
                Surface {
                    Column(
                        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)
                    ) {
                        Text(
                            "Test d’affichage · tracés synthétiques",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        NativeRouteMap(origin, routes.first(), null, false, alternatives = routes)
                    }
                }
            }
        }
        val map = compose.onNodeWithTag("map-gestures")
        map.assertContentDescriptionContains("5 parcours affichés.", substring = true)
        compose.onNodeWithTag("show-all-routes").performScrollTo().performClick()
        map.assertContentDescriptionContains("1 parcours affichés.", substring = true)
        compose.onNodeWithTag("fit-all-routes").performClick()
        map.assertContentDescriptionContains("5 parcours affichés.", substring = true)
        compose.onNodeWithTag("route-map").performScrollTo()
        capture("20-boucles-simultanees")
    }
}
