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
    const val TILE_PNG = 2
    const val COMPRESSION_NONE = 1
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
        require(tiles.isNotEmpty() && tiles.size <= MAX_ENTRIES)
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
        var root = gzip(directory(entries))
        val leaves = ByteArrayOutputStream()
        if (root.size > MAX_ROOT_DIRECTORY) {
            // One level is sufficient for the bounded regional index. Each pointer is
            // relative to the leaf section, while tile offsets remain relative to data.
            val pointers = entries.chunked(4096).map { chunk ->
                val compressed = gzip(directory(chunk))
                require(compressed.size <= MAX_DIRECTORY)
                Entry(chunk.first().tileId, leaves.size().toLong(), compressed.size, 0).also {
                    leaves.write(compressed)
                }
            }
            root = gzip(directory(pointers))
        }
        require(root.size <= MAX_ROOT_DIRECTORY) { "Index racine régional supérieur à 16 Kio." }
        val metadata = gzip(metadataJson.toByteArray(Charsets.UTF_8))
        val rootOffset = HEADER_BYTES.toLong()
        val metadataOffset = rootOffset + root.size
        val leafOffset = metadataOffset + metadata.size
        val tileOffset = leafOffset + leaves.size()
        val zooms = tiles.map { it.z }
        val header = headerBytes(
            rootOffset = rootOffset,
            rootLength = root.size.toLong(),
            metadataOffset = metadataOffset,
            metadataLength = metadata.size.toLong(),
            leafOffset = if (leaves.size() == 0) 0L else leafOffset,
            leafLength = leaves.size().toLong(),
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
        val out = ByteArrayOutputStream(header.size + root.size + metadata.size + leaves.size() + tileBytes.size())
        out.write(header)
        out.write(root)
        out.write(metadata)
        leaves.writeTo(out)
        tileBytes.writeTo(out)
        return out.toByteArray()
    }

    data class FileTile(val z: Int, val x: Int, val y: Int, val mvt: File)

    /** Bounded explicit regional export. Raw tiles stay on private disk; only one
     * tile (2 MiB maximum) and its compressed representation are retained in RAM.
     * The target is staging only: caller validates and atomically imports it. */
    fun buildToFile(
        tiles: List<FileTile>, target: File, metadataJson: String,
        minLon: Double, minLat: Double, maxLon: Double, maxLat: Double,
        centerZoom: Int, centerLon: Double, centerLat: Double,
        checkActive: () -> Unit = {},
    ) {
        require(tiles.size in 1..3000)
        require(metadataJson.length <= MAX_INFLATE_METADATA)
        require(metadataJson.toByteArray(Charsets.UTF_8).size <= MAX_INFLATE_METADATA)
        require(com.programmesport.MapBounds(minLon,minLat,maxLon,maxLat).valid())
        val parent = requireNotNull(target.parentFile)
        require(parent.isDirectory && !java.nio.file.Files.isSymbolicLink(parent.toPath()))
        require(!java.nio.file.Files.isSymbolicLink(target.toPath()) && !target.exists())
        val ordered = tiles.sortedBy { zxyToTileId(it.z,it.x,it.y) }
        require(ordered.map { zxyToTileId(it.z,it.x,it.y) }.distinct().size == ordered.size)
        val data = File.createTempFile("pmtiles-data-", ".partial", target.parentFile)
        try {
            val entries = ArrayList<Entry>(tiles.size)
            var rawBytes = 0L
            data.outputStream().use { stream ->
                ordered.forEach { tile ->
                    checkActive()
                    require(!java.nio.file.Files.isSymbolicLink(tile.mvt.toPath()) && tile.mvt.isFile)
                    val size = tile.mvt.length()
                    require(size in 1..2L*1024*1024 && rawBytes + size <= 48_000_000L)
                    rawBytes += size
                    val bytes = tile.mvt.inputStream().use { input ->
                        val buffer = ByteArray(size.toInt())
                        var offset = 0
                        while (offset < buffer.size) {
                            checkActive()
                            val count = input.read(buffer,offset,minOf(16*1024,buffer.size-offset))
                            require(count > 0) { "Tuile interrompue pendant la préparation." }
                            offset += count
                        }
                        require(input.read() == -1) { "Tuile modifiée pendant la préparation." }
                        buffer
                    }
                    val compressed = gzip(bytes)
                    val offset = entries.lastOrNull()?.let { it.offset+it.length } ?: 0L
                    require(offset+compressed.size <= 50_000_000L)
                    entries += Entry(zxyToTileId(tile.z,tile.x,tile.y),offset,compressed.size,1)
                    stream.write(compressed)
                }
                stream.fd.sync()
            }
            var root = gzip(directory(entries))
            val leaves = ByteArrayOutputStream()
            if(root.size > MAX_ROOT_DIRECTORY) {
                val pointers=entries.chunked(512).map { chunk ->
                    val compressed=gzip(directory(chunk))
                    Entry(chunk.first().tileId,leaves.size().toLong(),compressed.size,0).also { leaves.write(compressed) }
                }
                root=gzip(directory(pointers))
            }
            require(root.size <= MAX_ROOT_DIRECTORY)
            val metadata=gzip(metadataJson.toByteArray(Charsets.UTF_8))
            require(metadata.size <= MAX_METADATA)
            val metadataOffset=HEADER_BYTES.toLong()+root.size
            val leafOffset=metadataOffset+metadata.size
            val tileOffset=leafOffset+leaves.size()
            require(tileOffset+data.length() <= 50_000_000L)
            val header=headerBytes(HEADER_BYTES.toLong(),root.size.toLong(),metadataOffset,metadata.size.toLong(),
                if(leaves.size()==0)0L else leafOffset,leaves.size().toLong(),tileOffset,data.length(),
                entries.size.toLong(),entries.size.toLong(),entries.size.toLong(),
                tiles.minOf {it.z},tiles.maxOf {it.z},minLon,minLat,maxLon,maxLat,centerZoom,centerLon,centerLat)
            checkActive()
            target.outputStream().use { stream ->
                stream.write(header); stream.write(root); stream.write(metadata); leaves.writeTo(stream)
                data.inputStream().use { input ->
                    val buffer=ByteArray(16*1024)
                    while(true) {
                        checkActive()
                        val count=input.read(buffer)
                        if(count<0)break
                        stream.write(buffer,0,count)
                    }
                }
                stream.fd.sync()
            }
        } catch(error:Throwable) {
            target.delete()
            throw error
        } finally { data.delete() }
    }

    /** Archive PMTiles raster (PNG d'altitude Terrarium). Les tuiles sont déjà des PNG encodés :
     * elles sont recopiées telles quelles, sans recompression (compression interne « aucune »),
     * seuls les répertoires restent gzippés comme l'exige le format. Mêmes garanties que
     * [buildToFile] : écriture en flux, une seule tuile en mémoire, cible de staging uniquement. */
    fun buildRasterToFile(
        tiles: List<FileTile>, target: File, metadataJson: String,
        minLon: Double, minLat: Double, maxLon: Double, maxLat: Double,
        centerZoom: Int, centerLon: Double, centerLat: Double,
        maxTiles: Int, maxDataBytes: Long,
        checkActive: () -> Unit = {},
    ) {
        require(tiles.size in 1..maxTiles)
        require(metadataJson.toByteArray(Charsets.UTF_8).size <= MAX_METADATA)
        require(com.programmesport.MapBounds(minLon,minLat,maxLon,maxLat).valid())
        val parent = requireNotNull(target.parentFile)
        require(parent.isDirectory && !java.nio.file.Files.isSymbolicLink(parent.toPath()))
        require(!java.nio.file.Files.isSymbolicLink(target.toPath()) && !target.exists())
        val ordered = tiles.sortedBy { zxyToTileId(it.z,it.x,it.y) }
        require(ordered.map { zxyToTileId(it.z,it.x,it.y) }.distinct().size == ordered.size)
        val data = File.createTempFile("pmtiles-raster-", ".partial", target.parentFile)
        try {
            val entries = ArrayList<Entry>(tiles.size)
            var dataBytes = 0L
            data.outputStream().use { stream ->
                ordered.forEach { tile ->
                    checkActive()
                    require(!java.nio.file.Files.isSymbolicLink(tile.mvt.toPath()) && tile.mvt.isFile)
                    val size = tile.mvt.length()
                    require(size in 1..MAX_TILE.toLong() && Math.addExact(dataBytes, size) <= maxDataBytes)
                    dataBytes = Math.addExact(dataBytes, size)
                    val bytes = tile.mvt.inputStream().use { input ->
                        val buffer = ByteArray(size.toInt())
                        var offset = 0
                        while (offset < buffer.size) {
                            checkActive()
                            val count = input.read(buffer,offset,minOf(16*1024,buffer.size-offset))
                            require(count > 0) { "Tuile de relief interrompue pendant la préparation." }
                            offset += count
                        }
                        require(input.read() == -1) { "Tuile de relief modifiée pendant la préparation." }
                        buffer
                    }
                    val offset = entries.lastOrNull()?.let { it.offset+it.length } ?: 0L
                    entries += Entry(zxyToTileId(tile.z,tile.x,tile.y),offset,size.toInt(),1)
                    stream.write(bytes)
                }
                stream.fd.sync()
            }
            var root = gzip(directory(entries))
            val leaves = ByteArrayOutputStream()
            if(root.size > MAX_ROOT_DIRECTORY) {
                val pointers=entries.chunked(4096).map { chunk ->
                    val compressed=gzip(directory(chunk))
                    require(compressed.size <= MAX_DIRECTORY)
                    Entry(chunk.first().tileId,leaves.size().toLong(),compressed.size,0).also { leaves.write(compressed) }
                }
                root=gzip(directory(pointers))
            }
            require(root.size <= MAX_ROOT_DIRECTORY)
            val metadata=gzip(metadataJson.toByteArray(Charsets.UTF_8))
            require(metadata.size <= MAX_METADATA)
            val metadataOffset=HEADER_BYTES.toLong()+root.size
            val leafOffset=metadataOffset+metadata.size
            val tileOffset=leafOffset+leaves.size()
            val header=headerBytes(HEADER_BYTES.toLong(),root.size.toLong(),metadataOffset,metadata.size.toLong(),
                if(leaves.size()==0)0L else leafOffset,leaves.size().toLong(),tileOffset,data.length(),
                entries.size.toLong(),entries.size.toLong(),entries.size.toLong(),
                tiles.minOf {it.z},tiles.maxOf {it.z},minLon,minLat,maxLon,maxLat,centerZoom,centerLon,centerLat,
                TILE_PNG, COMPRESSION_NONE)
            checkActive()
            target.outputStream().use { stream ->
                stream.write(header); stream.write(root); stream.write(metadata); leaves.writeTo(stream)
                data.inputStream().use { input ->
                    val buffer=ByteArray(16*1024)
                    while(true) {
                        checkActive()
                        val count=input.read(buffer)
                        if(count<0)break
                        stream.write(buffer,0,count)
                    }
                }
                stream.fd.sync()
            }
        } catch(error:Throwable) {
            target.delete()
            throw error
        } finally { data.delete() }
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

        /** Index racine borné, sans parcourir les répertoires feuilles. */
        fun rootIndex(): List<Entry> = rootIndex(rawHeader())

        private fun rootIndex(head: Raw): List<Entry> =
            directory(ungzip(range(head.rootOffset, head.rootLength.toInt()), MAX_INFLATE_DIRECTORY))
                .also { require(it.isNotEmpty()) }

        /** Index complet borné pour validation/préparation ; jamais appelé à chaque caméra. */
        fun tileIndex(): List<Entry> {
            val head = rawHeader()
            return tileIndex(head, rootIndex(head))
        }

        private fun tileIndex(head: Raw, root: List<Entry>): List<Entry> {
            val entries = ArrayList<Entry>()
            root.forEachIndexed { index, entry ->
                val batch = if (entry.runLength > 0) listOf(entry) else
                    leafIndex(head, entry, root.getOrNull(index + 1)?.tileId ?: MAX_TILE_ID_EXCLUSIVE)
                require(entries.size + batch.size <= MAX_ENTRIES) { "Index régional trop volumineux." }
                batch.forEach { tileRange(head, it) }
                entries.addAll(batch)
            }
            require(entries.isNotEmpty())
            return entries
        }

        /** Tuile décompressée, ou null si cette dalle n'a pas été préparée. */
        fun tile(z: Int, x: Int, y: Int): ByteArray? {
            if (z !in 0..26) return null
            val n = 1 shl z
            if (x !in 0 until n || y !in 0 until n) return null
            val head = rawHeader()
            return tile(z, x, y, head, rootIndex(head), mutableMapOf())
        }

        /** Root read once; only leaves needed by the five-by-five window are read.
         * This query owns its bounded leaf cache, so replacement cannot leave a stale index. */
        internal fun forEachTile(z: Int, xs: IntRange, ys: IntRange, checkActive: () -> Unit,
            consume: (Int, Int, ByteArray) -> Unit) {
            require(z in 0..26)
            require(xs.isEmpty() || xs.last.toLong() - xs.first < 5)
            require(ys.isEmpty() || ys.last.toLong() - ys.first < 5)
            val head = rawHeader()
            val index = rootIndex(head)
            val leaves = mutableMapOf<Entry, List<Entry>>()
            val n = 1 shl z
            for (x in xs) for (y in ys) {
                checkActive()
                if (x !in 0 until n || y !in 0 until n) continue
                val bytes = tile(z, x, y, head, index, leaves) ?: continue
                consume(x, y, bytes)
            }
        }

        private fun tile(z: Int, x: Int, y: Int, head: Raw, root: List<Entry>,
            leaves: MutableMap<Entry, List<Entry>>): ByteArray? {
            val id = zxyToTileId(z, x, y)
            val rootEntry = find(root, id) ?: return null
            val entry = if (rootEntry.runLength > 0) rootEntry else {
                val leaf = leaves.getOrPut(rootEntry) {
                    val next = root.getOrNull(root.binarySearchBy(rootEntry.tileId) { it.tileId } + 1)?.tileId
                        ?: MAX_TILE_ID_EXCLUSIVE
                    leafIndex(head, rootEntry, next).also { loaded ->
                        require(root.count { it.runLength > 0 } + leaves.values.sumOf { it.size } + loaded.size <= MAX_ENTRIES) {
                            "Index régional trop volumineux."
                        }
                    }
                }
                find(leaf, id) ?: return null
            }
            val offset = tileRange(head, entry)
            val compressed = range(offset, entry.length)
            return if (head.tileCompression == GZIP) ungzip(compressed, MAX_INFLATE_TILE) else compressed
        }

        private fun leafIndex(head: Raw, pointer: Entry, nextTileId: Long): List<Entry> {
            require(pointer.runLength == 0 && pointer.length in 1..MAX_DIRECTORY)
            require(pointer.offset <= head.leafLength && pointer.length <= head.leafLength - pointer.offset) {
                "Répertoire régional hors de la section feuilles."
            }
            val entries = directory(ungzip(range(Math.addExact(head.leafOffset, pointer.offset), pointer.length), MAX_INFLATE_DIRECTORY))
            require(entries.isNotEmpty() && entries.first().tileId == pointer.tileId)
            require(entries.all { it.runLength > 0 }) { "Index régional à plus d’un niveau de feuilles refusé." }
            require(entries.last().tileId + entries.last().runLength <= nextTileId) { "Répertoires régionaux chevauchants." }
            return entries
        }

        private fun tileRange(head: Raw, entry: Entry): Long {
            require(entry.runLength > 0 && entry.length in 1..MAX_TILE)
            require(entry.offset <= head.tileLength && entry.length <= head.tileLength - entry.offset) {
                "Tuile régionale hors de la section de données."
            }
            return Math.addExact(head.tileOffset, entry.offset)
        }

        /** Validate every tile and bounded directory before publishing an import. */
        fun validate(expectedTileType: Int = TILE_MVT) {
            val header = header()
            require(header.minZoom in 0..26 && header.maxZoom in header.minZoom..26 &&
                com.programmesport.MapBounds(header.minLon, header.minLat, header.maxLon, header.maxLat).valid()) {
                "Emprise ou zooms régionaux invalides."
            }
            require(header.tileType == expectedTileType && header.tileCompression in setOf(COMPRESSION_NONE, GZIP)) { "Compression régionale non prise en charge." }
            metadataJson()
            val head = rawHeader()
            val entries = tileIndex(head, rootIndex(head))
            for (entry in entries) {
                val tile = range(tileRange(head, entry), entry.length)
                if (head.tileCompression == GZIP) ungzip(tile, MAX_INFLATE_TILE)
            }
        }

        private data class Raw(
            val rootOffset: Long,
            val rootLength: Long,
            val metadataOffset: Long,
            val metadataLength: Long,
            val leafOffset: Long,
            val leafLength: Long,
            val tileOffset: Long,
            val tileLength: Long,
            val tileCompression: Int,
        )

        private fun rawHeader(): Raw {
            val bytes = range(0, HEADER_BYTES)
            require(bytes.copyOfRange(0, 7).decodeToString() == "PMTiles" && bytes[7].toInt() == 3)
            val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
            require(bytes[97].toInt() == GZIP) { "Compression interne régionale non prise en charge." }
            val head = Raw(
                rootOffset = buf.getLong(8),
                rootLength = buf.getLong(16),
                metadataOffset = buf.getLong(24),
                metadataLength = buf.getLong(32),
                leafOffset = buf.getLong(40),
                leafLength = buf.getLong(48),
                tileOffset = buf.getLong(56),
                tileLength = buf.getLong(64),
                tileCompression = bytes[98].toInt() and 0xFF,
            )
            require(head.rootOffset >= HEADER_BYTES && head.rootLength in 1..MAX_ROOT_DIRECTORY &&
                head.rootOffset <= 16_384 - head.rootLength) { "Index racine régional hors des premiers 16 Kio." }
            require(head.metadataLength in 1..MAX_METADATA && head.leafLength >= 0 && head.tileLength > 0)
            val sections = listOf(head.rootOffset to head.rootLength, head.metadataOffset to head.metadataLength,
                head.leafOffset to head.leafLength, head.tileOffset to head.tileLength).filter { it.second > 0 }.sortedBy { it.first }
            var previousEnd = HEADER_BYTES.toLong()
            for ((offset, length) in sections) {
                require(offset >= previousEnd && offset <= file.length() && length <= file.length() - offset) {
                    "Sections régionales hors archive ou chevauchantes."
                }
                previousEnd = offset + length
            }
            return head
        }

        private fun range(offset: Long, length: Int): ByteArray {
            require(offset >= 0 && length >= 0 && offset <= file.length() && length <= file.length() - offset)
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
        val count = varint(input).also { require(it in 1..MAX_ENTRIES.toLong()) }.toInt()
        val ids = LongArray(count)
        var last = 0L
        for (i in 0 until count) {
            val delta = varint(input)
            require(delta >= 0 && (i == 0 || delta > 0))
            last = Math.addExact(last, delta)
            require(last in 0 until MAX_TILE_ID_EXCLUSIVE)
            ids[i] = last
        }
        val runs = IntArray(count) { varint(input).also { require(it in 0..Int.MAX_VALUE.toLong()) }.toInt() }
        val lengths = IntArray(count) { varint(input).also { require(it in 1..MAX_DIRECTORY.toLong()) }.toInt() }
        val entries = ArrayList<Entry>(count)
        var previousOffset = 0L
        var previousLength = 0
        for (i in 0 until count) {
            val raw = varint(input)
            require(raw >= 0)
            val offset = if (raw == 0L && i > 0) Math.addExact(previousOffset, previousLength.toLong()) else raw - 1L
            require(lengths[i] > 0 && offset >= 0)
            val nextId = ids.getOrNull(i + 1) ?: MAX_TILE_ID_EXCLUSIVE
            require(ids[i] + runs[i] <= nextId) { "Identifiants régionaux chevauchants." }
            previousOffset = offset
            previousLength = lengths[i]
            entries += Entry(ids[i], offset, lengths[i], runs[i])
        }
        require(input.available() == 0) { "Octets inattendus après l’index régional." }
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
        leafOffset: Long,
        leafLength: Long,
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
        tileType: Int = TILE_MVT,
        tileCompression: Int = GZIP,
    ): ByteArray {
        val buf = ByteBuffer.allocate(HEADER_BYTES).order(ByteOrder.LITTLE_ENDIAN)
        buf.put("PMTiles".toByteArray(Charsets.US_ASCII))
        buf.put(3)
        buf.putLong(rootOffset)
        buf.putLong(rootLength)
        buf.putLong(metadataOffset)
        buf.putLong(metadataLength)
        buf.putLong(leafOffset)
        buf.putLong(leafLength)
        buf.putLong(tileOffset)
        buf.putLong(tileLength)
        buf.putLong(addressed)
        buf.putLong(entries)
        buf.putLong(contents)
        buf.put(1) // clustered
        buf.put(GZIP.toByte())
        buf.put(tileCompression.toByte())
        buf.put(tileType.toByte())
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
            require(shift < 63 || byte == 0) { "Entier régional hors limite." }
            result = result or ((byte.toLong() and 0x7F) shl shift)
            if (byte and 0x80 == 0) return result
            shift += 7
        }
        error("varint")
    }

    const val MAX_DIRECTORY = 4 * 1024 * 1024
    const val MAX_ROOT_DIRECTORY = 16_384 - HEADER_BYTES
    const val MAX_ENTRIES = 200_000
    private const val MAX_TILE_ID_EXCLUSIVE = ((1L shl 54) - 1) / 3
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
