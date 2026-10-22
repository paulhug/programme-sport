package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.*
import java.nio.file.Files
import javax.crypto.KeyGenerator
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], application=TestSportApplication::class)
class OfflineCoveragePresentationTest {
    @get:Rule val compose = createComposeRule()
    @Test fun onlyVerifiedPagesCanBeCalledAvailableAndAHoleRemainsVisible() {
        val dir = Files.createTempDirectory("SYNTHETIC-coverage").toFile()
        val key = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        val a = GeoPoint(45.0, 6.0); val b = GeoPoint(45.01, 6.01)
        val route = RunningRoute("synthetic", "Parcours synthétique", a, listOf(a,b), 1200.0, null, null, mode=RunMode.TRAIL, computedAt=1)
        val area = MapBounds(5.99,44.99,6.02,45.02)
        val manifest = OfflineMapManifest(route=route, bounds=area, marginM=500,
            pages=listOf(OfflineMapPageRef("synthetic", "0".repeat(64), 10, area, OfflineMapLayer.ROADS, 1)),
            layerCounts=mapOf(OfflineMapLayer.ROADS to 1), downloadedAt=1, storedBytes=10)
        var state by mutableStateOf(OfflineRouteState(route=route, manifest=manifest, verifiedPages=0))
        val controller = OfflineRouteController(scope, OfflineMapStore(dir) {key}, OfflineMapService(get={error("Aucun réseau attendu")})) {error("Aucune écriture attendue")}
        try {
            compose.setContent { MaterialTheme { Page("Carte", "Fixture") { OfflineMapPanel(state, controller) {} } } }
            compose.onNodeWithTag("offline-ready").assertDoesNotExist()
            compose.onNodeWithTag("offline-unverified").performScrollTo().assertIsDisplayed()
            compose.runOnIdle { state = state.copy(verifiedPages=1, viewport=OfflineMapViewport(emptyList(), insideCoverage=false)) }
            compose.onNodeWithTag("offline-ready").performScrollTo().assertTextContains("Carte locale vérifiée", substring=true)
            compose.onNodeWithTag("offline-partial").performScrollTo().assertTextContains("des détails de carte manquent sans réseau", substring=true)
            compose.runOnIdle { state = state.copy(integrityFailure=true) }
            compose.onNodeWithTag("offline-ready").assertDoesNotExist()
            compose.onNodeWithTag("offline-unverified").performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("Relief ombré : non inclus.", substring = true).assertExists()
            compose.onNodeWithText("Grille d'altitude du corridor : non préparée", substring = true).assertExists()
            compose.runOnIdle { state = state.copy(reliefNote = "4 altitudes IGN reçues, 1 manquantes laissées vides.") }
            compose.onNodeWithText("4 altitudes IGN reçues", substring = true).assertExists()
        } finally { scope.cancel(); dir.deleteRecursively() }
    }
}
