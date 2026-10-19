package com.programmesport

import java.math.BigDecimal

/**
 * Réception des contrats GPX longs (laboratoire PR #25, `OutdoorFacade.exportLong` /
 * `GpxFormatAdapt.exchange`). Découpage sans perte aux limites de [GpxImport] :
 * 20 000 points et 4 Mo par fichier. Un segment vide ou un point isolé reste un trou.
 * Aucune droite n'est ajoutée. L'original n'est pas allégé.
 * Chaque partie relue est un [RunningRoute] prévu, jamais une activité réalisée.
 */
object LongGpx {
    const val MAX_POINTS = 20_000

    data class Part(
        val index: Int,
        val count: Int,
        val lot: String,
        val bytes: ByteArray,
        val pointCount: Int,
        /** Le premier point répète le dernier de la partie précédente : à retirer à l'assemblage. */
        val overlapsPrevious: Boolean,
        /** Cette partie ouvre un tronçon. Elle n'est pas collée à la précédente. */
        val gapBefore: Boolean,
    )

    data class Exchange(
        val pointCount: Int,
        val distanceM: Double,
        val parts: List<Part>,
        val rejoined: List<List<GeoPoint>>?,
        val noticesFr: List<String>,
    ) {
        /** Vrai seulement si l'assemblage a ajouté de la longueur entre les points reçus. */
        val straightLinesAdded: Boolean
            get() = rejoined != null && rejoined.sumOf { length(it) } > distanceM + 1.0
    }

    /**
     * @param segments géométries reçues, dans l'ordre. Une liste de moins de deux points est un trou, pas un raccourci.
     */
    fun exchange(segments: List<List<GeoPoint>>, name: String = "Parcours prévu"): Exchange {
        val real = segments.map { seg -> seg.filter { it.valid() } }
        val usable = real.filter { it.size >= 2 }
        val points = usable.flatten()
        val holes = real.count { it.size < 2 }
        if (points.size < 2) {
            return Exchange(
                real.sumOf { it.size },
                0.0,
                emptyList(),
                if (real.isEmpty()) emptyList() else null,
                listOf("Pas de tracé reçu : aucune géométrie n'est inventée."),
            )
        }
        val distance = usable.sumOf { length(it) }
        val lot = lotOf(points)
        val chunks = split(usable)
        val parts = chunks.mapIndexed { i, chunk ->
            val xml = write(name, lot, i + 1, chunks.size, chunk)
            val bytes = xml.toByteArray(Charsets.UTF_8)
            check(bytes.size <= GpxImport.MAX_BYTES) { "Partie ${i + 1} : ${bytes.size} octets > ${GpxImport.MAX_BYTES}" }
            val read = GpxImport.parse(bytes, 0).single()
            check(read.imported)
            check(read.durationEstimateSeconds == null)
            check(read.notes.any { it.contains("ne deviennent pas une activité réalisée") })
            check(read.points.size == chunk.points.size) { "Partie ${i + 1} : ${read.points.size} points lus, ${chunk.points.size} écrits" }
            check(!xml.contains("<time>"))
            Part(i + 1, chunks.size, lot, bytes, chunk.points.size, chunk.overlapsPrevious, chunk.gapBefore)
        }
        val back = read(parts)
        val notices = buildList {
            add("Export en ${parts.size} partie(s), lot $lot : aucun point de géométrie retiré, aucun raccourci ajouté.")
            if (holes > 0) add("$holes segment(s) sans géométrie : aucun raccord n'est ajouté.")
            if (back == null) add("Découpage produit, mais l'assemblage a été refusé. Rien n'est inventé à la place.")
            if (back != null && back.sumOf { length(it) } > distance + 1.0) {
                add("L'assemblage allongerait le parcours : il n'est pas une géométrie de remplacement.")
            }
        }
        return Exchange(points.size, distance, parts, back, notices)
    }

