package com.programmesport.adaptive

import kotlin.math.ceil
import kotlin.math.ln
import org.junit.Assert.*
import org.junit.Test

/**
 * Compares the fund that used to wait on a dense tile grid with the one that paints first.
 * No bitmap, no socket, no Robolectric: the decision itself must not touch the network.
 */
class MapFundLoadTest {
    @Test fun neutralAndRegionalFundsPaintBeforeAnyTile() {
        MapLoadCenter.resetForTest()
        val waited = elapsedNanos { Thread.sleep(80) }
        val neutral = MapLoadCenter.firstPaint(regionalCoversCenter = false)
        val regional = MapLoadCenter.firstPaint(regionalCoversCenter = true)
        assertFalse(neutral.waitedForNetwork)
        assertFalse(regional.waitedForNetwork)
        assertEquals("neutral", neutral.kind)
        assertEquals("regional", regional.kind)
        assertTrue(neutral.elapsedNanos < waited / 4)
        assertTrue(regional.elapsedNanos < 20_000_000)
        assertTrue(MapLoadCenter.state.value.localFund)
        assertFalse(MapLoadCenter.state.value.neutralFund)
    }

    @Test fun aDenseScreenAsksForFewerTilesThanTheDensityShrunkGrid() {
        // 1080×1920 physical pixels at density 3 → 360×640 CSS pixels, the Galaxy case
        // where tileSize 85 blanked OSM once the camera was close.
        val cssW = 360
        val cssH = 640
        val legacySize = legacyTileSize(3f)
        val before = viewportTiles(cssW, cssH, legacySize)
        val after = viewportTiles(cssW, cssH, rasterStyleTileSize(3f))
        assertEquals(85, legacySize)
        assertEquals(128, rasterStyleTileSize(3f)) // Recette 19/11 : netteté sur écran dense, un seul cran de zoom en plus
        assertEquals(40, before)
        assertEquals(15, after)
        assertTrue(before >= after * 2)
        val legacyZoom = legacySourceZoom(15.0, 3f, 19)
        val currentZoom = rasterSourceZoom(15.0, 3f, 0, 19)
        assertEquals(17, legacyZoom)
        assertEquals(16, currentZoom)
        // Two extra zooms was sixteen times the camera grid. One extra zoom is four.
        assertEquals(16, zoomFactor(15, legacyZoom))
        assertEquals(4, zoomFactor(15, currentZoom!!))
        // Camera 18, density 3. The old canvas asked zoom 20 and was clamped to the
        // published maximum. The style tile of 85 CSS pixels made the native renderer
        // ask past 19 anyway, and the transport rejects those URLs: the fund stayed blank.
        assertEquals(19, rasterSourceZoom(18.0, 3f, 0, 19))
        assertTrue(legacySourceZoom(18.0, 3f, 19) >= 19)
    }

    @Test fun statusesStayObservableAndRetryClearsTheAttempt() {
        MapLoadCenter.resetForTest()
        MapLoadCenter.noteFund(false)
        MapLoadCenter.noteRequest()
        MapLoadCenter.noteStatus(429)
        val blocked = MapLoadCenter.state.value
        assertEquals(1, blocked.requested)
        assertEquals(1, blocked.refused)
        assertEquals(MapTileBlock.TROP_DE_DEMANDES, blocked.block)
        assertEquals("429", blocked.reason)
        assertTrue(blocked.neutralFund)
        MapLoadCenter.noteStatus(503)
        assertEquals(MapTileBlock.SERVICE, MapLoadCenter.state.value.block)
        // Recette 19/11 : une tuile absente (404) n'est pas un refus ; un vrai refus (403) l'est tant que rien n'est servi.
        MapLoadCenter.noteStatus(404)
        assertEquals(MapTileBlock.SERVICE, MapLoadCenter.state.value.block)
        MapLoadCenter.noteStatus(403)
        assertEquals(MapTileBlock.REFUS_CLIENT, MapLoadCenter.state.value.block)
        MapLoadCenter.network()
        assertEquals(MapTileBlock.RESEAU, MapLoadCenter.state.value.block)
        MapLoadCenter.consentAbsent()
        assertEquals(MapTileBlock.CONSENTEMENT_ABSENT, MapLoadCenter.state.value.block)
        val generation = MapLoadCenter.retries.value
        MapLoadCenter.retry()
        val again = MapLoadCenter.state.value
        assertEquals(0, again.requested)
        assertEquals(0, again.refused)
        assertEquals(MapTileBlock.AUCUN, again.block)
        assertEquals(generation + 1, again.retries)
        assertEquals(again.retries, MapLoadCenter.retries.value)
        MapLoadCenter.noteRequest()
        MapLoadCenter.noteSessionHit()
        assertEquals(1, MapLoadCenter.state.value.requested)
        assertEquals(1, MapLoadCenter.state.value.received)
    }

    private fun elapsedNanos(block: () -> Unit): Long {
        val started = System.nanoTime()
        block()
        return System.nanoTime() - started
    }

    /** The grid this branch used before da66c47c: 256 CSS pixels divided by the density. */
    private fun legacyTileSize(density: Float): Int {
        val ratio = density.toDouble().takeIf { it.isFinite() && it >= 1.0 } ?: 1.0
        return kotlin.math.floor(256.0 / ratio).toInt().coerceIn(64, 256)
    }

    private fun legacySourceZoom(cameraZoom: Double, density: Float, maxZoom: Int): Int {
        val ratio = density.toDouble().takeIf { it.isFinite() && it >= 1.0 } ?: 1.0
        return ceil(cameraZoom + ln(ratio) / ln(2.0) - 1e-6).toInt().coerceAtMost(maxZoom + 8)
    }

    private fun zoomFactor(camera: Int, source: Int) = 1 shl (2 * (source - camera))

    @Test fun aServedMapIsNotDeclaredUnavailableByIsolatedRefusals() {
        MapLoadCenter.resetForTest()
        MapLoadCenter.noteFund(false)
        MapLoadCenter.noteRequest(); MapLoadCenter.noteStatus(200)
        MapLoadCenter.noteStatus(403); MapLoadCenter.noteStatus(429); MapLoadCenter.noteStatus(503); MapLoadCenter.noteStatus(404)
        assertEquals(MapTileBlock.AUCUN, MapLoadCenter.state.value.block)
        assertEquals(4, MapLoadCenter.state.value.refused)
    }
}
