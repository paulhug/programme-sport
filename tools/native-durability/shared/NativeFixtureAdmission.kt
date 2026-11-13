package com.programmesport.adaptive

import java.io.File

/** A failed @Before still invokes JUnit @After. Cleanup is itself a privileged fixture write. */
internal class NativeFixtureAdmission {
    var admitted: Boolean = false
        private set

    fun verify(checks: () -> Unit) {
        check(!admitted) { "FIXTURE_ALREADY_ADMITTED" }
        checks()
        admitted = true
    }
}

/** Read-only admission; initialization belongs to the explicit disposable-bench procedure. */
internal fun requireExistingNativeDebugFixture(packageName: String, emulator: Boolean, systemUser: Boolean, marker: File) {
    check(packageName == "com.programmesport.adaptive.debug") { "DEBUG_FIXTURE_PACKAGE_REQUIRED" }
    check(emulator || !systemUser) { "PERSONAL_DEBUG_USER0_REFUSED" }
    check(marker.isFile && marker.length() == 12L && marker.inputStream().use { stream ->
        val bytes = ByteArray(13)
        var size = 0
        while (size < bytes.size) {
            val count = stream.read(bytes, size, bytes.size - size)
            if (count < 0) break
            size += count
        }
        bytes.copyOf(size).contentEquals("fixture-only".toByteArray(Charsets.UTF_8))
    }) {
        "EXISTING_DISPOSABLE_DEBUG_MARKER_REQUIRED"
    }
}
