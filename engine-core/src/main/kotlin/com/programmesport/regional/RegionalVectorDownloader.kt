package com.programmesport.regional

import java.io.File
import java.nio.file.Files
import java.time.Instant
import kotlinx.serialization.json.*

/** No HTTP client and no authority to enable the online basemap. The caller supplies
 * the same admitted SDK transport, with redirects/retries disabled and bounded body
 * reads, and runs this on its IO worker. One request at a time, never background. */
class RegionalVectorDownloader(
    private val store: RegionalMapStore,
    private val stagingDirectory: File,
) {
    data class FetchedTile(val mvt: ByteArray, val transferredBytes: Int)

    suspend fun download(
        plan: RegionalVectorDownloadPlan,
        slug: String,
        titleFr: String,
        downloadedAt: Instant,
        explicitUserAction: Boolean,
        checkActive: () -> Unit,
        fetch: suspend (RegionalVectorDownloadPlan.Tile, maximumResponseBytes: Int) -> FetchedTile,
        onPublishing: () -> Unit = {},
    ): RegionalMapStore.Open {
        require(explicitUserAction) { "Un téléchargement nécessite une action explicite après affichage du maximum." }
        require(slug.matches(Regex("[a-z0-9][a-z0-9-]{1,40}")))
        require(titleFr.isNotBlank() && titleFr.length <= 120)
        require(!Files.isSymbolicLink(stagingDirectory.toPath()))
        require(stagingDirectory.isDirectory || stagingDirectory.mkdirs())
        val staging = Files.createTempDirectory(stagingDirectory.toPath(), "regional-download-").toFile()
        try {
            val tiles = ArrayList<PmTiles.FileTile>(plan.tileCount)
            var transferred = 0L
            var raw = 0L
            for (tile in plan.tiles()) {
                checkActive()
                val remaining = minOf(RegionalVectorDownloadPlan.MAX_DOWNLOAD_BYTES - transferred,
                    RegionalVectorDownloadPlan.MAX_RAW_BYTES - raw)
                require(remaining > 0) { "Limite de téléchargement atteinte ; aucune carte partielle publiée." }
                val limit = minOf(remaining, RegionalVectorDownloadPlan.MAX_TILE_BYTES.toLong()).toInt()
                val result = fetch(tile, limit)
                checkActive()
                require(result.transferredBytes in 1..limit && result.mvt.size in 1..limit) {
                    "Tuile trop volumineuse ou incomplète ; aucune carte partielle publiée."
                }
                transferred += result.transferredBytes
                raw += result.mvt.size
                val spool = File(staging,"${tile.z}-${tile.x}-${tile.y}.mvt")
                spool.outputStream().use { it.write(result.mvt) }
                tiles += PmTiles.FileTile(tile.z, tile.x, tile.y, spool)
            }
            checkActive()
            val metadata = buildJsonObject {
                put("name", slug); put("description", titleFr)
                put("license", "ODbL-1.0"); put("sourceProvider", "OpenFreeMap")
                put("attribution", "© OpenStreetMap contributors · OpenFreeMap · OpenMapTiles")
                put("dataDate", "inconnue")
                put("dataDateKind", "source-date-unknown")
                put("downloadedAt", downloadedAt.toString())
                put("method", "Téléchargement explicite OpenFreeMap le $downloadedAt ; date de l’extrait source inconnue.")
                put("limitsFr", JsonArray(RegionalAtlas.LIMITS_FR.map(::JsonPrimitive)))
                put("vector_layers", JsonArray(LAYERS.map { id -> buildJsonObject {
                    put("id", id)
                    put("fields", buildJsonObject { put("class", "String"); put("name", "String") })
                } }))
            }.toString()
            val file = File(staging,"complete.pmtiles")
            PmTiles.buildToFile(tiles, file, metadata, plan.west, plan.south, plan.east, plan.north,
                13, (plan.west + plan.east) / 2, (plan.south + plan.north) / 2, checkActive)
            require(file.length() <= RegionalVectorDownloadPlan.MAX_ARCHIVE_BYTES)
            checkActive()
            // Full read-only validation precedes the store's existing atomic import.
            PmTiles.Archive(file).validate()
            checkActive()
            onPublishing()
            return store.importFile(file)
        } finally {
            staging.deleteRecursively()
        }
    }

    companion object {
        private val LAYERS = listOf("water", "aerodrome_label", "aeroway", "housenumber", "mountain_peak",
            "park", "transportation", "transportation_name", "place", "landcover", "landuse", "building",
            "water_name", "waterway", "boundary", "poi")
    }
}
