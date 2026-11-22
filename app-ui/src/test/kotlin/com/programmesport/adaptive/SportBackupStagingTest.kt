package com.programmesport.adaptive

import java.nio.file.Files
import org.junit.Assert.*
import org.junit.Test

class SportBackupStagingTest {
    @Test fun failedCrashCleanupCannotAdmitAnotherWindowUntilTheLeftoversAreRemoved() {
        val root = Files.createTempDirectory("synthetic-backup-failed-cleanup").toFile()
        try {
            val folder = root.resolve("sport-backup-import").apply { mkdirs() }
            // A nonempty entry cannot be deleted as a file, on every supported host filesystem.
            val blocked = folder.resolve("sport-restore-blocked.tmp").apply { mkdir() }
            val sentinel = blocked.resolve("keep.tmp").apply { writeText("synthetic stale plaintext") }
            repeat(2) {
                assertThrows(IllegalStateException::class.java) { SportBackupStaging.prepare(root) }
                assertTrue(sentinel.exists())
            }
            assertTrue(sentinel.delete()); assertTrue(blocked.delete())
            val leftover = folder.resolve("sport-restore-retry.tmp").apply { writeText("synthetic stale plaintext") }
            val admitted = SportBackupStaging.prepare(root)
            assertFalse(leftover.exists())
            val live = admitted.resolve("sport-restore-current.tmp").apply { writeText("synthetic authenticated preview") }
            assertEquals(admitted, SportBackupStaging.prepare(root))
            assertTrue(live.exists())
        } finally { root.deleteRecursively() }
    }

    @Test fun aSecondWindowPreservesTheLivePreviewAfterTheOneTimeCrashCleanup() {
        val root = Files.createTempDirectory("synthetic-backup-cache").toFile()
        try {
            val old = root.resolve("sport-backup-import").apply { mkdirs() }.resolve("sport-restore-old.tmp").apply { writeText("synthetic") }
            val unrelated = old.parentFile.resolve("other.tmp").apply { writeText("synthetic") }
            val first = SportBackupStaging.prepare(root)
            assertFalse(old.exists()); assertTrue(unrelated.exists())
            val current = first.resolve("sport-restore-current.tmp").apply { writeText("synthetic authenticated preview") }
            assertEquals(first, SportBackupStaging.prepare(root))
            assertTrue(current.exists())
        } finally { root.deleteRecursively() }
    }
}
