package com.programmesport.experience.outdoor

import com.programmesport.EncryptedBackup
import com.programmesport.outing.OutingPersistence
import java.util.Base64
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.encodeToStream

/**
 * Persistance de l'univers Outdoor dans le journal chiffré déjà utilisé par les roadbooks,
 * dans un dossier distinct des traces GPS. Aucune nouvelle clé.
 * Une restauration ajoute les documents absents et n'écrase pas un contenu différent.
 */
class OutdoorUniverseStore @JvmOverloads constructor(private val persistence: OutingPersistence,
    private val cameraReader: OutingPersistence = persistence) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    @Serializable
    private data class PortableUniverse(val type: String = TYPE, val version: Int = 1, val documents: List<PortableDoc> = emptyList())

    @Serializable
    private data class PortableDoc(val id: String, val lines: List<String>)

    data class Index(val expeditions: List<Expedition>, val adventures: List<Adventure>, val unreadable: Int)

    data class RestoreReport(val added: Int, val unchanged: Int, val conflicts: List<String>)

    @Serializable private data class CameraDocument(val context:String,val latitude:Double,val longitude:Double,
        val zoom:Double,val bearing:Double,val tilt:Double,val privateViewport:Boolean)
    private val cameraOwners=HashMap<String,OutdoorCameraAccess>()
    private fun cameraId(context:String):String {
        require(context.isNotBlank() && context.length<=200 && context.none {it.isISOControl()}) { "Contexte caméra Outdoor invalide." }
        return "oc-camera-"+com.programmesport.AssistantGateway.digest(context.toByteArray(Charsets.UTF_8))
    }
    /** Call off Main. Coordinates stay in the existing authenticated Outdoor store, excluded from portable copies. */
    @Synchronized fun openCamera(context:String):OutdoorCameraAccess {
        // Preserve explicit opening's existing recovery contract; host preparation uses prepareCamera.
        val id=cameraId(context)
        cameraOwners.remove(id)
        AtomicOutdoorDocuments.recover(persistence)
        return prepareCamera(context)
    }
    @Synchronized fun prepareCamera(context:String):OutdoorCameraAccess {
        val id=cameraId(context)
        cameraOwners.remove(id) // A failed new read must also retire callbacks from its previous owner.
        // Read-only opening: preserve recovery precedence without publishing or deleting any stage.
        // In particular host read-ahead must never recover unrelated journal documents.
        val ids=cameraReader.ids()
        val source=when {id in ids -> id; AtomicOutdoorDocuments.stageId(id) in ids -> AtomicOutdoorDocuments.stageId(id); else -> null}
        val snapshot=if(source==null) null else {
            val lines=cameraReader.boundedLines(source,65536,2)
            check(lines.size==2 && lines.first()=="1|camera|1") { "La dernière vue Outdoor ne peut pas être relue." }
            val document=runCatching {json.decodeFromString(CameraDocument.serializer(),lines[1])}.getOrNull()
                ?: error("La dernière vue Outdoor ne peut pas être relue.")
            check(document.context==context) { "Le contexte caméra Outdoor ne correspond pas." }
            val pose=OutdoorCameraPose(com.programmesport.GeoPoint(document.latitude,document.longitude),document.zoom,document.bearing,document.tilt)
            check(pose.valid()) { "La dernière vue Outdoor est invalide." }
            OutdoorCameraSnapshot(pose,document.privateViewport)
        }
        return OutdoorCameraAccess(this,id,context,snapshot).also {cameraOwners[id]=it}
    }
    /** A prepared access is unusable after another owner opens this context or local data is purged. */
    @Synchronized fun isCurrentCamera(access:OutdoorCameraAccess):Boolean =
        access.store===this && cameraOwners[access.documentId]===access

    /** Reserve on the callback's owner thread before dispatching IO so late writes cannot rewind the camera. */
    @Synchronized fun saveCamera(access:OutdoorCameraAccess,snapshot:OutdoorCameraSnapshot,
        sequence:Long=access.reserveWrite()):Boolean {
        if(access.store!==this || cameraOwners[access.documentId]!==access || !access.current(sequence)) return false
        require(snapshot.pose.valid()) { "Caméra Outdoor invalide." }
        val p=snapshot.pose
        val document=CameraDocument(access.context,p.center.lat,p.center.lon,p.zoom,p.bearing,p.tilt,snapshot.privateViewport)
        val payload=json.encodeToString(CameraDocument.serializer(),document)
        AtomicOutdoorDocuments.publish(persistence,access.documentId,listOf("1|camera|1",payload),keepPreviousAsUndo=false)
        return true
    }

    /** Remove only this context, including an interrupted publication, and retire queued callbacks. */
    @Synchronized fun forgetCamera(access:OutdoorCameraAccess):Boolean {
        if(access.store!==this || cameraOwners[access.documentId]!==access) return false
        cameraOwners.remove(access.documentId)
        val ids=setOf(access.documentId,AtomicOutdoorDocuments.stageId(access.documentId))
        ids.forEach {id -> if(id in persistence.ids())check(persistence.delete(id)) { "Effacement caméra Outdoor non confirmé." }}
        check(persistence.ids().none {it in ids}) { "La caméra Outdoor n’a pas été effacée." }
        return true
    }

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

    /** Global erasure also removes undo documents and interrupted publications: neither may revive a carnet. */
    @Synchronized fun purgeLocalData() {
        cameraOwners.clear() // Invalidate callbacks before erasure, including when erasure is refused part way.
        persistence.ids().forEach { id -> check(persistence.delete(id)) { "Outdoor universe erasure not acknowledged." } }
        check(persistence.ids().isEmpty()) { "Outdoor universe documents remain after erasure." }
    }

    @OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
    @Synchronized fun exportEncrypted(password: CharArray): ByteArray {
        AtomicOutdoorDocuments.recover(persistence)
        val documents = persistence.ids().filter { it.startsWith("xu-") && !it.startsWith(UNDO) && !it.startsWith("xu-s-") }
        val output = object : java.io.ByteArrayOutputStream() {
            private fun room(length: Int) {
                check(length >= 0 && size() <= com.programmesport.InputLimits.BACKUP_BYTES - length) {
                    "La copie dépasserait 50 Mio. Rien n'a été écrit. Retire des photos avant une nouvelle copie."
                }
            }
            override fun write(value: Int) { room(1); super.write(value) }
            override fun write(bytes: ByteArray, offset: Int, length: Int) { room(length); super.write(bytes, offset, length) }
            fun wipe() { buf.fill(0); reset() }
        }
        try {
            // Bound the actual UTF-8 JSON, including escaping, before a giant String or
            // ciphertext is allocated. Existing portable format and password policy stay intact.
            // Same version-1 JSON envelope, one document at a time. A photo-heavy carnet must
            // reach the existing byte limit without first decrypting every photo into memory.
            output.write("{\"type\":\"$TYPE\",\"version\":1,\"documents\":[".toByteArray(Charsets.UTF_8))
            documents.forEachIndexed { index, id ->
                if (index != 0) output.write(','.code)
                json.encodeToStream(PortableDoc.serializer(), PortableDoc(id, persistence.lines(id)), output)
            }
            output.write("]}".toByteArray(Charsets.UTF_8))
            val plain = output.toByteArray()
            try { return EncryptedBackup.encrypt(plain, password) } finally { plain.fill(0) }
        } finally {
            output.wipe()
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
            val text = plain.decodeToString(throwOnInvalidSequence = true)
            val archive = json.decodeFromString(PortableUniverse.serializer(), text)
            if (archive.type != TYPE || archive.version != 1) error("Sauvegarde d'univers Outdoor non reconnue. Rien n'a été écrit.")
            require(archive.documents.map { it.id }.distinct().size == archive.documents.size) {
                "La sauvegarde répète une identité de document. Aucune restauration commencée."
            }
            var added = 0
            var unchanged = 0
            val conflicts = ArrayList<String>()
            val existingIds=persistence.ids().toMutableSet()
            archive.documents.forEach { doc ->
                if (!(doc.id.startsWith(EXP) || doc.id.startsWith(ADV) || doc.id.startsWith(PHOTO)) || doc.id.startsWith(UNDO) || !doc.id.matches(FILE)) {
                    conflicts += doc.id
                    return@forEach
                }
                if (doc.lines.any { it.length > 60_000 }) {
                    conflicts += doc.id
                    return@forEach
                }
                // A successful copy must reopen as that exact document, rather than create
                // an empty file or a payload with another identity and announce it as restored.
                if (!readablePortableDocument(doc)) {
                    conflicts += doc.id
                    return@forEach
                }
                val existing = if (doc.id in existingIds) persistence.lines(doc.id) else null
                when {
                    existing == null -> {
                        persistence.importAbsent(doc.id, doc.lines)
                        existingIds += doc.id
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

    private fun readablePortableDocument(doc: PortableDoc): Boolean {
        return try {
            val kind=kindOf(doc.id)
            val header=doc.lines.firstOrNull()?.split('|') ?: return false
            if (header.size != 3 || header[0] != "1" || header[1] != kind ||
                header[2].toIntOrNull() != doc.lines.size - 1 || doc.lines.size < 2) return false
            val payload=doc.lines.drop(1).joinToString("")
            when (kind) {
                "expedition" -> json.decodeFromString(Expedition.serializer(),payload).id == doc.id.removePrefix(EXP)
                "adventure" -> json.decodeFromString(Adventure.serializer(),payload).id == doc.id.removePrefix(ADV)
                else -> Base64.getDecoder().decode(payload).let { bytes ->
                    try { bytes.isNotEmpty() && bytes.size <= MAX_PHOTO } finally { bytes.fill(0) }
                }
            }
        } catch (_: Exception) { false }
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
