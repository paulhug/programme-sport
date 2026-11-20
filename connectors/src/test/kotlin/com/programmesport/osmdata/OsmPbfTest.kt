package com.programmesport.osmdata

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.util.zip.Deflater
import org.junit.Assert.*
import org.junit.Test

/** Un extrait PBF synthétique, écrit selon la spécification, relu par [OsmPbf]. */
class OsmPbfTest {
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

    private fun sample(): ByteArray {
        val strings = listOf("", "amenity", "drinking_water", "name", "Fontaine du Lac", "highway", "path", "surface", "gravel", "route", "hiking", "ref", "GR 5", "outer")
        fun s(x: String) = strings.indexOf(x).toLong()
        val st = W().apply { strings.forEach { string(1, it) } }.o.toByteArray()
        // Nœuds denses : 3 nœuds (le premier porte deux étiquettes), coordonnées en nanodegrés / granularité 100.
        val ids = listOf(10L, 11L, 12L); val lats = listOf(459_200_000L, 459_210_000L, 459_220_000L); val lons = listOf(68_700_000L, 68_710_000L, 68_720_000L)
        val dense = W().apply { packed(1, deltas(ids)); packed(8, deltas(lats)); packed(9, deltas(lons))
            packed(10, listOf(s("amenity"), s("drinking_water"), s("name"), s("Fontaine du Lac"), 0L, 0L, 0L)) }.o.toByteArray()
        val way = W().apply { uint(1, 100); packed(2, listOf(s("highway"), s("surface"))); packed(3, listOf(s("path"), s("gravel"))); packed(8, deltas(listOf(10L, 11L, 12L))) }.o.toByteArray()
        val rel = W().apply { uint(1, 500); packed(2, listOf(s("route"), s("ref"))); packed(3, listOf(s("hiking"), s("GR 5"))); packed(8, listOf(s(""))); packed(9, deltas(listOf(100L))); packed(10, listOf(1L)) }.o.toByteArray()
        val group1 = W().apply { bytes(2, dense) }.o.toByteArray()
        val group2 = W().apply { bytes(3, way); bytes(4, rel) }.o.toByteArray()
        val block = W().apply { bytes(1, st); bytes(2, group1); bytes(2, group2) }.o.toByteArray()
        val header = W().apply { string(4, "OsmSchema-V0.6"); string(4, "DenseNodes"); uint(32, 1_795_000_000L) }.o.toByteArray()
        val out = ByteArrayOutputStream(); DataOutputStream(out).use { fileBlock("OSMHeader", header, it); fileBlock("OSMData", block, it) }
        return out.toByteArray()
    }

    @Test fun denseNodesWaysRelationsAndHeaderAreRead() {
        val nodes = mutableListOf<Triple<Long, Pair<Double, Double>, Map<String, String>>>(); var way: Pair<Map<String, String>, LongArray>? = null
        var rel: Map<String, String>? = null; var members: LongArray? = null; var ts: Long? = null; var blocks = 0
        OsmPbf.read(ByteArrayInputStream(sample()), object : OsmPbf.Visitor {
            override fun node(id: Long, lat: Double, lon: Double, tags: Map<String, String>) { nodes += Triple(id, lat to lon, tags) }
            override fun way(id: Long, tags: Map<String, String>, refs: LongArray) { way = tags to refs }
            override fun relation(id: Long, tags: Map<String, String>, memberIds: LongArray, types: IntArray, roles: List<String>) { rel = tags; members = memberIds }
            override fun header(timestampSeconds: Long?) { ts = timestampSeconds }
            override fun block(bytesRead: Long): Boolean { blocks++; return true }
        })
        assertEquals(listOf(10L, 11L, 12L), nodes.map { it.first })
        assertEquals(45.92, nodes[0].second.first, 1e-9); assertEquals(6.87, nodes[0].second.second, 1e-9)
        assertEquals(mapOf("amenity" to "drinking_water", "name" to "Fontaine du Lac"), nodes[0].third)
        assertTrue(nodes[1].third.isEmpty())
        assertEquals(mapOf("highway" to "path", "surface" to "gravel"), way!!.first); assertArrayEquals(longArrayOf(10, 11, 12), way!!.second)
        assertEquals("GR 5", rel!!["ref"]); assertArrayEquals(longArrayOf(100), members)
        assertEquals(1_795_000_000L, ts); assertEquals(2, blocks)
    }

    @Test fun aVisitorCanStopBetweenBlocks() {
        var blocks = 0
        OsmPbf.read(ByteArrayInputStream(sample()), object : OsmPbf.Visitor { override fun block(bytesRead: Long): Boolean { blocks++; return false } })
        assertEquals(1, blocks)
    }
}
