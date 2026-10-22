package com.programmesport.regional

import com.programmesport.GeoPoint
import com.programmesport.OfflineMapLimits
import com.programmesport.RouteMath
import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * JVM seulement. Les archives viennent d'extraits OSM bruts, pas d'un rendu Android
 * et pas d'un mode avion sur téléphone.
 */
class RegionalMapTest {
    @Test fun tileIdsMatchThePublishedVectors() {
        assertEquals(0L, PmTiles.zxyToTileId(0, 0, 0))
        assertEquals(1L, PmTiles.zxyToTileId(1, 0, 0))
        assertEquals(2L, PmTiles.zxyToTileId(1, 0, 1))
        assertEquals(4L, PmTiles.zxyToTileId(1, 1, 0))
        assertEquals(3L, PmTiles.zxyToTileId(1, 1, 1))
        assertEquals(5L, PmTiles.zxyToTileId(2, 0, 0))
        assertEquals(7L, PmTiles.zxyToTileId(2, 1, 1))
        assertEquals(17L, PmTiles.zxyToTileId(2, 3, 1))
        assertEquals(19832585L, PmTiles.zxyToTileId(12, 2130, 1476))
        assertEquals(317321365L, PmTiles.zxyToTileId(14, 8520, 5904))
        listOf(0 to 0 to 0, 2 to 3 to 1, 14 to 8520 to 5904).forEach { (zx, y) ->
            val (z, x) = zx
            assertEquals(Triple(z, x, y), PmTiles.tileIdToZxy(PmTiles.zxyToTileId(z, x, y)))
        }
    }

    @Test fun aShortRoadRoundTripsAtTwoZoomsWithoutAStraightJoin() {
        val card = sampleCard()
        val left = listOf(GeoPoint(45.800, 6.970), GeoPoint(45.801, 6.972))
        val right = listOf(GeoPoint(45.805, 6.978), GeoPoint(45.806, 6.979))
        val bytes = RegionalAtlas.build(card, listOf(
            RegionalAtlas.Line("roads", "residential", "Via Test", left),
            RegionalAtlas.Line("paths", "path", "Sentier Test", right),
        ), listOf(RegionalAtlas.Place("alpine_hut", "Rifugio Test", GeoPoint(45.802, 6.974), drinking = "maybe")))
        val root = folder()
        val store = RegionalMapStore(root)
        val opened = store.publish(bytes, card)
        val again = PmTiles.Archive(File(opened.file.path))
        assertEquals(RegionalMapStore.Presence.READY, store.presence(card.slug))
        listOf(12, 14).forEach { zoom ->
            val names = namesAt(again, card, zoom)
            assertTrue(names.toString(), "Via Test" in names)
            assertTrue("Sentier Test" in names)
        }
        val hut = features(again, card, 14).filter { it.kind == "alpine_hut" }
        assertEquals(listOf("Rifugio Test"), hut.map { it.name })
        assertTrue(hut.all { it.drinking == null })
        val road = features(again, card, 14).first { it.name == "Via Test" }
        assertTrue(road.lonLat.size >= 2)
        val gap = RouteMath.distance(GeoPoint(left.last().lat, left.last().lon), GeoPoint(right.first().lat, right.first().lon))
        val drawn = road.lonLat.zipWithNext().sumOf { (a, b) ->
            RouteMath.distance(GeoPoint(a.second, a.first), GeoPoint(b.second, b.first))
        }
        assertTrue("route $drawn gap $gap", drawn < gap)
    }

