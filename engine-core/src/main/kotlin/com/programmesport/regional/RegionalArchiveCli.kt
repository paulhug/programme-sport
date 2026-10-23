package com.programmesport.regional

import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest

/**
 * Écrit une archive déjà réduite en JSON compact.
 * Refuse un fichier que le lecteur intégré ne publierait pas : plus de 64 Mio,
 * plus de 200 000 entrées, ou un index à feuilles.
 */
fun main(args: Array<String>) {
    require(args.size >= 2) { "usage: RegionalArchiveCli entrée.json sortie.pmtiles [zoomMin zoomMax]" }
    val input = File(args[0])
    val output = File(args[1]).absoluteFile
    val minZoom = args.getOrNull(2)?.toInt() ?: RegionalAtlas.PREPARED_ZOOMS.first
    val maxZoom = args.getOrNull(3)?.toInt() ?: RegionalAtlas.PREPARED_ZOOMS.last
    val (card, lines, places) = RegionalAtlas.parseCompact(input.readText())
    val bytes = RegionalAtlas.build(card, lines, places, minZoom..maxZoom)
    require(bytes.size.toLong() <= 64L * 1024 * 1024) { "Archive au-delà de 64 Mio ; sortie précédente conservée." }
    require(output.parentFile.isDirectory || output.parentFile.mkdirs()) { "Dossier de sortie inaccessible" }
    val candidate = File.createTempFile(".regional-", ".pmtiles", output.parentFile)
    try {
        FileOutputStream(candidate).use { stream -> stream.write(bytes); stream.fd.sync() }
        val archive = PmTiles.Archive(candidate)
        archive.validate()
        val header = archive.header()
        val index = archive.rootIndex()
        val sha = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
        val limit = 64L * 1024 * 1024
        val problems = mutableListOf<String>()
        if (bytes.size.toLong() > limit) problems += "taille ${bytes.size} > $limit"
        if (index.size > 200_000) problems += "index ${index.size} > 200000"
        if (index.any { it.runLength <= 0 }) problems += "index à feuilles"
        if (header.tileType != PmTiles.TILE_MVT || header.tileCompression != PmTiles.GZIP) problems += "tuile non gzip/MVT"
        if (header.minZoom != minZoom || header.maxZoom != maxZoom) problems += "zooms ${header.minZoom}-${header.maxZoom}"
        var named = 0
        var drawn = 0
        var looked = 0
        for (entry in index) {
            val (z, x, y) = PmTiles.tileIdToZxy(entry.tileId)
            if (z != maxZoom) continue
            looked++
            if (looked > 500 && named > 20) break
            val decoded = VectorTile.decode(requireNotNull(archive.tile(z, x, y)), z, x, y)
            drawn += decoded.count { it.lonLat.size >= 2 }
            named += decoded.count { !it.name.isNullOrBlank() }
        }
        val overview = index.any { PmTiles.tileIdToZxy(it.tileId).first == minZoom }
        if (!overview) problems += "aucune dalle au zoom $minZoom"
        if (named == 0 || drawn == 0) problems += "aucune géométrie nommée au zoom $maxZoom"
        val tokens = args.drop(4)
        if (tokens.isNotEmpty()) {
            val hits = tokens.associateWith { 0 }.toMutableMap()
            for (entry in index) {
                val (z, x, y) = PmTiles.tileIdToZxy(entry.tileId)
                if (z != maxZoom && z != 14) continue
                val decoded = VectorTile.decode(requireNotNull(archive.tile(z, x, y)), z, x, y)
                for (feature in decoded) {
                    val featureName = feature.name ?: continue
                    for (token in tokens) {
                        if (featureName.contains(token, ignoreCase = true)) hits[token] = hits[token]!! + 1
                    }
                }
            }
            println("names " + hits.entries.joinToString(" ") { "${it.key}=${it.value}" })
            if (hits.values.any { it == 0 }) problems += "nom absent des dalles ${hits.filterValues { it == 0 }.keys}"
        }
        println(
            "slug=${card.slug} bytes=${bytes.size} sha256=$sha zooms=${header.minZoom}-${header.maxZoom} " +
                "entries=${index.size} sampledNamed=$named sampledLines=$drawn",
        )
        require(problems.isEmpty()) { problems.joinToString("; ") + "; sortie précédente conservée." }
        // Same-directory atomic replacement: an interrupted/failed preparation never publishes a partial file.
        Files.move(candidate.toPath(), output.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        println("published=${output.name}")
    } finally {
        candidate.delete()
    }
}
