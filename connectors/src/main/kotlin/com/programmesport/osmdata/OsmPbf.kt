package com.programmesport.osmdata

import java.io.DataInputStream
import java.io.EOFException
import java.io.InputStream
import java.util.zip.Inflater

/**
 * Lecteur minimal du format OpenStreetMap PBF (https://wiki.openstreetmap.org/wiki/PBF_Format), sans dépendance :
 * protobuf lu à la main, blocs zlib décompressés par Java. Nœuds (simples et denses), chemins et relations sont rendus un
 * par un à [Visitor] ; rien n'est gardé en mémoire au-delà d'un bloc (8 000 objets environ).
 */
object OsmPbf {
    interface Visitor {
        fun node(id: Long, lat: Double, lon: Double, tags: Map<String, String>) {}
        fun way(id: Long, tags: Map<String, String>, refs: LongArray) {}
        /** [types] : 0 nœud, 1 chemin, 2 relation. */
        fun relation(id: Long, tags: Map<String, String>, memberIds: LongArray, types: IntArray, roles: List<String>) {}
        /** Date des données (osmosis_replication_timestamp), en secondes, si l'en-tête la donne. */
        fun header(timestampSeconds: Long?) {}
        /** Appelé après chaque bloc : le lecteur peut s'arrêter ou céder la main. Faux arrête la lecture. */
        fun block(bytesRead: Long): Boolean = true
    }

    /** Lit des champs protobuf dans un tableau. */
    private class Pb(val b: ByteArray, var p: Int = 0, val end: Int = b.size) {
        fun more() = p < end
        fun varint(): Long { var r = 0L; var s = 0; while (true) { val x = b[p++].toInt(); r = r or ((x and 0x7f).toLong() shl s); if (x and 0x80 == 0) return r; s += 7 } }
        fun key(): Pair<Int, Int> { val k = varint().toInt(); return (k ushr 3) to (k and 7) }
        fun bytes(): Pb { val n = varint().toInt(); val r = Pb(b, p, p + n); p += n; return r }
        // La longueur se lit AVANT d'avancer : « p += varint() » lirait p avant que varint() ne l'avance.
        fun skip(wire: Int) { when (wire) { 0 -> varint(); 1 -> p += 8; 2 -> { val n = varint().toInt(); p += n }; 5 -> p += 4; else -> error("type protobuf $wire") } }
        fun string(): String { val n = varint().toInt(); val s = String(b, p, n, Charsets.UTF_8); p += n; return s }
        fun packed(): LongArray { val sub = bytes(); val out = ArrayList<Long>(); while (sub.more()) out += sub.varint(); return out.toLongArray() }
    }
    private fun zig(v: Long) = (v ushr 1) xor -(v and 1)

    fun read(input: InputStream, visitor: Visitor) {
        val data = DataInputStream(input.buffered(1 shl 16))
        var read = 0L
        while (true) {
            val headerLength = try { data.readInt() } catch (_: EOFException) { return }
            require(headerLength in 1..65_536) { "En-tête PBF invalide" }
            val header = ByteArray(headerLength).also(data::readFully)
            var type = ""; var size = 0
            Pb(header).run { while (more()) { val (f, w) = key(); when (f) { 1 -> type = string(); 3 -> size = varint().toInt(); else -> skip(w) } } }
            require(size in 1..64 * 1024 * 1024) { "Bloc PBF invalide" }
            val blob = ByteArray(size).also(data::readFully)
            read += 4 + headerLength + size
            val raw = unpack(blob)
            when (type) { "OSMHeader" -> header(raw, visitor); "OSMData" -> block(raw, visitor) }
            if (!visitor.block(read)) return
        }
    }

    private fun unpack(blob: ByteArray): ByteArray {
        var raw: ByteArray? = null; var rawSize = 0; var zlib: Pb? = null
        Pb(blob).run { while (more()) { val (f, w) = key(); when (f) {
            1 -> { val s = bytes(); raw = s.b.copyOfRange(s.p, s.end) }
            2 -> rawSize = varint().toInt()
            3 -> zlib = bytes()
            else -> skip(w) } } }
        raw?.let { return it }
        val z = zlib ?: error("Compression PBF non prise en charge (zlib seulement)")
        require(rawSize in 1..64 * 1024 * 1024)
        val out = ByteArray(rawSize)
        Inflater().run { try { setInput(z.b, z.p, z.end - z.p); var n = 0; while (n < rawSize && !finished()) { val k = inflate(out, n, rawSize - n); if (k == 0 && needsInput()) break; n += k } } finally { end() } }
        return out
    }

