package com.programmesport.adaptive

import java.io.File

/** Purge only leftovers from the previous process. A second ViewModel must not erase an
 * authenticated preview or transaction currently owned by another window in this process. */
internal object SportBackupStaging {
    private val initialized = hashSetOf<String>()
    @Synchronized fun prepare(cache: File): File = File(cache, "sport-backup-import").apply {
        mkdirs()
        check(isDirectory) { "Dossier temporaire de restauration indisponible" }
        val identity = canonicalPath
        if (identity !in initialized) {
            checkNotNull(listFiles()) { "Dossier temporaire de restauration illisible" }
                .filter { it.name.startsWith("sport-restore-") }.forEach {
                check(it.delete()) { "Ancien fichier temporaire impossible à supprimer" }
            }
            // A failed cleanup must not let another window admit the leftover private plaintext.
            initialized.add(identity)
        }
    }
}
