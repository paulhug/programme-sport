package com.programmesport.adaptive

import android.security.keystore.KeyProperties
import org.junit.Assert.*
import org.junit.Test

class NativeKeystoreSecurityPolicyTest {
    private val source = "a".repeat(40)
    private val run = "9d79ffec-bbeb-42f1-8c52-39c051e05813"
    private fun admitted(suite: String = NativeKeystoreSecurityPolicy.SUITE,
        method: String = NativeKeystoreSecurityPolicy.METHOD,
        selector: String? = "${NativeKeystoreSecurityPolicy.SUITE}#${NativeKeystoreSecurityPolicy.METHOD}",
        optIn: String? = NativeKeystoreSecurityPolicy.CONTRACT, sha: String = source, id: String = run) =
        NativeKeystoreSecurityPolicy.admits(suite, method, selector, optIn, sha, id)

    @Test fun aGeneralSuiteOrMissingExplicitOptInCannotInspectKeys() {
        assertTrue(admitted())
        assertFalse(admitted(selector = NativeKeystoreSecurityPolicy.SUITE))
        assertFalse(admitted(selector = null))
        assertFalse(admitted(selector = "${NativeKeystoreSecurityPolicy.SUITE}#${NativeKeystoreSecurityPolicy.METHOD},Other"))
        assertFalse(admitted(suite = "Other"))
        assertFalse(admitted(method = "other"))
        assertFalse(admitted(optIn = null))
        assertFalse(admitted(optIn = "true"))
        assertFalse(admitted(optIn = "existing-production-keyinfo-v1"))
    }

    @Test fun receiptsMustBelongToAnExactSourceAndCanonicalRun() {
        for (sha in listOf("", source.take(8), source.uppercase(), "$source\n")) assertFalse(admitted(sha = sha))
        for (id in listOf("", "../$run", run.uppercase(), "$run\n", run.replace("42f1", "12f1")))
            assertFalse(admitted(id = id))
    }

    @Test fun softwareUnknownAndUnavailableMetadataNeverBecomeHardware() {
        assertEquals(NativeKeystoreSecurityPolicy.Level.LOGICIEL,
            NativeKeystoreSecurityPolicy.securityDetail(KeyProperties.SECURITY_LEVEL_SOFTWARE).level)
        for (value in listOf(null, KeyProperties.SECURITY_LEVEL_UNKNOWN, 99))
            assertEquals(NativeKeystoreSecurityPolicy.Level.INCONNU, NativeKeystoreSecurityPolicy.securityDetail(value).level)
        assertEquals(NativeKeystoreSecurityPolicy.Level.INCONNU, NativeKeystoreSecurityPolicy.legacyDetail(null).level)
        assertEquals(NativeKeystoreSecurityPolicy.Level.LOGICIEL, NativeKeystoreSecurityPolicy.legacyDetail(false).level)
    }

    @Test fun hardwareClassificationDoesNotInventASpecificBackend() {
        for (value in listOf(KeyProperties.SECURITY_LEVEL_TRUSTED_ENVIRONMENT, KeyProperties.SECURITY_LEVEL_STRONGBOX,
            KeyProperties.SECURITY_LEVEL_UNKNOWN_SECURE))
            assertEquals(NativeKeystoreSecurityPolicy.Level.MATERIEL, NativeKeystoreSecurityPolicy.securityDetail(value).level)
        assertEquals(NativeKeystoreSecurityPolicy.Level.MATERIEL, NativeKeystoreSecurityPolicy.legacyDetail(true).level)
        assertEquals(setOf("MATERIEL", "LOGICIEL", "INCONNU"), NativeKeystoreSecurityPolicy.Level.entries.map { it.name }.toSet())
    }

    @Test fun receiptsPreserveSpecificMetadataWithoutInventingBackendOrExceptionText() {
        assertEquals("SECURITY_LEVEL_TRUSTED_ENVIRONMENT", NativeKeystoreSecurityPolicy.securityDetail(1).name)
        assertEquals("SECURITY_LEVEL_STRONGBOX", NativeKeystoreSecurityPolicy.securityDetail(2).name)
        assertEquals("SECURITY_LEVEL_UNKNOWN_SECURE", NativeKeystoreSecurityPolicy.securityDetail(-1).name)
        assertEquals("SECURITY_LEVEL_UNKNOWN", NativeKeystoreSecurityPolicy.securityDetail(-2).name)
        assertEquals("SECURITY_LEVEL_UNRECOGNIZED", NativeKeystoreSecurityPolicy.securityDetail(99).name)
        assertEquals("LEGACY_INSIDE_SECURE_HARDWARE_TRUE", NativeKeystoreSecurityPolicy.legacyDetail(true).name)
        assertEquals("LEGACY_INSIDE_SECURE_HARDWARE_FALSE", NativeKeystoreSecurityPolicy.legacyDetail(false).name)
        val unmeasured = listOf("KEYINFO_UNAVAILABLE", "ALIAS_ABSENT", "NOT_SECRET_KEY", "KEYINFO_ALIAS_MISMATCH",
            "GENERAL_SECURITY_EXCEPTION", "PROVIDER_EXCEPTION", "SECURITY_EXCEPTION")
        for (name in unmeasured) assertEquals(NativeKeystoreSecurityPolicy.Level.INCONNU,
            NativeKeystoreSecurityPolicy.Detail.valueOf(name).level)
    }
}
