package com.programmesport

import android.content.Context
import android.system.Os
import android.system.OsConstants
import java.io.Closeable
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/** Opaque private archive identity; no journal payload or key is retained in the receipt. */
data class AutomaticJournalBackup(val id: String, val at: Long, val entryCount: Int)

data class JournalRestoreReceipt(
    val automaticBackup: AutomaticJournalBackup,
    val restoredEntryCount: Int,
    val temporaryCleanupIncomplete: Boolean = false,
)

/** The outer boundary does not change dispatcher, so the committed result is delivered.
 * All cancellation checks supplied to validation/writes still inspect the original caller. */
internal suspend fun <T> committingJournalRestore(block: suspend (() -> Unit) -> T): T {
    val caller = currentCoroutineContext()
    return withContext(NonCancellable) { block { caller.ensureActive() } }
}

/** Before commit, preserve the actual failure; after commit, report a cleanup-only problem. */
internal suspend fun finalizingJournalRestore(
    staging: Closeable?, block: suspend () -> JournalRestoreReceipt,
): JournalRestoreReceipt {
    val committed = try { block() }
    catch (failure: Throwable) {
        try { staging?.close() } catch (close: Throwable) { failure.addSuppressed(close) }
        throw failure
    }
    return try { staging?.close(); committed }
    catch (_: Exception) { committed.copy(temporaryCleanupIncomplete = true) }
}

/** The preview owns only private staging; an explicit erasure closes it before returning. */
internal class PreparedAutomaticJournalEntries(
    val owner: String, val archiveId: String, val fingerprint: ByteArray,
    private val delegate: List<Entry>, private val release: (PreparedAutomaticJournalEntries) -> Unit,
) : AbstractList<Entry>(), Closeable {
    @Volatile var closed = false
        private set
    override val size get() = delegate.size
    @Synchronized override fun get(index: Int): Entry { check(!closed); return delegate[index] }
    override fun close() {
        var started = false
        try {
            synchronized(this) {
                if (!closed) {
                    started = true
                    closed = true
                    try { (delegate as? Closeable)?.close() }
                    finally { fingerprint.fill(0) }
                }
            }
        } finally {
            // Even a failed delegate close must release the registration. Never acquire
            // the owner's gate while retaining the per-preview monitor.
            if (started) release(this)
        }
    }
}

/** CW068: immutable private encrypted snapshots, protected by the existing database root.
 * No alias or key envelope is created, replaced or repaired by any recovery operation. */
internal class JournalRestoreBackups(private val context: Context) {
    companion object {
        private val gate = Any()
        // Identity is essential: AbstractList.hashCode would decode every private payload,
        // and would cease to be readable after close. Callers explicitly close their preview.
        private val previews = java.util.IdentityHashMap<PreparedAutomaticJournalEntries, String>()
        const val KEPT = 10
    }
    private val parent get() = context.noBackupFilesDir.canonicalFile
    private val root get() = File(parent, "journal-restore-backups-v1")

    private fun directory(create: Boolean): File? {
        val folder = root
        if (!folder.exists()) {
            if (!create) return null
            check(folder.mkdirs()) { "AUTOMATIC_BACKUP_DIRECTORY_UNAVAILABLE" }
        }
        check(folder.isDirectory && !Files.isSymbolicLink(folder.toPath()) && folder.canonicalFile.parentFile == parent) {
            "AUTOMATIC_BACKUP_DIRECTORY_UNAVAILABLE"
        }
        // Also retry this barrier if an earlier attempt created the folder but failed its sync.
        if (create) sync(parent)
        return folder
    }

    private fun file(id: String): File {
        require(id.matches(Regex("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}"))) {
            "AUTOMATIC_BACKUP_ID_INVALID"
        }
        val folder = requireNotNull(directory(false)) { "AUTOMATIC_BACKUP_NOT_FOUND" }
        return File(folder, "$id.psbackup").also {
            require(it.isFile && !Files.isSymbolicLink(it.toPath()) && it.canonicalFile.parentFile == folder.canonicalFile) {
                "AUTOMATIC_BACKUP_NOT_FOUND"
            }
        }
    }

