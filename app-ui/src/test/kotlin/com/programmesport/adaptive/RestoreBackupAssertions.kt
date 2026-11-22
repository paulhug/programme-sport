package com.programmesport.adaptive

import com.programmesport.Entry
import com.programmesport.JournalRestoreReceipt
import com.programmesport.Repository
import java.io.Closeable
import org.junit.Assert.*

/** Verifies exact replacement and the authenticated production return path, never
 * just the presence of an archive file. The preview's private staging is closed. */
internal suspend fun assertAuthenticatedRestore(
    repository:Repository,receipt:JournalRestoreReceipt,
    admittedEntries:List<Entry>,previousEntries:List<Entry>,
) {
    assertEquals(admittedEntries,repository.backup().entries)
    assertTrue(repository.automaticJournalBackups().any {it.id==receipt.automaticBackup.id})
    val previous=repository.prepareAutomaticJournalBackup(receipt.automaticBackup.id)
    try {assertEquals(previousEntries,previous.entries.toList())}
    finally {(previous.entries as? Closeable)?.close()}
}
