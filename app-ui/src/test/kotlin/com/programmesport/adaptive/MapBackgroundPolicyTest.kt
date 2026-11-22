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
        // Recette 19/11 : zone synthétique placée en France (Ain, Haute-Savoie) ; hors de France, Rando bascule sur OpenStreetMap.
        val inside = GeoPoint(45.96, 5.38)
        val partial = GeoPoint(45.96, 6.3799)
        val outside = GeoPoint(45.961, 6.381)
        val card = RegionalAtlas.Card("synthetic-region", "SYNTHETIC local coverage", 4.38, 44.96, 6.38, 46.96,
            "ODbL-1.0", "SYNTHETIC fixture", "2026-11-03", "Synthetic geometry, no real-world coverage claim")
        source.writeBytes(RegionalAtlas.build(card, listOf(RegionalAtlas.Line("roads", "path", "SYNTHETIC",
            listOf(inside, GeoPoint(45.9601, 5.3801)))), emptyList(), 12..12))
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
        for (cachedPoint in listOf(inside, outside)) for (z in 14..16) {
            val count = 1 shl z
            val x = floor((cachedPoint.lon + 180) / 360 * count).toInt()
            val radians = Math.toRadians(cachedPoint.lat)
            val y = floor((1 - ln(tan(radians) + 1 / cos(radians)) / PI) / 2 * count).toInt()
            for (dx in -8..8) for (dy in -8..8) {
                File(cache, "IGN-$z-${x + dx}-${y + dy}.png").also { it.writeBytes(png); cached += it }
            }
        }
        var point by mutableStateOf(inside)
        var network by mutableStateOf(true)
        var online by mutableStateOf(false)
        var downloads = 0
        var preparedBounds: com.programmesport.MapBounds? = null
        val controls = OutdoorMapControls().apply { options=true }
        MapLoadCenter.resetForTest()
        compose.setContent { MaterialTheme {
            // This fixture seeds IGN raster cache entries; choose that optional provider explicitly.
            // The product default remains OpenFreeMap and a selected provider is not proof of loaded pixels.
            NativeRouteMap(point, null, null, online, regionalMaps = regional, bare = true, controls = controls,
                initialLayer = MapLayer.IGN,
                onAllowLiveTiles = { online = true }, networkAvailable = network,
                onDownloadRegion = { bounds -> downloads++; preparedBounds = bounds })
        } }
        try {
            compose.awaitOrDump("verified READY region selected") { regional.state.value.opened != null && controls.layer == "Région hors ligne" }
            assertEquals(RegionalMapStore.Presence.READY, regional.state.value.regions.single().presence)
            compose.onNodeWithText("Carte hors ligne").assertExists()
            compose.onNodeWithText("Une partie de la vue est hors de la carte téléchargée.").assertDoesNotExist()
            compose.onNodeWithTag("map-background-enable").assertDoesNotExist()
            compose.onNodeWithText("Détails du zoom 12 agrandis : aucun détail supplémentaire.").assertExists()
            compose.runOnIdle { repeat(4) { controls.zoomOut() } }
            compose.awaitOrDump("legacy archive truthfully reports its minimum usable zoom") {
                compose.onAllNodesWithTag("map-background-zoom-local").fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithText("Carte hors ligne").assertDoesNotExist()
            compose.onNodeWithText("Cette carte hors ligne est disponible à partir du zoom 12.").assertExists()
            compose.onNodeWithTag("map-background-zoom-local").performScrollTo().assertIsDisplayed().performClick()
            compose.awaitOrDump("explicit zoom action makes the local map usable") {
                compose.onAllNodesWithText("Carte hors ligne").fetchSemanticsNodes().isNotEmpty()
            }
            compose.runOnIdle { online = true }
            compose.awaitOrDump("full local coverage remains the effective source with the background enabled") { controls.layer == "Région hors ligne" }
            compose.runOnIdle { online = false; point = partial }
            compose.awaitOrDump("partial local coverage stays visible without HTTP") {
                controls.layer == "Région hors ligne" && compose.onAllNodesWithText("Une partie de la vue est hors de la carte téléchargée.").fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithTag("map-background-download").performScrollTo().assertIsDisplayed().performClick()
            assertEquals(1, downloads)
            assertTrue(requireNotNull(preparedBounds).valid())
            assertTrue(requireNotNull(preparedBounds).contains(partial))
            assertFalse("Preparing a region must not authorize live tiles", online)
            // The callback only prepares this viewport; transfer still needs the separate review confirmation.
            compose.onNodeWithTag("map-background-enable").performScrollTo().assertIsDisplayed().performClick()
            compose.awaitOrDump("partial local coverage gives way to the explicitly selected IGN provider") { controls.layer == "Plan IGN" }
            compose.runOnIdle { point = outside }
            compose.awaitOrDump("the selected IGN provider resumes outside the local region") { controls.layer == "Plan IGN" }
            assertTrue(online)
            compose.runOnIdle { network = false }
            compose.awaitOrDump("network loss outside an archive retains the selected cache-capable IGN provider") { controls.layer == "Plan IGN" }
            compose.onNodeWithText("Pas de réseau : fond de carte indisponible ici").assertDoesNotExist()
            assertTrue(regional.state.value.enabled)
            assertTrue("Fresh synthetic cache must avoid HTTP", MapLoadCenter.state.value.observations.isEmpty())
        } finally {
            scope.cancel(); cached.forEach { it.delete() }; source.delete(); directory.deleteRecursively()
        }
    }

    @Test fun aDisabledBackgroundNeverClaimsOfflineWhenConnectivityIsAvailable() {
        var network by mutableStateOf(true)
        MapLoadCenter.resetForTest()
        compose.setContent {MaterialTheme {Page("SYNTHETIC réseau") {
            NativeRouteMap(GeoPoint(44.7,6.8),null,null,false,networkAvailable=network)
        }}}
        compose.onNodeWithTag("map-offline-badge").assertDoesNotExist()
        compose.runOnIdle {network=false}
        compose.onNodeWithTag("map-offline-badge").assertExists()
        compose.onNodeWithText("Hors ligne").assertExists()
        assertEquals(0,MapLoadCenter.state.value.requested)
    }

    @Test fun theBackgroundSwitchLivesInSettingsAndKeepsItsExistingPreference() {
        val application=ApplicationProvider.getApplicationContext<TestSportApplication>()
        val prefs=application.getSharedPreferences(MapBackgroundPreference.FILE,Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
        val vm=AppModel(application)
        compose.setContent {MaterialTheme {
            SettingsScreen(vm,Snapshot(loaded=true),dismiss={},openAssistantSettings={},openRawModelSmokeTest={},
                openGoals={},openPrograms={},openSync={},openDiagnostics={},openAdvancedPreferences={},
                openBackup={},openCsvExport={},openRestore={},openReset={},openDataManagement={})
        }}
        compose.onNodeWithTag("map-background-switch").performScrollTo().assertIsOn().performClick().assertIsOff()
        assertFalse(MapBackgroundPreference(prefs).value)
        compose.onNodeWithTag("map-background-switch").performClick().assertIsOn()
        assertTrue(MapBackgroundPreference(prefs).value)
    }

    @Test fun privateNetworkConsentIsRememberedOnlyAfterAllowAndDoesNotEnableTheDisabledBackground() {
        val application=ApplicationProvider.getApplicationContext<TestSportApplication>()
        val prefs=application.getSharedPreferences(MapBackgroundPreference.FILE,Context.MODE_PRIVATE)
        prefs.edit().clear().putBoolean(MapBackgroundPreference.KEY,false).commit()
        var owner by mutableIntStateOf(0)
        MapLoadCenter.resetForTest()
        compose.setContent {MaterialTheme { key(owner) {
            var consent by rememberMapLiveTilesConsent()
            Page("SYNTHETIC carte privée") {
                NativeRouteMap(GeoPoint(44.7,6.8),null,null,false,privateViewport=true,networkAvailable=false,
                    liveTilesConsentNeeded=!consent,onConsentLiveTiles={consent=true})
            }
        }}}
        compose.onNodeWithTag("map-private-consent-later").performScrollTo().performClick()
        assertFalse(prefs.getBoolean("private-view-consent",false))
        assertEquals(0,MapLoadCenter.state.value.requested)
        compose.onNodeWithTag("map-private-consent-allow").assertDoesNotExist()
        compose.runOnIdle { owner++ }
        compose.onNodeWithTag("map-private-consent-allow").performScrollTo().performClick()
        assertTrue(prefs.getBoolean("private-view-consent",false))
        assertFalse(MapBackgroundPreference(prefs).value)
        compose.onNodeWithTag("outdoor-location-controls").assertDoesNotExist()
        compose.runOnIdle { owner++ }
        compose.onNodeWithTag("map-private-consent-allow").assertDoesNotExist()
        assertEquals(0,MapLoadCenter.state.value.requested)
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
        compose.onNodeWithText("Aucune archive prépubliée pour cette zone. Tu peux importer un fichier compatible.").assertExists()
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
        compose.onNodeWithTag("map-background-not-downloaded").assertTextEquals("Zone non téléchargée").assertExists()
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
