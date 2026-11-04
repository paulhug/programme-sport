package com.programmesport.regional

import java.io.ByteArrayOutputStream
import java.util.LinkedHashSet
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.sinh
import kotlin.math.tan

/** Tuile vectorielle Mapbox 2, sans dépendance Protocol Buffers. */
object VectorTile {
    const val EXTENT = 4096

    data class Line(val layer: String, val kind: String, val name: String?, val points: List<Pair<Double, Double>>)
    data class Place(val kind: String, val name: String?, val lat: Double, val lon: Double, val drinking: String?)
    data class Decoded(val layer: String, val kind: String, val name: String?, val drinking: String?, val lonLat: List<Pair<Double, Double>>,
        val subclass: String? = null, val elevationM: Double? = null)

    fun encode(z: Int, x: Int, y: Int, lines: List<Line>, places: List<Place>): ByteArray {
        val layers = linkedMapOf<String, MutableList<Geom>>()
        lines.forEach { line ->
            val local = line.points.map { (lat, lon) -> pixel(z, x, y, lon, lat) }
            if (local.size >= 2) layers.getOrPut(line.layer) { mutableListOf() }
                .add(Geom(2, line.kind, line.name, null, local))
        }
        places.forEach { place ->
            layers.getOrPut("places") { mutableListOf() }
                .add(Geom(1, place.kind, place.name, place.drinking, listOf(pixel(z, x, y, place.lon, place.lat))))
        }
        val out = ByteArrayOutputStream()
        layers.forEach { (name, geoms) -> out.write(protoBytes(3, layer(name, geoms))) }
        return out.toByteArray()
    }

    fun decode(tile: ByteArray, z: Int, x: Int, y: Int,
        profile: RegionalStyleProfile.Schema = RegionalStyleProfile.Schema.REGIONAL_LINES_V1,
        namedOnly: Boolean = false, limit: Int = 50_000, labelLayers: Set<String>? = null): List<Decoded> {
        require(tile.size <= PmTiles.MAX_INFLATE_TILE && limit in 1..50_000)
        require(z in 0..26 && x in 0 until (1 shl z) && y in 0 until (1 shl z))
        val result = mutableListOf<Decoded>()
        for (field in message(tile)) {
            if (field.number != 3 || field.bytes == null) continue
            val layerBytes = field.bytes
            val layerFields = message(layerBytes)
            var name = layerFields.firstOrNull { it.number == 1 }?.bytes?.decodeToString().orEmpty()
            if (labelLayers != null && name !in labelLayers) continue
            var version = 1
            val keys = mutableListOf<String>()
            val values = mutableListOf<MvtValue>()
            var extent = EXTENT
            val features = mutableListOf<ByteArray>()
            for (part in layerFields) {
                when (part.number) {
                    1 -> name = part.bytes?.decodeToString() ?: name
                    2 -> part.bytes?.let { features += it }
                    3 -> keys += part.bytes?.decodeToString().orEmpty()
                    4 -> values += mvtValue(part.bytes)
                    5 -> extent = part.varint?.toInt() ?: extent
                    15 -> version = part.varint?.toInt() ?: version
                }
            }
            require(version == 2 || version == 1 && profile == RegionalStyleProfile.Schema.REGIONAL_LINES_V1)
            require(extent in 1..65_536 && features.size <= 50_000)
            features.forEach { feature ->
                if (result.size >= limit) {
                    require(namedOnly) { "Tuile vectorielle trop dense pour une lecture entière." }
                    return result
                }
                var geomType = 0
                var tags = IntArray(0)
                var geometry = IntArray(0)
                for (part in message(feature)) {
                    when (part.number) {
                        2 -> tags = packed(part.bytes)
                        3 -> geomType = part.varint?.toInt() ?: 0
                        4 -> geometry = packed(part.bytes)
                    }
                }
                val props = mutableMapOf<String, String>()
                var elevation: Double? = null
                var i = 0
                while (i + 1 < tags.size) {
                    val key = keys.getOrNull(tags[i])
                    val value = values.getOrNull(tags[i + 1])
                    if (key != null && value != null) {
                        value.text?.let { props[key] = it }
                        if (key == "ele") elevation = (value.number ?: value.text?.toDoubleOrNull())
                            ?.takeIf { it.isFinite() && it in -12000.0..12000.0 }
                    }
                    i += 2
                }
                val openMapTiles = profile == RegionalStyleProfile.Schema.OPENMAPTILES
                val label = if (openMapTiles) props["name:fr"]?.takeIf { it.isNotBlank() } ?: props["name"] else props["name"]
                val outdoor = openMapTiles && name == "poi" &&
                    listOf(props["class"], props["subclass"]).any { it in RegionalLabels.OUTDOOR_KINDS }
                // Commercial POIs must not consume the bounded local-label budget before settlements.
                if (openMapTiles && namedOnly && name == "poi" && !outdoor) return@forEach
                if (!namedOnly || !label.isNullOrBlank() || outdoor) result += Decoded(name,
                    (if (openMapTiles) props["class"] else props["kind"]).orEmpty(), label,
                    if (openMapTiles) null else props["drinking"], lonLat(z, x, y, extent, geomType, geometry),
                    if (openMapTiles) props["subclass"] else null,
                    if (openMapTiles && name == "mountain_peak") elevation else null)
            }
        }
        return result
    }

