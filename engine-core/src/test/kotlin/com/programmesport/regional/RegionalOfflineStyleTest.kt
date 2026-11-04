package com.programmesport.regional

import com.programmesport.GeoPoint
import com.programmesport.map.VectorBasemapStyle
import java.io.File
import java.nio.file.Files
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

/** Actual synthetic PMTiles/import/reopen, JVM only. No tiles/fonts/network or Android. */
class RegionalOfflineStyleTest {
    private val card = RegionalAtlas.Card("offline-fixture", "Région synthétique", 6.96, 45.79, 6.99, 45.82,
        "ODbL-1.0", "© contributeurs OpenStreetMap", "2026-11-03", "Fixture synthétique")
    private fun metadata() = RegionalAtlas.metadata(card)
    private fun declared(vararg ids: String) = JsonObject(Json.parseToJsonElement(metadata()).jsonObject +
        ("vector_layers" to JsonArray(ids.map { id -> buildJsonObject {
            put("id", id); put("fields", buildJsonObject { put("kind", "String"); put("name", "String") })
        } }))).toString()

    @Test fun realLegacyArchiveReopensWithBothThemesAndLocalLabelsWithoutChangingItsBytes() {
        val root = Files.createTempDirectory("regional-offline-style-").toFile()
        try {
            val bytes = RegionalAtlas.build(card, listOf(RegionalAtlas.Line("paths", "path", "Sentier synthétique",
                listOf(GeoPoint(45.800, 6.970), GeoPoint(45.801, 6.972)))),
                listOf(RegionalAtlas.Place("alpine_hut", "Refuge synthétique", GeoPoint(45.802, 6.974), null),
                    RegionalAtlas.Place("restaurant", "Commerce caché", GeoPoint(45.802, 6.974), null)))
            val opened = RegionalMapStore(root).publish(bytes, card)
            val before = RegionalMapStore.sha256(opened.file)
            val reopened = RegionalMapStore(root).open(card.slug)!!
            assertEquals(RegionalStyleProfile.Schema.REGIONAL_LINES_V1,
                RegionalStyleProfile.detect(reopened.archive.metadataJson()))
            assertTrue(RegionalLabels.visible(reopened.archive, reopened.card, 14).any { it.text == "Refuge synthétique" })
            assertFalse(RegionalLabels.visible(reopened.archive, reopened.card, 14).any { it.text == "Commerce caché" })
            for (dark in listOf(false, true)) {
                val f = RegionalMapStyle.fragments(reopened.file.absolutePath, reopened.archive.metadataJson(), card.attribution, dark)
                val online = VectorBasemapStyle.fragments(dark)
                val ground = f.layers.first().jsonObject.getValue("paint")
                assertEquals(online.layers.first().jsonObject.getValue("paint"), ground)
                fun colour(layers: JsonArray, id: String) = layers.first {
                    it.jsonObject.getValue("id").jsonPrimitive.content == id
                }.jsonObject.getValue("paint").jsonObject.getValue("line-color")
                assertEquals(colour(online.layers, "basemap-paths"), colour(f.layers, "regional-paths"))
                val localPoints=f.layers.first {it.jsonObject.getValue("id").jsonPrimitive.content=="regional-places"}.jsonObject
                assertTrue(localPoints.getValue("filter").toString().contains("alpine_hut"))
                assertFalse(localPoints.getValue("filter").toString().contains("restaurant"))
                assertEquals(card.attribution, f.attribution)
                assertEquals("pmtiles://file://" + reopened.file.absolutePath,
                    f.sources.getValue("regional").jsonObject.getValue("url").jsonPrimitive.content)
                assertTrue(f.layers.none { it.jsonObject.getValue("type").jsonPrimitive.content == "symbol" })
                val document = Json.parseToJsonElement(RegionalMapStyle.json(reopened.file.absolutePath,
                    attribution = card.attribution, dark = dark)).jsonObject
                assertFalse(document.containsKey("glyphs")); assertFalse(document.containsKey("sprite"))
                assertFalse(document.toString().contains("https://"))
            }
            assertEquals(before, RegionalMapStore.sha256(reopened.file))
            assertEquals(bytes.size.toLong(), reopened.card.bytes)
            assertTrue(reopened.card.covers(GeoPoint(45.802, 6.974)))
        } finally { root.deleteRecursively() }
    }

