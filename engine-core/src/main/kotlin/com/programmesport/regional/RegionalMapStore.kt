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
 * Le remplacement interrompu laisse l'archive précédente en place.
 * Les noms de fichiers sont l'identifiant de région, jamais une trace ou une note.
 */
class RegionalMapStore(
    private val root: File,
    private val archiveBytes: Long = RegionalMapBudget.PROPOSED_ARCHIVE_BYTES,
    private val totalBytes: Long = RegionalMapBudget.PROPOSED_TOTAL_BYTES,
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

    fun presence(slug: String): Presence {
        val dir = directory(slug) ?: return Presence.ABSENT
        val published = File(dir, PUBLISHED)
        val manifest = File(dir, MANIFEST)
        val incoming = File(dir, INCOMING)
        if (!published.exists() && !manifest.exists()) {
            return if (incoming.exists() || File(dir, INCOMING_MANIFEST).exists()) Presence.PARTIAL else Presence.ABSENT
        }
        return try {
            val card = readManifest(manifest)
            if (card.slug != slug) return Presence.CORRUPT
            val bytes = published.readBytes()
            if (bytes.size.toLong() != card.bytes || sha256(bytes) != card.sha256) return Presence.CORRUPT
            val header = PmTiles.Archive(published).header()
            if (header.version != 3 || header.tileType != PmTiles.TILE_MVT) return Presence.CORRUPT
            Presence.READY
        } catch (_: Exception) {
            Presence.CORRUPT
        }
    }

    /** Archives prêtes dont la boîte contient le point. Deux archives ne sont jamais reliées. */
    fun readyCovering(point: GeoPoint): List<String> {
        if (!point.valid()) return emptyList()
        val names = root.listFiles()?.filter { it.isDirectory }?.map { it.name }.orEmpty()
        return names.mapNotNull { slug -> open(slug)?.takeIf { it.card.covers(point) }?.card?.slug }
    }

    fun open(slug: String): Open? {
        if (presence(slug) != Presence.READY) return null
        val dir = directory(slug) ?: return null
        val file = File(dir, PUBLISHED)
        val card = readManifest(File(dir, MANIFEST))
        return Open(card, file, PmTiles.Archive(file))
    }

    fun publish(bytes: ByteArray, card: RegionalAtlas.Card): Open {
        require(card.slug.matches(SLUG)) { "Identifiant d'archive illisible" }
        require(bytes.size.toLong() in 1..archiveBytes) {
            "Archive régionale hors du budget proposé ($archiveBytes octets). Le plafond IGN n'est pas modifié."
        }
        val others = usedBytes(except = card.slug)
        require(others + bytes.size <= totalBytes) {
            "Budget régional proposé atteint. L'archive précédente, s'il y en a une, est conservée. Le plafond IGN de 256 Mio n'est pas utilisé ici."
        }
        val header = try {
            val temp = File.createTempFile("regional-", ".pmtiles", root.also { it.mkdirs() })
            try {
                temp.writeBytes(bytes)
                PmTiles.Archive(temp).header()
            } finally {
                temp.delete()
            }
        } catch (_: Exception) {
            throw IllegalArgumentException("Archive illisible : elle n'est pas publiée.")
        }
        require(header.tileType == PmTiles.TILE_MVT && header.minZoom <= header.maxZoom) {
            "Archive illisible : elle n'est pas publiée."
        }
        val dir = File(root, card.slug)
        dir.mkdirs()
        val incoming = File(dir, INCOMING)
        val incomingManifest = File(dir, INCOMING_MANIFEST)
        try {
            writeAtomically(incoming, bytes)
            val stamped = card.copy(bytes = bytes.size.toLong(), sha256 = sha256(bytes))
            writeAtomically(incomingManifest, json.encodeToString(RegionalAtlas.Card.serializer(), stamped).toByteArray())
            val reread = incoming.readBytes()
            require(sha256(reread) == stamped.sha256 && reread.size == bytes.size)
            PmTiles.Archive(incoming).header()
            commit(dir)
        } catch (e: Exception) {
            incoming.delete()
            incomingManifest.delete()
            if (e is IllegalArgumentException) throw e
            throw IllegalArgumentException("Publication interrompue : l'archive précédente reste la seule qui puisse être prête.")
        }
        return requireNotNull(open(card.slug)) { "Publication interrompue : l'archive précédente reste la seule qui puisse être prête." }
    }

    fun delete(slug: String) {
        val dir = directory(slug) ?: return
        dir.listFiles()?.forEach { it.delete() }
        dir.delete()
    }

    fun usedBytes(except: String? = null): Long {
        val dirs = root.listFiles()?.filter { it.isDirectory && it.name != except }.orEmpty()
        return dirs.sumOf { dir ->
            val manifest = File(dir, MANIFEST)
            val published = File(dir, PUBLISHED)
            if (!manifest.exists() || !published.exists()) 0L else published.length()
        }
    }

    private fun commit(dir: File) {
        val published = File(dir, PUBLISHED)
        val manifest = File(dir, MANIFEST)
        val previous = File(dir, PREVIOUS)
        val previousManifest = File(dir, PREVIOUS_MANIFEST)
        val incoming = File(dir, INCOMING)
        val incomingManifest = File(dir, INCOMING_MANIFEST)
        previous.delete()
        previousManifest.delete()
        try {
            if (published.exists()) move(published, previous)
            if (manifest.exists()) move(manifest, previousManifest)
            move(incoming, published)
            move(incomingManifest, manifest)
            previous.delete()
            previousManifest.delete()
        } catch (e: Exception) {
            restorePrevious(published, manifest, previous, previousManifest)
            throw e
        }
    }

    /** Remet l'ancienne paire, ou retire une publication neuve restée à moitié. */
    private fun restorePrevious(published: File, manifest: File, previous: File, previousManifest: File) {
        if (!previous.exists() && !previousManifest.exists()) {
            if (published.exists() != manifest.exists()) {
                published.delete()
                manifest.delete()
            }
            return
        }
        if (previous.exists()) {
            if (published.exists()) published.delete()
            runCatching { relocate(previous, published) }
        }
        if (previousManifest.exists()) {
            if (manifest.exists()) manifest.delete()
            runCatching { relocate(previousManifest, manifest) }
        }
    }

    private fun directory(slug: String): File? {
        if (!slug.matches(SLUG)) return null
        val dir = File(root, slug)
        if (dir.exists() && !dir.isDirectory) return null
        return dir.takeIf { it.exists() }
    }

    private fun readManifest(file: File): RegionalAtlas.Card {
        require(file.isFile && file.length() <= 64 * 1024)
        return json.decodeFromString(RegionalAtlas.Card.serializer(), file.readText())
    }

    private fun writeAtomically(target: File, bytes: ByteArray) {
        val temp = File(target.parentFile, target.name + ".partial")
        try {
            temp.outputStream().use { stream ->
                stream.write(bytes)
                stream.fd.sync()
            }
            move(temp, target)
        } catch (e: IOException) {
            temp.delete()
            throw e
        }
    }

    private fun move(from: File, to: File) {
        if (MoveGate.remaining != Int.MAX_VALUE) {
            if (MoveGate.remaining <= 0) throw IOException("Déplacement interrompu")
            MoveGate.remaining -= 1
        }
        relocate(from, to)
    }

    private fun relocate(from: File, to: File) {
        if (to.exists()) to.delete()
        try {
            Files.move(from.toPath(), to.toPath(), StandardCopyOption.ATOMIC_MOVE)
        } catch (_: AtomicMoveNotSupportedException) {
            require(from.renameTo(to)) { "Déplacement interrompu" }
        }
    }

    companion object {
        private const val PUBLISHED = "published.pmtiles"
        private const val MANIFEST = "published.json"
        private const val INCOMING = "incoming.pmtiles"
        private const val INCOMING_MANIFEST = "incoming.json"
        private const val PREVIOUS = "previous.pmtiles"
        private const val PREVIOUS_MANIFEST = "previous.json"
        private val SLUG = Regex("[a-z0-9][a-z0-9-]{1,40}")

        fun sha256(bytes: ByteArray): String =
            MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
    }
}

/** Un test peut faire échouer le N-ième déplacement. La restauration n'utilise pas cette porte. */
internal object MoveGate {
    var remaining: Int = Int.MAX_VALUE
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
