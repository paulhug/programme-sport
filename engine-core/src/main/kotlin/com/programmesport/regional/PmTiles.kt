package com.programmesport.regional

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/**
 * Archive PMTiles v3, lue par plages comme MapLibre `pmtiles://file://`.
 * Ce n'est pas un paquet `.omap`. Aucune requête réseau.
 */
object PmTiles {
    const val HEADER_BYTES = 127
    const val TILE_MVT = 1
    const val GZIP = 2

    data class Header(
        val version: Int,
        val minZoom: Int,
        val maxZoom: Int,
        val minLon: Double,
        val minLat: Double,
        val maxLon: Double,
        val maxLat: Double,
        val centerZoom: Int,
        val centerLon: Double,
        val centerLat: Double,
        val tileType: Int,
        val tileCompression: Int,
        val addressedTiles: Long,
    )

    data class Entry(val tileId: Long, val offset: Long, val length: Int, val runLength: Int)

    fun zxyToTileId(z: Int, x: Int, y: Int): Long {
        require(z in 0..26)
        val limit = 1 shl z
        require(x in 0 until limit && y in 0 until limit)
        var acc = ((1L shl (z * 2)) - 1L) / 3L
        var xx = x
        var yy = y
        var a = z - 1
        while (a >= 0) {
            val s = 1 shl a
            val rx = s and xx
            val ry = s and yy
            acc += ((3L * rx) xor ry.toLong()) shl a
            if (ry == 0) {
                if (rx != 0) {
                    xx = s - 1 - xx
                    yy = s - 1 - yy
                }
                val tmp = xx
                xx = yy
                yy = tmp
            }
            a--
        }
        return acc
    }

    fun tileIdToZxy(tileId: Long): Triple<Int, Int, Int> {
        require(tileId >= 0)
        val z = ((java.lang.Long.SIZE - (3L * tileId + 1L).countLeadingZeroBits()) - 1) / 2
        require(z in 0..26)
        val acc = ((1L shl (z * 2)) - 1L) / 3L
        var pos = tileId - acc
        var x = 0
        var y = 0
        var s = 1
        val n = 1 shl z
        while (s < n) {
            val rx = ((pos / 2L) and s.toLong()).toInt()
            val ry = ((pos xor rx.toLong()) and s.toLong()).toInt()
            if (ry == 0) {
                if (rx != 0) {
                    x = s - 1 - x
                    y = s - 1 - y
                }
                val tmp = x
                x = y
                y = tmp
            }
            x += rx
            y += ry
            pos = pos shr 1
            s = s shl 1
        }
        return Triple(z, x, y)
    }

    data class BuiltTile(val z: Int, val x: Int, val y: Int, val mvt: ByteArray)

    fun build(
        tiles: List<BuiltTile>,
        metadataJson: String,
        minLon: Double,
        minLat: Double,
        maxLon: Double,
        maxLat: Double,
        centerZoom: Int,
        centerLon: Double,
        centerLat: Double,
    ): ByteArray {
        require(tiles.isNotEmpty())
        val blobs = tiles.map { tile ->
            Triple(zxyToTileId(tile.z, tile.x, tile.y), gzip(tile.mvt), tile)
        }.sortedBy { it.first }
        require(blobs.map { it.first }.distinct().size == blobs.size)
        val tileBytes = ByteArrayOutputStream()
        val entries = ArrayList<Entry>(blobs.size)
        blobs.forEach { (id, gz, _) ->
            val offset = tileBytes.size().toLong()
            tileBytes.write(gz)
            entries += Entry(id, offset, gz.size, runLength = 1)
        }
        val root = gzip(directory(entries))
        val metadata = gzip(metadataJson.toByteArray(Charsets.UTF_8))
        val rootOffset = HEADER_BYTES.toLong()
        val metadataOffset = rootOffset + root.size
        val tileOffset = metadataOffset + metadata.size
        val zooms = tiles.map { it.z }
        val header = headerBytes(
            rootOffset = rootOffset,
            rootLength = root.size.toLong(),
            metadataOffset = metadataOffset,
            metadataLength = metadata.size.toLong(),
            tileOffset = tileOffset,
            tileLength = tileBytes.size().toLong(),
            addressed = entries.size.toLong(),
            entries = entries.size.toLong(),
            contents = entries.size.toLong(),
            minZoom = zooms.min(),
            maxZoom = zooms.max(),
            minLon = minLon,
            minLat = minLat,
            maxLon = maxLon,
            maxLat = maxLat,
            centerZoom = centerZoom,
            centerLon = centerLon,
            centerLat = centerLat,
        )
        val out = ByteArrayOutputStream(header.size + root.size + metadata.size + tileBytes.size())
        out.write(header)
        out.write(root)
        out.write(metadata)
        tileBytes.writeTo(out)
        return out.toByteArray()
    }

