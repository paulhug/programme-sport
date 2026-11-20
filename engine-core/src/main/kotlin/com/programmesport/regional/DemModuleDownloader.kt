package com.programmesport.regional

import java.io.File
import java.io.IOException
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.time.Instant
import kotlinx.serialization.json.*

/**
 * Aucun client HTTP dans engine-core : l'appelant fournit [fetch] via le transport déjà autorisé
 * (les tuiles Terrarium sont admises par MapNetworkPolicy.terrainTile), une requête à la fois,
 * jamais en arrière-plan. Le téléchargement spoule chaque tuile dans le staging du module ; une
 * coupure laisse ce staging en place et la reprise saute les tuiles déjà écrites. L'archive
 * PMTiles raster n'est assemblée et publiée que lorsqu'elle est complète, puis relue en entier
 * avant le renommage atomique final.
 */
class DemModuleDownloader(
    private val modulesDirectory: File,
    private val stagingRoot: File,
    /** Espace libre réel : un relief ne remplit jamais le téléphone. */
    private val freeBytes: (File) -> Long = { it.usableSpace },
) {
    data class FetchedTile(val png: ByteArray, val transferredBytes: Int)

    suspend fun download(
        plan: DemModulePlan,
        slug: String,
        titleFr: String,
        downloadedAt: Instant,
        explicitUserAction: Boolean,
        checkActive: () -> Unit,
        fetch: suspend (DemModulePlan.Tile, maximumResponseBytes: Int) -> FetchedTile,
        onPublishing: () -> Unit = {},
        /** Progression honnête : tuiles complètes en staging (reprises comprises) sur total du plan. */
        onProgress: (receivedTiles: Int, totalTiles: Int) -> Unit = { _, _ -> },
    ): InstalledDem {
        require(explicitUserAction) { "Un téléchargement de relief nécessite une action explicite après affichage du maximum." }
        require(slug.matches(SLUG))
        require(titleFr.isNotBlank() && titleFr.length <= 120)
        prepareDirectory(modulesDirectory)
        prepareDirectory(stagingRoot)
        val staging = File(stagingRoot, slug)
        require(!Files.isSymbolicLink(staging.toPath()) && (staging.isDirectory || staging.mkdirs()))
        alignStagingWithPlan(staging, plan, slug)
        val planned = plan.tiles()
        var spooled = spoolBytes(staging)
        // Tuiles en staging puis archive publiée : deux fois l'estimation restante, plus 1 Go laissé au téléphone.
        val needed = 2 * (plan.estimatedBytes - spooled).coerceAtLeast(0) + HEADROOM_BYTES
        require(freeBytes(staging) >= needed) {
            "Pas assez de place libre sur le téléphone : il faut ${needed / (1024 * 1024)} Mo libres."
        }
        var received = staging.listFiles().orEmpty().count { it.isFile && it.name.endsWith(".png") }
        onProgress(received, planned.size)
        for (tile in planned) {
            checkActive()
            val spool = File(staging, "${tile.z}-${tile.x}-${tile.y}.png")
            // Reprise après coupure : une tuile complète déjà spoolée n'est pas retéléchargée.
            if (realFile(spool) && spool.length() in 1..DemModulePlan.MAX_TILE_BYTES.toLong()) continue
            val remaining = minOf(DemModulePlan.MAX_RAW_BYTES - spooled, DemModulePlan.MAX_TILE_BYTES.toLong()).toInt()
            require(remaining > 0) {
                "Relief plus volumineux que prévu ; aucun module partiel publié. Réduisez la zone."
            }
            val result = fetch(tile, remaining)
            checkActive()
            require(result.transferredBytes in 1..remaining && result.png.size in 1..remaining &&
                result.png.size >= PNG_SIGNATURE.size &&
                result.png.copyOfRange(0, PNG_SIGNATURE.size).contentEquals(PNG_SIGNATURE)) {
                "Tuile de relief invalide ou trop volumineuse ; aucun module partiel publié."
            }
            spooled += result.png.size
            writeSpool(spool, result.png)
            onProgress(++received, planned.size)
        }
        checkActive()
        val metadata = buildJsonObject {
            put("name", slug); put("description", titleFr)
            put("license", "AWS Open Data")
            put("sourceProvider", "Terrarium (elevation-tiles-prod)")
            put("attribution", "Terrain Tiles · Mapzen · AWS Open Data · NASA SRTM et sources publiques")
            put("encoding", "terrarium")
            put("dataDate", "inconnue")
            put("dataDateKind", "source-date-unknown")
            put("downloadedAt", downloadedAt.toString())
            put("method", "Téléchargement explicite des tuiles Terrarium le $downloadedAt ; date de l’extrait source inconnue.")
            put("limitsFr", JsonArray(listOf(
                "Un relief téléchargé n’est pas un chemin praticable.",
                "Le module ne couvre que son emprise ; la vue doit rester à l’intérieur.",
            ).map(::JsonPrimitive)))
        }.toString()
        val archive = File(staging, MODULE_NAME)
        if (realFile(archive)) archive.delete()
        PmTiles.buildRasterToFile(
            planned.map { PmTiles.FileTile(it.z, it.x, it.y, File(staging, "${it.z}-${it.x}-${it.y}.png")) },
            archive, metadata, plan.west, plan.south, plan.east, plan.north,
            plan.maxZoom, (plan.west + plan.east) / 2, (plan.south + plan.north) / 2,
            DemModulePlan.MAX_TILES, DemModulePlan.MAX_RAW_BYTES, checkActive)
        require(archive.length() <= DemModulePlan.MAX_MODULE_BYTES) {
            "Module de relief trop volumineux ; aucun module partiel publié. Réduisez la zone."
        }
        checkActive()
        // Relecture complète avant publication : index, métadonnées et chaque tuile.
        PmTiles.Archive(archive).validate(PmTiles.TILE_PNG)
        checkActive()
        onPublishing()
        val published = publish(archive, slug)
        staging.deleteRecursively()
        return try {
            readInstalled(published)
        } catch (error: Exception) {
            throw IllegalArgumentException(
                "Le module $slug est publié mais illisible : vérifiez la zone installée avant de la réutiliser.", error)
        }
    }

    /** Modules publiés, relus depuis leurs archives auto-descriptives ; les illisibles sont ignorés. */
    fun installed(): List<InstalledDem> {
        if (!modulesDirectory.isDirectory || Files.isSymbolicLink(modulesDirectory.toPath())) return emptyList()
        return modulesDirectory.listFiles().orEmpty()
            .filter { it.isFile && !Files.isSymbolicLink(it.toPath()) && it.name.endsWith(".pmtiles") }
            .mapNotNull { file -> runCatching { readInstalled(file) }.getOrNull() }
            .sortedBy { it.slug }
    }

    /** Un retrait explicite ne touche que le module publié ; le staging d'une reprise est conservé. */
    fun delete(slug: String) {
        if (!slug.matches(SLUG)) return
        val file = File(modulesDirectory, "$slug.pmtiles")
        if (Files.isSymbolicLink(file.toPath())) {
            if (!file.delete() && file.exists()) throw IOException("Le module de relief n’a pas pu être retiré.")
            return
        }
        if (file.exists() && !file.delete()) throw IOException("Le module de relief n’a pas pu être retiré.")
    }

    private fun readInstalled(file: File): InstalledDem {
        val archive = PmTiles.Archive(file)
        val header = archive.header()
        require(header.tileType == PmTiles.TILE_PNG && header.minZoom <= header.maxZoom)
        // L'identité vient des métadonnées, pas du nom de fichier ; ils doivent concorder.
        val name = runCatching {
            Json.parseToJsonElement(archive.metadataJson()).jsonObject["name"]?.jsonPrimitive?.content
        }.getOrNull()
        val slug = file.name.removeSuffix(".pmtiles")
        require(slug.matches(SLUG) && name == slug)
        return InstalledDem(
            slug = slug,
            west = header.minLon, south = header.minLat, east = header.maxLon, north = header.maxLat,
            minZoom = header.minZoom, maxZoom = header.maxZoom,
            file = file,
        )
    }

    /** Le staging est réutilisé seulement pour le même plan ; sinon il est vidé avant reprise. */
    private fun alignStagingWithPlan(staging: File, plan: DemModulePlan, slug: String) {
        val marker = File(staging, MARKER)
        val identity = buildJsonObject {
            put("slug", slug)
            put("west", plan.west); put("south", plan.south); put("east", plan.east); put("north", plan.north)
            put("maxZoom", plan.maxZoom); put("tiles", plan.tileCount)
        }.toString()
        if (realFile(marker) && marker.length() <= 64 * 1024 && marker.readText() == identity) return
        staging.listFiles().orEmpty().forEach { it.delete() }
        marker.writeText(identity)
    }

    private fun spoolBytes(staging: File): Long =
        staging.listFiles().orEmpty().filter { it.isFile && it.name.endsWith(".png") }.sumOf { it.length() }

    private fun writeSpool(spool: File, bytes: ByteArray) {
        val partial = File(spool.parentFile, spool.name + ".partial")
        try {
            partial.outputStream().use { stream ->
                stream.write(bytes)
                stream.fd.sync()
            }
            if (!partial.renameTo(spool)) throw IOException("Écriture de la tuile de relief interrompue.")
        } finally {
            partial.delete()
        }
    }

    /** Copie puis renommage atomique dans le répertoire des modules : le nom final n'apparaît
     * jamais à moitié écrit, même si le staging est sur un autre système de fichiers. */
    private fun publish(archive: File, slug: String): File {
        val target = File(modulesDirectory, "$slug.pmtiles")
        val temp = File.createTempFile("dem-", ".pmtiles.partial", modulesDirectory)
        try {
            archive.inputStream().use { input ->
                temp.outputStream().use { stream ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        stream.write(buffer, 0, count)
                    }
                    stream.fd.sync()
                }
            }
            if (Files.isSymbolicLink(target.toPath())) target.delete()
            try {
                Files.move(temp.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE)
            } catch (_: AtomicMoveNotSupportedException) {
                if (target.exists()) target.delete()
                require(temp.renameTo(target)) { "Publication du relief interrompue." }
            }
        } finally {
            temp.delete()
        }
        return target
    }

    private fun prepareDirectory(directory: File) {
        require(!Files.isSymbolicLink(directory.toPath()))
        require(directory.isDirectory || directory.mkdirs()) { "Dossier de relief illisible" }
    }

    private fun realFile(file: File) = file.isFile && !Files.isSymbolicLink(file.toPath())

    companion object {
        const val HEADROOM_BYTES = 1024L * 1024 * 1024
        const val MODULE_NAME = "module.pmtiles"
        private const val MARKER = "plan.json"
        private val SLUG = Regex("[a-z0-9][a-z0-9-]{1,40}")
        private val PNG_SIGNATURE = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
    }
}
