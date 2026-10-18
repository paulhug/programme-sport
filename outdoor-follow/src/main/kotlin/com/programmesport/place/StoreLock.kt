package com.programmesport.place

import java.io.File
import java.nio.channels.FileChannel
import java.nio.file.LinkOption
import java.nio.file.StandardOpenOption
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.locks.ReentrantLock

/**
 * Verrou d'un dossier de magasin (D-STORE-04) : exclusion entre instances du même processus (verrou JVM par chemin canonique)
 * ET entre processus (verrou de fichier `root/.lock`). Réentrant dans un même fil. Le fichier de verrou est vide et jamais supprimé.
 * Un `.lock` qui est un lien est refusé : l'ouverture ne le suit pas et ne crée pas sa cible (GEO-S-01).
 * Un fichier ordinaire déjà présent est rouvert, pas remplacé.
 */
class StoreLock private constructor(private val root: File, private val jvm: ReentrantLock) {
    inline fun <T> with(block: () -> T): T { acquire(); try { return block() } finally { release() } }

    private var depth = 0
    private var channel: FileChannel? = null
    private var fileLock: java.nio.channels.FileLock? = null

    fun acquire() {
        jvm.lock()
        if (depth++ == 0) try {
            root.mkdirs()
            val opened = FileChannel.open(
                File(root, ".lock").toPath(),
                StandardOpenOption.READ,
                StandardOpenOption.WRITE,
                StandardOpenOption.CREATE,
                LinkOption.NOFOLLOW_LINKS,
            )
            channel = opened
            fileLock = opened.lock()
        } catch (e: Exception) {
            depth--
            runCatching { channel?.close() }
            channel = null
            jvm.unlock()
            throw e
        }
    }
    fun release() {
        if (--depth == 0) {
            runCatching { fileLock?.release() }
            runCatching { channel?.close() }
            fileLock = null
            channel = null
        }
        jvm.unlock()
    }

    companion object {
        private val locks = ConcurrentHashMap<String, StoreLock>()
        fun of(root: File): StoreLock { val key = runCatching { root.absoluteFile.normalize().path }.getOrDefault(root.path)
            return locks.computeIfAbsent(key) { StoreLock(root, ReentrantLock()) } }
    }
}
