package com.programmesport.adaptive

import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import com.programmesport.GeoPoint
import com.programmesport.regional.RegionalAtlas
import com.programmesport.regional.RegionalMapStore
import android.graphics.Bitmap
import kotlinx.coroutines.*
import java.io.File
import java.io.ByteArrayOutputStream
import kotlin.math.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MapBackgroundPolicyTest {
    @get:Rule val compose = createComposeRule()

    @Test fun aReadyRegionFallsBackToTheEnabledBackgroundWhenTheViewportLeavesItsCoverage() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val directory = File(context.cacheDir, "synthetic-region-${java.util.UUID.randomUUID()}")
        val source = File.createTempFile("synthetic-region-", ".pmtiles", context.cacheDir)
        val inside = GeoPoint(45.96, 6.88)
        val outside = GeoPoint(45.961, 6.881)
        val card = RegionalAtlas.Card("synthetic-region", "SYNTHETIC local coverage", 6.8797, 45.9597, 6.8803, 45.9603,
            "ODbL-1.0", "SYNTHETIC fixture", "2026-11-03", "Synthetic geometry, no real-world coverage claim")
        source.writeBytes(RegionalAtlas.build(card, listOf(RegionalAtlas.Line("roads", "path", "SYNTHETIC",
            listOf(inside, GeoPoint(45.9601, 6.8801)))), emptyList(), 12..12))
        val store = RegionalMapStore(directory)
        val opened = store.importFile(source)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        val regional = RegionalMapController(context, scope, store)
        regional.select(opened.card.slug)
        val cache = File(context.cacheDir, "map-tiles").apply { mkdirs() }
        val png = ByteArrayOutputStream().also { output ->
            Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888).also { bitmap ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, output); bitmap.recycle()
            }
        }.toByteArray()
        val cached = mutableListOf<File>()
        // Cover the tiny movement with fresh synthetic raster cache entries, so this UI regression makes no HTTP call.
        for (z in 14..16) {
            val count = 1 shl z
            val x = floor((outside.lon + 180) / 360 * count).toInt()
            val radians = Math.toRadians(outside.lat)
            val y = floor((1 - ln(tan(radians) + 1 / cos(radians)) / PI) / 2 * count).toInt()
            for (dx in -8..8) for (dy in -8..8) {
                File(cache, "IGN-$z-${x + dx}-${y + dy}.png").also { it.writeBytes(png); cached += it }
            }
        }
        var point by mutableStateOf(inside)
        var network by mutableStateOf(true)
        var online by mutableStateOf(false)
        val controls = OutdoorMapControls()
        MapLoadCenter.resetForTest()
        compose.setContent { MaterialTheme {
            NativeRouteMap(point, null, null, online, regionalMaps = regional, bare = true, controls = controls,
                onAllowLiveTiles = { online = true }, networkAvailable = network)
        } }
        try {
            compose.awaitOrDump("verified READY region selected") { regional.state.value.opened != null && controls.layer == "Région hors ligne" }
            assertEquals(RegionalMapStore.Presence.READY, regional.state.value.regions.single().presence)
            compose.onNodeWithText("Carte hors ligne").assertExists()
            compose.onNodeWithText("Une partie de la vue est hors de la carte téléchargée.").assertExists()
            compose.runOnIdle { online = true }
            compose.awaitOrDump("local region retained while its centre is covered") { controls.layer == "Région hors ligne" }
            compose.runOnIdle { point = outside }
            compose.awaitOrDump("same enabled background resumes outside the local region") { controls.layer == "Plan IGN" }
            assertTrue(online)
            compose.runOnIdle { network = false }
            compose.awaitOrDump("network loss outside an archive retains the cache-capable background") { controls.layer == "Plan IGN" }
            compose.onNodeWithText("Pas de réseau : fond de carte indisponible ici").assertDoesNotExist()
            assertTrue(regional.state.value.enabled)
            assertTrue("Fresh synthetic cache must avoid HTTP", MapLoadCenter.state.value.observations.isEmpty())
        } finally {
            scope.cancel(); cached.forEach { it.delete() }; source.delete(); directory.deleteRecursively()
        }
    }

    @Test fun missingPreferenceEnablesMapsAndAnExplicitOffSurvivesANewOwner() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("map-background-fixture", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
        val first = MapBackgroundPreference(prefs)
        assertTrue(first.value)
        first.value = false
        assertFalse(MapBackgroundPreference(prefs).value)
        first.value = true
        assertTrue(MapBackgroundPreference(prefs).value)
        prefs.edit().clear().commit()
        assertTrue(MapBackgroundPreference(prefs).value)
    }

    @Test fun preparationNamesTheRealRegionalPackageAndSizeBeforeOpeningItsPrivateSource() {
        var point by mutableStateOf(GeoPoint(44.7, 6.8))
        var opened: String? = null
        var imports = 0
        compose.setContent {
            CompositionLocalProvider(LocalUriHandler provides object : UriHandler {
                override fun openUri(uri: String) { opened = uri }
            }) { MaterialTheme { RegionalMapPreparation(point, false, true, { imports++ }) } }
        }
        compose.onNodeWithTag("regional-map-download-size").assertTextContains("6456437 octets", substring = true)
        assertNull(opened)
        compose.onNodeWithTag("regional-map-download-source").performClick()
        assertTrue(opened!!.endsWith("/regional-archives/fr-queyras.pmtiles"))
        assertEquals(0, imports)
        compose.onNodeWithTag("regional-map-import-preparation").performClick()
        assertEquals(1, imports)
        compose.runOnIdle { point = GeoPoint(0.0, 0.0) }
        compose.onNodeWithTag("regional-map-download-source").assertDoesNotExist()
        compose.onNodeWithTag("regional-map-download-size").assertDoesNotExist()
        compose.onNodeWithText("Aucun paquet régional n’est publié pour cette zone. Tu peux importer une archive régionale compatible.").assertExists()
    }

    @Test fun coveredOfflineMapIsQuietButAnUncoveredViewOffersExplicitRecovery() {
        var covered by mutableStateOf(true)
        var network by mutableStateOf(true)
        var online by mutableStateOf(false)
        var fundUnavailable by mutableStateOf(true)
        var enabled = 0
        var downloads = 0
        compose.setContent { MaterialTheme {
            MapBackgroundNotice(online, covered, network, { enabled++; online = true }, { downloads++ }, fundUnavailable = fundUnavailable)
        } }
        compose.onNodeWithText("Carte hors ligne").assertExists()
        compose.onNodeWithTag("map-background-enable").assertDoesNotExist()
        compose.onNodeWithTag("map-background-download").assertDoesNotExist()
        compose.runOnIdle { covered = false }
        compose.onNodeWithText("Fond de carte en ligne désactivé").assertExists()
        compose.onNodeWithText("Pas de carte téléchargée ici.").assertExists()
        compose.onNodeWithTag("map-background-download").performClick()
        assertEquals(1, downloads)
        compose.runOnIdle { network = false }
        compose.onNodeWithTag("map-background-download").assertIsNotEnabled()
        compose.onNodeWithTag("map-background-enable").performClick()
        assertEquals(1, enabled)
        compose.onNodeWithText("Pas de réseau : fond de carte indisponible ici").assertExists()
        compose.runOnIdle { fundUnavailable = false }
        compose.onNodeWithText("Pas de réseau : fond de carte indisponible ici").assertDoesNotExist()
        compose.onNodeWithText("Sans réseau").assertExists()
    }
}
