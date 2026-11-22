package com.programmesport.adaptive

import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption

/** Read-only admission of one synthetic run below the Context-provided private parent. */
internal class NativeFiveContinuityNamespace(noBackup: File, run: String) {
    private val suppliedParent = noBackup.absoluteFile
    private val parent = noBackup.canonicalFile
    val root: File

    init {
        check(Regex("[a-zA-Z0-9_-]{8,64}").matches(run)) { "FIVE_CONTINUITY_RUN_ID_REQUIRED" }
        // Android may expose its private directory through an alias. Acquire its canonical parent
        // once, then require the synthetic child itself to be canonical and never a link.
        root = File(parent, "SYNTHETIC-five-continuity-$run")
        verify()
    }

    fun verify(): File {
        val absolute = root.absoluteFile
        val canonical = root.canonicalFile
        val symbolicLink = Files.isSymbolicLink(root.toPath())
        check(parent.isDirectory && parent.canonicalFile == parent && !symbolicLink &&
            canonical == absolute && canonical.parentFile == parent &&
            absolute.parentFile == parent) {
            "FIVE_CONTINUITY_PRIVATE_NAMESPACE_REFUSED " +
                "supplied_parent=$suppliedParent canonical_parent=$parent " +
                "absolute=$absolute canonical=$canonical symbolic_link=$symbolicLink"
        }
        check(!Files.exists(root.toPath(), LinkOption.NOFOLLOW_LINKS) || root.isDirectory) {
            "FIVE_CONTINUITY_DIRECTORY_REQUIRED absolute=$absolute canonical=$canonical"
        }
        if (root.exists()) {
            val entries = checkNotNull(root.listFiles()) { "FIVE_CONTINUITY_UNREADABLE_NAMESPACE absolute=$absolute" }
            val expected = setOf("original.enc", "state.enc", "ready.json")
            check(entries.all { entry ->
                entry.name in expected && !Files.isSymbolicLink(entry.toPath()) &&
                    Files.isRegularFile(entry.toPath(), LinkOption.NOFOLLOW_LINKS) &&
                    entry.canonicalFile == entry.absoluteFile && entry.canonicalFile.parentFile == canonical
            }) { "FIVE_CONTINUITY_UNOWNED_CHECKPOINT_ENTRY_REFUSED absolute=$absolute" }
        }
        return root
    }
}
