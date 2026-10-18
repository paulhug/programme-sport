package com.programmesport.offline

import java.io.ByteArrayInputStream
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.FileChannel
import java.util.zip.GZIPInputStream

/**
 * Lecteur PMTiles v3 (spécification protomaps/PMTiles v3) en Kotlin pur, fichier projeté en mémoire, sans dépendance.
 * Défensif : en-tête et répertoires validés (bornes dans le fichier, nombre d'entrées, décompression bornée, profondeur des
 * répertoires feuilles bornée, identifiants croissants). Toute anomalie → [Invalid] typée, jamais un index « à moitié » lu.
 */
class PmTiles private constructor(private val buf: ByteBuffer, val header: Header, private val root: List<Entry>, val fileBytes: Long, val warningsFr: List<String>) {
    data class Header(val rootOffset: Long, val rootLength: Long, val metadataOffset: Long, val metadataLength: Long, val leafOffset: Long, val leafLength: Long,
                      val dataOffset: Long, val dataLength: Long, val addressedTiles: Long, val tileEntries: Long, val tileContents: Long, val clustered: Boolean,
                      val internalCompression: Int, val tileCompression: Int, val tileType: Int, val minZoom: Int, val maxZoom: Int,
                      val minLon: Double, val minLat: Double, val maxLon: Double, val maxLat: Double, val centerZoom: Int, val centerLon: Double, val centerLat: Double)
    data class Entry(val tileId: Long, val offset: Long, val length: Int, val runLength: Int)
    class Invalid(msg: String) : Exception(msg)
    data class ZoomStats(val zoom: Int, val tiles: Long, val bytes: Long)

    /** Octets (compressés tels que stockés) de la tuile z/x/y, ou null si absente. */
    fun tile(z: Int, x: Int, y: Int): ByteArray? {
        if (z !in header.minZoom..header.maxZoom || x < 0 || y < 0 || x >= (1 shl z) || y >= (1 shl z)) return null
        val id = zxyToId(z, x, y)
        var dir = root
        repeat(MAX_DEPTH) {
            val e = find(dir, id) ?: return null
            if (e.runLength > 0) return slice(header.dataOffset + e.offset, e.length)
            dir = readDir(buf, header.leafOffset + e.offset, e.length.toLong(), header.internalCompression, fileBytes)
        }
        throw Invalid("Répertoires feuilles trop profonds")
    }

    fun has(z: Int, x: Int, y: Int) = tile(z, x, y) != null

    /** Toutes les entrées de tuiles (répertoires feuilles dépliés), dans l'ordre des identifiants. */
    fun entries(): Sequence<Entry> = sequence {
        suspend fun SequenceScope<Entry>.walk(d: List<Entry>, depth: Int) {
            if (depth > MAX_DEPTH) throw Invalid("Répertoires feuilles trop profonds")
            for (e in d) if (e.runLength > 0) yield(e) else walk(readDir(buf, header.leafOffset + e.offset, e.length.toLong(), header.internalCompression, fileBytes), depth + 1)
        }
        walk(root, 0)
    }

    fun zoomStats(): List<ZoomStats> {
        val m = sortedMapOf<Int, LongArray>()
        val seen = HashSet<Long>()
        entries().forEach { e -> for (k in 0 until e.runLength) { val z = idToZxy(e.tileId + k).first; val a = m.getOrPut(z) { LongArray(2) }; a[0]++; if (k == 0 && seen.add(e.offset)) a[1] += e.length.toLong() } }
        return m.map { (z, a) -> ZoomStats(z, a[0], a[1]) }
    }

    fun metadataJson(): String = String(decompress(slice(header.metadataOffset, header.metadataLength.toInt()), header.internalCompression, MAX_META), Charsets.UTF_8)

    private fun slice(off: Long, len: Int): ByteArray { val b = ByteArray(len); buf.duplicate().position(off.toInt()).get(b); return b }

