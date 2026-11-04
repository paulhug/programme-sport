package com.programmesport.regional

import java.io.File
import java.io.IOException
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import kotlinx.serialization.json.Json
import com.programmesport.GeoPoint

/**
 * Dossier distinct des paquets `.omap`.
 * Une archive n'est prête que si le manifeste publié et les octets concordent.
 * Le remplacement interrompu, y compris par la mort du processus, garde la dernière paire
 * fichier/manifeste dont le hash a réellement été vérifié.
 * Les noms de fichiers sont l'identifiant de région, jamais une trace ou une note.
 */
class RegionalMapStore(
    private val root: File,
    private val archiveBytes: Long = RegionalMapBudget.PROPOSED_ARCHIVE_BYTES,
    private val totalBytes: Long = RegionalMapBudget.PROPOSED_TOTAL_BYTES,
    private val externalBytes: () -> Long = {0L},
    private val externalPackages: () -> Int = {0},
    private val lock: Any = Any(),
) {
    enum class Presence { ABSENT, PARTIAL, CORRUPT, READY }

    data class Open(
        val card: RegionalAtlas.Card,
        val file: File,
        val archive: PmTiles.Archive,
    ) {
        override fun toString() = "RegionalMapStore.Open(${card.slug})"
    }

    private val json = Json { ignoreUnknownKeys = true }
    private val hashed = HashMap<String, String>()

    /**
     * Identité utilisée par le cache d'un seul appel.
     * Le test peut la figer pour reproduire un horodatage grossier qui ne bouge pas.
     */
    internal var contentIdentity: (File) -> String? = { contentStamp(it) }

    data class Summary(val slug:String,val presence:Presence,val card:RegionalAtlas.Card?,val minZoom:Int?,val maxZoom:Int?)
    fun summaries():List<Summary> = synchronized(lock) {
        hashed.clear()
        if(!root.isDirectory || Files.isSymbolicLink(root.toPath()))return emptyList()
        root.listFiles().orEmpty().filter {it.isDirectory && it.name.matches(SLUG)}.take(20).map {dir->
            val status=presenceLocked(dir.name)
            val opened=if(status==Presence.READY)openLocked(dir.name) else null
            val header=opened?.archive?.header()
            Summary(dir.name,status,opened?.card,header?.minZoom,header?.maxZoom)
        }.sortedBy {it.card?.titleFr ?: it.slug}
    }
    private fun storageBytesLocked():Long = storageBytes(root)

    fun presence(slug: String): Presence = synchronized(lock) {
        hashed.clear()
        presenceLocked(slug)
    }

    fun readySlugs(): List<String> = synchronized(lock) {
        hashed.clear()
        if (!root.isDirectory || Files.isSymbolicLink(root.toPath())) return emptyList()
        root.listFiles().orEmpty()
            .filter { it.isDirectory && !Files.isSymbolicLink(it.toPath()) }
            .map { it.name }
            .filter { presenceLocked(it) == Presence.READY }
            .sorted()
    }

    /** Archives prêtes dont la boîte contient le point. Deux archives ne sont jamais reliées. */
    fun readyCovering(point: GeoPoint): List<String> = synchronized(lock) {
        hashed.clear()
        if (!point.valid()) return emptyList()
        readySlugsUnlocked().mapNotNull { slug -> openLocked(slug)?.takeIf { it.card.covers(point) }?.card?.slug }
    }

    fun open(slug: String): Open? = synchronized(lock) {
        hashed.clear()
        openLocked(slug)
    }

    fun publish(bytes: ByteArray, card: RegionalAtlas.Card): Open = synchronized(lock) {
        hashed.clear()
        val temp = File.createTempFile("regional-", ".pmtiles", root.also { prepareRoot() })
        try {
            temp.outputStream().use { stream ->
                stream.write(bytes)
                stream.fd.sync()
            }
            publishFileLocked(temp, card)
        } finally {
            temp.delete()
        }
    }

    /** Copie un fichier déjà sur le disque. Le slug vient des métadonnées, pas du nom de fichier. */
    fun importFile(source: File): Open = synchronized(lock) {
        hashed.clear()
        require(realFile(source)) { "Archive illisible : elle n'est pas publiée." }
        require(source.length() in 1..archiveBytes) {
            "Archive régionale trop volumineuse ($archiveBytes octets maximum). Le plafond IGN reste inchangé."
        }
        val opened = try {
            PmTiles.Archive(source)
        } catch (_: Exception) {
            throw IllegalArgumentException("Archive illisible : elle n'est pas publiée.")
        }
        opened.validate()
        val header = opened.header()
        require(header.tileType == PmTiles.TILE_MVT && header.minZoom <= header.maxZoom) {
            "Archive illisible : elle n'est pas publiée."
        }
        publishFileLocked(source, RegionalAtlas.fromArchive(header, opened.metadataJson()))
    }

    fun delete(slug: String) {
        synchronized(lock) {
            hashed.clear()
            if (!slug.matches(SLUG)) return@synchronized
            val dir = File(root, slug)
            if (Files.notExists(dir.toPath(), java.nio.file.LinkOption.NOFOLLOW_LINKS)) return@synchronized
            fun remove(file: File) {
                if (!file.delete() && !Files.notExists(file.toPath(), java.nio.file.LinkOption.NOFOLLOW_LINKS))
                    throw IOException("La région n’a pas pu être retirée.")
            }
            if (Files.isSymbolicLink(dir.toPath())) {
                remove(dir)
                return@synchronized
            }
            val files = dir.listFiles() ?: throw IOException("La région n’a pas pu être retirée.")
            files.forEach(::remove)
            remove(dir)
        }
    }

    fun usedBytes(except: String? = null): Long = synchronized(lock) { usedBytesLocked(except) }

    private fun presenceLocked(slug: String): Presence {
        if (!slug.matches(SLUG)) return Presence.ABSENT
        val dir = File(root, slug)
        if (!dir.exists()) return Presence.ABSENT
        if (Files.isSymbolicLink(dir.toPath()) || !dir.isDirectory) return Presence.CORRUPT
        recover(dir)
        val published = publishedFile(dir)
        val manifest = File(dir, MANIFEST)
        if (!realFile(published) || !realFile(manifest)) {
            val incoming = File(dir, INCOMING)
            val partial = dir.listFiles()?.any { it.name.endsWith(".partial") } == true
            return if (realFile(incoming) || realFile(File(dir, INCOMING_MANIFEST)) || partial) Presence.PARTIAL else Presence.ABSENT
        }
        return if (pair(published, manifest, slug) != null) Presence.READY else Presence.CORRUPT
    }

    private fun readySlugsUnlocked(): List<String> {
        if (!root.isDirectory || Files.isSymbolicLink(root.toPath())) return emptyList()
        return root.listFiles().orEmpty()
            .filter { it.isDirectory && !Files.isSymbolicLink(it.toPath()) }
            .map { it.name }
            .filter { presenceLocked(it) == Presence.READY }
            .sorted()
    }

    private fun openLocked(slug: String): Open? {
        if (presenceLocked(slug) != Presence.READY) return null
        val file = publishedFile(File(root,slug))
        val card = readManifest(File(root, "$slug/$MANIFEST"))
        return Open(card, file, PmTiles.Archive(file))
    }

    private fun publishFileLocked(source: File, card: RegionalAtlas.Card): Open {
        require(card.slug.matches(SLUG)) { "Identifiant d'archive illisible" }
        require(realFile(source)) { "Archive illisible : elle n'est pas publiée." }
        require(source.length() in 1..archiveBytes) {
            "Archive régionale trop volumineuse ($archiveBytes octets maximum). Le plafond IGN reste inchangé."
        }
        require(storageBytesLocked() + externalBytes() + source.length() + 64 * 1024 <= totalBytes) {
            "Stockage cartographique plein. L’ancienne archive est conservée ; retirez une zone avant de réessayer."
        }
        val header = try {
            PmTiles.Archive(source).header()
        } catch (_: Exception) {
            throw IllegalArgumentException("Archive illisible : elle n'est pas publiée.")
        }
        require(header.tileType == PmTiles.TILE_MVT && header.minZoom <= header.maxZoom) {
            "Archive illisible : elle n'est pas publiée."
        }
        prepareRoot()
        val dir = File(root, card.slug)
        if (dir.exists() && (Files.isSymbolicLink(dir.toPath()) || !dir.isDirectory)) {
            throw IllegalArgumentException("Dossier régional illisible")
        }
        require(dir.exists() || root.listFiles().orEmpty().count {it.isDirectory} + externalPackages() < 20) {
            "Vingt zones cartographiques maximum ; retirez une ancienne zone."
        }
        dir.mkdirs()
        val incoming = File(dir, INCOMING)
        val incomingManifest = File(dir, INCOMING_MANIFEST)
        try {
            copyAtomically(source, incoming)
            val stamped = card.copy(bytes = incoming.length(), sha256 = sha256File(incoming))
            writeAtomically(incomingManifest, json.encodeToString(RegionalAtlas.Card.serializer(), stamped).toByteArray())
            require(pair(incoming, incomingManifest, card.slug) != null) { "Archive illisible : elle n'est pas publiée." }
            commit(dir)
        } catch (e: Exception) {
            recover(dir)
            if (e is IllegalArgumentException) throw e
            throw IllegalArgumentException("Publication interrompue : la dernière archive validée reste consultable.")
        }
        return requireNotNull(openLocked(card.slug)) {
            "Publication interrompue : la dernière archive validée reste consultable."
        }
    }

    private fun usedBytesLocked(except: String? = null): Long {
        if (!root.isDirectory || Files.isSymbolicLink(root.toPath())) return 0L
        return root.listFiles().orEmpty().filter { it.isDirectory && it.name != except && !Files.isSymbolicLink(it.toPath()) }.sumOf { dir ->
            val published = publishedFile(dir)
            if (!realFile(published) || !realFile(File(dir, MANIFEST))) 0L else published.length()
        }
    }

    private fun prepareRoot() {
        if (root.exists() && (Files.isSymbolicLink(root.toPath()) || !root.isDirectory)) {
            throw IllegalArgumentException("Dossier régional illisible")
        }
        root.mkdirs()
    }

    /** Dernière paire dont le hash correspond. Un lien symbolique n'est jamais suivi. */
    private fun recover(dir: File) {
        val published = publishedFile(dir)
        val manifest = File(dir, MANIFEST)
        val incoming = File(dir, INCOMING)
        val incomingManifest = File(dir, INCOMING_MANIFEST)
        val previous = File(dir, PREVIOUS)
        val previousManifest = File(dir, PREVIOUS_MANIFEST)
        listOf(published, manifest, incoming, incomingManifest, previous, previousManifest).forEach { file ->
            if (Files.isSymbolicLink(file.toPath())) file.delete()
        }
        val publishedCard = pair(published, manifest)
        val incomingCard = pair(incoming, incomingManifest)
        val publishedFromIncoming = pair(published, incomingManifest)
        val previousCard = pair(previous, previousManifest)
        val previousWithManifest = pair(previous, manifest)
        when {
            publishedFromIncoming != null && publishedCard == null -> {
                relocate(incomingManifest, manifest)
                incoming.delete()
                previous.delete()
                previousManifest.delete()
            }
            incomingCard != null -> {
                if (published.exists()) published.delete()
                if (manifest.exists()) manifest.delete()
                relocate(incoming, File(dir,PUBLISHED))
                relocate(incomingManifest, manifest)
                previous.delete()
                previousManifest.delete()
            }
            publishedCard != null -> {
                incoming.delete()
                incomingManifest.delete()
                previous.delete()
                previousManifest.delete()
                dir.listFiles()?.filter { it.name.endsWith(".partial") }?.forEach { it.delete() }
            }
            previousWithManifest != null && !realFile(published) -> relocate(previous, File(dir,PUBLISHED))
            previousCard != null -> {
                if (published.exists()) published.delete()
                if (manifest.exists()) manifest.delete()
                relocate(previous, File(dir,PUBLISHED))
                relocate(previousManifest, manifest)
                incoming.delete()
                incomingManifest.delete()
            }
        }
    }

    private fun pair(file: File, manifest: File, slug: String? = null): RegionalAtlas.Card? {
        if (!realFile(file) || !realFile(manifest)) return null
        return try {
            val card = readManifest(manifest)
            if (slug != null && card.slug != slug) return null
            if (file.length() != card.bytes || card.sha256.length != 64) return null
            if (sha256File(file) != card.sha256) return null
            val header = PmTiles.Archive(file).header()
            if (header.version != 3 || header.tileType != PmTiles.TILE_MVT) null else card
        } catch (_: Exception) {
            null
        }
    }

    private fun commit(dir: File) {
        val published = publishedFile(dir)
        val manifest = File(dir, MANIFEST)
        val previous = File(dir, PREVIOUS)
        val previousManifest = File(dir, PREVIOUS_MANIFEST)
        val incoming = File(dir, INCOMING)
        val incomingManifest = File(dir, INCOMING_MANIFEST)
        previous.delete()
        previousManifest.delete()
        if (realFile(published)) move(published, previous)
        MoveGate.haltIf(MoveGate.CrashPoint.AFTER_PUBLISHED_ASIDE)
        if (realFile(manifest)) move(manifest, previousManifest)
        MoveGate.haltIf(MoveGate.CrashPoint.AFTER_BOTH_ASIDE)
        move(incoming, File(dir,PUBLISHED))
        MoveGate.haltIf(MoveGate.CrashPoint.AFTER_NEW_FILE)
        move(incomingManifest, manifest)
        previous.delete()
        previousManifest.delete()
    }

    /** Manifest format is unchanged. Render publication may rename the single archive
     * to its verified digest, so a replacement gets a new MapLibre resource identity. */
    private fun publishedFile(dir:File):File {
        val fixed=File(dir,PUBLISHED)
        if(fixed.exists())return fixed
        return try {
            val card=readManifest(File(dir,MANIFEST))
            require(card.sha256.matches(Regex("[a-f0-9]{64}")))
            File(dir,".render-${card.sha256}.pmtiles").takeIf {realFile(it)} ?: fixed
        } catch(_:Exception) {fixed}
    }

    private fun readManifest(file: File): RegionalAtlas.Card {
        require(realFile(file) && file.length() <= 64 * 1024)
        return json.decodeFromString(RegionalAtlas.Card.serializer(), file.readText())
    }

    private fun copyAtomically(source: File, target: File) {
        val temp = File(target.parentFile, target.name + ".partial")
        try {
            source.inputStream().use { input ->
                temp.outputStream().use { stream ->
                    val buf = ByteArray(1024 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        stream.write(buf, 0, n)
                    }
                    stream.fd.sync()
                }
            }
            relocate(temp, target)
        } catch (e: IOException) {
            temp.delete()
            throw e
        }
    }

    private fun writeAtomically(target: File, bytes: ByteArray) {
        val temp = File(target.parentFile, target.name + ".partial")
        try {
            temp.outputStream().use { stream ->
                stream.write(bytes)
                stream.fd.sync()
            }
            relocate(temp, target)
        } catch (e: IOException) {
            temp.delete()
            throw e
        }
    }

    private fun sha256File(file: File): String {
        // Le cache ne vit que le temps de l'appel verrouillé (voir hashed.clear() à l'entrée).
        // mtime, ctime et inode ne prouvent pas les octets : sur un ext4 à horloge grossière
        // (noyau 6.12, timestamps multi-grain), un écrasement de même longueur peut garder
        // la même identité. Un cache entre deux appels déclarerait alors READY une archive
        // dont un octet du milieu a changé.
        val stamp = contentIdentity(file)
        if (stamp != null) hashed[stamp]?.let { return it }
        return sha256(file).also { if (stamp != null) { if (hashed.size >= 64) hashed.clear(); hashed[stamp] = it } }
    }

    private fun contentStamp(file: File): String? {
        val path = file.toPath()
        val changed = runCatching { Files.getAttribute(path, "unix:ctime") }.getOrNull() ?: return null
        val modified = Files.getLastModifiedTime(path)
        val inode = runCatching { Files.readAttributes(path, java.nio.file.attribute.BasicFileAttributes::class.java).fileKey() }.getOrNull()
        return "${path.toAbsolutePath()}:${file.length()}:$modified:$changed:$inode"
    }

    /** Compte uniquement les déplacements du commit, pas la copie d'entrée. */
    private fun move(from: File, to: File) {
        if (MoveGate.remaining != Int.MAX_VALUE) {
            if (MoveGate.remaining <= 0) throw IOException("Déplacement interrompu")
            MoveGate.remaining -= 1
        }
        relocate(from, to)
    }

    private fun relocate(from: File, to: File) {
        if (Files.isSymbolicLink(from.toPath())) throw IOException("Lien refusé")
        if (to.exists()) to.delete()
        try {
            Files.move(from.toPath(), to.toPath(), StandardCopyOption.ATOMIC_MOVE)
        } catch (_: AtomicMoveNotSupportedException) {
            require(from.renameTo(to)) { "Déplacement interrompu" }
        }
    }

    private fun realFile(file: File) = file.isFile && !Files.isSymbolicLink(file.toPath())

    companion object {
        private const val PUBLISHED = "published.pmtiles"
        private const val MANIFEST = "published.json"
        private const val INCOMING = "incoming.pmtiles"
        private const val INCOMING_MANIFEST = "incoming.json"
        private const val PREVIOUS = "previous.pmtiles"
        private const val PREVIOUS_MANIFEST = "previous.json"
        private val SLUG = Regex("[a-z0-9][a-z0-9-]{1,40}")

        fun storageBytes(root:File):Long {
            if(!root.exists())return 0L
            require(!Files.isSymbolicLink(root.toPath()))
            return root.walkTopDown().maxDepth(2).sumOf {file->
                require(!Files.isSymbolicLink(file.toPath()))
                if(file.isFile)file.length() else 0L
            }
        }

        fun sha256(bytes: ByteArray): String =
            MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

        fun sha256(file: File): String {
            val digest = MessageDigest.getInstance("SHA-256")
            file.inputStream().use { input ->
                val buf = ByteArray(1024 * 1024)
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    digest.update(buf, 0, n)
                }
            }
            return digest.digest().joinToString("") { "%02x".format(it) }
        }
    }
}

/** Un test peut couper le N-ième déplacement du commit, ou tuer le processus après un renommage. */
internal object MoveGate {
    var remaining: Int = Int.MAX_VALUE
    enum class CrashPoint { AFTER_PUBLISHED_ASIDE, AFTER_BOTH_ASIDE, AFTER_NEW_FILE }
    var crash: CrashPoint? = null
    fun haltIf(point: CrashPoint) {
        if (crash == point) Runtime.getRuntime().halt(77)
    }
}

/**
 * Budget du nouveau dossier seulement.
 * N'écrit pas dans [com.programmesport.OfflineMapLimits] : 64 Mio par paquet IGN, 256 Mio et 20 dossiers restent.
 * Ces plafonds sont une proposition pour Codex, pas une politique déjà fusionnée au stockage chiffré.
 */
object RegionalMapBudget {
    const val PROPOSED_ARCHIVE_BYTES = 128L * 1024 * 1024
    const val PROPOSED_TOTAL_BYTES = 512L * 1024 * 1024
    const val PROPOSED_MAX_NOTE_FR =
        "Proposition séparée du plafond IGN (64 Mio par paquet, 256 Mio, 20 dossiers). Codex décide si le téléphone partage un seul budget."
}
