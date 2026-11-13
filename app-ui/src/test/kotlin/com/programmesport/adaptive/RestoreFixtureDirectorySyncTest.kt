package com.programmesport.adaptive

import android.system.ErrnoException
import android.system.Os
import android.system.OsConstants
import java.io.File
import java.nio.channels.ClosedChannelException
import java.nio.file.Files
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Package robolectric.properties must install the shadow; no explicit per-test override.
 * Real host directory fsync only, not Android/SQLCipher/physical power-loss evidence. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34,36],application=TestSportApplication::class)
class RestoreFixtureDirectorySyncTest {
    private fun root()=Files.createTempDirectory("SYNTHETIC-restore-owner-sync-").toFile()

    @Test fun registeredDirectoryUsesActualHostForceAndClosesItsChannel() {
        val root=root()
        val owner=RestoreFixtureDirectorySync.register(root)
        try {
            val directory=File(root,"owner-0").apply {check(mkdir())}
            val file=File(directory,"synthetic.txt").apply {writeText("SYNTHETIC durable fixture")}
            val fd=Os.open(directory.path,OsConstants.O_RDONLY,0)
            val host=RestoreFixtureDirectorySync.channelForTest(fd)
            try {
                assertTrue(host.isOpen)
                assertEquals(1,owner.openHandles)
                Os.fsync(fd)
                assertEquals(1,owner.forcedDirectories.get())
            } finally {Os.close(fd)}
            assertFalse(host.isOpen)
            assertEquals(0,owner.openHandles)
            assertEquals("SYNTHETIC durable fixture",file.readText())
        } finally {owner.close();root.deleteRecursively()}
    }

    @Test fun actualHostForceFailurePropagatesAndFinallyClosesTheDescriptor() {
        val root=root();val owner=RestoreFixtureDirectorySync.register(root)
        try {
            val fd=Os.open(root.path,OsConstants.O_RDONLY,0)
            val host=RestoreFixtureDirectorySync.channelForTest(fd)
            host.close() // Real ClosedChannelException, not an injected successful fsync.
            try {
                val failed=assertThrows(ErrnoException::class.java) {Os.fsync(fd)}
                assertEquals(OsConstants.EIO,failed.errno)
                assertTrue(failed.cause is ClosedChannelException)
                assertEquals(0,owner.forcedDirectories.get())
            } finally {Os.close(fd)}
            assertFalse(host.isOpen)
            assertEquals(0,owner.openHandles)
        } finally {owner.close();root.deleteRecursively()}
    }

    @Test fun unregisteredDirectoriesStillUseTheOriginalFailingRobolectricLinux() {
        val root=root();val outside=Files.createTempDirectory("unregistered-sync-").toFile()
        val owner=RestoreFixtureDirectorySync.register(root)
        try {
            val failed=assertThrows(ErrnoException::class.java) {Os.open(outside.path,OsConstants.O_RDONLY,0)}
            assertEquals(OsConstants.EIO,failed.errno)
            assertEquals(0,owner.forcedDirectories.get())
            assertEquals(0,owner.openHandles)
        } finally {owner.close();root.deleteRecursively();outside.deleteRecursively()}
    }

    @Test fun aSymlinkCannotEscapeTheRegisteredNamespace() {
        val root=root();val outside=Files.createTempDirectory("outside-sync-").toFile()
        val owner=RestoreFixtureDirectorySync.register(root)
        try {
            val link=File(root,"escape")
            Files.createSymbolicLink(link.toPath(),outside.toPath())
            val failed=assertThrows(ErrnoException::class.java) {Os.open(link.path,OsConstants.O_RDONLY,0)}
            assertEquals(OsConstants.ELOOP,failed.errno)
            assertEquals(0,owner.openHandles)
            assertEquals(0,owner.forcedDirectories.get())
        } finally {owner.close();root.deleteRecursively();outside.deleteRecursively()}
    }

    @Test fun forgottenCloseIsReportedAndTheRealHostChannelIsStillClosedOnCleanup() {
        val root=root();val owner=RestoreFixtureDirectorySync.register(root)
        try {
            val fd=Os.open(root.path,OsConstants.O_RDONLY,0)
            val host=RestoreFixtureDirectorySync.channelForTest(fd)
            assertThrows(IllegalStateException::class.java) {owner.close()}
            assertFalse(host.isOpen)
            assertEquals(0,owner.openHandles)
            assertNull(RestoreFixtureDirectorySync.open(root.path,OsConstants.O_RDONLY))
        } finally {owner.close();root.deleteRecursively()}
    }
}
