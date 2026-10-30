package com.programmesport

import java.io.File
import java.io.IOException

/** Disposable private cache. A full disk must not discard an otherwise valid network response. */
class MapDiskCache(
    private val directory: File,
    private val maxBytes: Long,
    private val maxEntries: Int,
) {
    init {
        require(maxBytes > 0 && maxEntries > 0)
    }

    fun write(file: File, bytes: ByteArray): Boolean {
        require(file.parentFile == directory)
        if (bytes.size > maxBytes) return false
        var temporary: File? = null
        return try {
            if (!directory.isDirectory && !directory.mkdirs()) return false
            // A killed write leaves cache-*.tmp. It is not a tile. Counting it
            // evicts a neighbour on the next replacement. Callers serialize one
            // directory; this class does not share a write with another thread.
            directory.listFiles()?.forEach { leftover ->
                if (
                    leftover.isFile &&
                        leftover != file &&
                        leftover.name.startsWith("cache-") &&
                        leftover.name.endsWith(".tmp")
                )
                    leftover.delete()
            }
            val files = directory.listFiles()?.filter { it.isFile } ?: return false
            val existing = files.firstOrNull { it == file }
            val replacedBytes = existing?.length() ?: 0L
            var size = files.sumOf { it.length() }
            var count = files.size
            // A replacement keeps the previous file readable until rename. That
            // temporary file must not evict a neighbour when the steady state
            // still fits: the replaced entry is not an additional slot.
            fun fits() =
                size - replacedBytes + bytes.size <= maxBytes &&
                    (if (existing != null) count else count + 1) <= maxEntries
            for (old in files.filter { it != file }.sortedBy { it.lastModified() }) {
                if (fits()) break
                val length = old.length()
                if (old.delete()) {
                    size -= length
                    count--
                }
            }
            if (!fits()) return false
            temporary = File.createTempFile("cache-", ".tmp", directory)
            temporary.writeBytes(bytes)
            moveIntoPlace(temporary, file)
            true
        } catch (_: IOException) {
            false
        } catch (_: SecurityException) {
            false
        } finally {
            temporary?.delete()
        }
    }

    /** File.renameTo never replaces an existing destination on Windows: an entry replacement
     * would fail outside Linux. The explicit NIO move replaces atomically where the platform
     * supports it (POSIX, Android) and falls back to a plain replacing move elsewhere. */
    private fun moveIntoPlace(from: File, to: File) {
        try {
            java.nio.file.Files.move(
                from.toPath(), to.toPath(),
                java.nio.file.StandardCopyOption.REPLACE_EXISTING,
                java.nio.file.StandardCopyOption.ATOMIC_MOVE,
            )
        } catch (_: java.nio.file.AtomicMoveNotSupportedException) {
            java.nio.file.Files.move(
                from.toPath(), to.toPath(),
                java.nio.file.StandardCopyOption.REPLACE_EXISTING,
            )
        }
    }
}