    fun tileIndex(z: Int, lon: Double, lat: Double): Pair<Int, Int> {
        val (wx, wy) = world(z, lon, lat)
        val n = (1 shl z) - 1
        return wx.toInt().coerceIn(0, n) to wy.toInt().coerceIn(0, n)
    }

    /**
     * Dalles réellement traversées par le trait, pas le rectangle de son emprise.
     * Un segment diagonal inclut aussi la case de coin, pour ne pas ouvrir un trou.
     */
    internal fun tilesCovered(z: Int, latLon: List<Pair<Double, Double>>): List<Pair<Int, Int>> {
        if (latLon.size < 2) return emptyList()
        val tiles = LinkedHashSet<Pair<Int, Int>>()
        for (i in 0 until latLon.lastIndex) coverSegment(z, latLon[i], latLon[i + 1], tiles)
        return tiles.toList()
    }

    /**
     * Coupe le trait sur la dalle, avec un ourlet au-delà du bord.
     * Une sortie puis une rentrée donnent deux traits : ils ne sont pas reliés.
     */
    internal fun clipLine(z: Int, x: Int, y: Int, latLon: List<Pair<Double, Double>>, buffer: Int = 48): List<List<Pair<Double, Double>>> {
        if (latLon.size < 2) return emptyList()
        val min = -buffer.toDouble()
        val max = (EXTENT + buffer).toDouble()
        val pixels = latLon.map { (lat, lon) ->
            val (wx, wy) = world(z, lon, lat)
            (wx - x) * EXTENT to (wy - y) * EXTENT
        }
        val pieces = mutableListOf<MutableList<Pair<Double, Double>>>()
        var current: MutableList<Pair<Double, Double>>? = null
        for (i in 0 until pixels.lastIndex) {
            val clipped = clipSegment(pixels[i], pixels[i + 1], min, max)
            if (clipped == null) {
                current = null
                continue
            }
            val (start, end) = clipped
            if (current == null || !samePixel(current.last(), start)) {
                current = mutableListOf(start)
                pieces += current
            }
            current.add(end)
        }
        return pieces.mapNotNull { piece ->
            if (piece.size < 2) return@mapNotNull null
            piece.map { (px, py) ->
                val (lon, lat) = unpixelDouble(z, x, y, px, py)
                lat to lon
            }
        }
    }

    private data class Geom(val type: Int, val kind: String, val name: String?, val drinking: String?, val pixels: List<Pair<Int, Int>>)

    private fun layer(name: String, geoms: List<Geom>): ByteArray {
        val keys = mutableListOf<String>()
        val values = mutableListOf<String>()
        fun key(text: String): Int = keys.indexOf(text).takeIf { it >= 0 } ?: keys.size.also { keys += text }
        fun value(text: String): Int = values.indexOf(text).takeIf { it >= 0 } ?: values.size.also { values += text }
        val features = geoms.map { geom ->
            val tags = mutableListOf(key("kind"), value(geom.kind))
            geom.name?.let { tags += key("name"); tags += value(it) }
            geom.drinking?.let { tags += key("drinking"); tags += value(it) }
            feature(geom.type, tags, commands(geom.type, geom.pixels))
        }
        val out = ByteArrayOutputStream()
        out.write(protoString(1, name))
        features.forEach { out.write(protoBytes(2, it)) }
        keys.forEach { out.write(protoString(3, it)) }
        values.forEach { out.write(protoBytes(4, protoString(1, it))) }
        out.write(protoVarint(5, EXTENT.toLong()))
        out.write(protoVarint(15, 2))
        return out.toByteArray()
    }

