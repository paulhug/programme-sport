package com.programmesport.adaptive

import com.programmesport.OsmPlaces
import com.programmesport.osmdata.LocalOsmIndex
import com.programmesport.osmdata.OsmImporter
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.util.zip.Deflater
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Import d'un extrait PBF synthétique dans la base locale, puis lecture par l'IA (vrai SQLite Android). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OsmLocalDatabaseTest {
    private class W {
        val o = ByteArrayOutputStream()
        fun varint(v: Long) { var x = v; while (true) { if (x and 0x7f.inv().toLong() == 0L) { o.write(x.toInt()); return }; o.write(((x and 0x7f) or 0x80).toInt()); x = x ushr 7 } }
        fun key(f: Int, w: Int) = varint(((f shl 3) or w).toLong())
        fun bytes(f: Int, b: ByteArray) { key(f, 2); varint(b.size.toLong()); o.write(b) }
        fun string(f: Int, s: String) = bytes(f, s.toByteArray())
        fun uint(f: Int, v: Long) { key(f, 0); varint(v) }
        fun packed(f: Int, values: List<Long>) = bytes(f, W().also { w -> values.forEach(w::varint) }.o.toByteArray())
    }
    private fun zz(v: Long) = (v shl 1) xor (v shr 63)
    private fun deltas(v: List<Long>) = v.mapIndexed { i, x -> zz(x - (if (i == 0) 0 else v[i - 1])) }

    private fun fileBlock(type: String, raw: ByteArray, out: DataOutputStream) {
        val d = Deflater().apply { setInput(raw); finish() }; val buf = ByteArray(raw.size + 64); val n = d.deflate(buf); d.end()
        val blob = W().apply { uint(2, raw.size.toLong()); bytes(3, buf.copyOf(n)) }.o.toByteArray()
        val header = W().apply { string(1, type); uint(3, blob.size.toLong()) }.o.toByteArray()
        out.writeInt(header.size); out.write(header); out.write(blob)
    }


    /** 2 000 points d'eau en grille autour de Lille, un parc de street workout en surface, un sentier et un GR. */
    private fun extract(): ByteArray {
        val strings = mutableListOf("", "amenity", "drinking_water", "name", "Bercy Street Workout", "leisure", "fitness_station", "highway", "path",
            "surface", "gravel", "type", "route", "hiking", "ref", "GR 121", "opening_hours", "24/7")
        fun s(x: String) = strings.indexOf(x).toLong()
        val ids = ArrayList<Long>(); val lats = ArrayList<Long>(); val lons = ArrayList<Long>(); val kv = ArrayList<Long>()
        for (i in 0 until 2_000) { ids += (i + 1).toLong(); lats += 506_000_000L + (i / 50) * 20_000L; lons += 30_000_000L + (i % 50) * 20_000L
            kv += listOf(s("amenity"), s("drinking_water"), s("opening_hours"), s("24/7"), 0L) }
        // nœuds sans étiquette du parc (3001..3004) et du sentier (4001..4012)
        for (i in 0 until 4) { ids += 3001L + i; lats += 506_100_000L + i * 1_000L; lons += 30_100_000L + (i % 2) * 1_000L; kv += 0L }
        for (i in 0 until 12) { ids += 4001L + i; lats += 506_200_000L + i * 5_000L; lons += 30_200_000L; kv += 0L }
        val st = W().apply { strings.forEach { string(1, it) } }.o.toByteArray()
        val dense = W().apply { packed(1, deltas(ids)); packed(8, deltas(lats)); packed(9, deltas(lons)); packed(10, kv) }.o.toByteArray()
        val park = W().apply { uint(1, 900); packed(2, listOf(s("leisure"), s("name"))); packed(3, listOf(s("fitness_station"), s("Bercy Street Workout"))); packed(8, deltas(listOf(3001L, 3002L, 3003L, 3004L))) }.o.toByteArray()
        val path = W().apply { uint(1, 901); packed(2, listOf(s("highway"), s("surface"))); packed(3, listOf(s("path"), s("gravel"))); packed(8, deltas((4001L..4012L).toList())) }.o.toByteArray()
        val rel = W().apply { uint(1, 77); packed(2, listOf(s("type"), s("route"), s("ref"))); packed(3, listOf(s("route"), s("hiking"), s("GR 121"))); packed(8, listOf(s(""))); packed(9, deltas(listOf(901L))); packed(10, listOf(1L)) }.o.toByteArray()
        val block = W().apply { bytes(1, st); bytes(2, W().apply { bytes(2, dense) }.o.toByteArray()); bytes(2, W().apply { bytes(3, park); bytes(3, path); bytes(4, rel) }.o.toByteArray()) }.o.toByteArray()
        val out = ByteArrayOutputStream(); DataOutputStream(out).use { fileBlock("OSMHeader", W().apply { uint(32, 1_795_000_000L) }.o.toByteArray(), it); fileBlock("OSMData", block, it) }
        return out.toByteArray()
    }

    @Test fun anExtractBecomesAFastLocalIndexForTheAssistant() {
        val bytes = extract()
        val file = java.io.File.createTempFile("osm-test", ".db").apply { delete(); deleteOnExit() }
        val db = OsmImporter.open(file)
        val stats = OsmImporter(db).import({ ByteArrayInputStream(bytes) }, bytes.size.toLong())
        assertEquals(2_001, stats.places); assertEquals(1, stats.paths); assertEquals(1, stats.routes)
        assertEquals("2026-11-18", stats.dataDateIso)
        val area = OsmPlaces.Box(50.5, 2.9, 50.8, 3.3)
        val index = LocalOsmIndex { listOf(db to area) }
        val box = OsmPlaces.Box(50.60, 3.00, 50.62, 3.02)
        assertTrue(index.covers(box)); assertFalse(index.covers(OsmPlaces.Box(48.0, 2.0, 48.1, 2.1)))
        index.places(OsmPlaces.Category.WATER, box) // chauffe
        val started = System.nanoTime()
        val water = index.places(OsmPlaces.Category.WATER, box)!!
        val ms = (System.nanoTime() - started) / 1_000_000
        assertTrue("${water.places.size} points", water.places.size in 1..40)
        assertTrue("requête en $ms ms", ms < 100)
        assertTrue(water.places.first().detailFr.contains("Horaires : 24/7"))
        val park = index.places(OsmPlaces.Category.FITNESS, OsmPlaces.Box(50.60, 3.00, 50.62, 3.02))!!.places.single()
        assertEquals("Bercy Street Workout", park.name)
        db.rawQuery("SELECT surface, length_m FROM paths", null).use { c -> c.moveToFirst(); assertEquals("gravel", c.getString(0)); assertEquals(611.0, c.getDouble(1), 5.0) }
        db.rawQuery("SELECT ref, min_lat FROM routes", null).use { c -> c.moveToFirst(); assertEquals("GR 121", c.getString(0)); assertEquals(50.62, c.getDouble(1), 1e-6) }
        db.close()
    }

    @Test fun aReadyRegionIsListedReadByTheAssistantAndDeleted() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        androidx.work.testing.WorkManagerTestInitHelper.initializeTestWorkManager(context)
        val modules = OsmModulesImpl.get(context)
        val id = "europe/france/nord-pas-de-calais"
        val bytes = extract()
        OsmImporter.open(modules.database(id)).use { OsmImporter(it).import({ ByteArrayInputStream(bytes) }, bytes.size.toLong()) }
        modules.ready(id)
        val ready = modules.states.value[id] as com.programmesport.osmdata.OsmModuleState.Ready
        assertEquals(2_001, ready.places); assertEquals(1, ready.routes)
        assertTrue(modules.installedBytes() > 0)
        val water = modules.localPlaces(OsmPlaces.Category.WATER, OsmPlaces.Box(50.60, 3.00, 50.62, 3.02))!!
        assertTrue(water.places.isNotEmpty())
        assertTrue(modules.diagnosticFr(id)!!.contains("2001 lieux"))
        assertTrue(modules.diagnosticFr(id)!!.contains("dernière requête de l'IA"))
        assertNull("hors couverture", modules.localPlaces(OsmPlaces.Category.WATER, OsmPlaces.Box(43.0, 5.0, 43.02, 5.02)))
        assertEquals("Nord-Pas-de-Calais", modules.regionHint(50.6, 3.06)!!.nameFr)
        modules.delete(id)
        assertNull(modules.states.value[id]); assertFalse(modules.database(id).exists())
    }

    @Test fun markedRoutesComeFromTheLocalDatabaseWithTheirGeometry(): Unit = kotlinx.coroutines.runBlocking {
        val bytes = extract()
        val file = java.io.File.createTempFile("osm-routes", ".db").apply { delete(); deleteOnExit() }
        val db = OsmImporter.open(file); OsmImporter(db).import({ ByteArrayInputStream(bytes) }, bytes.size.toLong())
        val index = LocalOsmIndex { listOf(db to OsmPlaces.Box(50.5, 2.9, 50.8, 3.3)) }
        val lille = com.programmesport.GeoPoint(50.62, 3.02)
        val tool = MarkedRoutesTool(geocode = { "Lille" to lille }, routes = { box, kinds -> index.markedRoutes(box, kinds) })
        val out = tool.run(kotlinx.serialization.json.buildJsonObject { put("autour_de", kotlinx.serialization.json.JsonPrimitive("Lille")) })
        assertTrue(out.text, out.text.contains("GR 121"))
        assertEquals(1, out.routes.size); assertTrue(out.routes.single().points.size >= 2)
        val none = MarkedRoutesTool(geocode = { "Marseille" to com.programmesport.GeoPoint(43.3, 5.4) }, routes = { box, kinds -> index.markedRoutes(box, kinds) },
            moduleHint = { "Télécharge le module de Provence." }).run(kotlinx.serialization.json.buildJsonObject { put("autour_de", kotlinx.serialization.json.JsonPrimitive("Marseille")) })
        assertTrue(none.text, none.text.contains("Télécharge le module de Provence.") && none.text.contains("Ne cite aucun itinéraire"))
        assertEquals("parcours_balises", LocalPlannerRequests.parse("Un GR autour de Lille")!!.tool)
        db.close()
    }
}
