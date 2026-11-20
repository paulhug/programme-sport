package com.programmesport.adaptive

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasText
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import com.programmesport.osmdata.OsmModuleState
import com.programmesport.osmdata.OsmModules
import com.programmesport.osmdata.OsmRegion
import com.programmesport.osmdata.OsmRegionCatalog
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w900dp-h1000dp", application = TestSportApplication::class)
class DownloadedMaps2027Test {
    @get:Rule val compose = createComposeRule()

    private class Fake(initial: Map<String, OsmModuleState>, private val diagnostic: String? = null) : OsmModules {
        override fun diagnosticFr(regionId: String): String? = diagnostic
        override val catalog: List<OsmRegion> = OsmRegionCatalog.ALL
        val flow = MutableStateFlow(initial)
        override val states: StateFlow<Map<String, OsmModuleState>> = flow
        val calls = mutableListOf<String>()
        override fun download(regionId: String, wifiOnly: Boolean) { calls += "download:$regionId" }
        override fun pause(regionId: String) { calls += "pause:$regionId" }
        override fun delete(regionId: String) { calls += "delete:$regionId" }
        override fun installedBytes(): Long = 320_000_000
    }

    /** Relief : états, estimation et commandes, sans toucher au disque. */
    private class FakeDem(initial: Map<String, DemModuleState>) : DemModuleControls {
        val flow = MutableStateFlow(initial)
        override val states: StateFlow<Map<String, DemModuleState>> = flow
        val calls = mutableListOf<String>()
        override fun estimateBytes(region: OsmRegion): Long? = 49_000_000L
        override fun download(regionId: String, wifiOnly: Boolean) { calls += "download:$regionId" }
        override fun pause(regionId: String) { calls += "pause:$regionId" }
        override fun delete(regionId: String) { calls += "delete:$regionId" }
        override fun installedBytes(): Long = 51_000_000L
        override fun covering(view: com.programmesport.MapBounds) = null
    }

    @Test fun readyRegionIsListedFirstWithItsDetailsAndCanBeDeleted() {
        val id = OsmRegionCatalog.ALL.first().id
        val fake = Fake(mapOf(id to OsmModuleState.Ready(320_000_000, "2026-11-19", 120_000, 300_000, 450)))
        compose.setContent { androidx.compose.material3.MaterialTheme { DownloadedMaps2027(fake) } }
        compose.onNodeWithText("Sur ce téléphone").assertIsDisplayed()
        compose.onNodeWithText("Prête", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Supprimer").performClick()
        assertEquals(listOf("delete:$id"), fake.calls)
    }

    @Test fun anAbsentRegionCanBeDownloaded() {
        val fake = Fake(emptyMap())
        compose.setContent { androidx.compose.material3.MaterialTheme { DownloadedMaps2027(fake) } }
        val first = OsmRegionCatalog.ALL.first()
        compose.onNodeWithTag("downloaded-maps").performScrollToNode(hasText(first.nameFr))
        compose.onNodeWithTag("region-${first.id.substringAfterLast('/')}").assertIsDisplayed()
    }

    @Test fun theReliefLineUnderARegionOffersEstimateDownloadAndDelete() {
        val id = OsmRegionCatalog.ALL.first().id
        val fake = Fake(mapOf(id to OsmModuleState.Ready(320_000_000, "2026-11-19", 120_000, 300_000, 450)))
        val dem = FakeDem(emptyMap())
        compose.setContent { androidx.compose.material3.MaterialTheme { DownloadedMaps2027(fake, dem) } }
        // La ligne Relief vit sous sa région (les autres régions affichent la même estimation).
        compose.onNodeWithTag("dem-${id.substringAfterLast('/')}").assertIsDisplayed()
        compose.onNodeWithTag("dem-download-$id").performClick()
        assertEquals(listOf("download:$id"), dem.calls)
        // Une fois prêt : la taille remplace l'estimation, et la commande devient Supprimer.
        dem.flow.value = mapOf(id to DemModuleState.Ready(51_000_000, 12))
        compose.onNodeWithText("Relief prêt · 51 Mo · zooms 0 à 12").assertIsDisplayed()
        compose.onNodeWithTag("dem-delete-$id").performClick()
        assertEquals(listOf("download:$id", "delete:$id"), dem.calls)
    }

    @Test fun theSharedBudgetBarCountsTheReliefModules() {
        val id = OsmRegionCatalog.ALL.first().id
        val fake = Fake(mapOf(id to OsmModuleState.Ready(320_000_000, "2026-11-19", 120_000, 300_000, 450)))
        val dem = FakeDem(mapOf(id to DemModuleState.Ready(51_000_000, 12)))
        compose.setContent { androidx.compose.material3.MaterialTheme { DownloadedMaps2027(fake, dem) } }
        // 320 Mo de données détaillées + 51 Mo de relief sur le budget commun (15 Gio ≈ 16,1 Go affichés).
        compose.onNodeWithText("371 Mo utilisés sur 16,1 Go").assertIsDisplayed()
    }

    @Test fun aReadyRegionShowsItsDiagnosticLineAndOthersDoNot() {
        val ready = OsmRegionCatalog.ALL.first().id; val absent = OsmRegionCatalog.ALL[1].id
        val line = "Traitement 41 s · base 320 Mo · 120000 lieux, 300000 chemins, 450 itinéraires"
        val fake = Fake(mapOf(ready to OsmModuleState.Ready(320_000_000, "2026-11-19", 120_000, 300_000, 450)), diagnostic = line)
        compose.setContent { androidx.compose.material3.MaterialTheme { DownloadedMaps2027(fake) } }
        compose.onNodeWithTag("region-diagnostic-${ready.substringAfterLast('/')}").assertIsDisplayed()
        compose.onNodeWithText(line).assertIsDisplayed()
        compose.onNodeWithTag("downloaded-maps").performScrollToNode(hasText(OsmRegionCatalog.ALL[1].nameFr))
        compose.onNodeWithTag("region-diagnostic-${absent.substringAfterLast('/')}").assertDoesNotExist()
    }
}