    class Archive(private val file: File) {
        init {
            require(file.isFile && file.length() >= HEADER_BYTES)
        }

        fun header(): Header {
            val bytes = range(0, HEADER_BYTES)
            require(bytes.copyOfRange(0, 7).decodeToString() == "PMTiles")
            require(bytes[7].toInt() == 3)
            val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
            val tileType = bytes[99].toInt() and 0xFF
            val tileCompression = bytes[98].toInt() and 0xFF
            return Header(
                version = 3,
                minZoom = bytes[100].toInt() and 0xFF,
                maxZoom = bytes[101].toInt() and 0xFF,
                minLon = buf.getInt(102) / 1e7,
                minLat = buf.getInt(106) / 1e7,
                maxLon = buf.getInt(110) / 1e7,
                maxLat = buf.getInt(114) / 1e7,
                centerZoom = bytes[118].toInt() and 0xFF,
                centerLon = buf.getInt(119) / 1e7,
                centerLat = buf.getInt(123) / 1e7,
                tileType = tileType,
                tileCompression = tileCompression,
                addressedTiles = buf.getLong(72),
            )
        }

        fun metadataJson(): String {
            val head = rawHeader()
            require(head.metadataLength in 1..PmTiles.MAX_METADATA)
            val bytes = range(head.metadataOffset, head.metadataLength.toInt())
            return ungzip(bytes, PmTiles.MAX_INFLATE_METADATA).decodeToString()
        }

        /** Index racine borné, utile à la préparation sans parcourir les tuiles. */
        fun rootIndex(): List<Entry> {
            val head = rawHeader()
            require(head.rootLength in 1..MAX_DIRECTORY)
            return directory(ungzip(range(head.rootOffset, head.rootLength.toInt()), MAX_INFLATE_DIRECTORY))
        }

        /** Tuile décompressée, ou null si cette dalle n'a pas été préparée. */
        fun tile(z: Int, x: Int, y: Int): ByteArray? {
            if (z !in 0..26) return null
            val n = 1 shl z
            if (x !in 0 until n || y !in 0 until n) return null
            val head = rawHeader()
            return tile(z, x, y, head, rootIndex())
        }

        /** Read the directory once for a label window, consuming one tile at a time.
         * The index lives only for this query; a replacement cannot leave a cached index stale. */
        internal fun forEachTile(z: Int, xs: IntRange, ys: IntRange, checkActive: () -> Unit,
            consume: (Int, Int, ByteArray) -> Unit) {
            require(z in 0..26)
            val head = rawHeader()
            val index = rootIndex()
            for (x in xs) for (y in ys) {
                checkActive()
                val bytes = tile(z, x, y, head, index) ?: continue
                consume(x, y, bytes)
            }
        }

        private fun tile(z: Int, x: Int, y: Int, head: Raw, directory: List<Entry>): ByteArray? {
            val id = zxyToTileId(z, x, y)
            val entry = find(directory, id) ?: return null
            if (entry.runLength <= 0 || id >= entry.tileId + entry.runLength) return null
            require(entry.length in 1..PmTiles.MAX_TILE)
            val compressed = range(head.tileOffset + entry.offset, entry.length)
            return if (head.tileCompression == GZIP) ungzip(compressed, PmTiles.MAX_INFLATE_TILE) else compressed
        }