    /** Derive a purpose-separated ephemeral password; the wrapping alias stays in Keystore. */
    private inline fun <T> withPassword(block: (CharArray) -> T): T {
        val material = DatabaseKeyStore(context).load(databaseExists = true)
        val derived = try {
            MessageDigest.getInstance("SHA-256").apply {
                update("ProgrammeSport/journal-restore-backup/1".toByteArray(Charsets.US_ASCII))
                update(0.toByte())
                update(material)
            }.digest()
        } finally { material.fill(0) }
        val password = try {
            CharArray(derived.size * 2) { i ->
                "0123456789abcdef"[if (i % 2 == 0) (derived[i / 2].toInt() ushr 4) and 15 else derived[i / 2].toInt() and 15]
            }
        } finally { derived.fill(0) }
        try { return block(password) } finally { password.fill('\u0000') }
    }

    private fun readFile(file: File, staging: File, password: CharArray, checkActive: () -> Unit): Backup {
        val plain = file.inputStream().use { EncryptedBackup.decryptToFile(it, password, staging, checkActive) }
        var prepared: Backup? = null
        var failure: Throwable? = null
        try {
            val backup = plain.inputStream().use { StreamingBackup.inspect(it, staging, checkActive) }
            prepared = backup
            checkActive()
            require(SportJournalValidation.referenceIssues(backup.entries).isEmpty()) { "AUTOMATIC_BACKUP_REFERENCE_INVALID" }
            return backup
        } catch (error: Throwable) {
            failure = error
            try { (prepared?.entries as? Closeable)?.close() }
            catch (close: Throwable) { error.addSuppressed(close) }
            throw error
        } finally {
            if (plain.exists() && !plain.delete()) {
                val cleanup = IllegalStateException("AUTOMATIC_BACKUP_TEMP_CLEANUP_FAILED")
                val original = failure
                if (original != null) original.addSuppressed(cleanup)
                else {
                    // The return value has not been handed off yet. Do not strand its
                    // private staging, or admit a restore with an undeleted plaintext copy.
                    try { (prepared?.entries as? Closeable)?.close() }
                    catch (close: Throwable) { cleanup.addSuppressed(close) }
                    throw cleanup
                }
            }
        }
    }