    private fun header(raw: ByteArray, v: Visitor) {
        var ts: Long? = null
        Pb(raw).run { while (more()) { val (f, w) = key(); if (f == 32 && w == 0) ts = varint() else skip(w) } }
        v.header(ts)
    }

    private fun block(raw: ByteArray, v: Visitor) {
        val strings = ArrayList<String>(); val groups = ArrayList<Pb>()
        var granularity = 100L; var latOffset = 0L; var lonOffset = 0L
        Pb(raw).run { while (more()) { val (f, w) = key(); when (f) {
            1 -> bytes().run { while (more()) { val (g, gw) = key(); if (g == 1) strings += string() else skip(gw) } }
            2 -> groups += bytes()
            17 -> granularity = varint(); 19 -> latOffset = varint(); 20 -> lonOffset = varint()
            else -> skip(w) } } }
        fun coord(value: Long, offset: Long) = (offset + granularity * value) * 1e-9
        fun tags(keys: LongArray, vals: LongArray) = keys.indices.associate { strings[keys[it].toInt()] to strings[vals[it].toInt()] }
        for (g in groups) while (g.more()) {
            val (f, w) = g.key()
            when (f) {
                1 -> { val n = g.bytes(); var id = 0L; var lat = 0L; var lon = 0L; var keys = LongArray(0); var vals = LongArray(0)
                    while (n.more()) { val (k, kw) = n.key(); when (k) { 1 -> id = zig(n.varint()); 2 -> keys = n.packed(); 3 -> vals = n.packed()
                        8 -> lat = zig(n.varint()); 9 -> lon = zig(n.varint()); else -> n.skip(kw) } }
                    v.node(id, coord(lat, latOffset), coord(lon, lonOffset), tags(keys, vals)) }
                2 -> { val d = g.bytes(); var ids = LongArray(0); var lats = LongArray(0); var lons = LongArray(0); var kv = LongArray(0)
                    while (d.more()) { val (k, kw) = d.key(); when (k) { 1 -> ids = d.packed(); 8 -> lats = d.packed(); 9 -> lons = d.packed(); 10 -> kv = d.packed(); else -> d.skip(kw) } }
                    var id = 0L; var lat = 0L; var lon = 0L; var kp = 0
                    for (i in ids.indices) {
                        id += zig(ids[i]); lat += zig(lats[i]); lon += zig(lons[i])
                        val t = HashMap<String, String>()
                        while (kp < kv.size && kv[kp] != 0L) { t[strings[kv[kp].toInt()]] = strings[kv[kp + 1].toInt()]; kp += 2 }
                        kp++
                        v.node(id, coord(lat, latOffset), coord(lon, lonOffset), t)
                    } }
                3 -> { val wy = g.bytes(); var id = 0L; var keys = LongArray(0); var vals = LongArray(0); var refs = LongArray(0)
                    while (wy.more()) { val (k, kw) = wy.key(); when (k) { 1 -> id = wy.varint(); 2 -> keys = wy.packed(); 3 -> vals = wy.packed(); 8 -> refs = wy.packed(); else -> wy.skip(kw) } }
                    var acc = 0L; val nodes = LongArray(refs.size) { acc += zig(refs[it]); acc }
                    v.way(id, tags(keys, vals), nodes) }
                4 -> { val r = g.bytes(); var id = 0L; var keys = LongArray(0); var vals = LongArray(0); var roles = LongArray(0); var mem = LongArray(0); var types = LongArray(0)
                    while (r.more()) { val (k, kw) = r.key(); when (k) { 1 -> id = r.varint(); 2 -> keys = r.packed(); 3 -> vals = r.packed()
                        8 -> roles = r.packed(); 9 -> mem = r.packed(); 10 -> types = r.packed(); else -> r.skip(kw) } }
                    var acc = 0L; val ids = LongArray(mem.size) { acc += zig(mem[it]); acc }
                    v.relation(id, tags(keys, vals), ids, IntArray(types.size) { types[it].toInt() }, roles.map { strings[it.toInt()] }) }
                else -> g.skip(w)
            }
        }
    }
}
