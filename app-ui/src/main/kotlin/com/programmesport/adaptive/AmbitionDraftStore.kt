package com.programmesport.adaptive

import android.content.Context
import com.programmesport.Codec
import com.programmesport.AmbitionConfiguration
import com.programmesport.EncryptedOutingPersistence
import java.io.File
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.nio.file.StandardOpenOption
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.SecretKey
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString

/** Editing state only. Restoring this never restores a project, review, prescription or write permission. */
@Serializable
internal data class AmbitionDraft(val phrase: String, val step: String, val understandingConfirmed: Boolean,
    @OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
    @kotlinx.serialization.EncodeDefault(kotlinx.serialization.EncodeDefault.Mode.NEVER)
    val configuration: AmbitionConfiguration? = null,
) {
    init {
        require(phrase.length <= 4_000) { "La phrase du brouillon est trop longue." }
        require(step.matches(Regex("[A-Za-z][A-Za-z0-9_]{0,63}"))) { "Étape du brouillon invalide." }
    }
}

internal interface AmbitionDraftPersistence {
    /** Missing draft returns null; unreadable/authentication failures throw, without restoring any state. */
    fun load(): AmbitionDraft?
    fun save(draft: AmbitionDraft)
    fun clear()
}

/**
 * Private, backup-excluded single snapshot using the existing Outdoor encryption/key and frame format.
 * The staging and published frames keep the SAME identity, hence the same authenticated AAD.
 * Every save publishes one complete snapshot atomically; no append-only history accumulates.
 * Like the existing Outdoor writer, all callers must belong to the application's single process.
 */
internal class EncryptedAmbitionDraftStore(context: Context, private val key: (() -> SecretKey)? = null) : AmbitionDraftPersistence {
    private val root = File(context.noBackupFilesDir, "ambition-draft-v1")
    private val stage get() = File(root, "staging")
    private val monitor = monitors.computeIfAbsent(root.canonicalPath) { Any() }
    private fun encrypted(directory: File) = key?.let { EncryptedOutingPersistence(directory, it) }
        ?: EncryptedOutingPersistence(directory)

    private fun directory() {
        root.mkdirs()
        check(root.isDirectory && !Files.isSymbolicLink(root.toPath())) { "Stockage du brouillon inaccessible." }
        check(!Files.isSymbolicLink(File(root, SNAPSHOT).toPath())) { "Stockage du brouillon inaccessible." }
    }

    override fun load(): AmbitionDraft? = synchronized(monitor) {
        directory()
        if (!File(root, SNAPSHOT).exists()) return@synchronized null
        val lines = encrypted(root).boundedLines(ID, MAX_BYTES, 1)
        check(lines.size == 1) { "Brouillon Atelier illisible." }
        Codec.json.decodeFromString<AmbitionDraft>(lines.single())
    }

    override fun save(draft: AmbitionDraft) = synchronized(monitor) {
        directory()
        cleanStage()
        check(stage.mkdirs() || stage.isDirectory) { "Stockage du brouillon inaccessible." }
        try {
            encrypted(stage).importAbsent(ID, listOf(Codec.json.encodeToString(draft)))
            Files.move(File(stage, SNAPSHOT).toPath(), File(root, SNAPSHOT).toPath(),
                StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            syncRoot()
        } finally { cleanStage() }
    }

    override fun clear() = synchronized(monitor) {
        directory()
        encrypted(root).delete(ID)
        cleanStage()
        syncRoot()
    }

    private fun cleanStage() {
        check(!Files.isSymbolicLink(stage.toPath())) { "Stockage du brouillon inaccessible." }
        if (!stage.exists()) return
        check(stage.isDirectory) { "Stockage du brouillon inaccessible." }
        stage.listFiles().orEmpty().forEach { file ->
            check(!Files.isSymbolicLink(file.toPath()) && file.isFile) { "Stockage du brouillon inaccessible." }
            Files.delete(file.toPath())
        }
        Files.delete(stage.toPath())
    }

    private fun syncRoot() { FileChannel.open(root.toPath(), StandardOpenOption.READ).use { it.force(true) } }

    private companion object {
        const val ID = "draft-v1"
        const val SNAPSHOT = "$ID.outdoor"
        const val MAX_BYTES = 32 * 1024
        val monitors = ConcurrentHashMap<String, Any>()
    }
}