    @Test fun courmayeurAndAorakiReopenFromDiskAndDoNotFillTheGap() {
        val root = folder()
        val store = RegionalMapStore(root)
        val courmayeur = publishResource(store, "/regional/it-courmayeur.json")
        val aoraki = publishResource(store, "/regional/nz-aoraki.json")
        assertEquals(setOf("it-courmayeur", "nz-aoraki"), setOf(courmayeur.card.slug, aoraki.card.slug))
        val closedCourmayeur = PmTiles.Archive(courmayeur.file)
        val closedAoraki = PmTiles.Archive(aoraki.file)
        listOf(12, 13, 14).forEach { zoom ->
            val italy = namesAt(closedCourmayeur, courmayeur.card, zoom)
            assertTrue(italy.toString(), "Viale Monte Bianco" in italy || "Traforo del Monte Bianco" in italy)
            assertTrue(italy.toString(), "Strada del Villair" in italy)
            assertFalse("Hooker Valley Track" in italy)
            val nz = namesAt(closedAoraki, aoraki.card, zoom)
            assertTrue(nz.toString(), "Hooker Valley Track" in nz)
            assertTrue(nz.toString(), "Mount Cook Road" in nz || "Tasman Valley Road" in nz)
            assertFalse("Strada del Villair" in nz)
        }
        val peaks = features(closedAoraki, aoraki.card, 14).filter { it.kind == "peak" }.map { it.name }
        assertTrue(peaks.toString(), "Mount Wakefield" in peaks)
        assertFalse(peaks.contains("Aoraki / Mount Cook"))
        val huts = features(closedCourmayeur, courmayeur.card, 14).filter { it.kind == "alpine_hut" }
        assertTrue(huts.any { it.name == "Rifugio Pavillon" && it.drinking == null })
        val taps = features(closedCourmayeur, courmayeur.card, 14).filter { it.kind == "drinking_water" }
        assertTrue(taps.isNotEmpty())
        assertTrue(taps.all { it.drinking == null })
        val metadata = closedCourmayeur.metadataJson()
        RegionalAtlas.LIMITS_FR.forEach { assertTrue(metadata, metadata.contains(it)) }
        assertTrue(metadata.contains("OpenStreetMap"))
        assertFalse(metadata.contains("tile.openstreetmap.org"))
        val town = GeoPoint(45.796, 6.968)
        val chamonix = GeoPoint(45.9237, 6.8694)
        val zermatt = GeoPoint(46.0207, 7.7491)
        val cook = GeoPoint(-43.735, 170.097)
        val summit = GeoPoint(-43.595, 170.142)
        assertEquals(listOf("it-courmayeur"), store.readyCovering(town))
        assertEquals(listOf("nz-aoraki"), store.readyCovering(cook))
        assertTrue(store.readyCovering(summit).isEmpty())
        assertTrue(store.readyCovering(chamonix).isEmpty())
        assertTrue(store.readyCovering(zermatt).isEmpty())
        assertTrue(store.readyCovering(GeoPoint(45.75, 4.85)).isEmpty())
        assertNull(closedCourmayeur.tile(14, 0, 0))
        assertTrue(courmayeur.file.parentFile.list()?.contains("published.pmtiles") == true)
        assertFalse(courmayeur.file.path.contains("45."))
    }

    @Test fun partialCorruptAndInterruptedReplacementDoNotBecomeReady() {
        val root = folder()
        val store = RegionalMapStore(root, archiveBytes = 50)
        val card = sampleCard()
        val bytes = RegionalAtlas.build(card, listOf(RegionalAtlas.Line(
            "roads", "residential", "Via Test", listOf(GeoPoint(45.800, 6.970), GeoPoint(45.801, 6.972)),
        )), emptyList())
        val refused = runCatching { store.publish(bytes, card) }
        assertTrue(refused.exceptionOrNull() is IllegalArgumentException)
        assertTrue(refused.exceptionOrNull()!!.message!!.contains("plafond IGN"))
        assertEquals(RegionalMapStore.Presence.ABSENT, store.presence(card.slug))
        val openStore = RegionalMapStore(root)
        val first = openStore.publish(bytes, card)
        val hash = first.card.sha256
        val bad = runCatching { openStore.publish(byteArrayOf(1, 2, 3, 4), card) }
        assertTrue(bad.exceptionOrNull() is IllegalArgumentException)
        val kept = requireNotNull(openStore.open(card.slug))
        assertEquals(hash, kept.card.sha256)
        MoveGate.remaining = 4
        try {
            val cut = runCatching { openStore.publish(bytes, card) }
            val cutError = cut.exceptionOrNull()
            assertTrue(cutError is IllegalArgumentException)
            assertTrue(cutError!!.message!!, cutError.message!!.contains("précédente"))
            assertEquals(RegionalMapStore.Presence.READY, openStore.presence(card.slug))
            assertEquals(hash, requireNotNull(openStore.open(card.slug)).card.sha256)
            val dir = File(root, card.slug)
            assertTrue(File(dir, "published.pmtiles").isFile)
            assertFalse(File(dir, "previous.pmtiles").exists())
            assertFalse(File(dir, "incoming.pmtiles").exists())
        } finally {
            MoveGate.remaining = Int.MAX_VALUE
        }
        File(root, "${card.slug}/incoming.pmtiles").writeBytes(ByteArray(32) { 7 })
        assertEquals(RegionalMapStore.Presence.READY, openStore.presence(card.slug))
        val published = File(root, "${card.slug}/published.pmtiles")
        val flipped = published.readBytes()
        flipped[flipped.size / 2] = (flipped[flipped.size / 2] + 1).toByte()
        published.writeBytes(flipped)
        assertEquals(RegionalMapStore.Presence.CORRUPT, openStore.presence(card.slug))
        assertNull(openStore.open(card.slug))
        openStore.delete(card.slug)
        assertEquals(RegionalMapStore.Presence.ABSENT, openStore.presence(card.slug))
        File(root, "it-partial").mkdirs()
        File(root, "it-partial/incoming.pmtiles").writeBytes(byteArrayOf(1, 2, 3))
        assertEquals(RegionalMapStore.Presence.PARTIAL, RegionalMapStore(root).presence("it-partial"))
        assertEquals(256L * 1024 * 1024, OfflineMapLimits.TOTAL_BYTES)
        assertEquals(64L * 1024 * 1024, OfflineMapLimits.PACKAGE_BYTES)
    }