    private fun feature(type: Int, tags: List<Int>, geometry: List<Int>): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(protoBytes(2, pack(tags)))
        out.write(protoVarint(3, type.toLong()))
        out.write(protoBytes(4, pack(geometry)))
        return out.toByteArray()
    }

    private fun commands(type: Int, pixels: List<Pair<Int, Int>>): List<Int> {
        val distinct = pixels.fold(mutableListOf<Pair<Int, Int>>()) { acc, point ->
            if (acc.lastOrNull() != point) acc += point
            acc
        }
        if (distinct.isEmpty()) return emptyList()
        val out = mutableListOf<Int>()
        var cx = 0
        var cy = 0
        fun move(point: Pair<Int, Int>) {
            out += command(1, 1)
            out += zigzag(point.first - cx)
            out += zigzag(point.second - cy)
            cx = point.first
            cy = point.second
        }
        if (type == 1) {
            move(distinct.first())
            return out
        }
        move(distinct.first())
        val rest = distinct.drop(1)
        if (rest.isEmpty()) return out
        out += command(2, rest.size)
        rest.forEach { point ->
            out += zigzag(point.first - cx)
            out += zigzag(point.second - cy)
            cx = point.first
            cy = point.second
        }
        return out
    }

    private fun lonLat(z: Int, x: Int, y: Int, extent: Int, type: Int, geometry: IntArray): List<Pair<Double, Double>> {
        val points = mutableListOf<Pair<Double, Double>>()
        var i = 0
        var cx = 0
        var cy = 0
        while (i < geometry.size) {
            val cmd = geometry[i++]
            val id = cmd and 7
            val count = cmd ushr 3
            if (id == 7) continue
            repeat(count) {
                if (i + 1 >= geometry.size) return points.map { (lon, lat) -> lon to lat }
                cx += unzigzag(geometry[i++])
                cy += unzigzag(geometry[i++])
                if (id == 1 || id == 2) points += unpixel(z, x, y, extent, cx, cy)
            }
            if (type == 1) break
        }
        return points
    }

    private fun pixel(z: Int, x: Int, y: Int, lon: Double, lat: Double): Pair<Int, Int> {
        val (wx, wy) = world(z, lon, lat)
        val px = Math.round((wx - x) * EXTENT).toInt()
        val py = Math.round((wy - y) * EXTENT).toInt()
        return px to py
    }

    private fun unpixel(z: Int, x: Int, y: Int, extent: Int, px: Int, py: Int): Pair<Double, Double> {
        val n = (1 shl z).toDouble()
        val gx = (x + px.toDouble() / extent) / n
        val gy = (y + py.toDouble() / extent) / n
        val lon = gx * 360.0 - 180.0
        val lat = atan(sinh(PI * (1 - 2 * gy))) * 180.0 / PI
        return lon to lat
    }

    private fun world(z: Int, lon: Double, lat: Double): Pair<Double, Double> {
        val n = (1 shl z).toDouble()
        val clamped = lat.coerceIn(-85.05112878, 85.05112878)
        val rad = Math.toRadians(clamped)
        val x = (lon + 180.0) / 360.0 * n
        val y = (1.0 - ln(tan(rad) + 1.0 / cos(rad)) / PI) / 2.0 * n
        return x to y
    }

    private fun coverSegment(z: Int, a: Pair<Double, Double>, b: Pair<Double, Double>, out: MutableSet<Pair<Int, Int>>) {
        val (ax, ay) = world(z, a.second, a.first)
        val (bx, by) = world(z, b.second, b.first)
        var x = floor(ax).toInt()
        var y = floor(ay).toInt()
        val xEnd = floor(bx).toInt()
        val yEnd = floor(by).toInt()
        val dx = bx - ax
        val dy = by - ay
        val stepX = if (dx > 0) 1 else if (dx < 0) -1 else 0
        val stepY = if (dy > 0) 1 else if (dy < 0) -1 else 0
        val tDeltaX = if (stepX == 0) Double.POSITIVE_INFINITY else abs(1.0 / dx)
        val tDeltaY = if (stepY == 0) Double.POSITIVE_INFINITY else abs(1.0 / dy)
        var tMaxX = if (stepX == 0) Double.POSITIVE_INFINITY else {
            val edge = if (stepX > 0) floor(ax) + 1.0 else floor(ax)
            abs((edge - ax) / dx)
        }
        var tMaxY = if (stepY == 0) Double.POSITIVE_INFINITY else {
            val edge = if (stepY > 0) floor(ay) + 1.0 else floor(ay)
            abs((edge - ay) / dy)
        }
        val limit = (1 shl z) - 1
        val maxSteps = abs(xEnd - x) + abs(yEnd - y) + 4
        var steps = 0
        while (steps++ <= maxSteps) {
            if (x in 0..limit && y in 0..limit) out += x to y
            if (x == xEnd && y == yEnd) return
            when {
                tMaxX < tMaxY -> {
                    tMaxX += tDeltaX
                    x += stepX
                }
                tMaxY < tMaxX -> {
                    tMaxY += tDeltaY
                    y += stepY
                }
                else -> {
                    tMaxX += tDeltaX
                    tMaxY += tDeltaY
                    val sideX = x + stepX
                    val sideY = y + stepY
                    if (x in 0..limit && sideY in 0..limit) out += x to sideY
                    if (sideX in 0..limit && y in 0..limit) out += sideX to y
                    x = sideX
                    y = sideY
                }
            }
        }
        tileIndex(z, b.second, b.first).let { out += it }
    }

    private fun unpixelDouble(z: Int, x: Int, y: Int, px: Double, py: Double): Pair<Double, Double> {
        val n = (1 shl z).toDouble()
        val gx = (x + px / EXTENT) / n
        val gy = (y + py / EXTENT) / n
        val lon = gx * 360.0 - 180.0
        val lat = atan(sinh(PI * (1 - 2 * gy))) * 180.0 / PI
        return lon to lat
    }

    private fun samePixel(a: Pair<Double, Double>, b: Pair<Double, Double>) =
        abs(a.first - b.first) < 1e-4 && abs(a.second - b.second) < 1e-4

    private fun clipSegment(
        a: Pair<Double, Double>,
        b: Pair<Double, Double>,
        min: Double,
        max: Double,
    ): Pair<Pair<Double, Double>, Pair<Double, Double>>? {
        var x0 = a.first
        var y0 = a.second
        var x1 = b.first
        var y1 = b.second
        var c0 = outside(x0, y0, min, max)
        var c1 = outside(x1, y1, min, max)
        repeat(8) {
            if (c0 or c1 == 0) return (x0 to y0) to (x1 to y1)
            if (c0 and c1 != 0) return null
            val code = if (c0 != 0) c0 else c1
            val dx = x1 - x0
            val dy = y1 - y0
            val x: Double
            val y: Double
            when {
                code and 8 != 0 && dy != 0.0 -> {
                    x = x0 + dx * (max - y0) / dy
                    y = max
                }
                code and 4 != 0 && dy != 0.0 -> {
                    x = x0 + dx * (min - y0) / dy
                    y = min
                }
                code and 2 != 0 && dx != 0.0 -> {
                    y = y0 + dy * (max - x0) / dx
                    x = max
                }
                code and 1 != 0 && dx != 0.0 -> {
                    y = y0 + dy * (min - x0) / dx
                    x = min
                }
                else -> return null
            }
            if (code == c0) {
                x0 = x
                y0 = y
                c0 = outside(x0, y0, min, max)
            } else {
                x1 = x
                y1 = y
                c1 = outside(x1, y1, min, max)
            }
        }
        return null
    }

    private fun outside(x: Double, y: Double, min: Double, max: Double): Int {
        var code = 0
        if (x < min) code = code or 1
        else if (x > max) code = code or 2
        if (y < min) code = code or 4
        else if (y > max) code = code or 8
        return code
    }

    private fun command(id: Int, count: Int) = (id and 7) or (count shl 3)
    private fun zigzag(value: Int) = (value shl 1) xor (value shr 31)
    private fun unzigzag(value: Int) = (value ushr 1) xor -(value and 1)

    private class Field(val number: Int, val varint: Long?, val bytes: ByteArray?, val fixed: ByteArray? = null)

    private fun message(bytes: ByteArray): List<Field> {
        val fields = mutableListOf<Field>()
        var i = 0
        while (i < bytes.size) {
            val key = readVarint(bytes, i)
            i = key.second
            val number = (key.first ushr 3).toInt()
            require(number in 1..536_870_911 && fields.size < 200_000)
            when ((key.first and 7).toInt()) {
                0 -> {
                    val value = readVarint(bytes, i)
                    i = value.second
                    fields += Field(number, value.first, null)
                }
                2 -> {
                    val length = readVarint(bytes, i)
                    i = length.second
                    require(length.first in 0..(bytes.size - i).toLong())
                    val size = length.first.toInt()
                    fields += Field(number, null, bytes.copyOfRange(i, i + size))
                    i += size
                }
                // Keep numeric slots exact. Only a declared mountain_peak ele becomes a displayed elevation.
                1 -> { require(bytes.size - i >= 8); fields += Field(number, null, null, bytes.copyOfRange(i, i + 8)); i += 8 }
                5 -> { require(bytes.size - i >= 4); fields += Field(number, null, null, bytes.copyOfRange(i, i + 4)); i += 4 }
                else -> error("champ protobuf non utilisé")
            }
        }
        return fields
    }

    private data class MvtValue(val text: String?, val number: Double?)
    private fun mvtValue(bytes: ByteArray?): MvtValue {
        if (bytes == null) return MvtValue(null, null)
        val fields = message(bytes)
        val text = fields.firstOrNull { it.number == 1 }?.bytes?.decodeToString()
        val number = fields.firstNotNullOfOrNull { field ->
            when (field.number) {
                2 -> field.fixed?.takeIf { it.size == 4 }?.let {
                    java.nio.ByteBuffer.wrap(it).order(java.nio.ByteOrder.LITTLE_ENDIAN).float.toDouble() }
                3 -> field.fixed?.takeIf { it.size == 8 }?.let {
                    java.nio.ByteBuffer.wrap(it).order(java.nio.ByteOrder.LITTLE_ENDIAN).double }
                4 -> field.varint?.toDouble()
                5 -> field.varint?.takeIf { it >= 0L }?.toDouble()
                6 -> field.varint?.let { ((it ushr 1) xor -(it and 1L)).toDouble() }
                else -> null
            }
        }
        return MvtValue(text, number)
    }

    private fun packed(bytes: ByteArray?): IntArray {
        if (bytes == null) return IntArray(0)
        val values = mutableListOf<Int>()
        var i = 0
        while (i < bytes.size) {
            val value = readVarint(bytes, i)
            values += value.first.toInt()
            i = value.second
        }
        return values.toIntArray()
    }

    private fun pack(values: List<Int>): ByteArray {
        val out = ByteArrayOutputStream()
        values.forEach { writeVarint(out, it.toLong() and 0xFFFFFFFFL) }
        return out.toByteArray()
    }

    private fun protoVarint(field: Int, value: Long) = byteArrayOf(*writeKey(field, 0)) + run {
        val out = ByteArrayOutputStream()
        writeVarint(out, value)
        out.toByteArray()
    }

    private fun protoBytes(field: Int, payload: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(writeKey(field, 2))
        writeVarint(out, payload.size.toLong())
        out.write(payload)
        return out.toByteArray()
    }

    private fun protoString(field: Int, text: String) = protoBytes(field, text.toByteArray(Charsets.UTF_8))

    private fun writeKey(field: Int, wire: Int): ByteArray {
        val out = ByteArrayOutputStream()
        writeVarint(out, (field.toLong() shl 3) or wire.toLong())
        return out.toByteArray()
    }

    private fun writeVarint(out: ByteArrayOutputStream, value: Long) {
        var rest = value
        while (rest >= 0x80) {
            out.write(((rest and 0x7F) or 0x80).toInt())
            rest = rest ushr 7
        }
        out.write(rest.toInt())
    }

    private fun readVarint(bytes: ByteArray, start: Int): Pair<Long, Int> {
        var result = 0L
        var shift = 0
        var i = start
        while (i < bytes.size && shift <= 63) {
            val byte = bytes[i].toInt() and 0xFF
            result = result or ((byte.toLong() and 0x7F) shl shift)
            i++
            if (byte and 0x80 == 0) return result to i
            shift += 7
        }
        error("varint")
    }
}
