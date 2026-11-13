package com.programmesport.adaptive

import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption

/** Ownership is acquired only over an absent or genuinely empty private Atelier namespace. */
internal class NativeFiveDraftOwnership(noBackup:File) {
    private val parent=noBackup.canonicalFile
    val root=File(parent,"ambition-draft-v1")
    private val snapshot=File(root,"draft-v1.outdoor")
    private val stage=File(root,"staging")
    private fun exists(file:File)=Files.exists(file.toPath(),LinkOption.NOFOLLOW_LINKS)
    private fun safeRoot() {
        check(root.canonicalFile.parentFile==parent && !Files.isSymbolicLink(root.toPath())) {
            "FIVE_DRAFT_PRIVATE_NAMESPACE_REQUIRED" }
        if(exists(root))check(root.isDirectory) {"FIVE_DRAFT_DIRECTORY_REQUIRED"}
    }
    /** Read-only. Existing snapshot, staging (even empty), unknown files and unreadable roots refuse. */
    fun observeInitiallyEmpty():Boolean {
        safeRoot()
        if(!exists(root))return false
        check(checkNotNull(root.listFiles()).isEmpty()) {"FIVE_PREEXISTING_DRAFT_OR_STAGE_REFUSED"}
        return true
    }
    fun verifyOwnedEmpty() {observeInitiallyEmpty()}
    /** Call only after authenticated ownership and all Activity/ViewModel jobs have terminated. */
    fun verifyOwnedFootprintBeforeClear() {
        safeRoot()
        if(!exists(root))return
        val entries=checkNotNull(root.listFiles())
        check(entries.all {it.name in setOf(snapshot.name,stage.name) && !Files.isSymbolicLink(it.toPath()) &&
            it.canonicalFile.parentFile==root.canonicalFile}) {"FIVE_UNOWNED_DRAFT_ENTRY_REFUSED"}
        if(exists(snapshot))check(snapshot.isFile)
        if(exists(stage)) {
            check(stage.isDirectory)
            check(checkNotNull(stage.listFiles()).all {
                it.isFile && !Files.isSymbolicLink(it.toPath()) && it.canonicalFile.parentFile==stage.canonicalFile &&
                    (it.name==snapshot.name || Regex("restore-[A-Za-z0-9_-]+\\.pending").matches(it.name))
            }) {"FIVE_UNOWNED_DRAFT_STAGE_ENTRY_REFUSED"}
        }
    }
    /** The real store must already have cleared its own files. Delete only an acquired empty root. */
    fun finishAfterRealClear(initialRootExisted:Boolean) {
        safeRoot()
        if(exists(root))check(checkNotNull(root.listFiles()).isEmpty()) {"FIVE_DRAFT_CLEAR_INCOMPLETE"}
        if(initialRootExisted)check(exists(root)) {"FIVE_ORIGINAL_EMPTY_DRAFT_ROOT_MISSING"}
        else if(exists(root))Files.delete(root.toPath())
        check(exists(root)==initialRootExisted) {"FIVE_DRAFT_NAMESPACE_NOT_RESTORED"}
    }
}
