package com.programmesport

import java.util.zip.DataFormatException
import java.util.zip.Inflater
import kotlin.math.ceil
import kotlin.math.floor

/**
 * Lecture locale d'une tuile Copernicus GLO-30 déjà reçue.
 * Aucun réseau ici. Une valeur absente, non finie ou hors plage reste un trou : l'océan sans tuile n'est pas mis à zéro.
 *
 * Licence à conserver avec chaque grille adaptée :
 * produced using Copernicus WorldDEM-30 © DLR e.V. 2010-2014 and © Airbus Defence and Space GmbH 2014-2018
 * provided under COPERNICUS by the European Union and ESA; all rights reserved.
 * DOI https://doi.org/10.5270/ESA-c5d3d65
 * Jeu ouvert AWS copernicus-dem-30m, région eu-central-1, sans compte :
 * https://registry.opendata.aws/copernicus-dem/
 */
object CopernicusDem {
    const val HOST = "copernicus-dem-30m.s3.eu-central-1.amazonaws.com"
    const val NOTICE =
        "produced using Copernicus WorldDEM-30 © DLR e.V. 2010-2014 and © Airbus Defence and Space GmbH 2014-2018 provided under COPERNICUS by the European Union and ESA; all rights reserved"
    const val DOI = "https://doi.org/10.5270/ESA-c5d3d65"
    const val REGISTRY = "https://registry.opendata.aws/copernicus-dem/"
    const val HEADER_BYTES = 65535

    data class Index(
        val width: Int,
        val height: Int,
        val tileWidth: Int,
        val tileLength: Int,
        val compression: Int,
        val predictor: Int,
        val sampleFormat: Int,
        val scaleX: Double,
        val scaleY: Double,
        val tieLon: Double,
        val tieLat: Double,
        val offsets: LongArray,
        val counts: IntArray,
    )

    data class Location(
        val internal: Int,
        val localX: Int,
        val localY: Int,
        val offset: Long,
        val count: Int,
    )

    fun key(lat: Double, lon: Double): String {
        val south = floor(lat).toInt()
        val west = floor(lon).toInt()
        val ns = if (south >= 0) "N%02d".format(south) else "S%02d".format(-south)
        val ew = if (west >= 0) "E%03d".format(west) else "W%03d".format(-west)
        return "Copernicus_DSM_COG_10_${ns}_00_${ew}_00_DEM"
    }

    fun url(key: String): String = "https://$HOST/$key/$key.tif"

    fun keep(z: Double?): Double? = z?.takeIf { it.isFinite() && it in -500.0..9000.0 }

    fun source(tileKey: String, lastModified: String?, fetchedOn: String): String =
        "Copernicus WorldDEM-30, tuile $tileKey, objet ${lastModified ?: "date d'objet non fournie"}, lecture $fetchedOn. $NOTICE DOI $DOI. Jeu AWS copernicus-dem-30m, $REGISTRY, sans compte. Échantillon de la tuile, pas une interpolation."

    fun readIndex(header: ByteArray): Index {
        require(header.size >= 8 && header[0] == 'I'.code.toByte() && header[1] == 'I'.code.toByte() && le16(header, 2) == 42) {
            "En-tête Copernicus inexploitable. Aucune altitude inventée."
        }
        val ifd = le32(header, 4).toInt()
        require(ifd in 0 until header.size - 2) { "En-tête Copernicus inexploitable. Aucune altitude inventée." }
        val count = le16(header, ifd)
        val tags = HashMap<Int, Tag>()
        for (i in 0 until count) {
            val at = ifd + 2 + i * 12
            require(at + 12 <= header.size) { "En-tête Copernicus tronqué. Aucune altitude inventée." }
            tags[le16(header, at)] = Tag(le16(header, at + 2), le32(header, at + 4), le32(header, at + 8), at + 8)
        }
        fun values(tag: Int): DoubleArray {
            val entry = tags[tag] ?: error("En-tête Copernicus incomplet. Aucune altitude inventée.")
            val size = when (entry.type) {
                3 -> 2
                4 -> 4
                12 -> 8
                else -> error("Type TIFF ${entry.type} non pris en charge. Aucune altitude inventée.")
            }
            val inline = size.toLong() * entry.count <= 4
            val origin = if (inline) entry.address.toLong() else entry.value
            require(origin >= 0 && origin + size.toLong() * entry.count <= header.size) {
                "Table TIFF hors de l'en-tête lu. Aucune altitude inventée."
            }
            return DoubleArray(entry.count.toInt()) { index ->
                val at = (origin + index.toLong() * size).toInt()
                when (entry.type) {
                    3 -> le16(header, at).toDouble()
                    4 -> le32(header, at).toDouble()
                    else -> leDouble(header, at)
                }
            }
        }
        val scale = values(33550)
        val tie = values(33922)
        val offsets = values(324)
        val counts = values(325)
        require(offsets.size == counts.size && offsets.isNotEmpty()) { "Tuiles Copernicus absentes de l'en-tête." }
        return Index(
            width = values(256)[0].toInt(),
            height = values(257)[0].toInt(),
            tileWidth = values(322)[0].toInt(),
            tileLength = values(323)[0].toInt(),
            compression = values(259)[0].toInt(),
            predictor = values(317)[0].toInt(),
            sampleFormat = values(339)[0].toInt(),
            scaleX = scale[0],
            scaleY = scale[1],
            tieLon = tie[3],
            tieLat = tie[4],
            offsets = LongArray(offsets.size) { offsets[it].toLong() },
            counts = IntArray(counts.size) { counts[it].toInt() },
        ).also {
            require(it.compression == 8 && it.predictor == 3 && it.sampleFormat == 3) {
                "Compression Copernicus non prise en charge. Aucune altitude inventée."
            }
            require(it.tileWidth in 1..4096 && it.tileLength in 1..4096) { "Tuile Copernicus de taille inattendue." }
        }
    }

