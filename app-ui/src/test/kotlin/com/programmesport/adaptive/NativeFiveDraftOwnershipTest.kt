package com.programmesport.adaptive

import java.io.File
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class NativeFiveDraftOwnershipTest {
    @get:Rule val temporary=TemporaryFolder()
    @Test fun absentNamespaceReturnsExactlyToAbsenceWithoutTouchingSibling() {
        val noBackup=temporary.newFolder("absent")
        val sentinel=File(noBackup,"unrelated").apply {writeText("keep")}
        val policy=NativeFiveDraftOwnership(noBackup)
        assertFalse(policy.observeInitiallyEmpty())
        assertTrue(policy.root.mkdir())
        policy.verifyOwnedEmpty();policy.verifyOwnedFootprintBeforeClear()
        policy.finishAfterRealClear(false)
        assertFalse(policy.root.exists());assertEquals("keep",sentinel.readText())
    }
    @Test fun preexistingEmptyDirectoryIsRetained() {
        val policy=NativeFiveDraftOwnership(temporary.newFolder("empty"))
        assertTrue(policy.root.mkdir());assertTrue(policy.observeInitiallyEmpty())
        policy.finishAfterRealClear(true);assertTrue(policy.root.isDirectory)
    }
    @Test fun existingSnapshotAndEvenEmptyStageRefuseBeforeMutation() {
        for(name in listOf("snapshot","stage")) {
            val policy=NativeFiveDraftOwnership(temporary.newFolder(name));assertTrue(policy.root.mkdir())
            val existing=File(policy.root,if(name=="snapshot")"draft-v1.outdoor" else "staging")
            if(name=="snapshot")existing.writeText("opaque original") else assertTrue(existing.mkdir())
            assertThrows(IllegalStateException::class.java) {policy.observeInitiallyEmpty()}
            assertTrue(existing.exists())
            if(name=="snapshot")assertEquals("opaque original",existing.readText())
        }
    }
    @Test fun unknownOrIncompleteOwnedFootprintIsNeverDeletedByPolicy() {
        val policy=NativeFiveDraftOwnership(temporary.newFolder("unknown"));assertTrue(policy.root.mkdir())
        val other=File(policy.root,"do-not-delete").apply {writeText("original")}
        assertThrows(IllegalStateException::class.java) {policy.verifyOwnedFootprintBeforeClear()}
        assertThrows(IllegalStateException::class.java) {policy.finishAfterRealClear(false)}
        assertEquals("original",other.readText())
    }
    @Test fun knownStoreFootprintIsAcceptedButNeverRemovedUntilRealStoreClears() {
        val policy=NativeFiveDraftOwnership(temporary.newFolder("owned"));assertFalse(policy.observeInitiallyEmpty())
        assertTrue(policy.root.mkdir())
        val snapshot=File(policy.root,"draft-v1.outdoor").apply {writeText("synthetic ciphertext")}
        val stage=File(policy.root,"staging").apply {mkdir()}
        val pending=File(stage,"restore-123.pending").apply {writeText("synthetic pending")}
        policy.verifyOwnedFootprintBeforeClear()
        assertThrows(IllegalStateException::class.java) {policy.finishAfterRealClear(false)}
        assertTrue(snapshot.exists());assertTrue(pending.exists())
        pending.delete();stage.delete();snapshot.delete() // stand-in for clear in this filesystem policy test only
        policy.finishAfterRealClear(false);assertFalse(policy.root.exists())
    }
}
