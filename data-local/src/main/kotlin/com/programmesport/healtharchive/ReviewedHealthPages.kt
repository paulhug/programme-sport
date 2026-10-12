package com.programmesport.healtharchive

import java.io.File
import java.nio.file.Files
import javax.crypto.SecretKey
import kotlinx.serialization.json.JsonObject

/** Bounded, explicitly confirmed source archives for Galaxy validation. Not canonical sessions. */
class ReviewedHealthPages(private val root: File, private val key: () -> SecretKey) {
    data class Receipt(val id: String, val context: JsonObject, val cursor: ArchiveCursor,
        val records: Int, val deletions: Int, val pages: Int) {
        override fun toString() = "HealthArchiveReceipt(REDACTED)"
    }
    companion object {
        const val MAX_RUNS = 16
        const val MAX_PAGES = 20
        const val MAX_TOTAL_BYTES = 128L * 1024 * 1024
        private val lock = Any()
    }
    private fun folder(id: String): File {
        require(id.matches(Regex("[a-f0-9]{32}")))
        require(!Files.isSymbolicLink(root.toPath()))
        return File(root,id).also { require(!Files.isSymbolicLink(it.toPath())) }
    }
    private fun directories(): List<File> {
        require(!Files.isSymbolicLink(root.toPath()))
        if (!root.exists()) return emptyList()
        return requireNotNull(root.listFiles()).toList().also { dirs ->
            require(dirs.size <= MAX_RUNS)
            dirs.forEach { require(folder(it.name).isDirectory) }
        }
    }
    private fun journal(id: String) = EncryptedArchiveJournal(folder(id),id,key)
    fun hasData(): Boolean = synchronized(lock) {
        directories().any { d -> requireNotNull(d.listFiles()).any { it.name.endsWith(".hpage") } }
    }
    fun receipts(): List<Receipt> = synchronized(lock) {
        directories().mapNotNull { read(it.name) }
    }
    fun read(id: String, visitor: (ArchiveBatch) -> Unit = {}): Receipt? = synchronized(lock) {
        if (!folder(id).exists()) return@synchronized null
        var last: ArchiveBatch?=null; var context: JsonObject?=null
        var records=0; var deletions=0; var pages=0
        journal(id).replay { batch ->
            require(++pages <= MAX_PAGES)
            require(batch.before.generation == id && batch.requestContext != null)
            if (last != null) {
                require(batch.before == last!!.after)
                require(batch.requestContext == context)
            }
            context=batch.requestContext; last=batch
            records+=batch.upserts.size; deletions+=batch.deletions.size
            visitor(batch)
        }
        last?.let { Receipt(id,requireNotNull(context),it.after,records,deletions,pages) }
    }
    /** Retain one decrypted page at a time; replay still authenticates the complete archive. No write. */
    fun page(id: String, index: Int): ArchiveBatch? = synchronized(lock) {
        require(index in 0 until MAX_PAGES)
        var current = 0
        var selected: ArchiveBatch? = null
        read(id) { if (current++ == index) selected = it }
        selected
    }
    fun confirm(id: String, batch: ArchiveBatch, userConfirmed: Boolean): Receipt = synchronized(lock) {
        require(userConfirmed) { "HEALTH_CONFIRMATION_REQUIRED" }
        require(batch.before.generation == id && batch.requestContext != null)
        val dirs=directories()
        require(folder(id).exists() || dirs.size < MAX_RUNS) { "HEALTH_ARCHIVE_RUN_LIMIT" }
        val current=read(id)
        require((current?.pages ?: 0) < MAX_PAGES) { "HEALTH_ARCHIVE_PAGE_LIMIT" }
        if (current != null) {
            require(current.context == batch.requestContext && current.cursor == batch.before)
        }
        val bytes=ArchiveCodec.encode(batch).size.toLong() + 28
        val used=dirs.sumOf { d -> requireNotNull(d.listFiles()).sumOf { it.length() } }
        require(used+bytes <= MAX_TOTAL_BYTES) { "HEALTH_ARCHIVE_STORAGE_LIMIT" }
        journal(id).append(batch)
        requireNotNull(read(id))
    }
    fun delete(id: String, userConfirmed: Boolean) = synchronized(lock) {
        require(userConfirmed)
        val dir=folder(id)
        check(!dir.exists() || dir.deleteRecursively()) { "HEALTH_ARCHIVE_DELETE_FAILED" }
        check(!dir.exists())
    }
    fun deleteAll(userConfirmed: Boolean) = synchronized(lock) {
        require(userConfirmed)
        directories().forEach { delete(it.name,true) }
        check(!hasData())
    }
}
