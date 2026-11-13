package com.programmesport.adaptive

import java.io.File
import java.nio.file.Files
import org.junit.Assert.*
import org.junit.Assume.assumeNoException
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class NativeFiveContinuityNamespaceTest {
    @get:Rule val temporary = TemporaryFolder()
    private val run = "five13-continuity"

    @Test fun canonicalParentIsAcquiredBeforeComparingTheSyntheticChild() {
        val parent = temporary.newFolder("private")
        File(parent, "alias-segment").mkdir()
        val supplied = File(parent, "alias-segment/..")
        val oldRoot = File(supplied, "SYNTHETIC-five-continuity-$run")
        assertNotEquals(oldRoot.absoluteFile, oldRoot.canonicalFile)
        val namespace = NativeFiveContinuityNamespace(supplied, run)
        assertEquals(parent.canonicalFile, namespace.root.parentFile)
        assertEquals(namespace.root.absoluteFile, namespace.verify().canonicalFile)
        assertFalse(namespace.root.exists()) // Admission never creates or repairs a namespace.
    }

    @Test fun existingRunDirectoryIsOnlyObservedAndNeverChanged() {
        val namespace = NativeFiveContinuityNamespace(temporary.newFolder("private"), run)
        assertTrue(namespace.root.mkdir())
        val checkpoint = File(namespace.root, "ready.json").apply { writeText("synthetic checkpoint") }
        namespace.verify()
        assertEquals("synthetic checkpoint", checkpoint.readText())
        assertEquals(listOf("ready.json"), namespace.root.list()!!.toList())
    }

    @Test fun traversalSeparatorsAndUnboundedRunIdsAreRefused() {
        val parent = temporary.newFolder("private")
        for (invalid in listOf("../outside", "validrun/child", "validrun\\child", "", "x".repeat(65))) {
            assertThrows(IllegalStateException::class.java) { NativeFiveContinuityNamespace(parent, invalid) }
        }
        assertTrue(parent.list()!!.isEmpty())
    }

    @Test fun unavailableParentAndNonDirectoryRunRefuseWithoutDeletingAnything() {
        val parent = temporary.newFolder("private")
        assertThrows(IllegalStateException::class.java) {
            NativeFiveContinuityNamespace(File(parent, "absent-parent"), run)
        }
        val namespace = NativeFiveContinuityNamespace(parent, run)
        namespace.root.writeText("do not overwrite")
        val refused = assertThrows(IllegalStateException::class.java) { namespace.verify() }
        assertTrue(refused.message!!.startsWith("FIVE_CONTINUITY_DIRECTORY_REQUIRED"))
        assertEquals("do not overwrite", namespace.root.readText())
    }

    @Test fun rootLinksToSiblingsAreRefusedEvenWhenTheirTargetStaysInThePrivateParent() {
        val parent = temporary.newFolder("private")
        val namespace = NativeFiveContinuityNamespace(parent, run)
        val target = File(parent, "unacquired-sibling").apply { mkdir() }
        val sentinel = File(target, "keep").apply { writeText("original") }
        link(namespace.root, target)
        val refused = assertThrows(IllegalStateException::class.java) { namespace.verify() }
        assertTrue(refused.message!!.contains("symbolic_link=true"))
        assertEquals("original", sentinel.readText())
    }

    @Test fun unknownFilesAndDirectoriesRefuseWithoutRemovingTheUnexpectedEntry() {
        for (name in listOf("unacquired.txt", "original.enc")) {
            val namespace = NativeFiveContinuityNamespace(temporary.newFolder(name), run)
            namespace.root.mkdir()
            val entry = File(namespace.root, name)
            if (name == "original.enc") entry.mkdir() else entry.writeText("keep")
            val refused = assertThrows(IllegalStateException::class.java) { namespace.verify() }
            assertTrue(refused.message!!.startsWith("FIVE_CONTINUITY_UNOWNED_CHECKPOINT_ENTRY_REFUSED"))
            assertTrue(entry.exists())
        }
    }

    @Test fun expectedCheckpointFilesCanNeverBeLinksEvenToAnotherExpectedSibling() {
        val namespace = NativeFiveContinuityNamespace(temporary.newFolder("private"), run)
        namespace.root.mkdir()
        val target = File(namespace.root, "original.enc").apply { writeText("synthetic ciphertext") }
        link(File(namespace.root, "state.enc"), target)
        val refused = assertThrows(IllegalStateException::class.java) { namespace.verify() }
        assertTrue(refused.message!!.startsWith("FIVE_CONTINUITY_UNOWNED_CHECKPOINT_ENTRY_REFUSED"))
        assertEquals("synthetic ciphertext", target.readText())
    }

    @Test fun metadataLinksOutsideTheRunRefuseBeforeAnyContentRead() {
        val namespace = NativeFiveContinuityNamespace(temporary.newFolder("private"), run)
        namespace.root.mkdir()
        val target = temporary.newFile("unacquired-metadata").apply { writeText("not a checkpoint") }
        link(File(namespace.root, "ready.json"), target)
        val refused = assertThrows(IllegalStateException::class.java) { namespace.verify() }
        assertTrue(refused.message!!.startsWith("FIVE_CONTINUITY_UNOWNED_CHECKPOINT_ENTRY_REFUSED"))
        assertEquals("not a checkpoint", target.readText())
    }

    @Test fun danglingAndOutsideRootLinksAreRefusedWithoutRepair() {
        for (exists in listOf(false, true)) {
            val parent = temporary.newFolder("private-$exists")
            val namespace = NativeFiveContinuityNamespace(parent, run)
            val target = File(temporary.root, "outside-$exists")
            if (exists) target.mkdir()
            link(namespace.root, target)
            val refused = assertThrows(IllegalStateException::class.java) { namespace.verify() }
            assertTrue(refused.message!!.startsWith("FIVE_CONTINUITY_PRIVATE_NAMESPACE_REFUSED"))
            assertTrue(Files.isSymbolicLink(namespace.root.toPath()))
            assertEquals(exists, target.exists())
        }
    }

    private fun link(path: File, target: File) {
        try { Files.createSymbolicLink(path.toPath(), target.toPath()) }
        catch (error: java.nio.file.FileSystemException) { assumeNoException("Host cannot create symlinks", error) }
        catch (error: UnsupportedOperationException) { assumeNoException("Host cannot create symlinks", error) }
    }
}
