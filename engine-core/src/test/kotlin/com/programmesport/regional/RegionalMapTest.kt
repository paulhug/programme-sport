package com.programmesport.regional

import com.programmesport.GeoPoint
import com.programmesport.OfflineMapLimits
import com.programmesport.RouteMath
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.util.zip.GZIPOutputStream
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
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
        ), listOf(RegionalAtlas.Place("alpine_hut", "Rifugio Test", GeoPoint(45.802, 6.974), drinking = "maybe")), RegionalAtlas.PREPARED_ZOOMS)
        val root = folder()
        val store = RegionalMapStore(root)
        val opened = store.publish(bytes, card)
        val again = PmTiles.Archive(File(opened.file.path))
        assertEquals(RegionalMapStore.Presence.READY, store.presence(card.slug))
        assertEquals(17, again.header().maxZoom)
        listOf(12, 14, 17).forEach { zoom ->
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

        // Names that exist only in detailed tiles must follow the archive's zoom range.
        val focus = GeoPoint(45.800, 6.970)
        fun namedTile(zoom: Int, point: GeoPoint, names: List<String>, kind: String = "alpine_hut"): PmTiles.BuiltTile {
            val (x, y) = VectorTile.tileIndex(zoom, point.lon, point.lat)
            return PmTiles.BuiltTile(zoom, x, y, VectorTile.encode(zoom, x, y, emptyList(), names.map {
                VectorTile.Place(kind, it, point.lat, point.lon, null)
            }))
        }
        val detailedFile = File(root, "detailed-labels.pmtiles")
        // Sparse tile addresses make the root exceed 16 KiB without a large payload.
        // They are outside the label window; querying it must not load every leaf.
        val random = java.util.Random(291)
        val tinyMvt = namedTile(17, focus, listOf("Hors fenêtre")).mvt
        val scattered = List(12_000) { x -> PmTiles.BuiltTile(17, x, random.nextInt(1 shl 17), tinyMvt) }
        detailedFile.writeBytes(PmTiles.build(
            listOf(
                // A coarse overview is a settlement, not a hut whose CW076 display starts at z13.
                namedTile(12, focus, listOf("Vue générale"), kind = "town"),
                namedTile(17, focus, listOf("Refuge détaillé") + List(30) { "Lieu $it" }),
                namedTile(17, GeoPoint(45.818, 6.988), listOf("Nom éloigné")),
            ) + scattered,
            RegionalAtlas.metadata(card), card.west, card.south, card.east, card.north,
            17, focus.lon, focus.lat,
        ))
        val detailedArchive = PmTiles.Archive(detailedFile)
        val detailedBytes = detailedFile.readBytes()
        val rawHeader = java.nio.ByteBuffer.wrap(detailedBytes).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        assertTrue(rawHeader.getLong(8) + rawHeader.getLong(16) <= 16_384)
        assertTrue(detailedArchive.rootIndex().all { it.runLength == 0 })
        assertEquals(12_003, detailedArchive.tileIndex().size)
        detailedArchive.validate()
        var visitedTiles = 0
        val detailedLabels = RegionalLabels.visible(detailedArchive, card, 17, center = focus) { visitedTiles++ }
        assertEquals(24, detailedLabels.size)
        assertTrue(detailedLabels.any { it.text == "Refuge détaillé" })
        assertFalse(detailedLabels.any { it.text == "Vue générale" || it.text == "Nom éloigné" })
        assertEquals("Only the five-by-five window around the centre is visited", 25, visitedTiles)
        assertEquals(detailedLabels, RegionalLabels.visible(detailedArchive, card, 20, center = focus))
        val overviewLabels = RegionalLabels.visible(detailedArchive, card, 0, center = focus)
        assertEquals(listOf("Vue générale"), overviewLabels.map { it.text })
        assertEquals("town", overviewLabels.single().kind)
        assertEquals(RegionalLabels.Role.SETTLEMENT, overviewLabels.single().role)
        assertTrue(detailedLabels.all { it.role == RegionalLabels.Role.OUTDOOR_POI })
        val cancelled = java.util.concurrent.CancellationException("Labels cancelled")
        assertTrue(runCatching {
            RegionalLabels.visible(detailedArchive, card, 17, center = focus) { throw cancelled }
        }.exceptionOrNull() === cancelled)

        val (focusX, focusY) = VectorTile.tileIndex(17, focus.lon, focus.lat)
        val windowIds = (focusX - 2..focusX + 2).flatMap { x ->
            (focusY - 2..focusY + 2).map { y -> PmTiles.zxyToTileId(17, x, y) }
        }
        val rootEntries = detailedArchive.rootIndex()
        val distantLeaf = rootEntries.withIndex().first { (index, entry) ->
            val next = rootEntries.getOrNull(index + 1)?.tileId ?: Long.MAX_VALUE
            windowIds.none { it >= entry.tileId && it < next }
        }.value
        val corrupt = detailedBytes.copyOf()
        val damagedAt = (rawHeader.getLong(40) + distantLeaf.offset + distantLeaf.length / 2).toInt()
        corrupt[damagedAt] = (corrupt[damagedAt].toInt() xor 1).toByte()
        detailedFile.writeBytes(corrupt)
        assertEquals("A camera query never scans an unrelated leaf", detailedLabels,
            RegionalLabels.visible(detailedArchive, card, 17, center = focus))
        assertTrue("Import still checks every compressed leaf", runCatching { detailedArchive.validate() }.isFailure)
        detailedFile.writeBytes(detailedBytes)

        // Panning along a tiled path must not move its name to the first outer tile.
        val pathPoints = listOf(
            GeoPoint(45.800, 6.968), GeoPoint(45.801, 6.970), GeoPoint(45.800, 6.973),
            GeoPoint(45.801, 6.976), GeoPoint(45.800, 6.979),
        )
        val pathFile = File(root, "panning-labels.pmtiles")
        pathFile.writeBytes(RegionalAtlas.build(card,
            listOf(RegionalAtlas.Line("paths", "path", "Chemin continu", pathPoints)), emptyList(), 17..17))
        val pathArchive = PmTiles.Archive(pathFile)
        assertTrue(pathArchive.tileIndex().size > 1)
        val beforePan = RegionalLabels.visible(pathArchive, card, 17, center=pathPoints[1]).single()
        val afterPan = RegionalLabels.visible(pathArchive, card, 17, center=pathPoints[3]).single()
        assertEquals("Chemin continu", beforePan.text)
        assertEquals(beforePan.text, afterPan.text)
        assertTrue("The initial name anchors to nearby real geometry", RouteMath.distance(pathPoints[1], beforePan.point) < 1.0)
        assertTrue("After panning the nearest copy wins", RouteMath.distance(pathPoints[3], afterPan.point) < 1.0)
        assertNotEquals(beforePan.point, afterPan.point)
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
        val labels = RegionalLabels.visible(closedCourmayeur, courmayeur.card, 14)
        assertTrue(labels.map { it.text }.toString(), labels.any { it.text == "Rifugio Pavillon" })
        assertTrue(labels.size <= 24)
        assertFalse(labels.any { it.text.contains("Hooker") })
        assertEquals(labels, RegionalLabels.visible(closedCourmayeur, courmayeur.card, 17))
        val imported = RegionalMapStore(folder()).importFile(courmayeur.file)
        assertEquals("it-courmayeur", imported.card.slug)
        val importedRoot=imported.file.parentFile!!.parentFile!!
        val allocated=RegionalMapStore.storageBytes(importedRoot)
        val immutable=File(imported.file.parentFile,".render-${imported.card.sha256}.pmtiles")
        java.nio.file.Files.move(imported.file.toPath(),immutable.toPath())
        val reopenedImport=RegionalMapStore(importedRoot)
        assertEquals("Render publication keeps one payload",allocated,RegionalMapStore.storageBytes(importedRoot))
        assertEquals(immutable,reopenedImport.open("it-courmayeur")!!.file)
        val replacement=reopenedImport.importFile(courmayeur.file)
        assertEquals(RegionalMapStore.Presence.READY,reopenedImport.presence("it-courmayeur"))
        assertEquals(imported.card.sha256,replacement.card.sha256)
        assertFalse("Replacement retires the previous immutable payload",immutable.exists())
        assertTrue(imported.card.attribution.contains("OpenStreetMap"))
        assertEquals("unspecified", imported.card.dataDateKind)
        assertTrue(imported.card.dateDescriptionFr().contains("portée non vérifiée"))
        val sourceDated = imported.card.copy(dataDateKind = "source-extract")
        val receivedDate = RegionalAtlas.fromArchive(closedCourmayeur.header(), RegionalAtlas.metadata(sourceDated))
        assertEquals("source-extract", receivedDate.dataDateKind)
        assertEquals("Date de l’extrait source : ${sourceDated.dataDate}", receivedDate.dateDescriptionFr())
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
        val renderFile=File(kept.file.parentFile,".render-${kept.card.sha256}.pmtiles")
        Files.move(kept.file.toPath(),renderFile.toPath())
        assertEquals(renderFile,openStore.open(card.slug)!!.file)
        MoveGate.remaining = 2
        val replacement = RegionalAtlas.build(card, listOf(RegionalAtlas.Line(
            "roads", "residential", "Via Coupure", listOf(GeoPoint(45.800, 6.970), GeoPoint(45.803, 6.976)),
        )), emptyList())
        try {
            val cut = runCatching { openStore.publish(replacement, card) }
            val cutError = cut.exceptionOrNull()
            assertTrue(cutError is IllegalArgumentException)
            assertTrue(cutError!!.message!!, cutError.message!!.contains("validée"))
            assertEquals(RegionalMapStore.Presence.READY, openStore.presence(card.slug))
            assertEquals(RegionalMapStore.sha256(replacement), requireNotNull(openStore.open(card.slug)).card.sha256)
            val dir = File(root, card.slug)
            assertTrue(File(dir, "published.pmtiles").isFile)
            assertFalse(File(dir, "previous.pmtiles").exists())
            assertFalse(File(dir, "incoming.pmtiles").exists())
        } finally {
            MoveGate.remaining = Int.MAX_VALUE
            MoveGate.crash = null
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

    @Test fun processDeathKeepsTheLastValidatedPair() {
        val card = sampleCard()
        val first = RegionalAtlas.build(card, listOf(RegionalAtlas.Line(
            "roads", "residential", "Via Test", listOf(GeoPoint(45.800, 6.970), GeoPoint(45.801, 6.972)),
        )), emptyList())
        val second = RegionalAtlas.build(card, listOf(RegionalAtlas.Line(
            "roads", "residential", "Via Coupure", listOf(GeoPoint(45.800, 6.970), GeoPoint(45.804, 6.978)),
        )), emptyList())
        val secondHash = RegionalMapStore.sha256(second)
        listOf("halt-aside", "halt-new-file").forEach { mode ->
            val root = folder()
            val code = runCrash(root, mode, first, second)
            assertEquals(mode, 77, code)
            val store = RegionalMapStore(root)
            assertEquals(RegionalMapStore.Presence.READY, store.presence(card.slug))
            val opened = requireNotNull(store.open(card.slug))
            assertEquals(secondHash, opened.card.sha256)
            assertTrue(namesAt(opened.archive, opened.card, 14).contains("Via Coupure"))
            assertFalse(File(root, "${card.slug}/incoming.pmtiles").exists())
        }
    }

    @Test fun symlinkHostileArchiveAndWideHashStayHonest() {
        val root = folder()
        val store = RegionalMapStore(root)
        val card = sampleCard()
        val bytes = RegionalAtlas.build(card, listOf(RegionalAtlas.Line(
            "roads", "residential", "Via Test", listOf(GeoPoint(45.800, 6.970), GeoPoint(45.801, 6.972)),
        )), emptyList())
        val opened = store.publish(bytes, card)
        val published = opened.file
        val aside = File(published.parentFile, "aside.pmtiles")
        assertTrue(published.renameTo(aside))
        Files.createSymbolicLink(published.toPath(), aside.toPath())
        assertNotEquals(RegionalMapStore.Presence.READY, store.presence(card.slug))
        assertNull(store.open(card.slug))
        val escaped = runCatching { store.publish(bytes, card.copy(slug = "../secret")) }
        assertTrue(escaped.exceptionOrNull() is IllegalArgumentException)
        assertFalse(File(root.parentFile, "secret").exists())
        val wide = File(root, "wide.bin")
        wide.outputStream().use { out ->
            val block = ByteArray(1024 * 1024)
            repeat(16) { out.write(block) }
        }
        val started = System.nanoTime()
        val hash = RegionalMapStore.sha256(wide)
        val elapsed = (System.nanoTime() - started) / 1_000_000
        assertEquals(64, hash.length)
        assertEquals(16L * 1024 * 1024, wide.length())
        println("regional-sha256-16MiB ms=$elapsed")
        val bomb = ByteArrayOutputStream()
        GZIPOutputStream(bomb).use { it.write(ByteArray(80_000) { 7 }) }
        val inflated = runCatching { PmTiles.ungzip(bomb.toByteArray(), 1000) }
        assertTrue(inflated.exceptionOrNull() is IllegalArgumentException)
    }

    @Test fun restoredMtimeDoesNotReuseAStaleHash() {
        val root = folder()
        val store = RegionalMapStore(root)
        val card = sampleCard()
        val bytes = RegionalAtlas.build(card, listOf(RegionalAtlas.Line(
            "roads", "residential", "Via Test", listOf(GeoPoint(45.800, 6.970), GeoPoint(45.801, 6.972)),
        )), emptyList())
        val opened = store.publish(bytes, card)
        assertEquals(RegionalMapStore.Presence.READY, store.presence(card.slug))
        val file = opened.file
        val stamp = file.lastModified()
        val flipped = file.readBytes()
        flipped[flipped.size / 2] = (flipped[flipped.size / 2] + 1).toByte()
        file.writeBytes(flipped)
        assertTrue(file.setLastModified(stamp))
        assertEquals(stamp, file.lastModified())
        assertEquals(flipped.size.toLong(), file.length())
        assertEquals(RegionalMapStore.Presence.CORRUPT, store.presence(card.slug))
        assertNull(store.open(card.slug))
    }

    @Test fun frozenContentIdentityDoesNotHideAMiddleByteChange() {
        val root = folder()
        val store = RegionalMapStore(root)
        val card = sampleCard()
        val bytes = RegionalAtlas.build(card, listOf(RegionalAtlas.Line(
            "roads", "residential", "Via Test", listOf(GeoPoint(45.800, 6.970), GeoPoint(45.801, 6.972)),
        )), emptyList())
        val opened = store.publish(bytes, card)
        assertEquals(RegionalMapStore.Presence.READY, store.presence(card.slug))
        store.contentIdentity = { "identite-figee" }
        assertEquals(RegionalMapStore.Presence.READY, store.presence(card.slug))
        val file = opened.file
        val flipped = file.readBytes()
        flipped[flipped.size / 2] = (flipped[flipped.size / 2] + 1).toByte()
        file.writeBytes(flipped)
        assertEquals(file.length(), opened.file.length())
        assertEquals(RegionalMapStore.Presence.CORRUPT, store.presence(card.slug))
        assertNull(store.open(card.slug))
    }

    @Test fun coarseClockOverwriteDoesNotStayReady() {
        val root = folder()
        val store = RegionalMapStore(root)
        val card = sampleCard()
        val bytes = RegionalAtlas.build(card, listOf(RegionalAtlas.Line(
            "roads", "residential", "Via Test", listOf(GeoPoint(45.800, 6.970), GeoPoint(45.801, 6.972)),
        )), emptyList())
        val opened = store.publish(bytes, card)
        val file = opened.file
        val original = file.readBytes()
        var collisions = 0
        repeat(40) {
            file.writeBytes(original)
            val before = store.contentIdentity(file)
            assertEquals(RegionalMapStore.Presence.READY, store.presence(card.slug))
            val flipped = original.copyOf()
            flipped[flipped.size / 2] = (flipped[flipped.size / 2] + 1 + it).toByte()
            file.writeBytes(flipped)
            if (store.contentIdentity(file) == before) collisions += 1
            assertEquals(RegionalMapStore.Presence.CORRUPT, store.presence(card.slug))
            assertNull(store.open(card.slug))
        }
        println("regional-stamp-collisions=$collisions/40")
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

    private fun runCrash(root: File, mode: String, first: ByteArray, second: ByteArray): Int {
        File(root, "first.pmtiles").writeBytes(first)
        File(root, "second.pmtiles").writeBytes(second)
        val java = File(System.getProperty("java.home"), "bin/java").absolutePath
        val log = File(root, "crash.log")
        val process = ProcessBuilder(
            java, "-cp", System.getProperty("java.class.path"),
            "com.programmesport.regional.RegionalMapCrashMain", root.absolutePath, mode,
        ).redirectErrorStream(true).redirectOutput(log).start()
        val code = process.waitFor()
        if (code != 77) error("$mode exit $code\n${log.readText()}")
        return code
    }

    private fun folder(): File = File.createTempFile("regional-map-", "").also {
        it.delete()
        it.mkdirs()
    }
}