        /** Verify the complete supported directory/tile payload before publishing an import.
         * Larger archives using leaf directories remain a specialised preparation task. */
        fun validate() {
            val header=header()
            require(header.minZoom in 0..26 && header.maxZoom in header.minZoom..26 &&
                com.programmesport.MapBounds(header.minLon,header.minLat,header.maxLon,header.maxLat).valid()) {"Emprise ou zooms régionaux invalides."}
            require(header.tileType==TILE_MVT && header.tileCompression in setOf(1,GZIP)) {"Compression régionale non prise en charge."}
            metadataJson()
            val raw=rawHeader()
            require(raw.rootLength in 1..MAX_DIRECTORY)
            val entries=directory(ungzip(range(raw.rootOffset,raw.rootLength.toInt()),MAX_INFLATE_DIRECTORY))
            require(entries.isNotEmpty() && entries.size<=200_000)
            for(entry in entries) {
                require(entry.runLength>0) {"Index régional à feuilles non pris en charge par cette préparation. L’archive précédente est conservée."}
                require(entry.length in 1..MAX_TILE)
                val tile=range(Math.addExact(raw.tileOffset,entry.offset),entry.length)
                if(raw.tileCompression==GZIP)ungzip(tile,MAX_INFLATE_TILE)
            }
        }

        private data class Raw(
            val rootOffset: Long,
            val rootLength: Long,
            val metadataOffset: Long,
            val metadataLength: Long,
            val tileOffset: Long,
            val tileCompression: Int,
        )

        private fun rawHeader(): Raw {
            val bytes = range(0, HEADER_BYTES)
            require(bytes.copyOfRange(0, 7).decodeToString() == "PMTiles" && bytes[7].toInt() == 3)
            val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
            return Raw(
                rootOffset = buf.getLong(8),
                rootLength = buf.getLong(16),
                metadataOffset = buf.getLong(24),
                metadataLength = buf.getLong(32),
                tileOffset = buf.getLong(56),
                tileCompression = bytes[98].toInt() and 0xFF,
            )
        }

        private fun range(offset: Long, length: Int): ByteArray {
            require(offset >= 0 && length >= 0 && offset + length <= file.length())
            RandomAccessFile(file, "r").use { raf ->
                raf.seek(offset)
                val buf = ByteArray(length)
                raf.readFully(buf)
                return buf
            }
        }
    }

    internal fun directory(entries: List<Entry>): ByteArray {
        val out = ByteArrayOutputStream()
        varint(out, entries.size.toLong())
        var last = 0L
        entries.forEach { entry ->
            require(entry.tileId >= last)
            varint(out, entry.tileId - last)
            last = entry.tileId
        }
        entries.forEach { varint(out, it.runLength.toLong()) }
        entries.forEach { varint(out, it.length.toLong()) }
        entries.forEachIndexed { index, entry ->
            val contiguous = index > 0 && entry.offset == entries[index - 1].offset + entries[index - 1].length
            varint(out, if (contiguous) 0L else entry.offset + 1L)
        }
        return out.toByteArray()
    }

    internal fun directory(bytes: ByteArray): List<Entry> {
        val input = bytes.inputStream()
        val count = varint(input).toInt()
        require(count in 0..1_000_000)
        val ids = LongArray(count)
        var last = 0L
        for (i in 0 until count) {
            last += varint(input)
            ids[i] = last
        }
        val runs = IntArray(count) { varint(input).toInt() }
        val lengths = IntArray(count) { varint(input).toInt() }
        val entries = ArrayList<Entry>(count)
        var previousOffset = 0L
        var previousLength = 0
        for (i in 0 until count) {
            val raw = varint(input)
            val offset = if (raw == 0L && i > 0) previousOffset + previousLength else raw - 1L
            require(lengths[i] > 0 && offset >= 0)
            previousOffset = offset
            previousLength = lengths[i]
            entries += Entry(ids[i], offset, lengths[i], runs[i])
        }
        return entries
    }

