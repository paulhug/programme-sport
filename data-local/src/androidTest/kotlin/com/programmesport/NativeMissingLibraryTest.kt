package com.programmesport

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** Host replaces ONLY the disposable test APK with one whose SQLCipher JNI libraries are absent. */
@RunWith(AndroidJUnit4::class)
class NativeMissingLibraryTest {
    @Test fun productionFactoryNeverFallsBackWhenJniIsUnavailable() = runBlocking {
        val mode=InstrumentationRegistry.getArguments().getString("nativeLibraryMode")
            ?: throw org.junit.AssumptionViolatedException("Use the explicit missing-JNI host protocol")
        val h=NativeDurabilityHarness()
        if(mode=="prepare") {
            h.close()
            Repository(h.open()).seedNativeTurn("native-missing-library")
            h.closeDatabases();h.assertEncrypted()
            return@runBlocking // Preserve the fixture for the next APK, not for a user installation.
        }
        check(mode=="missing")
        val before=h.journal().readBytes();val envelope=h.keyEnvelope().readBytes()
        try {
            assertThrows(UnsatisfiedLinkError::class.java) {runBlocking {h.open().events().all()}}
            assertArrayEquals(before,h.journal().readBytes())
            assertArrayEquals(envelope,h.keyEnvelope().readBytes())
            h.assertNoPlaintextFiles()
            assertFalse(h.context.getDatabasePath(EncryptedDatabase.LEGACY).exists())
        } finally {h.close()}
    }
}