    /**
     * Toutes les parties du même lot, dans l'ordre, sans trou de numérotation.
     * Un lot mélangé, une partie manquante ou un index en double : rien n'est assemblé.
     */
    fun read(parts: List<Part>): List<List<GeoPoint>>? {
        if (parts.isEmpty()) return emptyList()
        if (parts.map { it.lot }.distinct().size != 1) return null
        val n = parts.first().count
        if (n < 1 || parts.size != n || parts.any { it.count != n }) return null
        if (parts.map { it.index } != (1..n).toList()) return null
        val out = mutableListOf<MutableList<GeoPoint>>()
        parts.forEach { part ->
            val route = GpxImport.parse(part.bytes, 0).single()
            var segs = route.segments.ifEmpty { listOf(route.points) }.map { it.toMutableList() }
            if (segs.isEmpty()) return null
            if (part.overlapsPrevious && !part.gapBefore && out.isNotEmpty() && segs.first().first() == out.last().last()) {
                segs = listOf(segs.first().drop(1).toMutableList()) + segs.drop(1)
            }
            if (part.gapBefore || out.isEmpty()) out += segs
            else {
                out.last() += segs.first()
                if (segs.size > 1) out += segs.drop(1)
            }
        }
        return out.map { it.toList() }.filter { it.isNotEmpty() }
    }

    private data class Chunk(val points: List<GeoPoint>, val overlapsPrevious: Boolean, val gapBefore: Boolean)

    /** Un segment d'entrée n'est jamais collé au précédent. Au-delà de 20 000 points, recouvrement d'un point. */
    private fun split(segments: List<List<GeoPoint>>): List<Chunk> {
        val out = mutableListOf<Chunk>()
        for (seg in segments) {
            if (seg.size < 2) continue
            var index = 0
            var piece = 0
            while (index < seg.size) {
                val room = if (piece == 0) MAX_POINTS else MAX_POINTS - 1
                val take = minOf(room, seg.size - index)
                if (take < 1) break
                val start = if (piece == 0) index else index - 1
                val slice = seg.subList(start, index + take).toList()
                require(slice.size in 2..MAX_POINTS)
                out += Chunk(
                    points = slice,
                    overlapsPrevious = piece > 0,
                    gapBefore = piece == 0 && out.isNotEmpty(),
                )
                index += take
                piece++
            }
        }
        return out
    }

    private fun write(name: String, lot: String, index: Int, count: Int, chunk: Chunk): String {
        fun decimal(value: Double) = BigDecimal.valueOf(value).toPlainString()
        val points = chunk.points.joinToString("") { p ->
            val ele = p.elevation?.let { "<ele>${decimal(it)}</ele>" } ?: ""
            "<trkpt lat=\"${decimal(p.lat)}\" lon=\"${decimal(p.lon)}\">$ele</trkpt>"
        }
        val desc = "Parcours prévu, non réalisé. lot=$lot partie=$index/$count overlap=${if (chunk.overlapsPrevious) 1 else 0} gap=${if (chunk.gapBefore) 1 else 0}"
        return """<?xml version="1.0" encoding="UTF-8"?>
<gpx version="1.1" creator="Programme Sport" xmlns="http://www.topografix.com/GPX/1/1"><metadata><desc>${xml(desc)}</desc></metadata><trk><name>${xml(name)}</name><trkseg>$points</trkseg></trk></gpx>"""
    }

    private fun xml(s: String): String {
        val out = StringBuilder(s.length)
        for (ch in s) {
            when (ch) {
                '&' -> out.append('&').append("amp;")
                '<' -> out.append('&').append("lt;")
                '>' -> out.append('&').append("gt;")
                '"' -> out.append('&').append("quot;")
                '\'' -> out.append('&').append("apos;")
                else -> out.append(ch)
            }
        }
        return out.toString()
    }

    private fun lotOf(points: List<GeoPoint>): String {
        var hash = -0x340d631b7bdddcdbL
        points.forEach { p ->
            hash = hash xor p.lat.toRawBits()
            hash *= 0x100000001b3L
            hash = hash xor p.lon.toRawBits()
            hash *= 0x100000001b3L
            hash = hash xor (p.elevation?.toRawBits() ?: 0L)
            hash *= 0x100000001b3L
        }
        return hash.toULong().toString(16).padStart(16, '0').take(16)
    }

    private fun length(points: List<GeoPoint>) =
        points.zipWithNext().sumOf { (a, b) -> RouteMath.distance(a, b) }
}