    private fun find(entries: List<Entry>, tileId: Long): Entry? {
        var low = 0
        var high = entries.size - 1
        var found: Entry? = null
        while (low <= high) {
            val mid = (low + high) ushr 1
            val entry = entries[mid]
            if (entry.tileId <= tileId) {
                found = entry
                low = mid + 1
            } else high = mid - 1
        }
        val entry = found ?: return null
        if (entry.runLength == 0) return entry
        return if (tileId < entry.tileId + entry.runLength) entry else null
    }

    private fun headerBytes(
        rootOffset: Long,
        rootLength: Long,
        metadataOffset: Long,
        metadataLength: Long,
        tileOffset: Long,
        tileLength: Long,
        addressed: Long,
        entries: Long,
        contents: Long,
        minZoom: Int,
        maxZoom: Int,
        minLon: Double,
        minLat: Double,
        maxLon: Double,
        maxLat: Double,
        centerZoom: Int,
        centerLon: Double,
        centerLat: Double,
    ): ByteArray {
        val buf = ByteBuffer.allocate(HEADER_BYTES).order(ByteOrder.LITTLE_ENDIAN)
        buf.put("PMTiles".toByteArray(Charsets.US_ASCII))
        buf.put(3)
        buf.putLong(rootOffset)
        buf.putLong(rootLength)
        buf.putLong(metadataOffset)
        buf.putLong(metadataLength)
        buf.putLong(0L)
        buf.putLong(0L)
        buf.putLong(tileOffset)
        buf.putLong(tileLength)
        buf.putLong(addressed)
        buf.putLong(entries)
        buf.putLong(contents)
        buf.put(1) // clustered
        buf.put(GZIP.toByte())
        buf.put(GZIP.toByte())
        buf.put(TILE_MVT.toByte())
        buf.put(minZoom.toByte())
        buf.put(maxZoom.toByte())
        buf.putInt(e7(minLon))
        buf.putInt(e7(minLat))
        buf.putInt(e7(maxLon))
        buf.putInt(e7(maxLat))
        buf.put(centerZoom.toByte())
        buf.putInt(e7(centerLon))
        buf.putInt(e7(centerLat))
        require(buf.position() == HEADER_BYTES)
        return buf.array()
    }

    private fun e7(value: Double): Int {
        require(value.isFinite())
        return Math.round(value * 1e7).toInt()
    }

    private fun varint(out: ByteArrayOutputStream, value: Long) {
        require(value >= 0)
        var rest = value
        while (rest >= 0x80) {
            out.write(((rest and 0x7F) or 0x80).toInt())
            rest = rest ushr 7
        }
        out.write(rest.toInt())
    }

    private fun varint(input: ByteArrayInputStream): Long {
        var result = 0L
        var shift = 0
        while (shift <= 63) {
            val byte = input.read()
            require(byte >= 0)
            result = result or ((byte.toLong() and 0x7F) shl shift)
            if (byte and 0x80 == 0) return result
            shift += 7
        }
        error("varint")
    }

    const val MAX_DIRECTORY = 4 * 1024 * 1024
    const val MAX_METADATA = 256 * 1024
    const val MAX_TILE = 2 * 1024 * 1024
    const val MAX_INFLATE_DIRECTORY = 8 * 1024 * 1024
    const val MAX_INFLATE_METADATA = 1024 * 1024
    const val MAX_INFLATE_TILE = 4 * 1024 * 1024

    private fun gzip(bytes: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        GZIPOutputStream(out).use { it.write(bytes) }
        return out.toByteArray()
    }

    internal fun ungzip(bytes: ByteArray, limit: Int): ByteArray {
        val out = ByteArrayOutputStream()
        GZIPInputStream(ByteArrayInputStream(bytes)).use { input ->
            val buf = ByteArray(8192)
            var total = 0
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                total += n
                if (total > limit) throw IllegalArgumentException("Décompression au-delà de la limite")
                out.write(buf, 0, n)
            }
        }
        return out.toByteArray()
    }
}
