package com.programmesport

import java.util.zip.Inflater
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.tan

/**
 * Tuile Terrarium d'AWS Terrain Tiles. Ce n'est pas Copernicus.
 * Hauteur = (R × 256 + V + B / 256) − 32768. Une tuile absente ou une hauteur hors plage reste un trou.
 * Attribution des rasters : https://github.com/tilezen/joerd/blob/master/docs/attribution.md
 */
object Terrarium {
    const val HOST = "elevation-tiles-prod.s3.amazonaws.com"
    const val ATTRIBUTION = "https://github.com/tilezen/joerd/blob/master/docs/attribution.md"

    fun xyz(lat: Double, lon: Double, z: Int): Triple<Int, Int, Int> {
        val n = 1 shl z
        val x = floor((lon + 180.0) / 360.0 * n).toInt()
        val latR = Math.toRadians(lat)
        val y = floor((1.0 - ln(tan(latR) + 1.0 / kotlin.math.cos(latR)) / Math.PI) / 2.0 * n).toInt()
        return Triple(z, x, y)
    }

    fun url(z: Int, x: Int, y: Int): String = "https://$HOST/terrarium/$z/$x/$y.png"

    fun heightMeters(red: Int, green: Int, blue: Int): Double = (red * 256.0 + green + blue / 256.0) - 32768.0

    fun source(z: Int, x: Int, y: Int, imagery: String?, lastModified: String?, fetchedOn: String): String =
        "AWS Terrain Tiles, terrarium/$z/$x/$y, raster ${imagery ?: "non indiqué"}, objet ${lastModified ?: "date non fournie"}, lecture $fetchedOn. Ce n'est pas Copernicus. Attribution $ATTRIBUTION. Échantillon, pas une interpolation."

    fun sample(png: ByteArray, lat: Double, lon: Double, z: Int): Double? {
        val rgb = runCatching { pixel(png, lat, lon, z) }.getOrNull() ?: return null
        return CopernicusDem.keep(heightMeters(rgb[0], rgb[1], rgb[2]))
    }

    private fun pixel(png: ByteArray, lat: Double, lon: Double, z: Int): IntArray {
        require(png.size >= 8 && png[0] == 0x89.toByte() && png.copyOfRange(1, 4).contentEquals("PNG".toByteArray()))
        var pos = 8
        var width = 0
        var height = 0
        var color = 0
        val idat = java.io.ByteArrayOutputStream()
        while (pos + 8 <= png.size) {
            val len = ((png[pos].toInt() and 0xff) shl 24) or ((png[pos + 1].toInt() and 0xff) shl 16) or
                ((png[pos + 2].toInt() and 0xff) shl 8) or (png[pos + 3].toInt() and 0xff)
            val type = String(png, pos + 4, 4, Charsets.US_ASCII)
            require(len >= 0 && pos + 12 + len <= png.size)
            if (type == "IHDR") {
                width = readInt(png, pos + 8)
                height = readInt(png, pos + 12)
                val bit = png[pos + 16].toInt() and 0xff
                color = png[pos + 17].toInt() and 0xff
                val interlace = png[pos + 20].toInt() and 0xff
                require(bit == 8 && interlace == 0 && color in setOf(2, 6) && width in 1..1024 && height in 1..1024)
            } else if (type == "IDAT") {
                idat.write(png, pos + 8, len)
            } else if (type == "IEND") break
            pos += 12 + len
        }
        val channels = if (color == 2) 3 else 4
        val stride = width * channels
        val raw = inflate(idat.toByteArray(), height * (stride + 1))
        val (xFrac, yFrac) = fractions(lat, lon, z)
        val px = minOf(width - 1, maxOf(0, (xFrac * width).toInt()))
        val py = minOf(height - 1, maxOf(0, (yFrac * height).toInt()))
        var cursor = 0
        var prev = ByteArray(stride)
        var chosen: ByteArray? = null
        for (row in 0 until height) {
            val filter = raw[cursor].toInt() and 0xff
            cursor += 1
            val line = raw.copyOfRange(cursor, cursor + stride)
            cursor += stride
            val out = ByteArray(stride)
            for (i in 0 until stride) {
                val left = if (i >= channels) out[i - channels].toInt() and 0xff else 0
                val up = prev[i].toInt() and 0xff
                val ul = if (i >= channels) prev[i - channels].toInt() and 0xff else 0
                val value = line[i].toInt() and 0xff
                out[i] = when (filter) {
                    0 -> value
                    1 -> value + left
                    2 -> value + up
                    3 -> value + (left + up) / 2
                    4 -> value + paeth(left, up, ul)
                    else -> error("Filtre PNG $filter")
                }.toByte()
            }
            if (row == py) chosen = out
            prev = out
        }
        val row = chosen ?: error("Ligne PNG absente")
        val at = px * channels
        return intArrayOf(row[at].toInt() and 0xff, row[at + 1].toInt() and 0xff, row[at + 2].toInt() and 0xff)
    }

    private fun fractions(lat: Double, lon: Double, z: Int): Pair<Double, Double> {
        val n = (1 shl z).toDouble()
        val xf = (lon + 180.0) / 360.0 * n
        val latR = Math.toRadians(lat)
        val yf = (1.0 - ln(tan(latR) + 1.0 / kotlin.math.cos(latR)) / Math.PI) / 2.0 * n
        return (xf - floor(xf)) to (yf - floor(yf))
    }

    private fun paeth(left: Int, up: Int, ul: Int): Int {
        val p = left + up - ul
        val pa = kotlin.math.abs(p - left)
        val pb = kotlin.math.abs(p - up)
        val pc = kotlin.math.abs(p - ul)
        return when {
            pa <= pb && pa <= pc -> left
            pb <= pc -> up
            else -> ul
        }
    }

    private fun inflate(src: ByteArray, expected: Int): ByteArray {
        val inflater = Inflater()
        try {
            inflater.setInput(src)
            val out = ByteArray(expected)
            var off = 0
            while (off < expected) {
                val n = inflater.inflate(out, off, expected - off)
                if (n == 0) break
                off += n
            }
            require(off == expected) { "PNG terrain incomplet" }
            return out
        } finally {
            inflater.end()
        }
    }

    private fun readInt(b: ByteArray, o: Int) =
        ((b[o].toInt() and 0xff) shl 24) or ((b[o + 1].toInt() and 0xff) shl 16) or
            ((b[o + 2].toInt() and 0xff) shl 8) or (b[o + 3].toInt() and 0xff)
}
