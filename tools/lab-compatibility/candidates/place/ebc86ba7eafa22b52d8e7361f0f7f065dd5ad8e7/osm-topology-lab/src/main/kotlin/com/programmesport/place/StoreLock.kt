package com.programmesport.place

import java.io.File
import java.io.RandomAccessFile
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.locks.ReentrantLock

/**
 * Verrou d'un dossier de magasin (D-STORE-04) : exclusion entre instances du même processus (verrou JVM par chemin canonique)
 * ET entre processus (verrou de fichier `root/.lock`). Réentrant dans un même fil. Le fichier de verrou est vide et jamais supprimé.
 */
class StoreLock private constructor(private val root: File, private val jvm: ReentrantLock) {
    inline fun <T> with(block: () -> T): T { acquire(); try { return block() } finally { release() } }

    private var depth = 0
    private var raf: RandomAccessFile? = null
    private var fileLock: java.nio.channels.FileLock? = null

    fun acquire() {
        jvm.lock()
        if (depth++ == 0) try {
            root.mkdirs(); val r = RandomAccessFile(File(root, ".lock"), "rw"); raf = r; fileLock = r.channel.lock()
        } catch (e: Exception) { depth--; raf?.close(); raf = null; jvm.unlock(); throw e }
    }
    fun release() {
        if (--depth == 0) { runCatching { fileLock?.release() }; runCatching { raf?.close() }; fileLock = null; raf = null }
        jvm.unlock()
    }

    companion object {
        private val locks = ConcurrentHashMap<String, StoreLock>()
        fun of(root: File): StoreLock { val key = runCatching { root.absoluteFile.normalize().path }.getOrDefault(root.path)
            return locks.computeIfAbsent(key) { StoreLock(root, ReentrantLock()) } }
    }
}
