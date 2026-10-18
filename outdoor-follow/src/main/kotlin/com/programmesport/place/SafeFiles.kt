package com.programmesport.place

import java.io.File
import java.io.OutputStream
import java.nio.channels.Channels
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.StandardCopyOption
import java.nio.file.StandardOpenOption

/**
 * Écritures sûres des magasins (GEO-STORE-04) : un fichier temporaire est TOUJOURS créé neuf (CREATE_NEW, sans suivre de lien) après
 * suppression de ce qui occupe son nom (un lien est supprimé lui-même, jamais sa cible). Si quelqu'un recrée le nom entre-temps,
 * la création échoue au lieu d'écrire ailleurs. Données forcées sur disque avant le renommage atomique.
 */
object SafeFiles {
    fun createFresh(f: File): FileChannel {
        Files.deleteIfExists(f.toPath())   // supprime l'entrée (lien compris), jamais la cible
        return FileChannel.open(f.toPath(), StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE, LinkOption.NOFOLLOW_LINKS)
    }
    /** Écrit via `write` dans un temporaire neuf, synchronise, puis renomme atomiquement sur `target` (un lien en `target` est remplacé, pas suivi). */
    fun writeAtomically(target: File, tmp: File, write: (OutputStream) -> Unit) {
        createFresh(tmp).use { ch -> val o = Channels.newOutputStream(ch); write(o); o.flush(); ch.force(true) }
        Files.move(tmp.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
    }
    fun isLink(f: File) = Files.isSymbolicLink(f.toPath())
}