    companion object {
        const val MAX_DEPTH = 4
        private const val MAX_DIR_BYTES = 64 shl 20; private const val MAX_META = 4 shl 20; private const val MAX_ENTRIES = 5_000_000

        fun open(f: File): PmTiles {
            val len = f.length()
            if (len < 127) throw Invalid("Archive trop courte")
            if (len > Int.MAX_VALUE) throw Invalid("Archive > 2 Go non prise en charge par ce prototype")
            val buf = RandomAccessFile(f, "r").use { it.channel.map(FileChannel.MapMode.READ_ONLY, 0, len) }
            return parse(buf, len)
        }
        fun parse(bytes: ByteArray) = parse(ByteBuffer.wrap(bytes), bytes.size.toLong())

        private fun parse(buf: ByteBuffer, len: Long): PmTiles {
            if (len < 127) throw Invalid("Archive trop courte")
            val b = buf.duplicate().order(ByteOrder.LITTLE_ENDIAN)
            val magic = ByteArray(7).also { b.get(it) }
            if (String(magic, Charsets.US_ASCII) != "PMTiles") throw Invalid("Signature PMTiles absente")
            val v = b.get().toInt(); if (v != 3) throw Invalid("Version PMTiles $v non prise en charge (3 attendue)")
            fun u64() = b.long.also { if (it < 0) throw Invalid("Valeur négative dans l'en-tête") }
            val warnings = mutableListOf<String>()
            val r0 = u64(); val r1 = u64(); val m0 = u64(); val m1 = u64(); val l0 = u64(); val l1 = u64(); val d0 = u64()
            // tilemaker 3.0.0 écrit une longueur de données négative (dépassement, mesuré sur Monaco/Andorre) : bornée au fichier, signalée.
            val d1 = b.long.let { if (it < 0 || d0 > len || it > len - d0) { if (d0 > len) throw Invalid("Données hors de l'archive")
                warnings += "Longueur de la zone de données incohérente dans l'en-tête (producteur) : bornée à la fin du fichier."; len - d0 } else it }
            val h = Header(r0, r1, m0, m1, l0, l1, d0, d1, u64(), u64(), u64(), b.get().toInt() == 1,
                b.get().toInt() and 0xff, b.get().toInt() and 0xff, b.get().toInt() and 0xff, b.get().toInt() and 0xff, b.get().toInt() and 0xff,
                b.int / 1e7, b.int / 1e7, b.int / 1e7, b.int / 1e7, b.get().toInt() and 0xff, b.int / 1e7, b.int / 1e7)
            fun inFile(o: Long, l: Long, what: String) { if (o > len || l > len - o) throw Invalid("$what hors de l'archive") }
            inFile(h.rootOffset, h.rootLength, "Répertoire racine"); inFile(h.metadataOffset, h.metadataLength, "Métadonnées")
            inFile(h.leafOffset, h.leafLength, "Répertoires feuilles"); inFile(h.dataOffset, h.dataLength, "Données")
            if (h.rootLength > 16_384) throw Invalid("Répertoire racine > 16 Kio (spécification)")
            if (h.minZoom > h.maxZoom || h.maxZoom > 30) throw Invalid("Zooms incohérents")
            if (!(h.minLon in -180.0..180.0 && h.maxLon in -180.0..180.0 && h.minLat in -90.0..90.0 && h.maxLat in -90.0..90.0 && h.minLat <= h.maxLat)) throw Invalid("Emprise invalide")
            if (h.internalCompression !in 1..2) throw Invalid("Compression interne ${h.internalCompression} non prise en charge (aucune ou gzip)")
            val root = readDir(buf, h.rootOffset, h.rootLength, h.internalCompression, len)
            val t = PmTiles(buf, h, root, len, warnings)
            // Validation complète des répertoires (bornes des données incluses) avant tout usage.
            var n = 0L; t.entries().forEach { e -> if (e.offset + e.length > h.dataLength) throw Invalid("Tuile hors de la zone de données"); n++ }
            return t
        }

        internal fun readDir(buf: ByteBuffer, off: Long, len: Long, comp: Int, fileLen: Long): List<Entry> {
            if (off < 0 || len < 0 || off > fileLen || len > fileLen - off || len > MAX_DIR_BYTES) throw Invalid("Répertoire hors de l'archive")
            val raw = ByteArray(len.toInt()); buf.duplicate().position(off.toInt()).get(raw)
            val d = decompress(raw, comp, MAX_DIR_BYTES)
            var p = 0
            fun varint(): Long { var r = 0L; var s = 0; while (true) { if (p >= d.size) throw Invalid("Répertoire tronqué"); val c = d[p++].toInt() and 0xff
                if (s > 63) throw Invalid("Entier variable trop long"); r = r or ((c and 0x7f).toLong() shl s); if (c and 0x80 == 0) return r; s += 7 } }
            val n = varint(); if (n < 0 || n > MAX_ENTRIES) throw Invalid("Nombre d'entrées invalide")
            val ids = LongArray(n.toInt()); var last = 0L
            for (i in 0 until n.toInt()) { last += varint(); if (i > 0 && last <= ids[i - 1]) throw Invalid("Identifiants non croissants"); ids[i] = last }
            val runs = IntArray(n.toInt()) { varint().also { if (it > Int.MAX_VALUE) throw Invalid("Répétition invalide") }.toInt() }
            val lens = IntArray(n.toInt()) { varint().also { if (it <= 0 || it > Int.MAX_VALUE) throw Invalid("Longueur invalide") }.toInt() }
            val offs = LongArray(n.toInt())
            for (i in 0 until n.toInt()) { val v = varint(); offs[i] = if (v == 0L && i > 0) offs[i - 1] + lens[i - 1] else v - 1
                if (offs[i] < 0) throw Invalid("Décalage invalide") }
            return List(n.toInt()) { Entry(ids[it], offs[it], lens[it], runs[it]) }
        }

        private fun decompress(raw: ByteArray, comp: Int, max: Int): ByteArray = when (comp) {
            1 -> raw
            2 -> try { GZIPInputStream(ByteArrayInputStream(raw)).use { s -> val o = java.io.ByteArrayOutputStream(); val b = ByteArray(1 shl 16)
                while (true) { val r = s.read(b); if (r < 0) break; o.write(b, 0, r); if (o.size() > max) throw Invalid("Décompression trop volumineuse") }; o.toByteArray() } }
                catch (e: java.io.IOException) { throw Invalid("Compression gzip illisible") }
            else -> throw Invalid("Compression $comp non prise en charge")
        }

        private fun find(dir: List<Entry>, id: Long): Entry? {
            var lo = 0; var hi = dir.size - 1
            while (lo <= hi) { val m = (lo + hi) ushr 1; val c = dir[m].tileId.compareTo(id); if (c == 0) return dir[m]; if (c < 0) lo = m + 1 else hi = m - 1 }
            if (hi >= 0) { val e = dir[hi]; if (e.runLength == 0) return e; if (id - e.tileId < e.runLength) return e }
            return null
        }

        /** Identifiant PMTiles v3 : décalage du zoom + rang de Hilbert. */
        fun zxyToId(z: Int, x: Int, y: Int): Long {
            var acc = 0L; for (t in 0 until z) acc += 1L shl (2 * t)
            val n = 1L shl z; var rx: Long; var ry: Long; var d = 0L; var xx = x.toLong(); var yy = y.toLong(); var s = n / 2
            while (s > 0) { rx = if (xx and s > 0) 1 else 0; ry = if (yy and s > 0) 1 else 0; d += s * s * ((3 * rx) xor ry)
                if (ry == 0L) { if (rx == 1L) { xx = s - 1 - xx; yy = s - 1 - yy }; val t = xx; xx = yy; yy = t }; s /= 2 }
            return acc + d
        }
        fun idToZxy(id: Long): Triple<Int, Int, Int> {
            var acc = 0L; var z = 0
            while (true) { val c = 1L shl (2 * z); if (acc + c > id) break; acc += c; z++; if (z > 31) throw Invalid("Identifiant de tuile invalide") }
            var t = id - acc; val n = 1L shl z; var x = 0L; var y = 0L; var s = 1L
            while (s < n) { val rx = 1 and (t / 2).toInt(); val ry = 1 and (t xor rx.toLong()).toInt()
                if (ry == 0) { if (rx == 1) { x = s - 1 - x; y = s - 1 - y }; val tmp = x; x = y; y = tmp }
                x += s * rx; y += s * ry; t /= 4; s *= 2 }
            return Triple(z, x.toInt(), y.toInt())
        }
        fun lonLatToTile(lon: Double, lat: Double, z: Int): Pair<Int, Int> {
            val n = 1 shl z; val la = Math.toRadians(lat.coerceIn(-85.0511, 85.0511))
            val x = Math.floorMod(Math.floor((lon + 180.0) / 360.0 * n).toInt(), n)
            val y = Math.floor((1 - Math.log(Math.tan(la) + 1 / Math.cos(la)) / Math.PI) / 2 * n).toInt().coerceIn(0, n - 1)
            return x to y
        }
    }
}
