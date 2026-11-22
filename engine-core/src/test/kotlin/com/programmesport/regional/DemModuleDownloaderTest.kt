package com.programmesport.regional

import com.programmesport.MapBounds
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.time.Instant
import java.util.concurrent.CancellationException
import kotlin.coroutines.*
import org.junit.Assert.*
import org.junit.Test

class DemModuleDownloaderTest {
    private val date = Instant.parse("2026-11-20T12:00:00Z")
    private fun chamonix() = MapBounds(6.80, 45.85, 6.95, 45.98)
    private val pngSignature = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)

    /** Faux PNG Terrarium déterministe : le contenu distingue chaque tuile. */
    private fun png(t: DemModulePlan.Tile): ByteArray {
        val body = ByteArray(48) { ((it + t.z * 7 + t.x * 13 + t.y * 29) and 0xFF).toByte() }
        return pngSignature + body
    }

    @Test fun explicitActionRequiredBeforeAnyReliefFetch() = withRoot { _, _, downloader ->
        var calls = 0
        assertThrows(IllegalArgumentException::class.java) { immediate {
            downloader.download(DemModulePlan.plan(chamonix()), "chamonix-relief", "Chamonix", date, false, {}, { _, _ ->
                calls++; error("aucune requête attendue")
            })
        } }
        assertEquals(0, calls)
        assertTrue(downloader.installed().isEmpty())
    }

    @Test fun publishedModuleRereadsTileByTileIdenticalToTheFetchedBytes() = withRoot { _, modules, downloader ->
        val plan = DemModulePlan.plan(chamonix())
        val module = immediate { downloader.download(
            plan, "chamonix-relief", "Relief de Chamonix", date, true, {}, { t, limit ->
                val bytes = png(t)
                assertTrue(bytes.size <= limit)
                DemModuleDownloader.FetchedTile(bytes, bytes.size)
            }) }
        assertEquals(File(modules, "chamonix-relief.pmtiles"), module.file)
        assertTrue(module.file.length() in 1..DemModulePlan.MAX_MODULE_BYTES)
        val archive = PmTiles.Archive(module.file)
        archive.validate(PmTiles.TILE_PNG)
        val header = archive.header()
        assertEquals(PmTiles.TILE_PNG, header.tileType)
        assertEquals(PmTiles.COMPRESSION_NONE, header.tileCompression)
        assertEquals(0, header.minZoom)
        assertEquals(12, header.maxZoom)
        assertEquals(plan.tileCount.toLong(), header.addressedTiles)
        assertEquals(chamonix().west, header.minLon, 1e-7)
        assertEquals(chamonix().south, header.minLat, 1e-7)
        assertEquals(chamonix().east, header.maxLon, 1e-7)
        assertEquals(chamonix().north, header.maxLat, 1e-7)
        plan.tiles().forEach { assertArrayEquals(png(it), archive.tile(it.z, it.x, it.y)) }
        // Listing installé et branchement carte : couverture complète seulement.
        assertEquals(listOf("chamonix-relief"), downloader.installed().map { it.slug })
        assertEquals(12, module.maxZoom)
        assertEquals("pmtiles://${module.file.absolutePath}",
            demSourceFor(MapBounds(6.81, 45.86, 6.94, 45.97), downloader.installed()))
        assertNull(demSourceFor(MapBounds(6.0, 45.0, 7.0, 46.0), downloader.installed()))
        assertNull(demSourceFor(MapBounds(7.5, 45.9, 7.6, 45.95), downloader.installed()))
        // Le staging d'un module publié est nettoyé.
        assertFalse(File(modules.parentFile, "staging/chamonix-relief").exists())
    }

    @Test fun resumeAfterInterruptionSkipsAlreadySpooledTiles() = withRoot { root, _, downloader ->
        val plan = DemModulePlan.plan(chamonix())
        assertThrows(IOException::class.java) { immediate {
            downloader.download(plan, "chamonix-relief", "Chamonix", date, true, {}, { t, _ ->
                val bytes = png(t)
                if (t == plan.tiles()[6]) throw IOException("coupure réseau")
                DemModuleDownloader.FetchedTile(bytes, bytes.size)
            })
        } }
        assertTrue(downloader.installed().isEmpty())
        val staging = File(root, "staging/chamonix-relief")
        assertEquals(6, staging.listFiles().orEmpty().count { it.name.endsWith(".png") })
        // Reprise : seules les tuiles manquantes sont retéléchargées.
        var calls = 0
        val module = immediate { downloader.download(plan, "chamonix-relief", "Chamonix", date, true, {}, { t, limit ->
            calls++
            val bytes = png(t)
            assertTrue(bytes.size <= limit)
            DemModuleDownloader.FetchedTile(bytes, bytes.size)
        }) }
        assertEquals(plan.tileCount - 6, calls)
        val archive = PmTiles.Archive(module.file)
        archive.validate(PmTiles.TILE_PNG)
        plan.tiles().forEach { assertArrayEquals(png(it), archive.tile(it.z, it.x, it.y)) }
        assertFalse(staging.exists())
    }

    @Test fun cancellationBeforeEachTilePublishesNothingAndKeepsTheSpool() = withRoot { root, _, downloader ->
        val plan = DemModulePlan.plan(chamonix(), 8)
        // Deux premiers contrôles (avant/après la première tuile) passent, le troisième —
        // avant la deuxième tuile — annule : la première tuile spoolée est conservée.
        var checks = 0
        assertThrows(CancellationException::class.java) { immediate {
            downloader.download(plan, "chamonix-relief", "Chamonix", date, true,
                { if (++checks >= 3) throw CancellationException("synthetic") }, { t, _ ->
                    DemModuleDownloader.FetchedTile(png(t), png(t).size)
                })
        } }
        assertEquals(3, checks)
        assertTrue(downloader.installed().isEmpty())
        val spool = File(root, "staging/chamonix-relief")
        assertEquals(1, spool.listFiles().orEmpty().count { it.name.endsWith(".png") })
        // La reprise après annulation termine le module sans rien republier de partiel.
        val module = immediate { downloader.download(plan, "chamonix-relief", "Chamonix", date, true, {}, { t, _ ->
            DemModuleDownloader.FetchedTile(png(t), png(t).size)
        }) }
        assertEquals(9L, PmTiles.Archive(module.file).header().addressedTiles)
    }

    @Test fun aDifferentPlanForTheSameSlugStartsAFreshStaging() = withRoot { root, _, downloader ->
        assertThrows(IOException::class.java) { immediate {
            downloader.download(DemModulePlan.plan(chamonix()), "chamonix-relief", "Chamonix", date, true, {}, { t, _ ->
                val bytes = png(t)
                if (t == DemModulePlan.Tile(4, 8, 5)) throw IOException("coupure réseau")
                DemModuleDownloader.FetchedTile(bytes, bytes.size)
            })
        } }
        assertEquals(4, File(root, "staging/chamonix-relief").listFiles().orEmpty().count { it.name.endsWith(".png") })
        // Autre niveau de détail pour le même slug : le staging hérité est vidé, tout est retéléchargé.
        var calls = 0
        val module = immediate { downloader.download(
            DemModulePlan.plan(chamonix(), 8), "chamonix-relief", "Chamonix", date, true, {}, { t, _ ->
                calls++
                DemModuleDownloader.FetchedTile(png(t), png(t).size)
            }) }
        assertEquals(9, calls)
        assertEquals(8, module.maxZoom)
        assertEquals(9L, PmTiles.Archive(module.file).header().addressedTiles)
    }

    @Test fun anInvalidTileResponseNeverPublishes() = withRoot { _, _, downloader ->
        assertThrows(IllegalArgumentException::class.java) { immediate {
            downloader.download(DemModulePlan.plan(chamonix(), 8), "chamonix-relief", "Chamonix", date, true, {}, { _, limit ->
                DemModuleDownloader.FetchedTile(byteArrayOf(1, 2, 3), 3.coerceAtMost(limit))
            })
        } }
        assertTrue(downloader.installed().isEmpty())
    }

    @Test fun aFullPhoneRefusesBeforeAnyReliefFetch() {
        val root = Files.createTempDirectory("dem-full").toFile()
        try {
            val downloader = DemModuleDownloader(File(root, "modules"), File(root, "staging"), freeBytes = { DemModuleDownloader.HEADROOM_BYTES })
            var calls = 0
            val e = assertThrows(IllegalArgumentException::class.java) { immediate {
                downloader.download(DemModulePlan.plan(chamonix()), "chamonix-relief", "Chamonix", date, true, {}, { _, _ ->
                    calls++; error("aucune requête attendue")
                })
            } }
            assertTrue(e.message!!.contains("place libre"))
            assertEquals(0, calls)
        } finally { root.deleteRecursively() }
    }

    private fun withRoot(test: (File, File, DemModuleDownloader) -> Unit) {
        val root = Files.createTempDirectory("dem-module-test").toFile()
        try {
            val modules = File(root, "modules")
            test(root, modules, DemModuleDownloader(modules, File(root, "staging"), freeBytes = { Long.MAX_VALUE }))
        } finally { root.deleteRecursively() }
    }

    private fun <T> immediate(block: suspend () -> T): T {
        var outcome: Result<T>? = null
        block.startCoroutine(object : Continuation<T> {
            override val context = EmptyCoroutineContext
            override fun resumeWith(result: Result<T>) { outcome = result }
        })
        return requireNotNull(outcome) { "Synthetic callback must not suspend" }.getOrThrow()
    }
}