    fun write(before: Backup, staging: File, checkActive: () -> Unit): AutomaticJournalBackup = synchronized(gate) {
        try {
            val folder = requireNotNull(directory(true))
            withPassword { password ->
                checkActive()
                val length = StreamingBackup.serializedSize(before, checkActive)
                val candidate = EncryptedBackup.encryptToFile(length, password, folder,
                    { StreamingBackup.write(before, it, checkActive) }, checkActive)
                try {
                    // Authenticate and compare the actual file before any journal mutation.
                    val checked = readFile(candidate, staging, password, checkActive)
                    try {
                        check(checked.schema == before.schema && checked.at == before.at && checked.entries.size == before.entries.size) {
                            "AUTOMATIC_BACKUP_VERIFICATION_FAILED"
                        }
                        for (i in before.entries.indices) {
                            checkActive()
                            check(checked.entries[i] == before.entries[i]) { "AUTOMATIC_BACKUP_VERIFICATION_FAILED" }
                        }
                    } finally { (checked.entries as? Closeable)?.close() }
                    checkActive()
                    val id = UUID.randomUUID().toString()
                    val published = File(folder, "$id.psbackup")
                    check(!published.exists())
                    Files.move(candidate.toPath(), published.toPath(), StandardCopyOption.ATOMIC_MOVE)
                    sync(folder)
                    rotate(folder, published)
                    checkActive()
                    AutomaticJournalBackup(id, before.at, before.entries.size)
                } finally { candidate.delete() }
            }
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (error: Exception) {
            throw IllegalStateException("La sauvegarde automatique protégée n’a pas pu être créée. Le journal n’a pas été remplacé.", error)
        }
    }

    fun read(id: String, staging: File, checkActive: () -> Unit): Backup = synchronized(gate) {
        withPassword { password ->
            val source = file(id)
            val checked = readFile(source, staging, password, checkActive)
            try {
                val identity = root.canonicalPath
                val entries = PreparedAutomaticJournalEntries(identity, id, digest(source), checked.entries) {
                    synchronized(gate) { previews.remove(it) }
                }
                previews[entries] = identity
                checked.copy(entries = entries)
            } catch (error: Throwable) { (checked.entries as? Closeable)?.close(); throw error }
        }
    }

    fun validatePrepared(entries: PreparedAutomaticJournalEntries) = synchronized(gate) {
        require(!entries.closed && entries.owner == root.canonicalPath &&
            MessageDigest.isEqual(entries.fingerprint, digest(file(entries.archiveId)))) {
            "AUTOMATIC_BACKUP_PREVIEW_INVALIDATED"
        }
    }

    private val inventoryCache = HashMap<Triple<String, Long, Long>, AutomaticJournalBackup>()

    fun inventory(staging: File, checkActive: () -> Unit): List<AutomaticJournalBackup> = synchronized(gate) {
        val folder = directory(false) ?: return@synchronized emptyList()
        val files = requireNotNull(folder.listFiles()).filter { it.name.endsWith(".psbackup") }
        if (files.isEmpty()) return@synchronized emptyList()
        withPassword { password ->
            files.map { candidate ->
                checkActive()
                val id = candidate.name.removeSuffix(".psbackup")
                // V1.1 lot 9 : un fichier inchangé (même taille, même date, même empreinte de nom) n'est pas redéchiffré
                // à chaque affichage de la liste ; toute modification force une nouvelle lecture vérifiée.
                val stamp = Triple(id, candidate.length(), candidate.lastModified())
                inventoryCache[stamp] ?: run {
                    val checked = readFile(file(id), staging, password, checkActive)
                    try { AutomaticJournalBackup(id, checked.at, checked.entries.size) }
                    finally { (checked.entries as? Closeable)?.close() }
                }.also { inventoryCache[stamp] = it }
            }.sortedWith(compareByDescending<AutomaticJournalBackup> { it.at }.thenBy { it.id })
        }
    }

    /**
     * V1.1 (décision du 14/11) : on garde les [KEPT] filets de sécurité les plus récents. Jamais celui qui vient
     * d'être publié, jamais un fichier ouvert en aperçu de restauration ; un échec de suppression laisse le fichier.
     */
    private fun rotate(folder: File, published: File) {
        val open = previews.keys.filter { !it.closed }.map { it.archiveId }.toSet()
        val files = folder.listFiles().orEmpty().filter { it.isFile && it.name.endsWith(".psbackup") &&
            !Files.isSymbolicLink(it.toPath()) && it.canonicalFile.parentFile == folder.canonicalFile }
            .sortedByDescending { it.lastModified() }
        files.drop(KEPT).filter { it != published && it.name.removeSuffix(".psbackup") !in open }.forEach { old ->
            if (runCatching { old.delete() }.getOrDefault(false)) inventoryCache.keys.removeAll { it.first == old.name.removeSuffix(".psbackup") }
        }
        runCatching { sync(folder) }
    }

    /** Explicit erasure invalidates every local return path, even when a key is unavailable. */
    fun purge() = synchronized(gate) {
        previews.keys.filter { previews[it] == root.canonicalPath }.toList().forEach { it.close() }
        val folder = directory(false) ?: return@synchronized
        requireNotNull(folder.listFiles()).forEach { file ->
            check(file.isFile && !Files.isSymbolicLink(file.toPath()) && file.canonicalFile.parentFile == folder.canonicalFile) {
                "AUTOMATIC_BACKUP_PURGE_UNAVAILABLE"
            }
            check(file.delete()) { "AUTOMATIC_BACKUP_PURGE_FAILED" }
        }
        sync(folder)
    }

    private fun digest(file: File): ByteArray {
        val hash = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val bytes = ByteArray(8192)
            while (true) { val size = input.read(bytes); if (size < 0) break; hash.update(bytes, 0, size) }
        }
        return hash.digest()
    }

    private fun sync(directory: File) {
        val fd = Os.open(directory.absolutePath, OsConstants.O_RDONLY, 0)
        try { Os.fsync(fd) } finally { Os.close(fd) }
    }
}
