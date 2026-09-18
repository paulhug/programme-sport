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
            val files = directory.listFiles()?.filter { it.isFile } ?: return false
            var size = files.sumOf { it.length() }
            var count = files.size
            // Also reserve room for the temporary file while the old entry remains readable.
            for (old in files.filter { it != file }.sortedBy { it.lastModified() }) {
                if (size + bytes.size <= maxBytes && count + 1 <= maxEntries) break
                val length = old.length()
                if (old.delete()) {
                    size -= length
                    count--
                }
            }
            if (size + bytes.size > maxBytes || count + 1 > maxEntries) return false
            temporary = File.createTempFile("cache-", ".tmp", directory)
            temporary.writeBytes(bytes)
            if (!temporary.renameTo(file)) throw IOException("Cache replacement failed")
            true
        } catch (_: IOException) {
            false
        } catch (_: SecurityException) {
            false
        } finally {
            temporary?.delete()
        }
    }
}
