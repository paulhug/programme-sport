package com.programmesport.experience.outdoor

import com.programmesport.EncryptedBackup
import com.programmesport.outing.OutingPersistence
import java.util.Base64
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Persistance de l'univers Outdoor dans le journal chiffré déjà utilisé par les roadbooks,
 * dans un dossier distinct des traces GPS. Aucune nouvelle clé.
 * Une restauration ajoute les documents absents et n'écrase pas un contenu différent.
 */
class OutdoorUniverseStore(private val persistence: OutingPersistence) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    @Serializable
    private data class PortableUniverse(val type: String = TYPE, val version: Int = 1, val documents: List<PortableDoc> = emptyList())

    @Serializable
    private data class PortableDoc(val id: String, val lines: List<String>)

    data class Index(val expeditions: List<Expedition>, val adventures: List<Adventure>, val unreadable: Int)

    data class RestoreReport(val added: Int, val unchanged: Int, val conflicts: List<String>)

    @Synchronized fun index(): Index {
        AtomicOutdoorDocuments.recover(persistence)
        var unreadable = 0
        val expeditions = ArrayList<Expedition>()
        val adventures = ArrayList<Adventure>()
        persistence.ids().forEach { id ->
            when {
                id.startsWith(EXP) -> read(id, "expedition")?.let { runCatching { json.decodeFromString(Expedition.serializer(), it) }.getOrNull() }?.let { expeditions += it } ?: run { unreadable++ }
                id.startsWith(ADV) -> read(id, "adventure")?.let { runCatching { json.decodeFromString(Adventure.serializer(), it) }.getOrNull() }?.let { adventures += it } ?: run { unreadable++ }
            }
        }
        return Index(
            expeditions.sortedByDescending { it.updatedAt },
            adventures.sortedByDescending { it.atMillis ?: 0L },
            unreadable,
        )
    }

    @Synchronized fun saveExpedition(expedition: Expedition) = write(EXP + expedition.id, "expedition", json.encodeToString(Expedition.serializer(), expedition))

    @Synchronized fun saveAdventure(adventure: Adventure) = write(ADV + adventure.id, "adventure", json.encodeToString(Adventure.serializer(), adventure))

    @Synchronized fun deleteExpedition(id: String): Boolean = delete(EXP + id)

    @Synchronized fun deleteAdventure(id: String): Boolean = delete(ADV + id)

    @Synchronized fun undoExpedition(id: String): Expedition? = undo(EXP + id)?.let { json.decodeFromString(Expedition.serializer(), it) }

    @Synchronized fun undoAdventure(id: String): Adventure? = undo(ADV + id)?.let { json.decodeFromString(Adventure.serializer(), it) }

    @Synchronized fun savePhoto(id: String, bytes: ByteArray) {
        require(id.matches(ID)) { "Identifiant de photo invalide." }
        require(bytes.isNotEmpty() && bytes.size <= MAX_PHOTO) { "Photo vide ou trop volumineuse pour le carnet." }
        write(PHOTO + id, "photo", Base64.getEncoder().encodeToString(bytes))
    }

    @Synchronized fun photo(id: String): ByteArray? = read(PHOTO + id, "photo")?.let { runCatching { Base64.getDecoder().decode(it) }.getOrNull() }

    @Synchronized fun deletePhoto(id: String): Boolean = delete(PHOTO + id)

    @Synchronized fun exportEncrypted(password: CharArray): ByteArray {
        AtomicOutdoorDocuments.recover(persistence)
        val documents = persistence.ids().filter { it.startsWith("xu-") && !it.startsWith(UNDO) && !it.startsWith("xu-s-") }.map { id ->
            PortableDoc(id, persistence.lines(id))
        }
        val plain = json.encodeToString(PortableUniverse.serializer(), PortableUniverse(documents = documents)).toByteArray(Charsets.UTF_8)
        try {
            if (plain.size > com.programmesport.InputLimits.BACKUP_BYTES) {
                error("La copie ferait ${plain.size} octets, au-delà de 50 Mio. Rien n'a été écrit. Retirez des photos avant une nouvelle copie.")
            }
            return EncryptedBackup.encrypt(plain, password)
        } finally {
            plain.fill(0)
        }
    }

    /**
     * Restauration additive. Un document déjà présent avec le même contenu est ignoré.
     * Un contenu différent est un conflit : l'existant est conservé.
     */
    @Synchronized fun restoreEncrypted(bytes: ByteArray, password: CharArray): RestoreReport {
        AtomicOutdoorDocuments.recover(persistence)
        val plain = EncryptedBackup.decrypt(bytes, password)
        try {
            val text = String(plain, Charsets.UTF_8)
            val archive = json.decodeFromString(PortableUniverse.serializer(), text)
            if (archive.type != TYPE || archive.version != 1) error("Sauvegarde d'univers Outdoor non reconnue. Rien n'a été écrit.")
            var added = 0
            var unchanged = 0
            val conflicts = ArrayList<String>()
            archive.documents.forEach { doc ->
                if (!(doc.id.startsWith(EXP) || doc.id.startsWith(ADV) || doc.id.startsWith(PHOTO)) || doc.id.startsWith(UNDO) || !doc.id.matches(FILE)) {
                    conflicts += doc.id
                    return@forEach
                }
                if (doc.lines.any { it.length > 60_000 }) {
                    conflicts += doc.id
                    return@forEach
                }
                val existing = if (doc.id in persistence.ids()) persistence.lines(doc.id) else null
                when {
                    existing == null -> {
                        persistence.importAbsent(doc.id, doc.lines)
                        added++
                    }
                    existing == doc.lines -> unchanged++
                    else -> conflicts += doc.id
                }
            }
            return RestoreReport(added, unchanged, conflicts)
        } finally {
            plain.fill(0)
        }
    }

    private fun write(id: String, kind: String, payload: String) {
        require(id.matches(FILE)) { "Identifiant de document invalide." }
        val chunks = payload.chunked(20_000)
        val lines = listOf("1|$kind|${chunks.size}") + chunks
        replace(id, lines)
    }

    private fun read(id: String, kind: String): String? = runCatching {
        val lines = persistence.lines(id)
        if (lines.isEmpty()) return null
        val header = lines.first().split('|')
        if (header.size != 3 || header[0] != "1" || header[1] != kind) return null
        val count = header[2].toInt()
        if (count != lines.size - 1 || count < 1) return null
        lines.drop(1).joinToString("")
    }.getOrNull()

    private fun replace(id: String, lines: List<String>) {
        AtomicOutdoorDocuments.publish(persistence, id, lines, keepPreviousAsUndo = true)
    }

    private fun delete(id: String): Boolean {
        AtomicOutdoorDocuments.recover(persistence)
        persistence.delete(UNDO + id)
        return persistence.delete(id)
    }

    private fun undo(id: String): String? {
        AtomicOutdoorDocuments.recover(persistence)
        val undo = UNDO + id
        val previous = readRaw(undo) ?: return null
        AtomicOutdoorDocuments.publish(persistence, id, previous, keepPreviousAsUndo = false)
        persistence.delete(undo)
        return read(id, kindOf(id))
    }

    private fun readRaw(id: String): List<String>? = if (id in persistence.ids()) persistence.lines(id) else null

    private fun kindOf(id: String) = when {
        id.startsWith(EXP) -> "expedition"
        id.startsWith(ADV) -> "adventure"
        else -> "photo"
    }

    companion object {
        const val TYPE = "programme-sport/outdoor-universe"
        const val MAX_PHOTO = 1_200_000
        private const val EXP = "xu-e-"
        private const val ADV = "xu-a-"
        private const val PHOTO = "xu-p-"
        private const val UNDO = "xu-z-"
        private val ID = Regex("[A-Za-z0-9]{8,32}")
        private val FILE = Regex("[A-Za-z0-9-]{1,100}")
    }
}
