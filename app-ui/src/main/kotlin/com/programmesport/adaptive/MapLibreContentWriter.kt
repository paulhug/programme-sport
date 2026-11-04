package com.programmesport.adaptive

import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.TreeSet
import java.lang.ref.WeakReference

/** Disposable MapLibre content only. One bounded index per private directory avoids listing and
 * sorting the entire cache at every tile. No URL, viewport or owner is retained in this index.
 * Cache misses/refused writes never invalidate an admitted network response. */
internal class MapLibreContentWriter(private val directory: File, private val maxBytes: Long,
    private val maxEntries: Int) {
    private class Entry(val file: File, val bytes: Long, val stamp: Long)
    private class Index {
        var loaded = false
        var size = 0L
        var scanned = 0L
        var inspections = 0L
        var evictionChecks = 0L
        val entries = mutableMapOf<String, Entry>()
        val oldest = TreeSet<Entry>(compareBy<Entry> { it.stamp }.thenBy { it.file.name })
        fun remove(entry: Entry) { entries.remove(entry.file.name); oldest.remove(entry); size -= entry.bytes }
        fun add(entry: Entry) { entries[entry.file.name] = entry; oldest.add(entry); size += entry.bytes }
    }
    private val directoryKey = directory.absoluteFile.normalize().path
    private val index: Index = synchronized(indices) {
        indices.entries.removeAll {it.value.get()==null}
        indices[directoryKey]?.get() ?: Index().also {indices[directoryKey]=WeakReference(it)}
    }
    init { require(maxBytes > 0 && maxEntries in 1..MAX_INDEX_ENTRIES) }

    private fun safe(file: File) = !Files.isSymbolicLink(directory.toPath()) && directory.isDirectory &&
        !Files.isSymbolicLink(file.toPath()) && file.parentFile == directory

    private fun load(): Boolean {
        if (index.loaded) return true
        index.entries.clear(); index.oldest.clear(); index.size = 0L
        index.scanned++
        var visited = 0
        Files.newDirectoryStream(directory.toPath()).use { stream ->
            for (path in stream) {
                if (++visited > MAX_INDEX_ENTRIES) return false
                index.inspections++
                val file = path.toFile()
                if (Files.isSymbolicLink(path) || !file.isFile) return false
                if (file.name.startsWith("cache-") && file.name.endsWith(".tmp")) {
                    if (!file.delete()) return false
                    continue
                }
                if (!FILE_NAME.matches(file.name) || index.entries.size >= MAX_INDEX_ENTRIES) return false
                val bytes = file.length()
                if (bytes < 0 || index.size > Long.MAX_VALUE - bytes) return false
                index.add(Entry(file, bytes, file.lastModified()))
            }
        }
        index.loaded = true
        return true
    }

    private fun matches(file:File,fingerprint:ByteArray?):Boolean {
        if(fingerprint==null)return true
        if(fingerprint.size!=32 || !safe(file) || !file.isFile || file.length()<32L)return false
        return try {java.io.RandomAccessFile(file,"r").use {input->
            input.seek(input.length()-32L)
            val current=ByteArray(32).also(input::readFully)
            java.security.MessageDigest.isEqual(current,fingerprint)
        }} catch(_:IOException) {false} catch(_:SecurityException) {false}
    }
    fun write(file:File,bytes:ByteArray):Boolean=writeIfCurrent(file,bytes,null)
    internal fun writeIfCurrent(file: File, bytes: ByteArray, fingerprint:ByteArray?): Boolean = synchronized(index) {
        if (bytes.size > maxBytes || file.parentFile != directory || !FILE_NAME.matches(file.name)) return false
        var temporary: File? = null
        try {
            if (!directory.isDirectory && !directory.mkdirs()) return false
            if (!safe(file) || !matches(file,fingerprint) || !load()) return false
            val previous = index.entries[file.name]
            val replaced = previous?.bytes ?: 0L
            fun fits() = index.size - replaced + bytes.size <= maxBytes &&
                index.entries.size + (if (previous == null) 1 else 0) <= maxEntries
            var evicted = 0
            val iterator = index.oldest.iterator()
            while (!fits() && iterator.hasNext() && evicted < MAX_EVICTIONS_PER_WRITE) {
                val old = iterator.next()
                if (old === previous) continue
                index.evictionChecks++; evicted++
                if (!safe(old.file)) return false
                if (old.file.delete() || !old.file.exists()) {
                    iterator.remove(); index.entries.remove(old.file.name); index.size -= old.bytes
                } else return false
            }
            if (!fits()) return false
            temporary = File.createTempFile("cache-", ".tmp", directory)
            temporary.writeBytes(bytes)
            try {
                Files.move(temporary.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
            } catch (_: java.nio.file.AtomicMoveNotSupportedException) {
                Files.move(temporary.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
            }
            previous?.let(index::remove)
            index.add(Entry(file, bytes.size.toLong(), file.lastModified()))
            true
        } catch (_: IOException) { false } catch (_: SecurityException) { false }
        finally { temporary?.delete() }
    }

    fun delete(file:File):Boolean=deleteIfCurrent(file,null)
    internal fun deleteIfCurrent(file: File,fingerprint:ByteArray?): Boolean = synchronized(index) {
        if (!safe(file) || !matches(file,fingerprint)) return false
        val removed = file.delete() || !file.exists()
        if (removed) index.entries[file.name]?.let(index::remove)
        removed
    }
    fun invalidate() = synchronized(index) {
        index.loaded = false; index.entries.clear(); index.oldest.clear(); index.size = 0L
    }
    internal fun stats(): Stats = synchronized(index) {
        Stats(index.scanned, index.inspections, index.evictionChecks, index.entries.size, index.size)
    }
    internal data class Stats(val indexScans: Long, val entryInspections: Long, val evictionChecks: Long,
        val entries: Int, val bytes: Long)

    companion object {
        const val DEFAULT_ENTRIES = 32_768 // 500 MiB / 16 KiB, above the explicit region-preparation tile bound.
        const val MAX_EVICTIONS_PER_WRITE = 256
        private const val MAX_INDEX_ENTRIES = 65_536
        private val FILE_NAME = Regex("[0-9a-f]{64}\\.tile")
        // A live writer retains its Index, so equal directory strings always share the same lock.
        // Weak values allow unused indices to disappear without depending on one writer's key identity.
        private val indices = mutableMapOf<String, WeakReference<Index>>()
    }
}
