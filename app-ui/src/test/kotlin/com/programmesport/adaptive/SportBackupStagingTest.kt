package com.programmesport.adaptive

import java.nio.file.Files
import org.junit.Assert.*
import org.junit.Test

class SportBackupStagingTest {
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
