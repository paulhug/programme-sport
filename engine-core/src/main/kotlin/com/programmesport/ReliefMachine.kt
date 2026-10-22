package com.programmesport

import java.util.ArrayDeque

/** Réponse binaire déjà obtenue. Le statut 404 est une tuile absente, pas une altitude zéro. */
data class ReliefBlob(
    val status: Int,
    val body: ByteArray,
    val lastModified: String? = null,
    val imagery: String? = null,
)

sealed class ReliefAsk {
    data class Ign(val indexes: List<Int>) : ReliefAsk()
    data class Http(val id: String, val url: String, val range: String?) : ReliefAsk()
    data class Ready(val cells: List<CellAltitude>) : ReliefAsk()
}

sealed class ReliefReply {
    data class Ign(val values: List<Double?>) : ReliefReply()
    data class Http(val id: String, val blob: ReliefBlob) : ReliefReply()
}

/**
 * Décide les lectures, dans l'ordre : IGN seulement en France, puis Copernicus par tuile,
 * puis une tuile terrain AWS si Copernicus manque ou si la valeur est inexploitable.
 * Une cellule ne mélange pas deux phrases de source.
 */
class ReliefMachine(private val points: List<GeoPoint>, private val fetchedOn: String) {
    private val cells = MutableList(points.size) { CellAltitude(null, "") }
    private var started = false
    private var expect: String? = null
    private val need = ArrayList<Int>()
    private var groups: List<Pair<String, List<Int>>> = emptyList()
    private var groupIndex = 0
    private var headerAsked = false
    private var headerDone = false
    private var headerBlob: ReliefBlob? = null
    private var cog: CopernicusDem.Index? = null
    private var currentKey = ""
    private var currentIndexes: List<Int> = emptyList()
    private val tiles = ArrayDeque<TileJob>()
    private var inflight: TileJob? = null
    private val terra = ArrayDeque<Int>()
    private var inflightTerra: Int? = null
    private var internals = 0
    private var terras = 0

    fun step(reply: ReliefReply?): ReliefAsk {
        require(points.size <= 2_000 && points.all { it.valid() }) { "Demande d'altitude refusée. Aucune grille n'est enregistrée." }
        if (!started) {
            check(reply == null)
            started = true
            val french = points.indices.filter { FranceCoverage.contains(points[it].lat, points[it].lon) }
            if (french.isNotEmpty()) {
                expect = "ign"
                return ReliefAsk.Ign(french)
            }
            need += points.indices.toList()
            buildGroups()
            return pump()
        }
        consume(reply ?: error("Réponse de relief manquante"))
        return pump()
    }

    private fun consume(reply: ReliefReply) {
        val token = expect ?: error("Réponse de relief inattendue")
        expect = null
        when (reply) {
            is ReliefReply.Ign -> {
                require(token == "ign" && reply.values.size == points.indices.count { FranceCoverage.contains(points[it].lat, points[it].lon) })
                var cursor = 0
                points.indices.forEach { idx ->
                    if (!FranceCoverage.contains(points[idx].lat, points[idx].lon)) return@forEach
                    val z = CopernicusDem.keep(reply.values[cursor])
                    cursor += 1
                    if (z != null) cells[idx] = CellAltitude(z, IgnRelief.SOURCE_FR)
                }
                points.indices.forEach { idx -> if (cells[idx].sourceFr.isEmpty()) need += idx }
                buildGroups()
            }
            is ReliefReply.Http -> {
                require(reply.id == token)
                when {
                    token.startsWith("hdr:") -> onHeader(reply.blob)
                    token.startsWith("tile:") -> onTile(reply.blob)
                    token.startsWith("terra:") -> onTerra(reply.blob)
                    else -> error("Lecture de relief inconnue")
                }
            }
        }
    }

    private fun buildGroups() {
        val grouped = need.groupBy { CopernicusDem.key(points[it].lat, points[it].lon) }
        val keys = grouped.keys.toList()
        keys.drop(MAX_DEGREE).forEach { key ->
            grouped.getValue(key).forEach { cells[it] = CellAltitude(null, CAP_DEGREE) }
        }
        groups = keys.take(MAX_DEGREE).map { it to grouped.getValue(it) }
        groupIndex = 0
        need.clear()
    }

    private fun onHeader(blob: ReliefBlob) {
        headerBlob = blob
        headerDone = true
        val index = if (blob.status == 200 || blob.status == 206) runCatching { CopernicusDem.readIndex(blob.body) }.getOrNull() else null
        if (index == null) {
            currentIndexes.forEach { terra += it }
            return
        }
        cog = index
        val located = currentIndexes.mapNotNull { idx ->
            CopernicusDem.locate(index, points[idx].lat, points[idx].lon)?.let { idx to it }
        }
        currentIndexes.filter { idx -> located.none { it.first == idx } }.forEach { terra += it }
        located.groupBy { it.second.internal }.forEach { (internal, pairs) ->
            val loc = pairs.first().second
            tiles += TileJob(
                currentKey,
                internal,
                CopernicusDem.url(currentKey),
                "bytes=${loc.offset}-${loc.offset + loc.count - 1}",
                pairs.map { it.first },
            )
        }
    }