    @Test fun incompleteOpenMapTilesOrMixedSchemaCannotReplaceAReadyPackage() {
        val root = Files.createTempDirectory("regional-profile-refusal-").toFile()
        try {
            val legacy = RegionalAtlas.build(card, listOf(RegionalAtlas.Line("roads", "residential", "Rue synthétique",
                listOf(GeoPoint(45.800, 6.970), GeoPoint(45.801, 6.972)))), emptyList())
            val store = RegionalMapStore(File(root, "store")); val ready = store.publish(legacy, card)
            for (declared in listOf(declared("transportation", "place", "water"),
                declared("roads", "paths", "water", "places", "transportation"))) {
                assertEquals(RegionalStyleProfile.Schema.UNSUPPORTED, RegionalStyleProfile.detect(declared))
                val failure = runCatching { RegionalMapStyle.fragments(ready.file.absolutePath, declared, card.attribution) }.exceptionOrNull()
                assertEquals(RegionalStyleProfile.UNKNOWN_REFUSAL, failure?.message)
                val archive = PmTiles.Archive(ready.file)
                val tile = archive.tileIndex().first()
                val (z, x, y) = PmTiles.tileIdToZxy(tile.tileId)
                val received = File(root, "received.pmtiles")
                // An actual bounded PMTiles file, with an explicitly incompatible schema declaration.
                received.writeBytes(PmTiles.build(listOf(PmTiles.BuiltTile(z, x, y, archive.tile(z, x, y)!!)),
                    declared, card.west, card.south, card.east, card.north, z, 6.97, 45.80))
                assertEquals(RegionalStyleProfile.UNKNOWN_REFUSAL, runCatching { store.importFile(received) }.exceptionOrNull()?.message)
                assertEquals(ready.card.sha256, store.open(card.slug)!!.card.sha256)
                assertEquals(RegionalMapStore.Presence.READY, store.presence(card.slug))
            }
        } finally { root.deleteRecursively() }
    }

    @Test fun metadataBoundariesAndRemoteResourceInstructionsAreRefusedBeforeStyling() {
        for (metadata in listOf("{", "[]", "[".repeat(17) + "]".repeat(17),
            declared("unknown-layer"), declared("roads", "roads", "paths", "water", "places"),
            declared(*Array(65) { "layer-$it" }),
            JsonObject(Json.parseToJsonElement(metadata()).jsonObject +
                ("glyphs" to JsonPrimitive("https://unapproved.example/fonts/{range}.pbf"))).toString())) {
            assertEquals(metadata.take(100), RegionalStyleProfile.Schema.UNSUPPORTED, RegionalStyleProfile.detect(metadata))
        }
        assertEquals(RegionalStyleProfile.UNKNOWN_REFUSAL,
            runCatching { RegionalStyleProfile.detect("x".repeat(PmTiles.MAX_INFLATE_METADATA + 1)) }.exceptionOrNull()?.message)
    }

    @Test fun localFileSourceCannotBeTurnedIntoAnotherProtocolOrUriAuthority() {
        for (path in listOf("https://unapproved.example/map.pmtiles", "//remote/map.pmtiles", "/tmp/../map.pmtiles",
            "/tmp/map.pmtiles?request=1", "/tmp/map.pmtiles#fragment", "/tmp/%2e%2e/map.pmtiles", "/tmp/with space/map.pmtiles")) {
            assertTrue(path, runCatching { RegionalMapStyle.fileUrl(path) }.isFailure)
        }
        assertEquals("pmtiles://file:///tmp/valid/map.pmtiles", RegionalMapStyle.fileUrl("/tmp/valid/map.pmtiles"))
    }
}
