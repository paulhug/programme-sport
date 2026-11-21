package com.programmesport.adaptive

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.programmesport.MapBounds
import com.programmesport.osmdata.OsmModules
import com.programmesport.osmdata.OsmRegionCatalog
import com.programmesport.osmdata.RegionBounds
import com.programmesport.regional.DemModuleDownloader
import com.programmesport.regional.DemModulePlan
import java.time.Instant
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
class DemModulesImplTest {
    private val pngSignature = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
    private fun png(t: DemModulePlan.Tile): ByteArray =
        pngSignature + ByteArray(48) { ((it + t.z * 7 + t.x * 13 + t.y * 29) and 0xFF).toByte() }

    @Test fun budgetRefusalIsVisibleBeforeAnyScheduling() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        // Il ne reste qu'un méga-octet du budget commun : le plus petit relief régional ne tient pas.
        val modules = DemModulesImpl.create(context, osmInstalledBytes = { OsmModules.BUDGET_BYTES - 1_000_000L },
            workManager = { null })
        val id = OsmRegionCatalog.ALL.first().id
        modules.download(id)
        val state = modules.states.value[id]
        assertTrue("état $state", state is DemModuleState.Failed)
        state as DemModuleState.Failed
        assertTrue(state.reasonFr.contains("25 Go"))
        assertFalse(state.retryable)
    }

    @Test fun aPublishedModuleReadsReadyCoversItsViewAndCountsInTheSharedBudget() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val modules = DemModulesImpl.create(context)
        val corse = OsmRegionCatalog.byId("europe/france/corse")!!
        // Petit plan de test (z6) publié par le moteur, comme le ferait le travailleur.
        val plan = DemModulePlan.plan(RegionBounds.of(corse.id)!!, 6)
        val published = runBlocking {
            DemModuleDownloader(modules.demDirectory, modules.stagingRoot).download(
                plan, modules.slug(corse.id), "Relief Corse", Instant.parse("2026-11-20T12:00:00Z"),
                explicitUserAction = true, checkActive = {}, fetch = { t, _ ->
                    DemModuleDownloader.FetchedTile(png(t), png(t).size)
                })
        }
        modules.refresh()
        val state = modules.states.value[corse.id]
        assertTrue("état $state", state is DemModuleState.Ready)
        state as DemModuleState.Ready
        assertEquals(6, state.maxZoom)
        assertEquals(published.file.length(), state.bytes)
        // Recette S21+ : un nouveau démarrage avec un relief déjà installé plantait (init avant idBySlug).
        val restarted = DemModulesImpl.create(context)
        assertTrue("au redémarrage ${restarted.states.value[corse.id]}", restarted.states.value[corse.id] is DemModuleState.Ready)

        // Couverture : la vue entière dans l'emprise du module, sinon rien.
        assertEquals(published.file.absolutePath, modules.covering(MapBounds(8.6, 41.6, 9.3, 42.8))?.file?.absolutePath)
        assertNull(modules.covering(MapBounds(8.0, 41.0, 10.5, 43.5)))  // vue plus grande que la Corse
        assertNull(modules.covering(MapBounds(2.2, 48.8, 2.4, 48.9)))   // Paris
        assertTrue(modules.sourceUrl(MapBounds(8.6, 41.6, 9.3, 42.8))!!.startsWith("pmtiles://"))
        assertNull(modules.sourceUrl(MapBounds(2.2, 48.8, 2.4, 48.9)))

        // Budget commun : le relief publié compte avec les données OSM.
        assertTrue(modules.installedBytes() > 0)
        assertEquals(OsmModules.BUDGET_BYTES - modules.installedBytes(), modules.remainingBudgetBytes(0))
        assertEquals(OsmModules.BUDGET_BYTES - modules.installedBytes() - 1_000_000L, modules.remainingBudgetBytes(1_000_000L))

        // Suppression : plus de module, plus d'état, plus de couverture.
        modules.delete(corse.id)
        assertNull(modules.states.value[corse.id])
        assertNull(modules.covering(MapBounds(8.6, 41.6, 9.3, 42.8)))
        assertEquals(0L, modules.installedBytes())
    }
}