    @Test fun offlineStyleHasNoRemoteTileUrlAndKeepsAGapInTheTrace() {
        val path = "/tmp/programme-sport-regional/it-courmayeur/published.pmtiles"
        val style = RegionalMapStyle.json(path, listOf(
            listOf(GeoPoint(45.80, 6.97), GeoPoint(45.801, 6.972)),
            emptyList(),
            listOf(GeoPoint(45.81, 6.99), GeoPoint(45.812, 6.992)),
        ), "© contributeurs OpenStreetMap")
        assertTrue(style.contains("pmtiles://file://$path"))
        assertFalse(style.contains("http://"))
        assertFalse(style.contains("https://"))
        assertFalse(style.contains("tile.openstreetmap.org"))
        assertFalse(style.contains("glyphs"))
        assertTrue(style.indexOf("\"paths\"") < style.indexOf("\"route-line\""))
        assertEquals(2, Regex("\"LineString\"").findAll(style).count())
        assertTrue(style.contains("OpenStreetMap"))
    }

    private fun publishResource(store: RegionalMapStore, resource: String): RegionalMapStore.Open {
        val (card, lines, places) = load(resource)
        return store.publish(RegionalAtlas.build(card, lines, places), card)
    }

    private fun load(resource: String): Triple<RegionalAtlas.Card, List<RegionalAtlas.Line>, List<RegionalAtlas.Place>> {
        val text = requireNotNull(javaClass.getResourceAsStream(resource)).readBytes().decodeToString()
        val json = Json { ignoreUnknownKeys = true }
        val card = json.decodeFromString(RegionalAtlas.Card.serializer(), text)
        val root = json.parseToJsonElement(text).jsonObject
        fun textOf(obj: kotlinx.serialization.json.JsonObject, key: String): String? {
            val value = obj[key] ?: return null
            if (value is JsonNull) return null
            return value.jsonPrimitive.content
        }
        val lines = root.getValue("lines").jsonArray.map { element ->
            val obj = element.jsonObject
            RegionalAtlas.Line(
                textOf(obj, "layer")!!,
                textOf(obj, "kind")!!,
                textOf(obj, "name"),
                obj.getValue("pts").jsonArray.map { pair ->
                    val coords = pair.jsonArray
                    GeoPoint(coords[0].jsonPrimitive.content.toDouble(), coords[1].jsonPrimitive.content.toDouble())
                },
            )
        }
        val places = root.getValue("places").jsonArray.map { element ->
            val obj = element.jsonObject
            RegionalAtlas.Place(
                textOf(obj, "kind")!!,
                textOf(obj, "name"),
                GeoPoint(textOf(obj, "lat")!!.toDouble(), textOf(obj, "lon")!!.toDouble()),
                textOf(obj, "drinking"),
            )
        }
        return Triple(card, lines, places)
    }

    private fun namesAt(archive: PmTiles.Archive, card: RegionalAtlas.Card, zoom: Int) =
        features(archive, card, zoom).mapNotNull { it.name }.toSet()

    private fun features(archive: PmTiles.Archive, card: RegionalAtlas.Card, zoom: Int): List<VectorTile.Decoded> {
        val (x0, yNorth) = VectorTile.tileIndex(zoom, card.west, card.north)
        val (x1, ySouth) = VectorTile.tileIndex(zoom, card.east, card.south)
        val found = mutableListOf<VectorTile.Decoded>()
        for (x in minOf(x0, x1)..maxOf(x0, x1)) {
            for (y in minOf(yNorth, ySouth)..maxOf(yNorth, ySouth)) {
                val tile = archive.tile(zoom, x, y) ?: continue
                found += VectorTile.decode(tile, zoom, x, y)
            }
        }
        return found
    }

    private fun sampleCard() = RegionalAtlas.Card(
        slug = "it-sample",
        titleFr = "Essai",
        west = 6.96,
        south = 45.79,
        east = 6.99,
        north = 45.82,
        license = "ODbL-1.0",
        attribution = "© contributeurs OpenStreetMap",
        dataDate = "2026-10-15T20:21:10Z",
        methodFr = "Géométrie d'essai, sans serveur de tuiles.",
    )

    private fun folder(): File = File.createTempFile("regional-map-", "").also {
        it.delete()
        it.mkdirs()
    }
}
