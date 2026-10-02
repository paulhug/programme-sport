package com.programmesport.healtharchive

import java.io.File
import java.io.RandomAccessFile
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.StandardCopyOption
import java.nio.file.StandardOpenOption
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Encrypted pending pages, not the final indexed multi-year database. No plaintext fallback.
 * The caller MUST use an app-private noBackupFilesDir child and an Android Keystore key.
 * A persisted page contains records AND the cursor; failure cannot commit only the cursor.
 */
class EncryptedArchiveJournal(private val directory: File, private val archiveId: String,
    private val key: () -> SecretKey) : PendingArchive {
    init {
        require(archiveId.matches(Regex("[A-Za-z0-9_-]{1,100}")))
        require(!Files.isSymbolicLink(directory.toPath()))
        Files.createDirectories(directory.toPath())
    }
    private data class Head(val count: Long, val digest: String, val cursors: Map<String, ArchiveCursor>)
    private fun aad(index: Long, previous: String) = "ProgrammeSport.health.archive.v1|$archiveId|$index|$previous".toByteArray()
    private fun seal(plain: ByteArray, aad: ByteArray): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key()); cipher.updateAAD(aad)
        check(cipher.iv.size == 12)
        return cipher.iv + cipher.doFinal(plain)
    }
    private fun open(bytes: ByteArray, aad: ByteArray): ByteArray {
        require(bytes.size in 28..ArchiveLimits.MAX_PAGE_BYTES + 28)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, bytes.copyOfRange(0,12)))
        cipher.updateAAD(aad)
        return cipher.doFinal(bytes,12,bytes.size-12)
    }
    private fun scan(consume: (ArchiveBatch) -> Unit = {}): Head {
        val cursors = mutableMapOf<String, ArchiveCursor>()
        var count = 0L; var previous = "GENESIS"
        val files = directory.listFiles() ?: error("HEALTH_ARCHIVE_UNAVAILABLE")
        require(files.size <= 100_000) { "HEALTH_ARCHIVE_COMPACTION_REQUIRED" }
        files.filter { it.name.endsWith(".hpage") }.sortedBy { it.name }.forEach { file ->
            require(file.name == "%012d.hpage".format(count)) { "HEALTH_ARCHIVE_GAP" }
            require(Files.isRegularFile(file.toPath(), LinkOption.NOFOLLOW_LINKS))
            require(file.length() in 28..(ArchiveLimits.MAX_PAGE_BYTES + 28).toLong())
            val bytes = file.inputStream().use { input ->
                val b = input.readNBytes(ArchiveLimits.MAX_PAGE_BYTES + 29)
                require(b.size <= ArchiveLimits.MAX_PAGE_BYTES + 28); b
            }
            val plain = open(bytes, aad(count, previous))
            val batch = try { ArchiveCodec.decode(plain) } finally { plain.fill(0) }
            checkBefore(cursors[batch.before.stream], batch.before)
            cursors[batch.after.stream] = batch.after
            consume(batch); previous = ArchiveCodec.sha256(bytes); count++
        }
        return Head(count, previous, cursors)
    }
    private fun checkBefore(current: ArchiveCursor?, expected: ArchiveCursor) {
        if (current == null) require(expected.page == 0L && expected.token == null && !expected.complete)
        else check(current == expected) { "HEALTH_ARCHIVE_CONCURRENT_UPDATE" }
    }
    @Synchronized
    private fun <T> locked(block: () -> T): T {
        val lock = File(directory, "archive.lock")
        require(!Files.isSymbolicLink(lock.toPath()))
        return RandomAccessFile(lock,"rw").channel.use { c -> c.lock().use { block() } }
    }
    override fun cursor(stream: String): ArchiveCursor? = locked { scan().cursors[stream] }
    override fun append(batch: ArchiveBatch) = locked {
        val plain = ArchiveCodec.encode(batch)
        try {
            val head = scan(); checkBefore(head.cursors[batch.before.stream], batch.before)
            val destination = File(directory, "%012d.hpage".format(head.count)).toPath()
            check(!Files.exists(destination))
            val encrypted = seal(plain, aad(head.count, head.digest))
            val temporary = Files.createTempFile(directory.toPath(), "pending-", ".tmp")
            try {
                RandomAccessFile(temporary.toFile(),"rw").use { it.write(encrypted); it.fd.sync() }
                Files.move(temporary, destination, StandardCopyOption.ATOMIC_MOVE)
                FileChannel.open(directory.toPath(), StandardOpenOption.READ).use { it.force(true) }
            } finally { Files.deleteIfExists(temporary) }
        } finally { plain.fill(0) }
    }
    /** Visitor is bounded to one page at a time. Caller must not log/export raw pages implicitly. */
    fun replay(consume: (ArchiveBatch) -> Unit) = locked { scan(consume); Unit }
}