    private fun onTile(blob: ReliefBlob) {
        val job = inflight ?: error("Tuile interne sans demande")
        inflight = null
        val index = cog
        val sampled = if (index != null && (blob.status == 200 || blob.status == 206) && blob.body.isNotEmpty()) {
            runCatching {
                CopernicusDem.samples(
                    blob.body,
                    index.tileWidth,
                    index.tileLength,
                    job.indexes.map { idx ->
                        val loc = CopernicusDem.locate(index, points[idx].lat, points[idx].lon) ?: return@map -1 to -1
                        loc.localX to loc.localY
                    },
                )
            }.getOrNull()
        } else null
        if (sampled == null) {
            job.indexes.forEach { terra += it }
            return
        }
        job.indexes.forEachIndexed { i, idx ->
            val z = sampled[i]
            if (z != null) cells[idx] = CellAltitude(z, CopernicusDem.source(job.key, headerBlob?.lastModified, fetchedOn))
            else terra += idx
        }
    }

    private fun onTerra(blob: ReliefBlob) {
        val idx = inflightTerra ?: error("Tuile terrain sans demande")
        inflightTerra = null
        val point = points[idx]
        val (z, x, y) = Terrarium.xyz(point.lat, point.lon, 12)
        val height = if (blob.status == 200 || blob.status == 206) Terrarium.sample(blob.body, point.lat, point.lon, 12) else null
        cells[idx] = if (height != null) {
            CellAltitude(height, Terrarium.source(z, x, y, blob.imagery, blob.lastModified, fetchedOn))
        } else {
            CellAltitude(null, MISSING)
        }
    }

    private fun pump(): ReliefAsk {
        while (true) {
            if (tiles.isNotEmpty() && internals < MAX_INTERNAL) {
                val job = tiles.removeFirst()
                internals += 1
                inflight = job
                expect = "tile:${job.key}:${job.internal}"
                return ReliefAsk.Http(expect!!, job.url, job.range)
            }
            if (tiles.isNotEmpty()) {
                while (tiles.isNotEmpty()) tiles.removeFirst().indexes.forEach { cells[it] = CellAltitude(null, CAP_INTERNAL) }
            }
            if (groupIndex < groups.size && !headerAsked) {
                val (key, idxs) = groups[groupIndex]
                currentKey = key
                currentIndexes = idxs
                headerAsked = true
                expect = "hdr:$key"
                return ReliefAsk.Http(expect!!, CopernicusDem.url(key), "bytes=0-${CopernicusDem.HEADER_BYTES}")
            }
            if (headerDone && tiles.isEmpty()) {
                groupIndex += 1
                headerAsked = false
                headerDone = false
                headerBlob = null
                cog = null
                continue
            }
            if (terra.isNotEmpty() && terras < MAX_TERRA && groupIndex >= groups.size && tiles.isEmpty()) {
                val idx = terra.removeFirst()
                terras += 1
                inflightTerra = idx
                val (z, x, y) = Terrarium.xyz(points[idx].lat, points[idx].lon, 12)
                expect = "terra:$idx"
                return ReliefAsk.Http(expect!!, Terrarium.url(z, x, y), null)
            }
            if (terra.isNotEmpty() && groupIndex >= groups.size && tiles.isEmpty()) {
                while (terra.isNotEmpty()) cells[terra.removeFirst()] = CellAltitude(null, CAP_TERRA)
            }
            if (groupIndex >= groups.size && tiles.isEmpty() && terra.isEmpty() && !headerAsked) {
                points.indices.forEach { idx ->
                    if (cells[idx].sourceFr.isEmpty()) cells[idx] = CellAltitude(null, MISSING)
                }
                return ReliefAsk.Ready(cells.toList())
            }
            if (headerAsked && !headerDone) error("En-tête de relief non consommé")
        }
    }

    private class TileJob(val key: String, val internal: Int, val url: String, val range: String, val indexes: List<Int>)

    private companion object {
        const val MAX_DEGREE = 6
        const val MAX_INTERNAL = 8
        const val MAX_TERRA = 12
        const val CAP_DEGREE = "Emplacement non interrogé : plafond de 6 tuiles d'un degré. Trou conservé, sans altitude inventée."
        const val CAP_INTERNAL = "Emplacement non interrogé : plafond de 8 tuiles internes. Trou conservé, sans altitude inventée."
        const val CAP_TERRA = "Emplacement non interrogé : plafond de 12 tuiles terrain. Trou conservé, sans altitude inventée."
        const val MISSING = "Aucune tuile Copernicus ni tuile terrain AWS pour cet emplacement. Trou conservé. Ce n'est pas une altitude zéro."
    }
}