    fun locate(index: Index, lat: Double, lon: Double): Location? {
        if (index.scaleX == 0.0 || index.scaleY == 0.0) return null
        val px = (lon - index.tieLon) / index.scaleX
        val py = (index.tieLat - lat) / index.scaleY
        if (!px.isFinite() || !py.isFinite() || px < 0 || py < 0 || px >= index.width || py >= index.height) return null
        val col = (px / index.tileWidth).toInt()
        val row = (py / index.tileLength).toInt()
        val cols = ceil(index.width.toDouble() / index.tileWidth).toInt()
        val internal = row * cols + col
        if (internal !in index.offsets.indices) return null
        val localX = floor(px).toInt() - col * index.tileWidth
        val localY = floor(py).toInt() - row * index.tileLength
        val validW = minOf(index.tileWidth, index.width - col * index.tileWidth)
        val validH = minOf(index.tileLength, index.height - row * index.tileLength)
        if (localX !in 0 until validW || localY !in 0 until validH) return null
        val count = index.counts[internal]
        if (count <= 0 || count > 3_000_000) return null
        return Location(internal, localX, localY, index.offsets[internal], count)
    }

    /** Plusieurs pixels d'une même tuile interne déjà téléchargée. Le tableau décompressé n'est pas conservé. */
    fun samples(compressed: ByteArray, tileWidth: Int, tileLength: Int, locals: List<Pair<Int, Int>>): List<Double?> {
        val expected = tileWidth * tileLength * 4
        val raw = inflate(compressed, expected)
        val rowBytes = tileWidth * 4
        val rows = HashMap<Int, ByteArray>()
        return locals.map { (x, y) ->
            if (x !in 0 until tileWidth || y !in 0 until tileLength) null
            else {
                val decoded = rows.getOrPut(y) { undoRow(raw, y * rowBytes, rowBytes) }
                val b0 = decoded[x].toInt() and 0xff
                val b1 = decoded[tileWidth + x].toInt() and 0xff
                val b2 = decoded[2 * tileWidth + x].toInt() and 0xff
                val b3 = decoded[3 * tileWidth + x].toInt() and 0xff
                val bits = (b0 shl 24) or (b1 shl 16) or (b2 shl 8) or b3
                keep(Float.fromBits(bits).toDouble())
            }
        }
    }

    private fun undoRow(raw: ByteArray, base: Int, rowBytes: Int): ByteArray {
        val row = ByteArray(rowBytes)
        row[0] = raw[base]
        for (i in 1 until rowBytes) {
            row[i] = ((raw[base + i].toInt() and 0xff) + (row[i - 1].toInt() and 0xff)).toByte()
        }
        return row
    }

    private fun inflate(src: ByteArray, expected: Int): ByteArray {
        val inflater = Inflater()
        try {
            inflater.setInput(src)
            val out = ByteArray(expected)
            var off = 0
            while (off < expected) {
                val n = inflater.inflate(out, off, expected - off)
                if (n == 0) {
                    if (inflater.finished() || inflater.needsInput()) break
                }
                off += n
            }
            if (off != expected) throw DataFormatException("Tuile Copernicus de taille inattendue")
            return out
        } finally {
            inflater.end()
        }
    }

    private class Tag(val type: Int, val count: Long, val value: Long, val address: Int)

    private fun le16(b: ByteArray, o: Int) = (b[o].toInt() and 0xff) or ((b[o + 1].toInt() and 0xff) shl 8)

    private fun le32(b: ByteArray, o: Int): Long =
        (le16(b, o).toLong() and 0xffff) or ((le16(b, o + 2).toLong() and 0xffff) shl 16)

    private fun leDouble(b: ByteArray, o: Int): Double {
        var bits = 0L
        for (i in 0 until 8) bits = bits or ((b[o + i].toLong() and 0xff) shl (8 * i))
        return Double.fromBits(bits)
    }
}
